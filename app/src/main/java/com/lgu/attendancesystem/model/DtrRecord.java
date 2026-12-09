package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class DtrRecord {
    @SerializedName("dtr_id")
    private Long dtrId;

    @SerializedName("user_id")
    private Long userId;

    @SerializedName("period_start")
    private String periodStart;

    @SerializedName("period_end")
    private String periodEnd;

    @SerializedName("total_hours_rendered")
    private Double totalHoursRendered;

    @SerializedName("status")
    private String status;

    @SerializedName("endorsed_by_coordinator_id")
    private Long endorsedByCoordinatorId;

    @SerializedName("approved_by_hrmo_id")
    private Long approvedByHrmoId;

    public DtrRecord() {
    }

    public DtrRecord(Long dtrId, Long userId, String periodStart, String periodEnd, Double totalHoursRendered, String status, Long endorsedByCoordinatorId, Long approvedByHrmoId) {
        this.dtrId = dtrId;
        this.userId = userId;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.totalHoursRendered = totalHoursRendered;
        this.status = status != null ? status : "PENDING";
        this.endorsedByCoordinatorId = endorsedByCoordinatorId;
        this.approvedByHrmoId = approvedByHrmoId;
    }

    public DtrRecord(int dtrId, int userId, String periodStart, String periodEnd, double totalHoursRendered, String status, int endorsedByCoordinatorId, int approvedByHrmoId) {
        this.dtrId = (long) dtrId;
        this.userId = (long) userId;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.totalHoursRendered = totalHoursRendered;
        this.status = status != null ? status : "PENDING";
        this.endorsedByCoordinatorId = endorsedByCoordinatorId > 0 ? (long) endorsedByCoordinatorId : null;
        this.approvedByHrmoId = approvedByHrmoId > 0 ? (long) approvedByHrmoId : null;
    }

    public long getId() { return dtrId != null ? dtrId : 0; }
    public Long getDtrId() { return dtrId; }
    public void setDtrId(Long dtrId) { this.dtrId = dtrId; }
    public void setId(long id) { this.dtrId = id; }

    public long getWorkerId() { return userId != null ? userId : 0; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setWorkerId(long workerId) { this.userId = workerId; }

    public String getPeriodStart() { return periodStart; }
    public void setPeriodStart(String periodStart) { this.periodStart = periodStart; }

    public String getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(String periodEnd) { this.periodEnd = periodEnd; }

    public double getTotalHours() { return totalHoursRendered != null ? totalHoursRendered : 0.0; }
    public double getTotalHoursRendered() { return getTotalHours(); }
    public Double getTotalHoursRenderedObject() { return totalHoursRendered; }
    public void setTotalHours(double totalHours) { this.totalHoursRendered = totalHours; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getIsApprovedByCoordinator() { return (endorsedByCoordinatorId != null && endorsedByCoordinatorId > 0) ? 1 : 0; }
    public Long getEndorsedByCoordinatorId() { return endorsedByCoordinatorId; }
    public void setEndorsedByCoordinatorId(Long endorsedByCoordinatorId) { this.endorsedByCoordinatorId = endorsedByCoordinatorId; }
    public void setIsApprovedByCoordinator(int isApprovedByCoordinator) { }

    public int getIsApprovedByHRMO() { return (approvedByHrmoId != null && approvedByHrmoId > 0) ? 1 : 0; }
    public Long getApprovedByHrmoId() { return approvedByHrmoId; }
    public void setApprovedByHrmoId(Long approvedByHrmoId) { this.approvedByHrmoId = approvedByHrmoId; }
    public void setIsApprovedByHRMO(int isApprovedByHRMO) { }
}
