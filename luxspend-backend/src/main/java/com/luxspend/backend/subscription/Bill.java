package com.luxspend.backend.subscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.FinancialTransaction;
import com.luxspend.backend.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "bills")
public class Bill {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "expected_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal expectedAmount;

    @Column(name = "paid_amount", precision = 19, scale = 2)
    private BigDecimal paidAmount;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_transaction_id", unique = true)
    private FinancialTransaction paymentTransaction;

    @Column(name = "payment_request_hash", length = 64)
    private String paymentRequestHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected Bill() {
    }

    public Bill(Subscription subscription, BigDecimal expectedAmount, LocalDate dueDate) {
        this.id = UUID.randomUUID();
        this.subscription = subscription;
        this.user = subscription.getUser();
        this.expectedAmount = expectedAmount;
        this.dueDate = dueDate;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void updateFutureOccurrence(LocalDate dueDate, BigDecimal expectedAmount) {
        if (paymentTransaction != null) {
            throw new IllegalStateException("A paid bill occurrence cannot be changed.");
        }
        this.dueDate = dueDate;
        this.expectedAmount = expectedAmount;
    }

    public void markPaid(FinancialTransaction transaction, String paymentRequestHash) {
        if (paymentTransaction != null) {
            throw new IllegalStateException("A bill occurrence can only be paid once.");
        }
        this.paymentTransaction = transaction;
        this.paidAmount = transaction.getAmount();
        this.paymentRequestHash = paymentRequestHash;
    }

    public void archive(Instant now) {
        if (archivedAt == null) {
            archivedAt = now;
        }
    }

    public BillStatus statusOn(LocalDate today) {
        if (paymentTransaction != null) {
            return BillStatus.PAID;
        }
        if (dueDate.isAfter(today)) {
            return BillStatus.UPCOMING;
        }
        return dueDate.isEqual(today) ? BillStatus.PENDING : BillStatus.OVERDUE;
    }

    public UUID getId() {
        return id;
    }

    public Subscription getSubscription() {
        return subscription;
    }

    public AppUser getUser() {
        return user;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public BigDecimal getExpectedAmount() {
        return expectedAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public FinancialTransaction getPaymentTransaction() {
        return paymentTransaction;
    }

    public String getPaymentRequestHash() {
        return paymentRequestHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }
}
