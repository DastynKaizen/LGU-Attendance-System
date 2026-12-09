package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class Memo {
    @SerializedName("memo_id")
    private Long memoId;

    @SerializedName("title")
    private String title;

    @SerializedName("message")
    private String message;

    @SerializedName("target_barangay")
    private String targetBarangay;

    @SerializedName("target_role")
    private String targetRole;

    @SerializedName("event_datetime")
    private String eventDatetime;

    @SerializedName("timestamp")
    private String timestamp;

    @SerializedName("attachment_path")
    private String attachmentPath;

    @SerializedName("attachment_name")
    private String attachmentName;

    public Memo() {
    }

    public Memo(Long memoId, String title, String message, String targetBarangay, String targetRole, String eventDatetime, String timestamp, String attachmentPath, String attachmentName) {
        this.memoId = memoId;
        this.title = title;
        this.message = message;
        this.targetBarangay = targetBarangay;
        this.targetRole = targetRole;
        this.eventDatetime = eventDatetime;
        this.timestamp = timestamp;
        this.attachmentPath = attachmentPath;
        this.attachmentName = attachmentName;
    }

    public Memo(int memoId, String title, String message, String targetBarangay, String targetRole, String eventDate, String timestamp, String attachmentPath, String attachmentName) {
        this.memoId = memoId > 0 ? (long) memoId : null;
        this.title = title;
        this.message = message;
        this.targetBarangay = targetBarangay;
        this.targetRole = targetRole;
        this.eventDatetime = eventDate;
        this.timestamp = timestamp;
        this.attachmentPath = attachmentPath;
        this.attachmentName = attachmentName;
    }

    public Memo(int memoId, String title, String message, String targetBarangay, String targetRole, String eventDate, String timestamp) {
        this(memoId, title, message, targetBarangay, targetRole, eventDate, timestamp, null, null);
    }

    public int getMemoId() { return memoId != null ? memoId.intValue() : 0; }
    public Long getMemoIdLong() { return memoId; }
    public void setMemoId(Long memoId) { this.memoId = memoId; }
    public void setMemoId(int memoId) { this.memoId = (long) memoId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getTargetBarangay() { return targetBarangay; }
    public void setTargetBarangay(String targetBarangay) { this.targetBarangay = targetBarangay; }

    public String getTargetRole() { return targetRole; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }

    public String getEventDate() { return eventDatetime; }
    public String getEventDatetime() { return eventDatetime; }
    public void setEventDate(String eventDate) { this.eventDatetime = eventDate; }
    public void setEventDatetime(String eventDatetime) { this.eventDatetime = eventDatetime; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getAttachmentPath() { return attachmentPath; }
    public void setAttachmentPath(String attachmentPath) { this.attachmentPath = attachmentPath; }

    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String attachmentName) { this.attachmentName = attachmentName; }
}
