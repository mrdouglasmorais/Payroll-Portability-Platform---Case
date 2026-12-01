package br.com.payroll.portability.schedule.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.payroll.portability.consent.application.ConsentRepository;
import br.com.payroll.portability.consent.domain.Consent;
import br.com.payroll.portability.integration.central.CentralAgendaItem;
import br.com.payroll.portability.integration.central.CentralGateway;
import br.com.payroll.portability.integration.central.CentralPortabilityRequest;
import br.com.payroll.portability.integration.central.CentralStatus;
import br.com.payroll.portability.portability.application.CreatePortabilityService;
import br.com.payroll.portability.portability.domain.PortabilityCommand;
import br.com.payroll.portability.portability.domain.ReceivingAccount;
import br.com.payroll.portability.schedule.application.InstallmentRepository;
import br.com.payroll.portability.schedule.application.SyncAgendaService;
import br.com.payroll.portability.schedule.domain.InstallmentSnapshot;
import br.com.payroll.portability.schedule.domain.InstallmentStatus;
import br.com.payroll.portability.shared.domain.InstallmentConflictException;
import br.com.payroll.portability.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class InstallmentUnavailableSyncIT {

    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine")
                    .withDatabaseName("portability")
                    .withUsername("portability")
                    .withPassword("portability");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("app.central.worker-enabled", () -> "false");
    }

    @TestConfiguration
    static class FakeCentralConfig {
        @Bean
        @Primary
        CentralGateway fakeCentral() {
            return FakeAgenda.INSTANCE;
        }
    }

    @Autowired SyncAgendaService syncAgendaService;
    @Autowired CreatePortabilityService createService;
    @Autowired ConsentRepository consentRepository;
    @Autowired InstallmentRepository installmentRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;

    private UUID beneficiaryId;

    @BeforeEach
    void setUp() {
        FakeAgenda.INSTANCE.reset();
        jdbc.update("DELETE FROM idempotency_keys");
        jdbc.update("DELETE FROM processing_jobs");
        jdbc.update("TRUNCATE TABLE operation_events");
        jdbc.update("DELETE FROM installment_reservations");
        jdbc.update("DELETE FROM operation_installments");
        jdbc.update("DELETE FROM portability_operations");
        jdbc.update("DELETE FROM installment_snapshots");
        jdbc.update("DELETE FROM consents");
        jdbc.update("DELETE FROM beneficiaries");

        beneficiaryId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO beneficiaries (id, external_ref, display_name) VALUES (?, ?, ?)",
                beneficiaryId,
                "ben-sync",
                "Sync");
        Instant now = Instant.now(clock);
        Consent consent = Consent.request(beneficiaryId, "conv-1", now);
        consent.accept("auth-sync", now);
        consentRepository.save(consent);

        installmentRepository.save(
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-gone",
                        beneficiaryId,
                        "conv-1",
                        Money.of("50.00"),
                        LocalDate.of(2027, 1, 15),
                        InstallmentStatus.OPEN));
        installmentRepository.save(
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-kept",
                        beneficiaryId,
                        "conv-1",
                        Money.of("60.00"),
                        LocalDate.of(2027, 2, 15),
                        InstallmentStatus.OPEN));
        installmentRepository.save(
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-reserved",
                        beneficiaryId,
                        "conv-1",
                        Money.of("70.00"),
                        LocalDate.of(2027, 3, 15),
                        InstallmentStatus.OPEN));
        installmentRepository.reserveIfOpen(
                installmentRepository.findByExternalId("parcela-reserved").orElseThrow().id());
    }

    @Test
    void missingOpenBecomesUnavailableAndCannotBeSelected_reservedUntouched() {
        FakeAgenda.INSTANCE.items.add(
                new CentralAgendaItem(
                        "parcela-kept",
                        "conv-1",
                        new BigDecimal("60.00"),
                        LocalDate.of(2027, 2, 15),
                        "OPEN"));

        syncAgendaService.agenda("ben-sync", "corr-sync");

        assertEquals(
                InstallmentStatus.UNAVAILABLE,
                installmentRepository.findByExternalId("parcela-gone").orElseThrow().status());
        assertEquals(
                InstallmentStatus.OPEN,
                installmentRepository.findByExternalId("parcela-kept").orElseThrow().status());
        assertEquals(
                InstallmentStatus.RESERVED,
                installmentRepository.findByExternalId("parcela-reserved").orElseThrow().status());

        assertThrows(
                InstallmentConflictException.class,
                () ->
                        createService.create(
                                new PortabilityCommand(
                                        beneficiaryId,
                                        Set.of("parcela-gone"),
                                        "creditor-x",
                                        new ReceivingAccount("001", "1234", "56789-0"),
                                        "idem-gone",
                                        "corr-gone",
                                        "hash-gone")));
    }

    @Test
    void unavailableRestoredWhenParcelReappears() {
        FakeAgenda.INSTANCE.items.add(
                new CentralAgendaItem(
                        "parcela-kept",
                        "conv-1",
                        new BigDecimal("60.00"),
                        LocalDate.of(2027, 2, 15),
                        "OPEN"));
        syncAgendaService.agenda("ben-sync", "corr-gone-first");
        assertEquals(
                InstallmentStatus.UNAVAILABLE,
                installmentRepository.findByExternalId("parcela-gone").orElseThrow().status());

        FakeAgenda.INSTANCE.items.add(
                new CentralAgendaItem(
                        "parcela-gone",
                        "conv-1",
                        new BigDecimal("55.00"),
                        LocalDate.of(2027, 1, 20),
                        "OPEN"));
        syncAgendaService.agenda("ben-sync", "corr-restored");

        assertEquals(
                InstallmentStatus.OPEN,
                installmentRepository.findByExternalId("parcela-gone").orElseThrow().status());
        assertEquals(
                Money.of("55.00").amount(),
                installmentRepository
                        .findByExternalId("parcela-gone")
                        .orElseThrow()
                        .amount()
                        .amount());
    }

    @Test
    void emptyAuthorizedAgendaDoesNotWipeOpenInstallments() {
        syncAgendaService.agenda("ben-sync", "corr-empty");

        assertEquals(
                InstallmentStatus.OPEN,
                installmentRepository.findByExternalId("parcela-gone").orElseThrow().status());
        assertEquals(
                InstallmentStatus.OPEN,
                installmentRepository.findByExternalId("parcela-kept").orElseThrow().status());
        assertEquals(
                InstallmentStatus.RESERVED,
                installmentRepository.findByExternalId("parcela-reserved").orElseThrow().status());
    }

    static final class FakeAgenda implements CentralGateway {
        static final FakeAgenda INSTANCE = new FakeAgenda();
        final CopyOnWriteArrayList<CentralAgendaItem> items = new CopyOnWriteArrayList<>();

        void reset() {
            items.clear();
        }

        @Override
        public String createAuthorization(
                String beneficiaryExternalRef, String agreementId, String correlationId) {
            return "auth";
        }

        @Override
        public List<CentralAgendaItem> fetchAgenda(
                String beneficiaryExternalRef, String correlationId) {
            return List.copyOf(items);
        }

        @Override
        public String submitPortability(
                CentralPortabilityRequest request, String idempotencyKey, String correlationId) {
            return "prot";
        }

        @Override
        public CentralStatus pollStatus(String protocol, String correlationId) {
            return CentralStatus.terminal("CONFIRMADA", null);
        }
    }
}
