package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;
import com.lgu.attendancesystem.GpsLocationHelper;

public class Attendance {
    @SerializedName(value = "log_id", alternate = {"id", "logId"})
    private Long logId = null;

    @SerializedName(value = "user_id", alternate = {"userId"})
    private Long userId;

    @SerializedName(value = "time_in", alternate = {"timestamp", "timeIn", "created_at"})
    private String timeIn;

    @SerializedName(value = "time_out", alternate = {"timeOut"})
    private String timeOut;

    @SerializedName(value = "shift_type", alternate = {"type", "shiftType"})
    private String shiftType;

    @SerializedName(value = "gps_location", alternate = {"location", "gpsLocation"})
    private String gpsLocation;

    @SerializedName(value = "photo_path", alternate = {"photo_url", "photoPath", "photoUrl"})
    private String photoPath;

    @SerializedName(value = "time_out_photo_path", alternate = {"time_out_photo_url", "timeOutPhotoPath", "timeOutPhotoUrl"})
    private String timeOutPhotoPath;

    @SerializedName(value = "hrmo_approval", alternate = {"status", "hrmoApproval"})
    private String hrmoApproval;

    @SerializedName(value = "approval_timestamp", alternate = {"approvalTimestamp"})
    private String approvalTimestamp;

    // Transient UI helper fields (NOT serialized to Supabase JSON payload)
    private transient String employeeName;
    private transient String role;
    private transient String barangay;

    public Attendance() {
    }

    public Attendance(Long logId, Long userId, String timeIn, String timeOut, String shiftType, String gpsLocation, String photoPath, String timeOutPhotoPath, String hrmoApproval, String approvalTimestamp) {
        this.logId = logId;
        this.userId = userId;
        this.timeIn = timeIn;
        this.timeOut = timeOut;
        this.shiftType = shiftType;
        this.gpsLocation = GpsLocationHelper.cleanLocationString(gpsLocation);
        this.photoPath = photoPath;
        this.timeOutPhotoPath = timeOutPhotoPath;
        this.hrmoApproval = hrmoApproval != null ? hrmoApproval : "Pending Coordinator";
        this.approvalTimestamp = approvalTimestamp;
    }

    // Constructor with UI convenience fields
    public Attendance(Long logId, Long userId, String employeeName, String role, String barangay, String timeIn, String timeOut, String gpsLocation, String photoPath, String timeOutPhotoPath, String shiftType, String hrmoApproval) {
        this.logId = logId;
        this.userId = userId;
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timeIn = timeIn;
        this.timeOut = timeOut;
        this.gpsLocation = GpsLocationHelper.cleanLocationString(gpsLocation);
        this.photoPath = photoPath;
        this.timeOutPhotoPath = timeOutPhotoPath;
        this.shiftType = shiftType;
        this.hrmoApproval = hrmoApproval != null ? hrmoApproval : "Pending Coordinator";
    }

    // Constructor overload for backward compatibility with existing callers using Integer logId and String userId
    public Attendance(Integer logId, String userIdStr, String employeeName, String role, String barangay, String timestamp, String location, String photoUrl, String type, String status) {
        this.logId = logId != null ? logId.longValue() : null;
        try { this.userId = Long.parseLong(userIdStr); } catch (Exception e) { this.userId = null; }
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timeIn = timestamp;
        this.gpsLocation = GpsLocationHelper.cleanLocationString(location);
        this.photoPath = photoUrl;
        this.shiftType = type;
        this.hrmoApproval = status != null ? status : "Pending Coordinator";
    }

    public Attendance(Integer logId, String userIdStr, String employeeName, String role, String barangay, String timestamp, String timeOut, String location, String photoUrl, String timeOutPhotoUrl, String type, String status) {
        this.logId = logId != null ? logId.longValue() : null;
        try { this.userId = Long.parseLong(userIdStr); } catch (Exception e) { this.userId = null; }
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timeIn = timestamp;
        this.timeOut = timeOut;
        this.gpsLocation = GpsLocationHelper.cleanLocationString(location);
        this.photoPath = photoUrl;
        this.timeOutPhotoPath = timeOutPhotoUrl;
        this.shiftType = type;
        this.hrmoApproval = status != null ? status : "Pending Coordinator";
    }

    public int getLogId() { return logId != null ? logId.intValue() : 0; }
    public Long getLogIdLong() { return logId; }
    public void setLogId(Long logId) { this.logId = logId; }
    public void setLogId(Integer logId) { this.logId = logId != null ? logId.longValue() : null; }

    public String getUserId() { return userId != null ? String.valueOf(userId) : ""; }
    public Long getUserIdLong() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setUserId(String userIdStr) {
        try { this.userId = Long.parseLong(userIdStr); } catch (Exception e) { this.userId = null; }
    }

    public String getTimeIn() { return timeIn; }
    public void setTimeIn(String timeIn) { this.timeIn = timeIn; }

    public String getTimestamp() { return timeIn; }
    public void setTimestamp(String timestamp) { this.timeIn = timestamp; }

    public String getTimeOut() { return timeOut; }
    public void setTimeOut(String timeOut) { this.timeOut = timeOut; }

    public String getShiftType() { return shiftType; }
    public void setShiftType(String shiftType) { this.shiftType = shiftType; }

    public String getType() { return shiftType; }
    public void setType(String type) { this.shiftType = type; }

    public String getGpsLocation() { return GpsLocationHelper.cleanLocationString(gpsLocation); }
    public void setGpsLocation(String gpsLocation) { this.gpsLocation = GpsLocationHelper.cleanLocationString(gpsLocation); }

    public String getLocation() { return getGpsLocation(); }
    public void setLocation(String location) { setGpsLocation(location); }

    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }

    public String getPhotoUrl() { return photoPath; }
    public void setPhotoUrl(String photoUrl) { this.photoPath = photoUrl; }

    public String getTimeOutPhotoPath() { return timeOutPhotoPath; }
    public void setTimeOutPhotoPath(String timeOutPhotoPath) { this.timeOutPhotoPath = timeOutPhotoPath; }

    public String getTimeOutPhotoUrl() { return timeOutPhotoPath; }
    public void setTimeOutPhotoUrl(String timeOutPhotoUrl) { this.timeOutPhotoPath = timeOutPhotoUrl; }

    public String getHrmoApproval() { return hrmoApproval; }
    public void setHrmoApproval(String hrmoApproval) { this.hrmoApproval = hrmoApproval; }

    public String getStatus() { return hrmoApproval; }
    public void setStatus(String status) { this.hrmoApproval = status; }

    public String getApprovalTimestamp() { return approvalTimestamp; }
    public void setApprovalTimestamp(String approvalTimestamp) { this.approvalTimestamp = approvalTimestamp; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getBarangay() { return barangay; }
    public void setBarangay(String barangay) { this.barangay = barangay; }
}
