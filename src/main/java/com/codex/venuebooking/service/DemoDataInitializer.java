package com.codex.venuebooking.service;

import com.codex.venuebooking.domain.AppUser;
import com.codex.venuebooking.domain.Branch;
import com.codex.venuebooking.domain.DiscountRule;
import com.codex.venuebooking.domain.PaymentStatus;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements CommandLineRunner {

    private final BranchRepository branchRepository;
    private final RoomRepository roomRepository;
    private final AppUserRepository appUserRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PricingService pricingService;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(
        BranchRepository branchRepository,
        RoomRepository roomRepository,
        AppUserRepository appUserRepository,
        ReservationRepository reservationRepository,
        PaymentTransactionRepository paymentTransactionRepository,
        PricingService pricingService,
        PasswordEncoder passwordEncoder
    ) {
        this.branchRepository = branchRepository;
        this.roomRepository = roomRepository;
        this.appUserRepository = appUserRepository;
        this.reservationRepository = reservationRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.pricingService = pricingService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (branchRepository.count() > 0) {
            return;
        }

        Branch hongdae = branchRepository.save(new Branch(
            "Hongdae Music Hub",
            "서울 마포구 와우산로 00",
            "02-123-4567",
            LocalTime.of(10, 0),
            LocalTime.of(23, 0)));

        Branch gangnam = branchRepository.save(new Branch(
            "Gangnam Party Studio",
            "서울 강남구 테헤란로 00",
            "02-987-6543",
            LocalTime.of(9, 0),
            LocalTime.of(23, 0)));

        Room vocalA = new Room(
            hongdae,
            "Vocal Room A",
            4,
            "소규모 모임과 노래방 이용에 맞춘 기본형 룸",
            60,
            new BigDecimal("25000"),
            10,
            new BigDecimal("4000"),
            10);
        vocalA.addDiscountRule(new DiscountRule(120, 10, "2시간 이상 10% 할인"));
        vocalA.addDiscountRule(new DiscountRule(180, 15, "3시간 이상 15% 할인"));

        Room partyB = new Room(
            hongdae,
            "Party Room B",
            8,
            "생일 파티와 단체 대여를 위한 중형 룸",
            90,
            new BigDecimal("48000"),
            10,
            new BigDecimal("5000"),
            15);
        partyB.addDiscountRule(new DiscountRule(180, 8, "3시간 이상 8% 할인"));
        partyB.addDiscountRule(new DiscountRule(240, 12, "4시간 이상 12% 할인"));

        Room studioC = new Room(
            gangnam,
            "Studio C",
            12,
            "촬영과 리허설을 함께 소화할 수 있는 대형 공간",
            120,
            new BigDecimal("90000"),
            10,
            new BigDecimal("7000"),
            20);
        studioC.addDiscountRule(new DiscountRule(180, 7, "3시간 이상 7% 할인"));
        studioC.addDiscountRule(new DiscountRule(300, 15, "5시간 이상 15% 할인"));

        roomRepository.saveAll(List.of(vocalA, partyB, studioC));

        AppUser customer = appUserRepository.save(new AppUser(
            "고객 사용자",
            "customer@example.com",
            passwordEncoder.encode("password"),
            UserRole.CUSTOMER,
            null));
        appUserRepository.save(new AppUser(
            "홍대 지점 관리자",
            "branch.admin@example.com",
            passwordEncoder.encode("password"),
            UserRole.BRANCH_ADMIN,
            hongdae));
        appUserRepository.save(new AppUser(
            "플랫폼 운영자",
            "operator@example.com",
            passwordEncoder.encode("password"),
            UserRole.OPERATOR,
            null));

        seedReservation(customer, vocalA, LocalDate.now().plusDays(1).atTime(18, 0), 120);
        seedReservation(customer, partyB, LocalDate.now().plusDays(2).atTime(20, 0), 180);
    }

    private void seedReservation(AppUser customer, Room room, LocalDateTime startAt, int durationMinutes) {
        PricingService.PriceQuote quote = pricingService.quote(room, durationMinutes);
        Reservation reservation = reservationRepository.save(new Reservation(
            "RSV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            customer,
            room,
            startAt,
            startAt.plusMinutes(durationMinutes),
            durationMinutes,
            quote.totalAmount(),
            quote.totalAmount(),
            ReservationStatus.CONFIRMED,
            LocalDateTime.now().minusDays(1)));

        paymentTransactionRepository.save(new PaymentTransaction(
            reservation,
            quote.totalAmount(),
            "CARD",
            "DEMO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            PaymentStatus.PAID,
            LocalDateTime.now().minusDays(1)));
    }
}
