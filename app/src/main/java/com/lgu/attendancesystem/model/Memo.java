package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class Memo {
    private int memoId;
    private String title;
    private String message;
    private String targetBarangay;
    private String targetRole;
    private String eventDate;
    private String timestamp;

    @SerializedName("attachment_path")
    private String attachmentPath;

    @SerializedName("attachment_name")
    private String attachmentName;

    public Memo() {
    }

    public Memo(int memoId, String title, String message, String targetBarangay, String targetRole, String eventDate, String timestamp) {
        this(memoId, title, message, targetBarangay, targetRole, eventDate, timestamp, null, null);
    }

    public Memo(int memoId, String title, String message, String targetBarangay, String targetRole, String eventDate, String timestamp, String attachmentPath, String attachmentName) {
        this.memoId = memoId;
        this.title = title;
        this.message = message;
        this.targetBarangay = targetBarangay;
        this.targetRole = targetRole;
        this.eventDate = eventDate;
        this.timestamp = timestamp;
        this.attachmentPath = attachmentPath;
        this.attachmentName = attachmentName;
    }

    public int getMemoId() {
        return memoId;
    }

    public void setMemoId(int memoId) {
        this.memoId = memoId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTargetBarangay() {
        return targetBarangay;
    }

    public void setTargetBarangay(String targetBarangay) {
        this.targetBarangay = targetBarangay;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public String getEventDate() {
        return eventDate;
    }

    public void setEventDate(String eventDate) {
        this.eventDate = eventDate;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getAttachmentPath() {
        return attachmentPath;
    }

    public void setAttachmentPath(String attachmentPath) {
        this.attachmentPath = attachmentPath;
    }

    public String getAttachmentName() {
        return attachmentName;
    }

    public void setAttachmentName(String attachmentName) {
        this.attachmentName = attachmentName;
    }
}
