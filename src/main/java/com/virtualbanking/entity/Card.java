package com.virtualbanking.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cards")
@Access(AccessType.FIELD)
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "card_number", nullable = false, unique = true, length = 20)
    private String cardNumber;

    @Column(name = "card_holder_name", nullable = false, length = 100)
    private String cardHolderName;

    @Column(name = "expiry_date", nullable = false, length = 10)
    private String expiryDate;

    @Column(nullable = false, length = 4)
    private String cvv;

    /** PostgreSQL cards.is_frozen. Field is not named isFrozen to avoid Hibernate boolean naming bugs. */
    @Column(name = "is_frozen", nullable = false)
    private boolean frozen = false;

    @Column(name = "online_payments", nullable = false)
    private Boolean onlinePayments = true;

    @Column(nullable = false)
    private Boolean contactless = true;

    @Column(nullable = false)
    private Boolean international = false;

    @Column(name = "atm_withdrawals", nullable = false)
    private Boolean atmWithdrawals = true;

    @Column(name = "daily_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal dailyLimit = new BigDecimal("50000.00");

    @Column(name = "monthly_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal monthlyLimit = new BigDecimal("200000.00");

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    @JsonIgnore
    private Account account;

    public Card() {}

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.onlinePayments == null) this.onlinePayments = true;
        if (this.contactless == null) this.contactless = true;
        if (this.international == null) this.international = false;
        if (this.atmWithdrawals == null) this.atmWithdrawals = true;
        if (this.dailyLimit == null) this.dailyLimit = new BigDecimal("50000.00");
        if (this.monthlyLimit == null) this.monthlyLimit = new BigDecimal("200000.00");
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }

    public String getCardHolderName() { return cardHolderName; }
    public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }

    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }

    public String getCvv() { return cvv; }
    public void setCvv(String cvv) { this.cvv = cvv; }

    public Boolean getIsFrozen() { return frozen; }
    public void setIsFrozen(Boolean isFrozen) { this.frozen = Boolean.TRUE.equals(isFrozen); }

    public Boolean getOnlinePayments() { return onlinePayments; }
    public void setOnlinePayments(Boolean onlinePayments) { this.onlinePayments = onlinePayments; }

    public Boolean getContactless() { return contactless; }
    public void setContactless(Boolean contactless) { this.contactless = contactless; }

    public Boolean getInternational() { return international; }
    public void setInternational(Boolean international) { this.international = international; }

    public Boolean getAtmWithdrawals() { return atmWithdrawals; }
    public void setAtmWithdrawals(Boolean atmWithdrawals) { this.atmWithdrawals = atmWithdrawals; }

    public BigDecimal getDailyLimit() { return dailyLimit; }
    public void setDailyLimit(BigDecimal dailyLimit) { this.dailyLimit = dailyLimit; }

    public BigDecimal getMonthlyLimit() { return monthlyLimit; }
    public void setMonthlyLimit(BigDecimal monthlyLimit) { this.monthlyLimit = monthlyLimit; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
}
