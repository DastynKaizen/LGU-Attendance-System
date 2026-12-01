package com.lgu.attendancesystem.model;

public class User {
    private long userId;
    private String fullName;
    private String employeeType;
    private String roleCode;
    private long barangayId;
    private int age;
    private String address;
    private String profilePhotoPath;
    private String username;
    private String passwordHash;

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