package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;
import com.lgu.attendancesystem.GpsLocationHelper;

public class Attendance {
    @SerializedName("log_id")
    private Integer logId = null;

    @SerializedName("user_id")
    private String userId;

    @SerializedName("employee_name")
    private String employeeName;

    @SerializedName("role")
    private String role;

    @SerializedName("barangay")
    private String barangay;

    @SerializedName("timestamp")
    private String timestamp;

    @SerializedName("time_out")
    private String timeOut;

    @SerializedName("gps_location")
    private String location;

    @SerializedName("photo_path")
    private String photoUrl;

    @SerializedName("time_out_photo_path")
    private String timeOutPhotoUrl;

    @SerializedName("shift_type")
    private String type;

    @SerializedName("status")
    private String status;

    public Attendance() {
    }

    public Attendance(Integer logId, String userId, String employeeName, String role, String barangay, String timestamp, String location, String photoUrl, String type, String status) {
        this.logId = logId;
        this.userId = userId;
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timestamp = timestamp;
        this.location = GpsLocationHelper.cleanLocationString(location);
        this.photoUrl = photoUrl;
        this.type = type;
        this.status = status;
    }

    public Attendance(Integer logId, String userId, String employeeName, String role, String barangay, String timestamp, String timeOut, String location, String photoUrl, String timeOutPhotoUrl, String type, String status) {
        this.logId = logId;
        this.userId = userId;
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timestamp = timestamp;
        this.timeOut = timeOut;
        this.location = GpsLocationHelper.cleanLocationString(location);
        this.photoUrl = photoUrl;
        this.timeOutPhotoUrl = timeOutPhotoUrl;
        this.type = type;
        this.status = status;
    }

    public int getLogId() { return logId != null ? logId : 0; }
    public void setLogId(Integer logId) { this.logId = logId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getBarangay() { return barangay; }
    public void setBarangay(String barangay) { this.barangay = barangay; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
    public String getTimeOut() { return timeOut; }
    public void setTimeOut(String timeOut) { this.timeOut = timeOut; }
    public String getLocation() { return GpsLocationHelper.cleanLocationString(location); }
    public void setLocation(String location) { this.location = GpsLocationHelper.cleanLocationString(location); }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public String getTimeOutPhotoUrl() { return timeOutPhotoUrl; }
    public void setTimeOutPhotoUrl(String timeOutPhotoUrl) { this.timeOutPhotoUrl = timeOutPhotoUrl; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
