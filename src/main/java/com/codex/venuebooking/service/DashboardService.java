package com.codex.venuebooking.service;

import com.codex.venuebooking.domain.AppUser;
import com.codex.venuebooking.domain.Branch;
import com.codex.venuebooking.domain.PaymentTransaction;
import com.codex.venuebooking.domain.Reservation;
import com.codex.venuebooking.domain.ReservationStatus;
import com.codex.venuebooking.domain.Room;
import com.codex.venuebooking.domain.UserRole;
import com.codex.venuebooking.repository.AppUserRepository;
import com.codex.venuebooking.repository.BranchRepository;
import com.codex.venuebooking.repository.PaymentTransactionRepository;
import com.codex.venuebooking.repository.ReservationRepository;
import com.codex.venuebooking.repository.RoomRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
// Builds read-optimized data for the home page and each admin role's dashboard.
public class DashboardService {

    private final BranchRepository branchRepository;
    private final RoomRepository roomRepository;
    private final AppUserRepository appUserRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;

    public DashboardService(
        BranchRepository branchRepository,
        RoomRepository roomRepository,
        AppUserRepository appUserRepository,
        ReservationRepository reservationRepository,
        PaymentTransactionRepository paymentTransactionRepository
    ) {
        this.branchRepository = branchRepository;
        this.roomRepository = roomRepository;
        this.appUserRepository = appUserRepository;
        this.reservationRepository = reservationRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
    }

    public HomeSnapshot homeSnapshot() {
        // The landing page needs only headline counts plus a few featured rooms.
        long confirmedReservations = reservationRepository.findAll().stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .count();

        return new HomeSnapshot(
            branchRepository.count(),
            roomRepository.count(),
            confirmedReservations,
            roomRepository.findAllByOrderByNameAsc().stream().limit(3).toList());
    }

    // Branch admins are scoped to a single branch, so every query starts from their branch id.
    public BranchDashboard branchDashboard(String adminEmail) {
        AppUser admin = appUserRepository.findByEmailIgnoreCase(adminEmail)
            .orElseThrow(() -> new IllegalArgumentException("관리자 정보를 찾을 수 없습니다."));
        Branch branch = admin.getBranch();
        List<Room> rooms = roomRepository.findByBranchIdOrderByNameAsc(branch.getId());
        List<Reservation> reservations = reservationRepository.findByRoomBranchIdOrderByStartAtDesc(branch.getId());

        List<Reservation> upcomingReservations = reservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .filter(reservation -> reservation.getStartAt().isAfter(LocalDateTime.now()))
            .sorted(Comparator.comparing(Reservation::getStartAt))
            .limit(8)
            .toList();

        BigDecimal expectedRevenue = reservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .map(Reservation::getFinalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new BranchDashboard(branch, rooms, upcomingReservations, expectedRevenue);
    }

    // This screen is meant for day-to-day branch work, so it bundles reservation and payment info together.
    public BranchReservationManagement branchReservationManagement(
        String adminEmail,
        ReservationStatus statusFilter,
        String keyword
    ) {
        AppUser admin = appUserRepository.findByEmailIgnoreCase(adminEmail)
            .orElseThrow(() -> new IllegalArgumentException("Admin user was not found."));
        if (admin.getBranch() == null) {
            throw new IllegalArgumentException("Branch admin must be assigned to a branch.");
        }

        Branch branch = admin.getBranch();
        List<Reservation> branchReservations = reservationRepository.findByRoomBranchIdOrderByStartAtDesc(branch.getId());
        List<Long> reservationIds = branchReservations.stream()
            .map(Reservation::getId)
            .toList();

        Map<Long, PaymentTransaction> paymentByReservationId = reservationIds.isEmpty()
            ? Map.of()
            : paymentTransactionRepository.findByReservationIdIn(reservationIds)
                .stream()
                .collect(Collectors.toMap(payment -> payment.getReservation().getId(), payment -> payment));

        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        Predicate<Reservation> statusPredicate = statusFilter == null
            ? reservation -> true
            : reservation -> reservation.getStatus() == statusFilter;
        Predicate<Reservation> keywordPredicate = buildKeywordPredicate(normalizedKeyword);

        List<BranchReservationRow> rows = branchReservations.stream()
            .filter(statusPredicate)
            .filter(keywordPredicate)
            .map(reservation -> new BranchReservationRow(
                reservation,
                paymentByReservationId.get(reservation.getId())))
            .toList();

        long confirmedCount = branchReservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .count();
        long cancelledCount = branchReservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CANCELLED)
            .count();
        long upcomingCount = branchReservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .filter(reservation -> reservation.getStartAt().isAfter(LocalDateTime.now()))
            .count();

        return new BranchReservationManagement(
            branch,
            rows,
            normalizedKeyword,
            statusFilter,
            branchReservations.size(),
            rows.size(),
            confirmedCount,
            cancelledCount,
            upcomingCount
        );
    }

    // Operators see a platform-wide summary instead of branch-scoped data.
    public OperatorDashboard operatorDashboard() {
        List<Reservation> reservations = reservationRepository.findAll().stream()
            .sorted(Comparator.comparing(Reservation::getCreatedAt).reversed())
            .toList();
        BigDecimal confirmedRevenue = reservations.stream()
            .filter(reservation -> reservation.getStatus() == ReservationStatus.CONFIRMED)
            .map(Reservation::getFinalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new OperatorDashboard(
            branchRepository.count(),
            roomRepository.count(),
            appUserRepository.findByRole(UserRole.CUSTOMER).size(),
            confirmedRevenue,
            reservations.stream().limit(10).toList());
    }

    private Predicate<Reservation> buildKeywordPredicate(String normalizedKeyword) {
        if (normalizedKeyword.isBlank()) {
            return reservation -> true;
        }

        String needle = normalizedKeyword.toLowerCase(Locale.ROOT);
        return reservation ->
            containsIgnoreCase(reservation.getCode(), needle)
                || containsIgnoreCase(reservation.getRoom().getName(), needle)
                || containsIgnoreCase(reservation.getCustomer().getName(), needle)
                || containsIgnoreCase(reservation.getCustomer().getEmail(), needle);
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    public record HomeSnapshot(
        long branchCount,
        long roomCount,
        long confirmedReservationCount,
        List<Room> featuredRooms
    ) {
    }

    public record BranchDashboard(
        Branch branch,
        List<Room> rooms,
        List<Reservation> upcomingReservations,
        BigDecimal expectedRevenue
    ) {
    }

    public record BranchReservationManagement(
        Branch branch,
        List<BranchReservationRow> rows,
        String keyword,
        ReservationStatus statusFilter,
        long totalCount,
        long filteredCount,
        long confirmedCount,
        long cancelledCount,
        long upcomingCount
    ) {
    }

    public record BranchReservationRow(
        Reservation reservation,
        PaymentTransaction payment
    ) {
    }

    public record OperatorDashboard(
        long branchCount,
        long roomCount,
        int customerCount,
        BigDecimal confirmedRevenue,
        List<Reservation> recentReservations
    ) {
    }
}
