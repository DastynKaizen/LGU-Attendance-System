package com.lgu.attendancesystem.model;

public class NotificationItem {
    private String id;
    private String title;
    private String message;
    private String timestamp;
    private String category; // "PAYSLIP", "SHIFT", "MEMO", "SYSTEM"
    private boolean isRead;

    public NotificationItem() {}

    public NotificationItem(String id, String title, String message, String timestamp, String category, boolean isRead) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.timestamp = timestamp;
        this.category = category;
        this.isRead = isRead;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
}
