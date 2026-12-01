package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class User {
    @SerializedName("user_id")
    private long userId;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("employee_type")
    private String employeeType;

    @SerializedName("role_code")
    private String roleCode;

    @SerializedName("barangay_id")
    private long barangayId;

    @SerializedName("age")
    private int age;

    @SerializedName("address")
    private String address;

    @SerializedName("profile_photo_path")
    private String profilePhotoPath;

    @SerializedName("username")
    private String username;

    @SerializedName("password_hash")
    private String passwordHash;

    @SerializedName("is_active")
    private int isActive = 1;

    public User() {
    }

    public User(long userId, String fullName, String employeeType, String roleCode,
                long barangayId, int age, String address, String profilePhotoPath,
                String username, String passwordHash) {
        this.userId = userId;
        this.fullName = fullName;
        this.employeeType = employeeType;
        this.roleCode = roleCode;
        this.barangayId = barangayId;
        this.age = age;
        this.address = address;
        this.profilePhotoPath = profilePhotoPath;
        this.username = username;
        this.passwordHash = passwordHash;
        this.isActive = 1;
    }

    public User(String fullName, String employeeType, String roleCode,
                long barangayId, int age, String address, String profilePhotoPath,
                String username, String passwordHash) {
        this.fullName = fullName;
        this.employeeType = employeeType;
        this.roleCode = roleCode;
        this.barangayId = barangayId;
        this.age = age;
        this.address = address;
        this.profilePhotoPath = profilePhotoPath;
        this.username = username;
        this.passwordHash = passwordHash;
        this.isActive = 1;
    }

    public boolean canApproveLogs() {
        return "HRMO_ADMIN".equals(roleCode);
    }

    public boolean canEndorseLogs() {
        return "COORDINATOR".equals(roleCode);
    }

    public long getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public String getEmployeeType() { return employeeType; }
    public String getRoleCode() { return roleCode; }
    public long getBarangayId() { return barangayId; }
    public int getAge() { return age; }
    public String getAddress() { return address; }
    public String getProfilePhotoPath() { return profilePhotoPath; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
}
