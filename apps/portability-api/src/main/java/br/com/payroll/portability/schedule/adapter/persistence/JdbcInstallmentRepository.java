package br.com.payroll.portability.schedule.adapter.persistence;

import br.com.payroll.portability.portability.domain.ReceivingAccount;
import br.com.payroll.portability.schedule.application.InstallmentRepository;
import br.com.payroll.portability.schedule.domain.InstallmentSnapshot;
import br.com.payroll.portability.schedule.domain.InstallmentStatus;
import br.com.payroll.portability.shared.domain.Money;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcInstallmentRepository implements InstallmentRepository {

    private static final RowMapper<InstallmentSnapshot> MAPPER =
            (rs, rowNum) -> {
                String bank = rs.getString("effective_bank");
                String agency = rs.getString("effective_agency");
                String account = rs.getString("effective_account");
                ReceivingAccount effective =
                        (bank == null || agency == null || account == null)
                                ? new ReceivingAccount("000", "0001", "00000-0")
                                : new ReceivingAccount(bank, agency, account);
                return new InstallmentSnapshot(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("external_installment_id"),
                        UUID.fromString(rs.getString("beneficiary_id")),
                        rs.getString("agreement_id"),
                        Money.of(rs.getBigDecimal("amount")),
                        rs.getDate("discount_date").toLocalDate(),
                        InstallmentStatus.valueOf(rs.getString("status")),
                        effective);
            };

    private final JdbcTemplate jdbc;

    public JdbcInstallmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int reserveIfOpen(UUID installmentId) {
        return jdbc.update(
                """
        UPDATE installment_snapshots
        SET status = 'RESERVED'
        WHERE id = ?
          AND status = 'OPEN'
        """,
                installmentId);
    }

    @Override
    public void save(InstallmentSnapshot installment) {
        Integer exists =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM installment_snapshots WHERE id = ?",
                        Integer.class,
                        installment.id());
        if (exists != null && exists > 0) {
            // Financial/status transitions only — never used by agenda sync.
            jdbc.update(
                    """
          UPDATE installment_snapshots
          SET status = ?,
              effective_bank = ?,
              effective_agency = ?,
              effective_account = ?
          WHERE id = ?
          """,
                    installment.status().name(),
                    installment.effectiveAccount().bank(),
                    installment.effectiveAccount().agency(),
                    installment.effectiveAccount().account(),
                    installment.id());
            return;
        }
        jdbc.update(
                """
        INSERT INTO installment_snapshots (
          id, external_installment_id, beneficiary_id, agreement_id,
          amount, discount_date, status, created_at,
          effective_bank, effective_agency, effective_account
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
                installment.id(),
                installment.externalInstallmentId(),
                installment.beneficiaryId(),
                installment.agreementId(),
                installment.amount().amount(),
                Date.valueOf(installment.discountDate()),
                installment.status().name(),
                Timestamp.from(Instant.now()),
                installment.effectiveAccount().bank(),
                installment.effectiveAccount().agency(),
                installment.effectiveAccount().account());
    }

    @Override
    public int updateOpenAgendaAttributes(InstallmentSnapshot installment) {
        return jdbc.update(
                """
        UPDATE installment_snapshots
        SET agreement_id = ?,
            amount = ?,
            discount_date = ?
        WHERE id = ?
          AND status = 'OPEN'
        """,
                installment.agreementId(),
                installment.amount().amount(),
                Date.valueOf(installment.discountDate()),
                installment.id());
    }

    @Override
    public Optional<InstallmentSnapshot> findByExternalId(String externalInstallmentId) {
        var list =
                jdbc.query(
                        "SELECT * FROM installment_snapshots WHERE external_installment_id = ?",
                        MAPPER,
                        externalInstallmentId);
        return list.stream().findFirst();
    }

    @Override
    public List<InstallmentSnapshot> findByExternalIds(Collection<String> externalIds) {
        if (externalIds == null || externalIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(externalIds.size(), "?"));
        return jdbc.query(
                """
        SELECT * FROM installment_snapshots
        WHERE external_installment_id IN (%s)
        ORDER BY external_installment_id
        """
                        .formatted(placeholders),
                MAPPER,
                externalIds.toArray());
    }

    @Override
    public List<InstallmentSnapshot> findOpenByBeneficiaryAndAgreement(
            UUID beneficiaryId, String agreementId) {
        return jdbc.query(
                """
        SELECT * FROM installment_snapshots
        WHERE beneficiary_id = ? AND agreement_id = ? AND status = 'OPEN'
        ORDER BY discount_date
        """,
                MAPPER,
                beneficiaryId,
                agreementId);
    }

    @Override
    public int markOpenUnavailableExcept(
            UUID beneficiaryId, String agreementId, Collection<String> presentExternalIds) {
        if (presentExternalIds == null || presentExternalIds.isEmpty()) {
            return jdbc.update(
                    """
          UPDATE installment_snapshots
          SET status = 'UNAVAILABLE'
          WHERE beneficiary_id = ?
            AND agreement_id = ?
            AND status = 'OPEN'
          """,
                    beneficiaryId,
                    agreementId);
        }
        String placeholders = String.join(",", Collections.nCopies(presentExternalIds.size(), "?"));
        Object[] args = new Object[2 + presentExternalIds.size()];
        args[0] = beneficiaryId;
        args[1] = agreementId;
        int i = 2;
        for (String id : presentExternalIds) {
            args[i++] = id;
        }
        return jdbc.update(
                """
        UPDATE installment_snapshots
        SET status = 'UNAVAILABLE'
        WHERE beneficiary_id = ?
          AND agreement_id = ?
          AND status = 'OPEN'
          AND external_installment_id NOT IN (%s)
        """
                        .formatted(placeholders),
                args);
    }

    @Override
    public int restoreUnavailableToOpen(InstallmentSnapshot installment) {
        return jdbc.update(
                """
        UPDATE installment_snapshots
        SET status = 'OPEN',
            agreement_id = ?,
            amount = ?,
            discount_date = ?
        WHERE id = ?
          AND status = 'UNAVAILABLE'
        """,
                installment.agreementId(),
                installment.amount().amount(),
                Date.valueOf(installment.discountDate()),
                installment.id());
    }
}
