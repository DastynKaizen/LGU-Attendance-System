package com.lgu.attendancesystem.model;

public class Barangay {
    private int barangayId;
    private String barangayName;

    public Barangay() {
    }

    public Barangay(int barangayId, String barangayName) {
        this.barangayId = barangayId;
        this.barangayName = barangayName;
    }

    public int getBarangayId() {
        return barangayId;
    }

    public void setBarangayId(int barangayId) {
        this.barangayId = barangayId;
    }

    public String getBarangayName() {
        return barangayName;
    }

    public void setBarangayName(String barangayName) {
        this.barangayName = barangayName;
    }
}
