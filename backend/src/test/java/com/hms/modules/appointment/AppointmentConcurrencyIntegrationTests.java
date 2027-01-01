package com.hms.modules.appointment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.request.AppointmentMixedPaymentRequest;
import com.hms.modules.appointment.dto.response.AppointmentPaymentHistoryResponse;
import com.hms.modules.appointment.service.AppointmentBillingService;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.service.DoctorProfileService;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.service.DepartmentService;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;

@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN" })
@EnabledIf("databaseAvailable")
class AppointmentConcurrencyIntegrationTests {
    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry p) {
        PostgresTestDatabase.configure(p);
    }

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AppointmentService service;
    @Autowired
    DoctorProfileService doctorProfileService;
    @Autowired
    DepartmentService departmentService;
    @Autowired
    com.hms.modules.patientbilling.service.PatientBillService billService;
    @Autowired
    com.hms.modules.patientbilling.service.PatientPaymentService paymentService;
    @Autowired
    AppointmentBillingService appointmentBillingService;
    @Autowired
    com.hms.common.idempotency.IdempotencyService idempotencyService;
    @MockitoSpyBean
    AuditService auditService;

    @Test
    void concurrentIdenticalBookingsAllowMultipleAppointments() throws Exception {
        Fixture f = fixture();
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++)
                attempts.add(pool.submit(() -> {
                    authenticate(f);
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        service.create(f.request());
                        return true;
                    } catch (RuntimeException unexpected) {
                        return false;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int successes = 0;
            for (var result : attempts)
                if (result.get(30, TimeUnit.SECONDS))
                    successes++;
            assertThat(successes).isEqualTo(2);
            assertThat(jdbc.queryForObject("select count(*) from appointments where doctor_id=?", Integer.class,
                    f.doctor())).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_bills where appointment_id in "
                            + "(select id from appointments where doctor_id=?)",
                    Integer.class, f.doctor())).isEqualTo(2);
        }
    }

    @Test
    void bookingHonorsBranchTimezoneAndHoliday() {
        Fixture f = fixture();
        jdbc.update(
                "insert into holidays(id,organization_id,branch_id,holiday_date,name,status) values (?, ?, ?, ?, 'Closed','ACTIVE')",
                UUID.randomUUID(), f.organization(), f.branch(),
                java.sql.Date.valueOf(f.request().scheduledStartAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()));
        authenticate(f);
        try {
            assertThatThrownBy(() -> service.create(f.request()))
                    .isInstanceOf(com.hms.common.exception.ConflictException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void receptionistCanBookOutsideDoctorScheduleAndReopenTheSameBranchLocalTime() {
        Fixture f = fixture();
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        LocalDate appointmentDate = LocalDate.now(zone).plusDays(2);
        LocalTime appointmentTime = LocalTime.of(22, 15);
        jdbc.update(
                "insert into holidays(id,organization_id,branch_id,holiday_date,name,status) values (?, ?, ?, ?, 'Closed','ACTIVE')",
                UUID.randomUUID(), f.organization(), f.branch(), java.sql.Date.valueOf(appointmentDate));
        AppointmentRequest request = new AppointmentRequest(
                f.request().patientId(), f.request().doctorId(), f.request().departmentId(),
                f.request().appointmentTypeId(), null, null, f.request().reason(), f.request().notes(),
                f.request().consultationMode(), "PAY_LATER", null, null, appointmentDate, appointmentTime);
        authenticate(f);
        try {
            var created = service.create(request);
            Instant expected = appointmentDate.atTime(appointmentTime).atZone(zone).toInstant();
            assertThat(created.scheduledStartAt()).isEqualTo(expected);
            assertThat(service.get(created.id()).scheduledStartAt()).isEqualTo(expected);
            assertThat(jdbc.queryForObject(
                    "select scheduled_start_at from appointments where id=?",
                    java.sql.Timestamp.class, created.id()).toInstant()).isEqualTo(expected);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void receptionistManualBookingAllowsMultiplePatientsAtTheSameDoctorTime() {
        Fixture f = fixture();
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        LocalDate appointmentDate = LocalDate.now(zone).plusDays(3);
        LocalTime appointmentTime = LocalTime.of(11, 0);
        UUID secondPatient = UUID.randomUUID();
        jdbc.update(
                "insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values (?, ?, ?, ?, 'Second','Patient','ACTIVE',now(),now())",
                secondPatient, f.organization(), f.branch(), "UHID-SAME-SLOT");
        AppointmentRequest first = new AppointmentRequest(
                f.request().patientId(), f.request().doctorId(), f.request().departmentId(),
                f.request().appointmentTypeId(), null, null, "First identical slot",
                null, "Hospital Visit", "PAY_LATER", null, null,
                appointmentDate, appointmentTime);
        AppointmentRequest identical = new AppointmentRequest(
                secondPatient, f.request().doctorId(), f.request().departmentId(),
                f.request().appointmentTypeId(), null, null, "Second identical slot",
                null, "Hospital Visit", "PAY_LATER", null, null,
                appointmentDate, appointmentTime);
        authenticate(f);
        try {
            var firstCreated = service.create(first);
            var secondCreated = service.create(identical);

            Instant identicalStart = appointmentDate.atTime(appointmentTime).atZone(zone).toInstant();
            assertThat(firstCreated.scheduledStartAt()).isEqualTo(identicalStart);
            assertThat(secondCreated.scheduledStartAt()).isEqualTo(identicalStart);
            assertThat(firstCreated.patientId()).isEqualTo(f.request().patientId());
            assertThat(secondCreated.patientId()).isEqualTo(secondPatient);
            assertThat(jdbc.queryForObject(
                    "select count(*) from appointments where doctor_id=?",
                    Integer.class, f.doctor())).isEqualTo(2);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void reschedulingAllowsAnotherAppointmentAtTheSameDoctorTime() {
        Fixture f = fixture();
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        LocalDate appointmentDate = LocalDate.now(zone).plusDays(3);
        AppointmentRequest first = manualRequest(f, appointmentDate, LocalTime.of(11, 0), "First");
        AppointmentRequest second = manualRequest(f, appointmentDate, LocalTime.of(12, 0), "Second");
        authenticate(f);
        try {
            service.create(first);
            var rescheduled = service.create(second);
            AppointmentRequest sameSlot = manualRequest(f, appointmentDate, LocalTime.of(11, 0), "Reschedule");

            var updated = service.update(rescheduled.id(), sameSlot);
            assertThat(updated.scheduledStartAt())
                    .isEqualTo(appointmentDate.atTime(11, 0).atZone(zone).toInstant());
            assertThat(jdbc.queryForObject(
                    "select scheduled_start_at from appointments where id=?",
                    java.sql.Timestamp.class, rescheduled.id()).toInstant())
                    .isEqualTo(appointmentDate.atTime(11, 0).atZone(zone).toInstant());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void receptionistManualBookingRejectsPastBranchLocalDate() {
        Fixture f = fixture();
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        AppointmentRequest request = new AppointmentRequest(
                f.request().patientId(), f.request().doctorId(), f.request().departmentId(),
                f.request().appointmentTypeId(), null, null, f.request().reason(), f.request().notes(),
                f.request().consultationMode(), "PAY_LATER", null, null,
                LocalDate.now(zone).minusDays(1), LocalTime.of(10, 0));
        authenticate(f);
        try {
            assertThatThrownBy(() -> service.create(request))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                    .hasMessageContaining("cannot be in the past");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void bookingReturnsAndPersistsServerGeneratedBookingDetails() {
        Fixture f = fixture();
        authenticate(f);
        try {
            var response = service.create(f.request());
            assertThat(response.bookedAt()).isNotNull();
            assertThat(response.consultationMode()).isEqualTo("Hospital Visit");
            assertThat(response.reason()).isEqualTo("Patient requested follow-up");
            assertThat(response.paymentStatus()).isEqualTo("UNPAID");
            assertThat(response.billNumber()).startsWith("BL-");
            assertThat(response.patientBillId()).isNotNull();
            assertThat(response.totalAmount()).isEqualByComparingTo("500");
            assertThat(response.consultationFee()).isEqualByComparingTo("500");
            assertThat(response.currency()).isEqualTo("INR");

            var row = jdbc.queryForMap(
                    "select booked_at, consultation_mode, reason from appointments where id=?",
                    response.id());
            assertThat(row.get("booked_at")).isNotNull();
            assertThat(row.get("consultation_mode")).isEqualTo("Hospital Visit");
            assertThat(row.get("reason")).isEqualTo("Patient requested follow-up");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void payNowBookingCreatesFeeBillPartialPaymentAndReceipt() {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "ACTIVE");
        authenticate(f);
        try {
            var response = service.create(paymentRequest(
                    f, "PAY_NOW", methodId, new java.math.BigDecimal("125.00")));
            assertThat(response.paymentStatus()).isEqualTo("PARTIALLY_PAID");
            assertThat(response.paidAmount()).isEqualByComparingTo("125");
            assertThat(response.outstandingAmount()).isEqualByComparingTo("375");
            assertThat(response.status()).isEqualTo("BOOKED");
            assertThat(response.billNumber()).startsWith("BL-");
            assertThat(response.receiptNumber()).startsWith("RCP-");

            var bill = jdbc.queryForMap(
                    "select b.status,b.grand_total,b.paid_amount,b.outstanding_amount,"
                            + "(select count(*) from patient_bill_items i where i.patient_bill_id=b.id) item_count,"
                            + "(select count(*) from patient_receipts r join patient_payments p on p.id=r.patient_payment_id "
                            + "where p.patient_bill_id=b.id) receipt_count "
                            + "from patient_bills b where b.appointment_id=?",
                    response.id());
            assertThat(bill.get("status")).isEqualTo("ISSUED");
            assertThat((java.math.BigDecimal) bill.get("grand_total")).isEqualByComparingTo("500");
            assertThat((java.math.BigDecimal) bill.get("paid_amount")).isEqualByComparingTo("125");
            assertThat((java.math.BigDecimal) bill.get("outstanding_amount")).isEqualByComparingTo("375");
            assertThat(bill.get("item_count")).isEqualTo(1L);
            assertThat(bill.get("receipt_count")).isEqualTo(1L);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void payNowFullPaymentCreatesBalancedBillPaymentAndReceiptWithoutChangingAppointmentStatus() {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "ACTIVE");
        authenticate(f);
        try {
            var response = service.create(paymentRequest(
                    f, "PAY_NOW", methodId, new java.math.BigDecimal("500.00")));

            assertThat(response.status()).isEqualTo("BOOKED");
            assertThat(response.paymentStatus()).isEqualTo("PAID");
            assertThat(response.paidAmount()).isEqualByComparingTo("500");
            assertThat(response.outstandingAmount()).isEqualByComparingTo("0");
            assertThat(response.receiptNumber()).startsWith("RCP-");

            var bill = jdbc.queryForMap(
                    "select b.id,b.grand_total,b.paid_amount,b.outstanding_amount,"
                            + "(select count(*) from patient_bill_items i where i.patient_bill_id=b.id) item_count,"
                            + "(select count(*) from patient_payments p where p.patient_bill_id=b.id) payment_count,"
                            + "(select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=b.id) receipt_count "
                            + "from patient_bills b where b.appointment_id=?",
                    response.id());
            assertThat((java.math.BigDecimal) bill.get("grand_total")).isEqualByComparingTo("500");
            assertThat((java.math.BigDecimal) bill.get("paid_amount")).isEqualByComparingTo("500");
            assertThat((java.math.BigDecimal) bill.get("outstanding_amount")).isEqualByComparingTo("0");
            assertThat(bill.get("item_count")).isEqualTo(1L);
            assertThat(bill.get("payment_count")).isEqualTo(1L);
            assertThat(bill.get("receipt_count")).isEqualTo(1L);

            var payment = jdbc.queryForMap(
                    "select amount,status,payment_method_id from patient_payments where patient_bill_id=?",
                    bill.get("id"));
            assertThat((java.math.BigDecimal) payment.get("amount")).isEqualByComparingTo("500");
            assertThat(payment.get("status")).isEqualTo("SUCCESS");
            assertThat(payment.get("payment_method_id")).isEqualTo(methodId);
            assertThat(jdbc.queryForObject(
                    "select status from appointments where id=?", String.class, response.id()))
                    .isEqualTo("BOOKED");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void payLaterCreatesFullOutstandingBalanceWithoutPaymentOrReceipt() {
        Fixture f = fixture();
        authenticate(f);
        try {
            var response = service.create(f.request());

            assertThat(response.status()).isEqualTo("BOOKED");
            assertThat(response.paymentStatus()).isEqualTo("UNPAID");
            assertThat(response.paidAmount()).isEqualByComparingTo("0");
            assertThat(response.outstandingAmount()).isEqualByComparingTo("500");
            var bill = jdbc.queryForMap(
                    "select b.id,b.grand_total,b.paid_amount,b.outstanding_amount,"
                            + "(select count(*) from patient_payments p where p.patient_bill_id=b.id) payment_count,"
                            + "(select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=b.id) receipt_count "
                            + "from patient_bills b where b.appointment_id=?",
                    response.id());
            assertThat((java.math.BigDecimal) bill.get("grand_total")).isEqualByComparingTo("500");
            assertThat((java.math.BigDecimal) bill.get("paid_amount")).isEqualByComparingTo("0");
            assertThat((java.math.BigDecimal) bill.get("outstanding_amount")).isEqualByComparingTo("500");
            assertThat(bill.get("payment_count")).isEqualTo(0L);
            assertThat(bill.get("receipt_count")).isEqualTo(0L);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void multipleCollectionsRecalculateOutstandingAndCreateAnIndividualReceiptEach() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            UUID billId = jdbc.queryForObject(
                    "select id from patient_bills where appointment_id=?", UUID.class, appointment.id());

            var first = appointmentBillingService.collectPayment(appointment.id(),
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            cashMethodId, new java.math.BigDecimal("125.00"), "INR", "CONSULT-CASH-1"));
            assertThat(first.status()).isEqualTo("SUCCESS");
            assertThat(billService.get(billId).paidAmount()).isEqualByComparingTo("125");
            assertThat(billService.get(billId).outstandingAmount()).isEqualByComparingTo("375");

            var second = appointmentBillingService.collectPayment(appointment.id(),
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            upiMethodId, new java.math.BigDecimal("375.00"), "INR", "CONSULT-UPI-2"));
            assertThat(second.status()).isEqualTo("SUCCESS");
            var bill = billService.get(billId);
            assertThat(bill.grandTotal()).isEqualByComparingTo("500");
            assertThat(bill.paidAmount()).isEqualByComparingTo("500");
            assertThat(bill.outstandingAmount()).isEqualByComparingTo("0");
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?", Integer.class, billId))
                    .isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=?",
                    Integer.class, billId)).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(distinct payment_method_id) from patient_payments where patient_bill_id=?",
                    Integer.class, billId)).isEqualTo(2);
            var afterCollections = service.get(appointment.id());
            assertThat(afterCollections.status()).isEqualTo("BOOKED");
            assertThat(afterCollections.paymentStatus()).isEqualTo("PAID");
            java.sql.Timestamp firstPaidAt = jdbc.queryForObject(
                    "select paid_at from patient_payments where id=?", java.sql.Timestamp.class, first.id());
            java.sql.Timestamp secondPaidAt = jdbc.queryForObject(
                    "select paid_at from patient_payments where id=?", java.sql.Timestamp.class, second.id());
            assertThat(firstPaidAt).isNotNull();
            assertThat(secondPaidAt).isAfter(firstPaidAt);
            var history = appointmentBillingService.paymentHistory(appointment.id());
            assertThat(history).hasSize(2);
            assertThat(history.getFirst().paymentId()).isEqualTo(second.id());
            assertThat(history.getFirst().receiptNumber()).startsWith("RCP-");
            assertThat(history.getFirst().paymentMethod()).isEqualTo("UPI");
            assertThat(history.getFirst().transactionReference()).isEqualTo("CONSULT-UPI-2");
            assertThat(history.getFirst().status()).isEqualTo("SUCCESS");
            assertThat(history.getFirst().collectedBy()).isEqualTo(
                    jdbc.queryForObject("select concat_ws(' ',first_name,last_name) from users where id=?",
                            String.class, f.user()));
            assertThat(history.get(1).paymentId()).isEqualTo(first.id());
            assertThat(history.get(1).receiptNumber()).startsWith("RCP-");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void mixedCashAndUpiCreatesOneAtomicCollectionWithIndividualReceipts() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var response = appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("200.00"), null),
                            new AppointmentMixedPaymentRequest.Entry(
                                    upiMethodId, new java.math.BigDecimal("300.00"), null)));

            assertThat(response.collectedAmount()).isEqualByComparingTo("500");
            assertThat(response.payments()).hasSize(2);
            assertThat(response.payments().stream()
                    .map(payment -> payment.paymentMethodId())
                    .toList()).containsExactlyInAnyOrder(cashMethodId, upiMethodId);
            assertThat(response.payments()).anySatisfy(payment -> {
                assertThat(payment.paymentMethodId()).isEqualTo(cashMethodId);
                assertThat(payment.amount()).isEqualByComparingTo("200");
            });
            assertThat(response.payments()).anySatisfy(payment -> {
                assertThat(payment.paymentMethodId()).isEqualTo(upiMethodId);
                assertThat(payment.amount()).isEqualByComparingTo("300");
            });
            assertThat(response.payments()).allSatisfy(payment ->
                    assertThat(payment.status()).isEqualTo("SUCCESS"));
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(distinct mixed_collection_id) from patient_payments "
                            + "where patient_bill_id=? and mixed_collection_id=?",
                    Integer.class, appointment.patientBillId(), response.collectionId())).isEqualTo(1);

            var summary = service.get(appointment.id());
            assertThat(summary.paidAmount()).isEqualByComparingTo("500");
            assertThat(summary.outstandingAmount()).isEqualByComparingTo("0");
            assertThat(summary.status()).isEqualTo("BOOKED");
            assertThat(summary.paymentStatus()).isEqualTo("PAID");
            var history = appointmentBillingService.paymentHistory(appointment.id());
            assertThat(history).hasSize(2).allSatisfy(payment ->
                    assertThat(payment.collectionId()).isEqualTo(response.collectionId()));
            assertThat(history).extracting(
                            (AppointmentPaymentHistoryResponse payment) -> payment.paymentMethod())
                    .containsExactlyInAnyOrder("Cash", "UPI");
            assertThat(history).allSatisfy(payment ->
                    assertThat(payment.transactionReference()).isNull());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void mixedCashCardAndBankTransferPreservesEachTender() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID cardMethodId = createPaymentMethod(f.organization(), "Card", "CARD", "ACTIVE");
        UUID bankMethodId = createPaymentMethod(f.organization(), "Bank Transfer", "BANK_TRANSFER", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var response = appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("200.00"), null),
                            new AppointmentMixedPaymentRequest.Entry(
                                    cardMethodId, new java.math.BigDecimal("100.00"), "CARD-REF-1"),
                            new AppointmentMixedPaymentRequest.Entry(
                                    bankMethodId, new java.math.BigDecimal("200.00"), "BANK-REF-1")));

            assertThat(response.collectedAmount()).isEqualByComparingTo("500");
            assertThat(response.payments()).hasSize(3);
            assertThat(response.payments()).anySatisfy(payment -> {
                assertThat(payment.paymentMethodId()).isEqualTo(cashMethodId);
                assertThat(payment.amount()).isEqualByComparingTo("200");
            });
            assertThat(response.payments()).anySatisfy(payment -> {
                assertThat(payment.paymentMethodId()).isEqualTo(cardMethodId);
                assertThat(payment.amount()).isEqualByComparingTo("100");
            });
            assertThat(response.payments()).anySatisfy(payment -> {
                assertThat(payment.paymentMethodId()).isEqualTo(bankMethodId);
                assertThat(payment.amount()).isEqualByComparingTo("200");
            });
            assertThat(jdbc.queryForObject(
                    "select paid_amount from patient_bills where appointment_id=?",
                    java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("500");
            var history = appointmentBillingService.paymentHistory(appointment.id());
            assertThat(history).hasSize(3).allSatisfy(payment ->
                    assertThat(payment.collectionId()).isEqualTo(response.collectionId()));
            assertThat(history).extracting(payment -> payment.paymentMethod())
                    .containsExactlyInAnyOrder("Cash", "Card", "Bank Transfer");
            assertThat(history).extracting(payment -> payment.transactionReference())
                    .containsExactlyInAnyOrder(null, "CARD-REF-1", "BANK-REF-1");
            assertThat(history).allSatisfy(payment -> assertThat(payment.receiptNumber()).startsWith("RCP-"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void partialMixedCollectionLeavesTheCorrectOutstandingBalance() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var response = appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("200.00"), null),
                            new AppointmentMixedPaymentRequest.Entry(
                                    upiMethodId, new java.math.BigDecimal("100.00"), null)));

            assertThat(response.collectedAmount()).isEqualByComparingTo("300");
            var summary = service.get(appointment.id());
            assertThat(summary.paidAmount()).isEqualByComparingTo("300");
            assertThat(summary.outstandingAmount()).isEqualByComparingTo("200");
            assertThat(summary.paymentStatus()).isEqualTo("PARTIALLY_PAID");
            assertThat(summary.status()).isEqualTo("BOOKED");
            assertThat(appointmentBillingService.paymentHistory(appointment.id()))
                    .hasSize(2).allSatisfy(payment ->
                            assertThat(payment.collectionId()).isEqualTo(response.collectionId()));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void mixedCollectionValidatesEveryEntryAndAggregateBeforeRecording() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, java.math.BigDecimal.ZERO, null))))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("-1.00"), null))))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    null, new java.math.BigDecimal("100.00"), null))))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("300.00"), null),
                            new AppointmentMixedPaymentRequest.Entry(
                                    upiMethodId, new java.math.BigDecimal("300.00"), null))))
                    .isInstanceOf(com.hms.common.exception.ConflictException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("100.00"), "CASH-REF"))))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);

            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isZero();
            assertThat(jdbc.queryForObject(
                    "select outstanding_amount from patient_bills where appointment_id=?",
                    java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("500");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void duplicateMixedCollectionRequestReturnsTheOriginalTenderGroup() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var request = mixedPaymentRequest(
                    new AppointmentMixedPaymentRequest.Entry(
                            cashMethodId, new java.math.BigDecimal("200.00"), null),
                    new AppointmentMixedPaymentRequest.Entry(
                            upiMethodId, new java.math.BigDecimal("100.00"), null));
            var first = idempotencyService.execute(
                    "mixed-consult-payment-1", "APPOINTMENT_MIXED_PAYMENT:" + appointment.id(),
                    "PATIENT_PAYMENT_CREATE", request,
                    com.hms.modules.appointment.dto.response.AppointmentMixedPaymentResponse.class,
                    () -> appointmentBillingService.collectMixedPayment(appointment.id(), request));
            var repeated = idempotencyService.execute(
                    "mixed-consult-payment-1", "APPOINTMENT_MIXED_PAYMENT:" + appointment.id(),
                    "PATIENT_PAYMENT_CREATE", request,
                    com.hms.modules.appointment.dto.response.AppointmentMixedPaymentResponse.class,
                    () -> appointmentBillingService.collectMixedPayment(appointment.id(), request));

            assertThat(repeated.collectionId()).isEqualTo(first.collectionId());
            assertThat(repeated.payments()).extracting(payment -> payment.id())
                    .containsExactlyElementsOf(first.payments().stream()
                            .map(payment -> payment.id()).toList());
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(2);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void concurrentMixedCollectionsCannotOverpayTheAppointmentBill() throws Exception {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        var appointment = service.create(f.request());
        SecurityContextHolder.clearContext();
        var request = mixedPaymentRequest(
                new AppointmentMixedPaymentRequest.Entry(
                        cashMethodId, new java.math.BigDecimal("200.00"), null),
                new AppointmentMixedPaymentRequest.Entry(
                        upiMethodId, new java.math.BigDecimal("100.00"), null));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                attempts.add(pool.submit(() -> {
                    authenticate(f);
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        appointmentBillingService.collectMixedPayment(appointment.id(), request);
                        return true;
                    } catch (com.hms.common.exception.ConflictException expected) {
                        return false;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int successes = 0;
            for (Future<Boolean> attempt : attempts) {
                if (attempt.get(30, TimeUnit.SECONDS)) successes++;
            }
            assertThat(successes).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_payments where patient_bill_id=?",
                Integer.class, appointment.patientBillId())).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select paid_amount from patient_bills where appointment_id=?",
                java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("300");
    }

    @Test
    void mixedCollectionRollsBackAllTendersWhenALaterTenderFails() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        UUID upiMethodId = createPaymentMethod(f.organization(), "UPI", "UPI", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            AtomicInteger paymentAuditCalls = new AtomicInteger();
            doAnswer(invocation -> {
                AuditService.AuditEntry entry = invocation.getArgument(0);
                if ("PATIENT_PAYMENT_CREATE".equals(entry.action())
                        && paymentAuditCalls.incrementAndGet() == 2) {
                    throw new IllegalStateException("Simulated second tender audit failure");
                }
                return invocation.callRealMethod();
            }).when(auditService).record(any(AuditService.AuditEntry.class));

            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointment.id(),
                    mixedPaymentRequest(
                            new AppointmentMixedPaymentRequest.Entry(
                                    cashMethodId, new java.math.BigDecimal("200.00"), null),
                            new AppointmentMixedPaymentRequest.Entry(
                                    upiMethodId, new java.math.BigDecimal("100.00"), null))))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Simulated second tender audit failure");

            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isZero();
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isZero();
            assertThat(jdbc.queryForObject(
                    "select paid_amount from patient_bills where appointment_id=?",
                    java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("0");
            assertThat(jdbc.queryForObject(
                    "select outstanding_amount from patient_bills where appointment_id=?",
                    java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("500");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void fullSubsequentPaymentUsesAppointmentBillAndKeepsAppointmentStatusIndependent() {
        Fixture f = fixture();
        UUID cashMethodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var payment = appointmentBillingService.collectPayment(appointment.id(),
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            cashMethodId, new java.math.BigDecimal("500.00"), "INR", null));

            var summary = service.get(appointment.id());
            assertThat(payment.status()).isEqualTo("SUCCESS");
            assertThat(summary.patientBillId()).isNotNull();
            assertThat(summary.totalAmount()).isEqualByComparingTo("500");
            assertThat(summary.paidAmount()).isEqualByComparingTo("500");
            assertThat(summary.outstandingAmount()).isEqualByComparingTo("0");
            assertThat(summary.paymentStatus()).isEqualTo("PAID");
            assertThat(summary.status()).isEqualTo("BOOKED");
            var history = appointmentBillingService.paymentHistory(appointment.id());
            assertThat(history).hasSize(1);
            assertThat(history.getFirst().paymentId()).isEqualTo(payment.id());
            assertThat(history.getFirst().receiptNumber()).startsWith("RCP-");
            assertThat(history.getFirst().transactionReference()).isNull();
            assertThat(history.getFirst().paymentMethod()).isEqualTo("Cash");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void duplicateAppointmentPaymentRequestReturnsTheOriginalPayment() {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            var request = new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                    methodId, new java.math.BigDecimal("100.00"), "INR", null);
            var first = idempotencyService.execute(
                    "consult-payment-1", "APPOINTMENT_PAYMENT:" + appointment.id(),
                    "PATIENT_PAYMENT_CREATE", request,
                    com.hms.modules.patientbilling.dto.response.PatientPaymentResponse.class,
                    () -> appointmentBillingService.collectPayment(appointment.id(), request));
            var repeated = idempotencyService.execute(
                    "consult-payment-1", "APPOINTMENT_PAYMENT:" + appointment.id(),
                    "PATIENT_PAYMENT_CREATE", request,
                    com.hms.modules.patientbilling.dto.response.PatientPaymentResponse.class,
                    () -> appointmentBillingService.collectPayment(appointment.id(), request));

            assertThat(repeated.id()).isEqualTo(first.id());
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments where patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_receipts r join patient_payments p "
                            + "on p.id=r.patient_payment_id where p.patient_bill_id=?",
                    Integer.class, appointment.patientBillId())).isEqualTo(1);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void concurrentAppointmentCollectionsCannotOverpayTheLinkedBill() throws Exception {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "Cash", "CASH", "ACTIVE");
        authenticate(f);
        var appointment = service.create(f.request());
        SecurityContextHolder.clearContext();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                attempts.add(pool.submit(() -> {
                    authenticate(f);
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        appointmentBillingService.collectPayment(appointment.id(),
                                new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                                        methodId, new java.math.BigDecimal("300.00"), "INR", null));
                        return true;
                    } catch (com.hms.common.exception.ConflictException expected) {
                        return false;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int successes = 0;
            for (Future<Boolean> attempt : attempts) {
                if (attempt.get(30, TimeUnit.SECONDS)) successes++;
            }
            assertThat(successes).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject(
                "select paid_amount from patient_bills where appointment_id=?",
                java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("300");
        assertThat(jdbc.queryForObject(
                "select outstanding_amount from patient_bills where appointment_id=?",
                java.math.BigDecimal.class, appointment.id())).isEqualByComparingTo("200");
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_payments p join patient_bills b on b.id=p.patient_bill_id "
                        + "where b.appointment_id=?",
                Integer.class, appointment.id())).isEqualTo(1);
    }

    @Test
    void payNowRejectsZeroNegativeAndOverFeeAmountsAndRollsBackBooking() {
        for (java.math.BigDecimal amount : List.of(
                java.math.BigDecimal.ZERO,
                new java.math.BigDecimal("-0.01"),
                new java.math.BigDecimal("500.01"))) {
            Fixture f = fixture();
            UUID methodId = createPaymentMethod(f.organization(), "ACTIVE");
            authenticate(f);
            try {
                assertThatThrownBy(() -> service.create(paymentRequest(f, "PAY_NOW", methodId, amount)))
                        .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
                assertNoAppointmentBillOrPayment(f);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }

    @Test
    void payNowRejectsMissingInactiveAndForeignOrganizationPaymentMethods() {
        for (String methodCase : List.of("MISSING", "INACTIVE", "FOREIGN_ORGANIZATION")) {
            Fixture f = fixture();
            UUID methodId = switch (methodCase) {
                case "MISSING" -> null;
                case "INACTIVE" -> createPaymentMethod(f.organization(), "INACTIVE");
                default -> {
                    Fixture anotherOrganization = fixture();
                    yield createPaymentMethod(anotherOrganization.organization(), "ACTIVE");
                }
            };
            authenticate(f);
            try {
                var failure = assertThatThrownBy(() -> service.create(paymentRequest(
                        f, "PAY_NOW", methodId, new java.math.BigDecimal("100.00"))));
                if ("MISSING".equals(methodCase)) {
                    failure.isInstanceOf(com.hms.common.exception.BusinessValidationException.class);
                } else {
                    failure.isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
                }
                assertNoAppointmentBillOrPayment(f);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }

    @Test
    void payNowRejectsUnsupportedActivePaymentMethodBeforeCreatingBillOrPayment() {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "Cheque", "CHEQUE", "ACTIVE");
        authenticate(f);
        try {
            assertThatThrownBy(() -> service.create(paymentRequest(
                    f, "PAY_NOW", methodId, new java.math.BigDecimal("100.00"))))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                    .satisfies(exception -> assertThat(
                            ((com.hms.common.exception.BusinessValidationException) exception).getCode())
                            .isEqualTo("APPOINTMENT_PAYMENT_METHOD_INVALID"));
            assertNoAppointmentBillOrPayment(f);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void directRepeatingServiceRequestsCreateBothIdenticalAppointments() {
        Fixture f = fixture();
        authenticate(f);
        try {
            var created = service.create(f.request());
            var repeated = service.create(f.request());
            assertThat(jdbc.queryForObject(
                    "select count(*) from appointments where doctor_id=?", Integer.class, f.doctor())).isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_bills where appointment_id=?", Integer.class, created.id()))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_bills where appointment_id=?", Integer.class, repeated.id()))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_payments p join patient_bills b on b.id=p.patient_bill_id "
                            + "where b.appointment_id=?",
                    Integer.class, created.id())).isZero();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void databaseRejectsASecondPatientBillForTheSameAppointment() {
        Fixture f = fixture();
        authenticate(f);
        try {
            var appointment = service.create(f.request());
            UUID secondBillId = UUID.randomUUID();

            assertThatThrownBy(() -> jdbc.update(
                    "insert into patient_bills(id,organization_id,branch_id,patient_id,appointment_id) "
                            + "values(?,?,?,?,?)",
                    secondBillId, f.organization(), f.branch(), f.request().patientId(), appointment.id()))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
            assertThat(jdbc.queryForObject(
                    "select count(*) from patient_bills where appointment_id=?", Integer.class, appointment.id()))
                    .isEqualTo(1);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void cancellingCheckedInAppointmentPersistsCancellationOfUnpaidInvoice() {
        Fixture f = fixture();
        authenticateAs(f.organization(), f.branch(), f.user(), Set.of(
                "APPOINTMENT_CREATE", "APPOINTMENT_VIEW", "APPOINTMENT_UPDATE",
                "APPOINTMENT_CANCEL", "APPOINTMENT_CHECK_IN",
                "APPOINTMENT_AVAILABILITY_OVERRIDE", "PATIENT_BILL_CREATE",
                "PATIENT_PAYMENT_CREATE", "PATIENT_BILL_VIEW", "PATIENT_PAYMENT_VIEW",
                "DOCTOR_VIEW", "DEPARTMENT_VIEW"));
        try {
            var appointment = service.create(f.request());
            service.confirm(appointment.id());
            service.checkIn(appointment.id());

            var issuedBill = jdbc.queryForMap(
                    "select status, paid_amount, outstanding_amount from patient_bills where appointment_id=?",
                    appointment.id());
            assertThat(issuedBill.get("status")).isEqualTo("ISSUED");
            assertThat((java.math.BigDecimal) issuedBill.get("paid_amount")).isZero();
            assertThat((java.math.BigDecimal) issuedBill.get("outstanding_amount"))
                    .isEqualByComparingTo("500");

            assertThat(service.cancel(appointment.id()).status()).isEqualTo("CANCELLED");

            var cancelledBill = jdbc.queryForMap(
                    "select status, paid_amount, outstanding_amount from patient_bills where appointment_id=?",
                    appointment.id());
            assertThat(cancelledBill.get("status")).isEqualTo("CANCELLED");
            assertThat((java.math.BigDecimal) cancelledBill.get("paid_amount")).isZero();
            assertThat((java.math.BigDecimal) cancelledBill.get("outstanding_amount")).isZero();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void doctorAppointmentSearchMatchesEveryTokenAcrossThePatientName() {
        Fixture f = fixture();
        authenticate(f);
        try {
            jdbc.update(
                    "update patients set first_name='Rohan', middle_name='Suresh', last_name='Patil' "
                            + "where id=? and organization_id=? and branch_id=?",
                    f.request().patientId(), f.organization(), f.branch());
            var appointment = service.create(f.request());

            var results = service.list(null, null, null, null, null, null, 0, 7,
                    "Rohan Suresh Patil", null);

            assertThat(results.content()).singleElement()
                    .satisfies(item -> assertThat(item.id()).isEqualTo(appointment.id()));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void appointmentAndBillingAccessIsDeniedAcrossOrganizationsAndBranches() {
        Fixture f = fixture();
        UUID methodId = createPaymentMethod(f.organization(), "ACTIVE");
        authenticate(f);
        UUID appointmentId;
        try {
            appointmentId = service.create(f.request()).id();
        } finally {
            SecurityContextHolder.clearContext();
        }
        UUID billId = jdbc.queryForObject(
                "select id from patient_bills where appointment_id=?", UUID.class, appointmentId);

        authenticateAs(UUID.randomUUID(), f.branch(), f.user());
        try {
            assertThatThrownBy(() -> billService.get(billId))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.paymentHistory(appointmentId))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectPayment(appointmentId,
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            methodId, new java.math.BigDecimal("10.00"), "INR", null)))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointmentId,
                    mixedPaymentRequest(new AppointmentMixedPaymentRequest.Entry(
                            methodId, new java.math.BigDecimal("10.00"), null))))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> paymentService.create(billId,
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            methodId, new java.math.BigDecimal("10.00"), "INR", null)))
                    .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }

        authenticateAs(f.organization(), UUID.randomUUID(), f.user());
        try {
            assertThatThrownBy(() -> billService.get(billId))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.paymentHistory(appointmentId))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectPayment(appointmentId,
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            methodId, new java.math.BigDecimal("10.00"), "INR", null)))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> appointmentBillingService.collectMixedPayment(appointmentId,
                    mixedPaymentRequest(new AppointmentMixedPaymentRequest.Entry(
                            methodId, new java.math.BigDecimal("10.00"), null))))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
            assertThatThrownBy(() -> paymentService.create(billId,
                    new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                            methodId, new java.math.BigDecimal("10.00"), "INR", null)))
                    .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(jdbc.queryForObject(
                "select count(*) from patient_payments p join patient_bills b on b.id=p.patient_bill_id "
                        + "where b.appointment_id=?",
                Integer.class, appointmentId)).isZero();
    }

    @Test
    void appointmentBillingCannotBeCreatedOutsideAuthorizedOrganizationOrBranch() {
        for (boolean wrongOrganization : List.of(true, false)) {
            Fixture f = fixture();
            UUID organizationId = wrongOrganization ? UUID.randomUUID() : f.organization();
            UUID branchId = wrongOrganization ? f.branch() : UUID.randomUUID();
            authenticateAs(organizationId, branchId, f.user());
            try {
                assertThatThrownBy(() -> service.create(f.request()))
                        .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
                assertNoAppointmentBillOrPayment(f);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }

    @Test
    void bookingRejectsDoctorOutsideSelectedDepartment() {
        Fixture f = fixture();
        UUID otherDepartment = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Other department', ?, 'ACTIVE', now(), now())",
                otherDepartment, f.organization(), f.branch(), otherDepartment.toString());
        var invalidDepartmentRequest = new AppointmentRequest(
                f.request().patientId(),
                f.request().doctorId(),
                otherDepartment,
                f.request().appointmentTypeId(),
                f.request().scheduledStartAt(),
                f.request().scheduledEndAt(),
                f.request().reason(),
                f.request().notes(),
                f.request().consultationMode(),
                f.request().paymentChoice(),
                f.request().paymentMethodId(),
                f.request().amountReceived());
        authenticate(f);
        try {
            assertThatThrownBy(() -> service.create(invalidDepartmentRequest))
                    .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                    .hasMessageContaining("not assigned to the selected department");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void bookingOptionsUseActiveStaffDepartmentRoleAndIdentityName() {
        Fixture f = fixture();
        UUID generalMedicine = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'General Medicine', ?, 'ACTIVE', now(), now())",
                generalMedicine, f.organization(), f.branch(), generalMedicine.toString());
        UUID noDoctorDepartment = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'No Doctor Department', ?, 'ACTIVE', now(), now())",
                noDoctorDepartment, f.organization(), f.branch(), noDoctorDepartment.toString());
        UUID generalMedicineDoctor = createDoctorStaff(
                f, generalMedicine, "Rohan", "Kumar", "Patil", "MBBS, MD (Internal Medicine)");
        createDoctorStaff(
                f, f.request().departmentId(), "Inactive", "Staff", "Doctor", null, "INACTIVE", "DOCTOR", true);
        createDoctorStaff(
                f, f.request().departmentId(), "Unassigned", "Staff", "Doctor", "Internal Medicine",
                "ACTIVE", "DOCTOR", false);
        createDoctorStaff(
                f, f.request().departmentId(), "Other", "Role", "Staff", null, "ACTIVE", "RECEPTIONIST", true);

        authenticate(f);
        try {
            List<DoctorBookingOptionResponse> cardiologyDoctors =
                    doctorProfileService.bookingOptions(f.request().departmentId());
            List<DoctorBookingOptionResponse> generalMedicineDoctors =
                    doctorProfileService.bookingOptions(generalMedicine);
            List<DepartmentResponse> bookingDepartments = departmentService.bookingOptions();

            assertThat(cardiologyDoctors).hasSize(1);
            assertThat(cardiologyDoctors.getFirst().doctorId()).isEqualTo(f.doctor());
            assertThat(cardiologyDoctors.getFirst().firstName()).isEqualTo("Aniket");
            assertThat(cardiologyDoctors.getFirst().middleName()).isEqualTo("Rajesh");
            assertThat(cardiologyDoctors.getFirst().lastName()).isEqualTo("Kankal");
            assertThat(generalMedicineDoctors).hasSize(1);
            assertThat(generalMedicineDoctors.getFirst().doctorId()).isEqualTo(generalMedicineDoctor);
            assertThat(bookingDepartments.stream().map(department -> department.id()).toList())
                    .containsExactly(f.request().departmentId(), generalMedicine);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(Fixture f) {
        authenticateAs(f.organization(), f.branch(), f.user());
    }

    private void authenticateAs(UUID organizationId, UUID branchId, UUID userId) {
        authenticateAs(organizationId, branchId, userId, Set.of(
                "APPOINTMENT_CREATE", "APPOINTMENT_VIEW", "APPOINTMENT_UPDATE",
                "APPOINTMENT_AVAILABILITY_OVERRIDE", "PATIENT_BILL_CREATE", "PATIENT_PAYMENT_CREATE",
                "PATIENT_BILL_VIEW", "PATIENT_PAYMENT_VIEW", "DOCTOR_VIEW", "DEPARTMENT_VIEW"));
    }

    private void authenticateAs(UUID organizationId, UUID branchId, UUID userId, Set<String> permissions) {
        var user = new AuthenticatedUser(userId, organizationId, branchId, Set.of("RECEPTIONIST"),
                permissions, 0L);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private UUID createPaymentMethod(UUID organizationId, String status) {
        return createPaymentMethod(organizationId, "UPI", "UPI", status);
    }

    private UUID createPaymentMethod(UUID organizationId, String name, String code, String status) {
        UUID methodId = UUID.randomUUID();
        jdbc.update(
                "insert into payment_methods(id,organization_id,name,code,status,created_at,updated_at) "
                        + "values (?, ?, ?, ?, ?,now(),now())",
                methodId, organizationId, name, code, status);
        return methodId;
    }

    private AppointmentMixedPaymentRequest mixedPaymentRequest(
            AppointmentMixedPaymentRequest.Entry... entries) {
        return new AppointmentMixedPaymentRequest(List.of(entries), "INR");
    }

    private AppointmentRequest paymentRequest(
            Fixture f, String choice, UUID paymentMethodId, java.math.BigDecimal amount) {
        AppointmentRequest request = f.request();
        return new AppointmentRequest(
                request.patientId(), request.doctorId(), request.departmentId(), request.appointmentTypeId(),
                request.scheduledStartAt(), request.scheduledEndAt(), request.reason(), request.notes(),
                request.consultationMode(), choice, paymentMethodId, amount,
                request.appointmentDate(), request.appointmentTime());
    }

    private AppointmentRequest manualRequest(Fixture f, LocalDate date, LocalTime time, String reason) {
        return new AppointmentRequest(
                f.request().patientId(), f.request().doctorId(), f.request().departmentId(),
                f.request().appointmentTypeId(), null, null, reason, null, "Hospital Visit",
                "PAY_LATER", null, null, date, time);
    }

    private void assertNoAppointmentBillOrPayment(Fixture f) {
        assertThat(jdbc.queryForObject(
                "select count(*) from appointments where doctor_id=?", Integer.class, f.doctor())).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_bills where patient_id=?", Integer.class, f.request().patientId()))
                .isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_payments where patient_id=?", Integer.class, f.request().patientId()))
                .isZero();
    }

    private UUID createDoctorStaff(Fixture f, UUID departmentId, String firstName, String middleName,
                                   String lastName, String qualification) {
        return createDoctorStaff(
                f, departmentId, firstName, middleName, lastName, qualification, "ACTIVE", "DOCTOR", true);
    }

    private UUID createDoctorStaff(Fixture f, UUID departmentId, String firstName, String middleName,
                                   String lastName, String qualification, String status,
                                   String roleCode, boolean assignDepartment) {
        UUID userId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        jdbc.update(
                "insert into users(id,organization_id,first_name,middle_name,last_name,email,account_status,status,created_at,updated_at) values (?, ?, ?, ?, ?, ?, 'ACTIVE',?,now(),now())",
                userId, f.organization(), firstName, middleName, lastName, userId + "@example.test", status);
        jdbc.update(
                "insert into doctor_profiles(id,user_id,qualification,status,created_at,updated_at) values (?, ?, ?, 'ACTIVE',now(),now())",
                doctorId, userId, qualification);
        jdbc.update(
                "insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), userId, f.organization(), f.branch(), f.user());
        jdbc.update(
                "insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), userId, roleId(f.organization(), roleCode), f.organization(), f.branch(), f.user());
        if (assignDepartment) {
            jdbc.update(
                    "insert into user_departments(id,user_id,department_id,status,assigned_at) values(?,?,?,'ACTIVE',now())",
                    UUID.randomUUID(), userId, departmentId);
        }
        return doctorId;
    }

    private UUID doctorRoleId(UUID organizationId) {
        return roleId(organizationId, "DOCTOR");
    }

    private UUID roleId(UUID organizationId, String roleCode) {
        return jdbc.queryForObject(
                "select id from roles where organization_id=? and code=? and status='ACTIVE'",
                UUID.class, organizationId, roleCode);
    }

    private Fixture fixture() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), user = UUID.randomUUID(), doctor = UUID.randomUUID(),
                patient = UUID.randomUUID(), dept = UUID.randomUUID(), type = UUID.randomUUID();
        jdbc.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())",
                org, org.toString(), org.toString().replace("-", ""), org + "@example.test");
        createRole(org, "DOCTOR");
        createRole(org, "RECEPTIONIST");
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?, ?, 'Branch', ?, 'Asia/Kolkata','ACTIVE',now(),now())",
                branch, org, branch.toString());
        jdbc.update(
                "insert into users(id,organization_id,first_name,middle_name,last_name,email,account_status,status,created_at,updated_at) values (?, ?, 'Aniket','Rajesh','Kankal',?,'ACTIVE','ACTIVE',now(),now())",
                user, org, user + "@example.test");
        jdbc.update(
                "insert into doctor_profiles(id,user_id,status,created_at,updated_at) values (?, ?, 'ACTIVE',now(),now())",
                doctor, user);
        jdbc.update(
                "insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, org, branch, user);
        UUID priceVersion = UUID.randomUUID();
        jdbc.update(
                "insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,previous_price,follow_up_price,currency_code,effective_from,status,version_number,change_reason,created_by,created_at,updated_at,follow_up_validity_days,new_effective_from,follow_up_effective_from) values(?,?,?,'DOCTOR_FEE',?,500,300,250,'INR',now(),'PUBLISHED',1,'Concurrency fixture',?,now(),now(),7,now(),now())",
                priceVersion, org, branch, doctor, user);
        for (String consultationType : List.of("NEW", "FOLLOW_UP")) {
            jdbc.update("""
                    insert into doctor_fee_effective_periods(id,organization_id,branch_id,branch_scope_id,
                        doctor_id,price_version_id,consultation_type,effective_from,status,created_by)
                    values(?,?,?,?,?,?,?,now(),'PUBLISHED',?)
                    """, UUID.randomUUID(), org, branch, branch, doctor, priceVersion, consultationType, user);
        }
        jdbc.update(
                "insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values (?, ?, ?, ?, 'Patient','Test','ACTIVE',now(),now())",
                patient, org, branch, patient.toString());
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Cardiology', ?, 'ACTIVE',now(),now())",
                dept, org, branch, dept.toString());
        jdbc.update(
                "insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, doctorRoleId(org), org, branch, user);
        jdbc.update(
                "insert into user_departments(id,user_id,department_id,status,assigned_at) values(?,?,?,'ACTIVE',now())",
                UUID.randomUUID(), user, dept);
        jdbc.update(
                "insert into appointment_types(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Consultation', ?, 'ACTIVE',now(),now())",
                type, org, branch, type.toString());
        LocalDate day = LocalDate.of(2030, 1, 7);
        jdbc.update(
                "insert into doctor_schedules(id,doctor_id,branch_id,department_id,day_of_week,start_time,end_time,status,created_at,updated_at) values (?, ?, ?, ?, ?, '09:00','17:00','ACTIVE',now(),now())",
                UUID.randomUUID(), doctor, branch, dept, day.getDayOfWeek().getValue());
        Instant start = day.atTime(10, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        return new Fixture(org, branch, user, doctor,
                new AppointmentRequest(patient, doctor, dept, type, start, start.plusSeconds(1800),
                        "Patient requested follow-up", null, "Hospital Visit", null, null, null));
    }

    record Fixture(UUID organization, UUID branch, UUID user, UUID doctor, AppointmentRequest request) {
    }

    private void createRole(UUID organizationId, String roleCode) {
        jdbc.update(
                "insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values (?, ?, ?, ?, 'ORGANIZATION', true, 'ACTIVE', now(), now())",
                UUID.randomUUID(), organizationId, roleCode, roleCode);
    }
}
