package com.lgu.attendancesystem.model;

import com.google.gson.annotations.SerializedName;

public class User {
    @SerializedName("user_id")
    private Long userId = null;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("employee_type")
    private String employeeType;

    @SerializedName("role_code")
    private String roleCode;

    @SerializedName("barangay_id")
    private long barangayId;

    @SerializedName("birthday")
    private String birthday;

    @SerializedName("age")
    private int age;

    @SerializedName("contact_number")
    private String contactNumber;

    @SerializedName("address")
    private String address;

    @SerializedName("civil_status")
    private String civilStatus;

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

    public User(Long userId, String fullName, String employeeType, String roleCode,
                long barangayId, String birthday, int age, String contactNumber,
                String address, String civilStatus, String profilePhotoPath,
                String username, String passwordHash) {
        this.userId = userId;
        this.fullName = fullName;
        this.employeeType = employeeType;
        this.roleCode = roleCode;
        this.barangayId = barangayId;
        this.birthday = birthday;
        this.age = age;
        this.contactNumber = contactNumber;
        this.address = address;
        this.civilStatus = civilStatus;
        this.profilePhotoPath = profilePhotoPath;
        this.username = username;
        this.passwordHash = passwordHash;
        this.isActive = 1;
    }

    public User(String fullName, String employeeType, String roleCode,
                long barangayId, String birthday, int age, String contactNumber,
                String address, String civilStatus, String profilePhotoPath,
                String username, String passwordHash) {
        this.userId = null;
        this.fullName = fullName;
        this.employeeType = employeeType;
        this.roleCode = roleCode;
        this.barangayId = barangayId;
        this.birthday = birthday;
        this.age = age;
        this.contactNumber = contactNumber;
        this.address = address;
        this.civilStatus = civilStatus;
        this.profilePhotoPath = profilePhotoPath;
        this.username = username;
        this.passwordHash = passwordHash;
        this.isActive = 1;
    }

    public User(Long userId, String fullName, String employeeType, String roleCode,
                long barangayId, int age, String address, String profilePhotoPath,
                String username, String passwordHash) {
        this(userId, fullName, employeeType, roleCode, barangayId, "N/A", age, "N/A", address, "Single", profilePhotoPath, username, passwordHash);
    }

    public User(String fullName, String employeeType, String roleCode,
                long barangayId, int age, String address, String profilePhotoPath,
                String username, String passwordHash) {
        this(fullName, employeeType, roleCode, barangayId, "N/A", age, "N/A", address, "Single", profilePhotoPath, username, passwordHash);
    }

    public boolean canApproveLogs() {
        return "HRMO_ADMIN".equals(roleCode);
    }

    public boolean canEndorseLogs() {
        return "COORDINATOR".equals(roleCode);
    }

    public long getUserId() { return userId != null ? userId : -1; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmployeeType() { return employeeType; }
    public void setEmployeeType(String employeeType) { this.employeeType = employeeType; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public long getBarangayId() { return barangayId; }
    public void setBarangayId(long barangayId) { this.barangayId = barangayId; }
    public String getBirthday() {
        if (birthday == null || birthday.isEmpty() || "N/A".equalsIgnoreCase(birthday)) {
            return "";
        }
        return com.lgu.attendancesystem.DatabaseHelper.normalizeBirthday(birthday);
    }
    public void setBirthday(String birthday) { this.birthday = birthday; }
    public int getAge() {
        int computed = com.lgu.attendancesystem.DatabaseHelper.calculateAge(birthday);
        return computed > 0 ? computed : age;
    }
    public void setAge(int age) { this.age = age; }
    public String getContactNumber() { return contactNumber != null ? contactNumber : ""; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }
    public String getAddress() { return address != null ? address : ""; }
    public void setAddress(String address) { this.address = address; }
    public String getCivilStatus() { return civilStatus != null ? civilStatus : ""; }
    public void setCivilStatus(String civilStatus) { this.civilStatus = civilStatus; }
    public String getProfilePhotoPath() { return profilePhotoPath; }
    public void setProfilePhotoPath(String profilePhotoPath) { this.profilePhotoPath = profilePhotoPath; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public int getIsActive() { return isActive; }
    public void setIsActive(int isActive) { this.isActive = isActive; }
}
