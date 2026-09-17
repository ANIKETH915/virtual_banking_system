package com.virtualbanking.dto;

import java.math.BigDecimal;

public class CardControlsRequest {
    private Boolean onlinePayments;
    private Boolean contactless;
    private Boolean international;
    private Boolean atmWithdrawals;
    private BigDecimal dailyLimit;
    private BigDecimal monthlyLimit;

    public CardControlsRequest() {}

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
