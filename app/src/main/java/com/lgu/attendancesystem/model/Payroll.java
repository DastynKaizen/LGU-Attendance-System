package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class Payroll {
    @SerializedName("payroll_id")
    private Long payrollId;

    @SerializedName("dtr_id")
    private Long dtrId;

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("rate_per_day")
    private Double ratePerDay;

    @SerializedName("days_worked")
    private Double daysWorked;

    @SerializedName("gross_amount")
    private Double grossAmount;

    @SerializedName("disbursement_status")
    private String disbursementStatus;

    @SerializedName("disbursed_at")
    private String disbursedAt;

    public Payroll() {
    }

    public Payroll(Long payrollId, Long dtrId, Long userId, Double ratePerDay, Double daysWorked, Double grossAmount, String disbursementStatus, String disbursedAt) {
        this.payrollId = payrollId;
        this.dtrId = dtrId;
        this.userId = userId;
        this.ratePerDay = ratePerDay;
        this.daysWorked = daysWorked;
        this.grossAmount = grossAmount;
        this.disbursementStatus = disbursementStatus != null ? disbursementStatus : "RELEASED";
        this.disbursedAt = disbursedAt;
    }

    public Payroll(int payrollId, long dtrId, long userId, double ratePerDay, int daysWorked, double grossAmount, String disbursementStatus, String disbursedAt) {
        this.payrollId = payrollId > 0 ? (long) payrollId : null;
        this.dtrId = dtrId;
        this.userId = userId;
        this.ratePerDay = ratePerDay;
        this.daysWorked = (double) daysWorked;
        this.grossAmount = grossAmount;
        this.disbursementStatus = disbursementStatus != null ? disbursementStatus : "RELEASED";
        this.disbursedAt = disbursedAt;
    }

    public int getPayrollId() { return payrollId != null ? payrollId.intValue() : 0; }
    public Long getPayrollIdLong() { return payrollId; }
    public void setPayrollId(Long payrollId) { this.payrollId = payrollId; }
    public void setPayrollId(int payrollId) { this.payrollId = (long) payrollId; }

    public long getDtrId() { return dtrId != null ? dtrId : 0; }
    public Long getDtrIdLong() { return dtrId; }
    public void setDtrId(Long dtrId) { this.dtrId = dtrId; }
    public void setDtrId(long dtrId) { this.dtrId = dtrId; }

    public long getUserId() { return userId != null ? userId : 0; }
    public Long getUserIdLong() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setUserId(long userId) { this.userId = userId; }

    public double getRatePerDay() { return ratePerDay != null ? ratePerDay : 0.0; }
    public void setRatePerDay(double ratePerDay) { this.ratePerDay = ratePerDay; }

    public int getDaysWorked() { return daysWorked != null ? daysWorked.intValue() : 0; }
    public double getDaysWorkedDouble() { return daysWorked != null ? daysWorked : 0.0; }
    public void setDaysWorked(int daysWorked) { this.daysWorked = (double) daysWorked; }
    public void setDaysWorked(double daysWorked) { this.daysWorked = daysWorked; }

    public double getGrossAmount() { return grossAmount != null ? grossAmount : 0.0; }
    public void setGrossAmount(double grossAmount) { this.grossAmount = grossAmount; }

    public String getDisbursementStatus() { return disbursementStatus; }
    public void setDisbursementStatus(String disbursementStatus) { this.disbursementStatus = disbursementStatus; }

    public String getDisbursedAt() { return disbursedAt; }
    public void setDisbursedAt(String disbursedAt) { this.disbursedAt = disbursedAt; }
}
