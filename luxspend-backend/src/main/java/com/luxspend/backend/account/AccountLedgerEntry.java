package com.luxspend.backend.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.transfer.Transfer;
import com.luxspend.backend.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "account_ledger_entries")
public class AccountLedgerEntry {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    private FinancialTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id")
    private Transfer transfer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private LedgerDirection direction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected AccountLedgerEntry() {
    }

    private AccountLedgerEntry(
            AppUser user,
            Account account,
            FinancialTransaction transaction,
            Transfer transfer,
            LedgerDirection direction,
            BigDecimal amount,
            LocalDate entryDate
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.account = account;
        this.transaction = transaction;
        this.transfer = transfer;
        this.direction = direction;
        this.amount = amount;
        this.entryDate = entryDate;
        this.createdAt = Instant.now();
    }

    public static AccountLedgerEntry forTransaction(
            AppUser user,
            Account account,
            FinancialTransaction transaction,
            LedgerDirection direction,
            BigDecimal amount,
            LocalDate entryDate
    ) {
        return new AccountLedgerEntry(user, account, transaction, null, direction, amount, entryDate);
    }

    public static AccountLedgerEntry forTransfer(
            AppUser user,
            Account account,
            Transfer transfer,
            LedgerDirection direction,
            BigDecimal amount,
            LocalDate entryDate
    ) {
        return new AccountLedgerEntry(user, account, null, transfer, direction, amount, entryDate);
    }

    public void update(Account account, LedgerDirection direction, BigDecimal amount, LocalDate entryDate) {
        this.account = account;
        this.direction = direction;
        this.amount = amount;
        this.entryDate = entryDate;
    }

    public void archive(Instant now) {
        if (archivedAt == null) {
            archivedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public FinancialTransaction getTransaction() {
        return transaction;
    }

    public Transfer getTransfer() {
        return transfer;
    }

    public LedgerDirection getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getEntryDate() {
        return entryDate;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }
}
