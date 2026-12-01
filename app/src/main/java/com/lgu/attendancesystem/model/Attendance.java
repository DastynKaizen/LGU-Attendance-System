package com.lgu.attendancesystem.model;

public class Attendance {
    private int logId;
    private String userId;
    private String employeeName;
    private String role;
    private String barangay;
    private String timestamp;
    private String location;
    private String photoUrl;
    private String type;
    private String status;

    public Attendance() {
    }

    public Attendance(int logId, String userId, String employeeName, String role, String barangay, String timestamp, String location, String photoUrl, String type, String status) {
        this.logId = logId;
        this.userId = userId;
        this.employeeName = employeeName;
        this.role = role;
        this.barangay = barangay;
        this.timestamp = timestamp;
        this.location = location;
        this.photoUrl = photoUrl;
        this.type = type;
        this.status = status;
    }

    public int getLogId() {
        return logId;
    }

    public void setLogId(int logId) {
        this.logId = logId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getBarangay() {
        return barangay;
    }

    public void setBarangay(String barangay) {
        this.barangay = barangay;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
