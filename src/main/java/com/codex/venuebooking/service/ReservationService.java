package com.codex.venuebooking.service;

import com.codex.venuebooking.domain.AppUser;
import com.codex.venuebooking.domain.Branch;
import com.codex.venuebooking.domain.PaymentStatus;
import com.codex.venuebooking.domain.PaymentTransaction;
import com.codex.venuebooking.domain.Reservation;
import com.codex.venuebooking.domain.ReservationStatus;
import com.codex.venuebooking.domain.Room;
import com.codex.venuebooking.repository.AppUserRepository;
import com.codex.venuebooking.repository.PaymentTransactionRepository;
import com.codex.venuebooking.repository.ReservationRepository;
import com.codex.venuebooking.repository.RoomRepository;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
// Owns the reservation lifecycle: create, customer-side cancel, and conflict checks.
public class ReservationService {

    // Reservations in these states still occupy the room schedule.
    private static final Set<ReservationStatus> BLOCKING_STATUSES = Set.of(
        ReservationStatus.PENDING_PAYMENT,
        ReservationStatus.CONFIRMED
    );

    private final RoomRepository roomRepository;
    private final AppUserRepository appUserRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PricingService pricingService;
    private final CancellationPolicyService cancellationPolicyService;

    public ReservationService(
        RoomRepository roomRepository,
        AppUserRepository appUserRepository,
        ReservationRepository reservationRepository,
        PaymentTransactionRepository paymentTransactionRepository,
        PricingService pricingService,
        CancellationPolicyService cancellationPolicyService
    ) {
        this.roomRepository = roomRepository;
        this.appUserRepository = appUserRepository;
        this.reservationRepository = reservationRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.pricingService = pricingService;
        this.cancellationPolicyService = cancellationPolicyService;
    }

    public List<Reservation> findReservationsForCustomer(String email) {
        return reservationRepository.findByCustomerEmailOrderByStartAtDesc(email);
    }

    public CancellationPolicyService.CancellationQuote previewCancellation(Reservation reservation) {
        return cancellationPolicyService.quote(reservation, LocalDateTime.now());
    }

    @Transactional
    public Reservation createReservation(Long roomId, String email, LocalDateTime startAt, int durationMinutes) {
        Room room = roomRepository.findById(roomId)
            .orElseThrow(() -> new IllegalArgumentException("선택한 공간을 찾을 수 없습니다."));
        AppUser customer = appUserRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new IllegalArgumentException("로그인 사용자를 찾을 수 없습니다."));

        // The request becomes a real reservation only after rule validation and overlap checks pass.
        validateBusinessRules(room, startAt, durationMinutes);

        LocalDateTime endAt = startAt.plusMinutes(durationMinutes);
        ensureAvailability(room, startAt, endAt);

        // For the current MVP, payment is recorded immediately as a demo successful charge.
        PricingService.PriceQuote quote = pricingService.quote(room, durationMinutes);
        Reservation reservation = new Reservation(
            issueCode(),
            customer,
            room,
            startAt,
            endAt,
            durationMinutes,
            quote.totalAmount(),
            quote.totalAmount(),
            ReservationStatus.CONFIRMED,
            LocalDateTime.now());
        Reservation saved = reservationRepository.save(reservation);

        PaymentTransaction payment = new PaymentTransaction(
            saved,
            quote.totalAmount(),
            "CARD",
            "DEMO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            PaymentStatus.PAID,
            LocalDateTime.now());
        paymentTransactionRepository.save(payment);

        return saved;
    }

    @Transactional
    public CancellationPolicyService.CancellationQuote cancelReservation(Long reservationId, String email) {
        Reservation reservation = reservationRepository.findById(reservationId)
            .orElseThrow(() -> new IllegalArgumentException("예약 정보를 찾을 수 없습니다."));

        // This flow is intentionally limited to the customer who owns the reservation.
        if (!reservation.getCustomer().getEmail().equalsIgnoreCase(email)) {
            throw new IllegalArgumentException("본인 예약만 취소할 수 있습니다.");
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalArgumentException("확정된 예약만 취소할 수 있습니다.");
        }

        CancellationPolicyService.CancellationQuote quote = cancellationPolicyService.quote(
            reservation,
            LocalDateTime.now());

        reservation.cancel(quote.feeAmount(), LocalDateTime.now());
        PaymentTransaction payment = paymentTransactionRepository.findByReservationId(reservationId)
            .orElseThrow(() -> new IllegalArgumentException("결제 내역을 찾을 수 없습니다."));
        payment.applyRefund(quote.refundableAmount());

        return quote;
    }

    private void validateBusinessRules(Room room, LocalDateTime startAt, int durationMinutes) {
        // These checks enforce the room's own rules before schedule conflicts are considered.
        if (durationMinutes < room.getMinimumMinutes()) {
            throw new IllegalArgumentException("최소 이용 시간은 " + room.getMinimumMinutes() + "분입니다.");
        }
        if (!startAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("현재 시각 이후의 예약만 생성할 수 있습니다.");
        }

        Branch branch = room.getBranch();
        LocalTime startTime = startAt.toLocalTime();
        LocalTime endTime = startAt.plusMinutes(durationMinutes).toLocalTime();
        boolean crossesMidnight = endAtBeforeStart(startTime, endTime);
        if (crossesMidnight
            || startTime.isBefore(branch.getOperatingStart())
            || endTime.isAfter(branch.getOperatingEnd())) {
            throw new IllegalArgumentException("영업 시간 안에서만 예약할 수 있습니다.");
        }
    }

    private void ensureAvailability(Room room, LocalDateTime requestedStart, LocalDateTime requestedEnd) {
        // Cleaning buffer extends the occupied time beyond the visible reservation end.
        List<Reservation> existingReservations = reservationRepository.findByRoomIdAndStatusInOrderByStartAtAsc(
            room.getId(),
            BLOCKING_STATUSES);

        boolean conflict = existingReservations.stream().anyMatch(existing -> {
            LocalDateTime bufferedExistingEnd = existing.getEndAt().plusMinutes(room.getCleaningBufferMinutes());
            return requestedStart.isBefore(bufferedExistingEnd) && requestedEnd.isAfter(existing.getStartAt());
        });

        if (conflict) {
            throw new IllegalArgumentException("해당 시간에는 이미 예약이 있거나 정리 시간이 겹칩니다.");
        }
    }

    private boolean endAtBeforeStart(LocalTime startTime, LocalTime endTime) {
        return endTime.isBefore(startTime);
    }

    private String issueCode() {
        return "RSV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
