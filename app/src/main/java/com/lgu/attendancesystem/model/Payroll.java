package com.lgu.attendancesystem.model;

public class Payroll {
    private int payrollId;
    private long dtrId;
    private long userId;
    private double ratePerDay;
    private int daysWorked;
    private double grossAmount;
    private String disbursementStatus;
    private String disbursedAt;

    public Payroll() {
    }

    public Payroll(int payrollId, long dtrId, long userId, double ratePerDay, int daysWorked, double grossAmount, String disbursementStatus, String disbursedAt) {
        this.payrollId = payrollId;
        this.dtrId = dtrId;
        this.userId = userId;
        this.ratePerDay = ratePerDay;
        this.daysWorked = daysWorked;
        this.grossAmount = grossAmount;
        this.disbursementStatus = disbursementStatus;
        this.disbursedAt = disbursedAt;
    }

    public int getPayrollId() {
        return payrollId;
    }

    public void setPayrollId(int payrollId) {
        this.payrollId = payrollId;
    }

    public long getDtrId() {
        return dtrId;
    }

    public void setDtrId(long dtrId) {
        this.dtrId = dtrId;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public double getRatePerDay() {
        return ratePerDay;
    }

    public void setRatePerDay(double ratePerDay) {
        this.ratePerDay = ratePerDay;
    }

    public int getDaysWorked() {
        return daysWorked;
    }

    public void setDaysWorked(int daysWorked) {
        this.daysWorked = daysWorked;
    }

    public double getGrossAmount() {
        return grossAmount;
    }

    public void setGrossAmount(double grossAmount) {
        this.grossAmount = grossAmount;
    }

    public String getDisbursementStatus() {
        return disbursementStatus;
    }

    public void setDisbursementStatus(String disbursementStatus) {
        this.disbursementStatus = disbursementStatus;
    }

    public String getDisbursedAt() {
        return disbursedAt;
    }

    public void setDisbursedAt(String disbursedAt) {
        this.disbursedAt = disbursedAt;
    }
}
