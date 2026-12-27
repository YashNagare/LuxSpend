package com.luxspend.backend.card;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "cards")
public class Card {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 100)
    private String issuer;

    @Column(nullable = false, length = 100)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_type", nullable = false, length = 10)
    private CardType cardType;

    @Column(name = "last_four_digits", length = 4)
    private String lastFourDigits;

    @Column(name = "billing_cycle_day")
    private Integer billingCycleDay;

    @Column(name = "due_day_of_month")
    private Integer dueDayOfMonth;

    @Column(name = "credit_limit", precision = 19, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "outstanding_amount", precision = 19, scale = 2)
    private BigDecimal outstandingAmount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected Card() {
    }

    public Card(
            AppUser user,
            String issuer,
            String nickname,
            CardType cardType,
            String lastFourDigits,
            Integer billingCycleDay,
            Integer dueDayOfMonth,
            BigDecimal creditLimit,
            BigDecimal outstandingAmount
    ) {
        this.id = UUID.randomUUID();
        this.user = user;
        update(
                issuer,
                nickname,
                cardType,
                lastFourDigits,
                billingCycleDay,
                dueDayOfMonth,
                creditLimit,
                outstandingAmount
        );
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

    public void update(
            String issuer,
            String nickname,
            CardType cardType,
            String lastFourDigits,
            Integer billingCycleDay,
            Integer dueDayOfMonth,
            BigDecimal creditLimit,
            BigDecimal outstandingAmount
    ) {
        this.issuer = issuer;
        this.nickname = nickname;
        this.cardType = cardType;
        this.lastFourDigits = lastFourDigits;
        this.billingCycleDay = billingCycleDay;
        this.dueDayOfMonth = dueDayOfMonth;
        this.creditLimit = creditLimit;
        this.outstandingAmount = outstandingAmount;
    }

    public void archive(Instant now) {
        if (archivedAt == null) {
            archivedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getNickname() {
        return nickname;
    }

    public CardType getCardType() {
        return cardType;
    }

    public String getLastFourDigits() {
        return lastFourDigits;
    }

    public Integer getBillingCycleDay() {
        return billingCycleDay;
    }

    public Integer getDueDayOfMonth() {
        return dueDayOfMonth;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public BigDecimal getOutstandingAmount() {
        return outstandingAmount;
    }

    public String getCurrency() {
        return currency;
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
}
