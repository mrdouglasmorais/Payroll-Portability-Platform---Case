package br.com.payroll.portability.portability.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class OperationEventsAppendOnlyIT {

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

    @Autowired JdbcTemplate jdbc;

    private UUID eventId;
    private UUID operationId;

    @BeforeEach
    void seed() {
        jdbc.update("TRUNCATE TABLE operation_events");
        jdbc.update("DELETE FROM idempotency_keys");
        jdbc.update("DELETE FROM processing_jobs");
        jdbc.update("DELETE FROM installment_reservations");
        jdbc.update("DELETE FROM operation_installments");
        jdbc.update("DELETE FROM portability_operations");
        jdbc.update("DELETE FROM installment_snapshots");
        jdbc.update("DELETE FROM consents");
        jdbc.update("DELETE FROM beneficiaries");

        UUID beneficiaryId = UUID.randomUUID();
        operationId = UUID.randomUUID();
        eventId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO beneficiaries (id, external_ref, display_name) VALUES (?, ?, ?)",
                beneficiaryId,
                "ben-audit",
                "Audit");
        jdbc.update(
                """
                INSERT INTO portability_operations (
                  id, beneficiary_id, assignee_creditor, receiving_bank, receiving_agency,
                  receiving_account, business_status, correlation_id, created_at, updated_at
                ) VALUES (?, ?, 'creditor-x', '001', '1234', '56789-0', 'PENDENTE', 'corr-audit', NOW(), NOW())
                """,
                operationId,
                beneficiaryId);
        jdbc.update(
                """
                INSERT INTO operation_events (
                  id, operation_id, sequence_no, event_type, description, correlation_id, occurred_at
                ) VALUES (?, ?, 1, 'OPERATION_CREATED', 'seed', 'corr-audit', NOW())
                """,
                eventId,
                operationId);
    }

    @Test
    void updateIsRejected() {
        DataAccessException ex =
                assertThrows(
                        DataAccessException.class,
                        () ->
                                jdbc.update(
                                        "UPDATE operation_events SET description = 'tamper' WHERE id = ?",
                                        eventId));
        assertTrue(ex.getMostSpecificCause().getMessage().contains("append-only"));
    }

    @Test
    void deleteIsRejected() {
        DataAccessException ex =
                assertThrows(
                        DataAccessException.class,
                        () -> jdbc.update("DELETE FROM operation_events WHERE id = ?", eventId));
        assertTrue(ex.getMostSpecificCause().getMessage().contains("append-only"));
    }
}
