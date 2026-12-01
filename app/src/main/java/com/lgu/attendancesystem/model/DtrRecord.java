package com.lgu.attendancesystem.model;

public class DtrRecord {
    private long id;
    private long workerId;
    private String periodStart;
    private String periodEnd;
    private double totalHours;
    private String status;
    private int isApprovedByCoordinator;
    private int isApprovedByHRMO;

    public DtrRecord() {
    }

    public DtrRecord(long id, long workerId, String periodStart, String periodEnd, double totalHours, String status, int isApprovedByCoordinator, int isApprovedByHRMO) {
        this.id = id;
        this.workerId = workerId;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.totalHours = totalHours;
        this.status = status;
        this.isApprovedByCoordinator = isApprovedByCoordinator;
        this.isApprovedByHRMO = isApprovedByHRMO;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getWorkerId() {
        return workerId;
    }

    public void setWorkerId(long workerId) {
        this.workerId = workerId;
    }

    public String getPeriodStart() {
        return periodStart;
    }

    public void setPeriodStart(String periodStart) {
        this.periodStart = periodStart;
    }

    public String getPeriodEnd() {
        return periodEnd;
    }

    public void setPeriodEnd(String periodEnd) {
        this.periodEnd = periodEnd;
    }

    public double getTotalHours() {
        return totalHours;
    }

    public double getTotalHoursRendered() {
        return totalHours;
    }

    public void setTotalHours(double totalHours) {
        this.totalHours = totalHours;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getIsApprovedByCoordinator() {
        return isApprovedByCoordinator;
    }

    public void setIsApprovedByCoordinator(int isApprovedByCoordinator) {
        this.isApprovedByCoordinator = isApprovedByCoordinator;
    }

    public int getIsApprovedByHRMO() {
        return isApprovedByHRMO;
    }

    public void setIsApprovedByHRMO(int isApprovedByHRMO) {
        this.isApprovedByHRMO = isApprovedByHRMO;
    }
}
