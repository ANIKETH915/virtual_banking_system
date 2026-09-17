package com.virtualbanking.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public class CardResponse {
    private Long id;
    private String maskedCardNumber;
    private String cardHolderName;
    private String expiryDate;

    @JsonProperty("isFrozen")
    private Boolean isFrozen;

    /** Card status derived from cards.is_frozen. Distinct from accounts.status. */
    @JsonProperty("status")
    private String status;

    private Boolean onlinePayments;
    private Boolean contactless;
    private Boolean international;
    private Boolean atmWithdrawals;
    private BigDecimal dailyLimit;
    private BigDecimal monthlyLimit;

    public CardResponse() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMaskedCardNumber() { return maskedCardNumber; }
    public void setMaskedCardNumber(String maskedCardNumber) { this.maskedCardNumber = maskedCardNumber; }

    public String getCardHolderName() { return cardHolderName; }
    public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }

    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }

    public Boolean getIsFrozen() { return isFrozen; }
    public void setIsFrozen(Boolean isFrozen) {
        this.isFrozen = Boolean.TRUE.equals(isFrozen);
        this.status = this.isFrozen ? "FROZEN" : "ACTIVE";
    }

    public String getStatus() {
        return Boolean.TRUE.equals(isFrozen) ? "FROZEN" : "ACTIVE";
    }

    public void setStatus(String status) { this.status = status; }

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
}
