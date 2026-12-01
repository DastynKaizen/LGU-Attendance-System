package com.lgu.attendancesystem;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "LGU_Attendance_Payment.db";
    private static final int DATABASE_VERSION = 17; // V17: Clean DB - Only HRMO Admin account retained

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // ==========================================
        // 1. LGU ATTENDANCE TABLES
        // ==========================================
        db.execSQL("CREATE TABLE BARANGAYS (barangay_id INTEGER PRIMARY KEY AUTOINCREMENT, barangay_name TEXT)");

        String[] barangays = {
                "Bagontaas", "Banlag", "Barobo", "Batangan", "Catumbalon", "Colonia", "Concepcion",
                "Dagat-Kidavao", "Guinoyuran", "Kahapunan", "Laligan", "Lilingayon",
                "Lourdes", "Lumbayao", "Lumbo", "Lurogan (Lurugan)", "Maapag",
                "Mabuhay", "Mailag", "Mount Nebo (Mt. Nebo)", "Nabago", "Pinatilan",
                "Poblacion (City Proper)", "San Carlos", "San Isidro", "Sinabuagan",
                "Sinayawan", "Sugod", "Tongantongan", "Tugaya", "Vintar"
        };

        db.beginTransaction();
        try {
            for (String bName : barangays) {
                db.execSQL("INSERT INTO BARANGAYS (barangay_name) VALUES ('" + bName + "')");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        db.execSQL("CREATE TABLE USERS (" +
                "user_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "full_name TEXT, " +
                "employee_type TEXT, " +
                "role_code TEXT, " +
                "barangay_id INTEGER, " +
                "age INTEGER, " +
                "address TEXT, " +
                "profile_photo_path TEXT, " +
                "username TEXT, " +
                "password_hash TEXT, " +
                "is_active INTEGER DEFAULT 1, " +
                "FOREIGN KEY(barangay_id) REFERENCES BARANGAYS(barangay_id))");

        db.execSQL("CREATE TABLE ATTENDANCE (" +
                "log_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER, " +
                "time_in TEXT, " +
                "time_out TEXT, " +
                "shift_type TEXT, " +
                "gps_location TEXT, " +
                "photo_path TEXT, " +
                "time_out_photo_path TEXT, " +
                "hrmo_approval TEXT, " +
                "approval_timestamp TEXT, " +
                "FOREIGN KEY(user_id) REFERENCES USERS(user_id))");

        db.execSQL("CREATE TABLE MEMOS (" +
                "memo_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT, " +
                "message TEXT, " +
                "target_barangay TEXT, " +
                "target_role TEXT, " +
                "event_datetime TEXT, " +
                "timestamp TEXT)");

        // Insert Default HRMO Admin ONLY
        db.execSQL("INSERT INTO USERS (full_name, employee_type, role_code, barangay_id, age, address, profile_photo_path, username, password_hash) VALUES ('HRMO Admin', 'LGU Employee', 'HRMO_ADMIN', 23, 40, 'Valencia City Hall', '', 'admin', '1234')");

        // ==========================================
        // 2. DTR & PAYROLL TABLES (Lvl 1 & Lvl 2 Verification)
        // ==========================================
        db.execSQL("CREATE TABLE DTR_RECORDS (" +
                "dtr_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER, " +
                "period_start TEXT, " +
                "period_end TEXT, " +
                "total_hours_rendered REAL, " +
                "status TEXT, " + // PENDING, ENDORSED, APPROVED
                "endorsed_by_coordinator_id INTEGER, " +
                "approved_by_hrmo_id INTEGER, " +
                "FOREIGN KEY(user_id) REFERENCES USERS(user_id))");

        db.execSQL("CREATE TABLE PAYROLL (" +
                "payroll_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "dtr_id INTEGER, " +
                "user_id INTEGER, " +
                "rate_per_day REAL, " +
                "days_worked REAL, " +
                "gross_amount REAL, " +
                "disbursement_status TEXT, " + // PENDING, RELEASED
                "disbursed_at TEXT, " +
                "FOREIGN KEY(dtr_id) REFERENCES DTR_RECORDS(dtr_id), " +
                "FOREIGN KEY(user_id) REFERENCES USERS(user_id))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS PAYROLL");
        db.execSQL("DROP TABLE IF EXISTS DTR_RECORDS");
        db.execSQL("DROP TABLE IF EXISTS AUDIT_LOGS");
        db.execSQL("DROP TABLE IF EXISTS PAYMENT_ALLOCATIONS");
        db.execSQL("DROP TABLE IF EXISTS PAYMENTS");
        db.execSQL("DROP TABLE IF EXISTS STUDENT_OBLIGATIONS");
        db.execSQL("DROP TABLE IF EXISTS PAYMENT_METHODS");
        db.execSQL("DROP TABLE IF EXISTS FEE_TYPES");
        db.execSQL("DROP TABLE IF EXISTS STUDENTS");
        db.execSQL("DROP TABLE IF EXISTS ATTENDANCE");
        db.execSQL("DROP TABLE IF EXISTS USERS");
        db.execSQL("DROP TABLE IF EXISTS BARANGAYS");
        db.execSQL("DROP TABLE IF EXISTS MEMOS");
        onCreate(db);
    }

    // ==========================================
    // USER & AUTHENTICATION METHODS
    // ==========================================
    public Cursor authenticateUser(String username, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT u.user_id, u.full_name, u.employee_type, u.role_code, u.barangay_id, b.barangay_name, u.age, u.address, u.profile_photo_path " +
                "FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "WHERE u.username = ? AND u.password_hash = ? AND u.is_active = 1", new String[]{username, password});
    }

    public Cursor getUserById(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT u.user_id, u.full_name, u.employee_type, u.role_code, u.barangay_id, b.barangay_name, u.age, u.address, u.profile_photo_path, u.username " +
                "FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "WHERE u.user_id = ?", new String[]{String.valueOf(userId)});
    }

    public Cursor getUserByUsername(String username) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT u.user_id, u.full_name, u.employee_type, u.role_code, u.barangay_id, b.barangay_name, u.age, u.address, u.profile_photo_path " +
                "FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "WHERE u.username = ?", new String[]{username});
    }

    public boolean insertUser(String fullName, String role, int barangayId, int age, String address, String profilePhotoPath, String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("full_name", fullName);
        values.put("employee_type", role.equals("COORDINATOR") ? "LGU Employee" : (role.equals("WATCHMAN") ? "Security Personnel" : "Community Field Worker"));
        values.put("role_code", role);
        values.put("barangay_id", barangayId);
        values.put("age", age);
        values.put("address", address);
        values.put("profile_photo_path", profilePhotoPath);
        values.put("username", username);
        values.put("password_hash", password);
        values.put("is_active", 1);
        return db.insert("USERS", null, values) != -1;
    }

    public boolean upsertUser(String fullName, String role, int barangayId, int age, String address, String profilePhotoPath, String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("full_name", fullName);
        values.put("employee_type", role.equals("COORDINATOR") ? "LGU Employee" : (role.equals("WATCHMAN") ? "Security Personnel" : "Community Field Worker"));
        values.put("role_code", role);
        values.put("barangay_id", barangayId);
        values.put("age", age);
        values.put("address", address);
        values.put("profile_photo_path", profilePhotoPath);
        values.put("username", username);
        values.put("password_hash", password);
        values.put("is_active", 1);

        Cursor cursor = db.rawQuery("SELECT user_id FROM USERS WHERE username = ?", new String[]{username});
        boolean success;
        if (cursor.moveToFirst()) {
            success = db.update("USERS", values, "username = ?", new String[]{username}) > 0;
        } else {
            success = db.insert("USERS", null, values) != -1;
        }
        cursor.close();
        return success;
    }

    public Cursor getWorkersForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT user_id, full_name, role_code, employee_type, age, address, profile_photo_path FROM USERS WHERE barangay_id = ? ORDER BY full_name ASC", new String[]{String.valueOf(barangayId)});
    }

    public String getBarangayNameById(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT barangay_name FROM BARANGAYS WHERE barangay_id = ?", new String[]{String.valueOf(barangayId)});
        String name = "";
        if (cursor.moveToFirst()) {
            name = cursor.getString(0);
        }
        cursor.close();
        return name;
    }

    public long getBarangayIdByName(String barangayName) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT barangay_id FROM BARANGAYS WHERE barangay_name = ?", new String[]{barangayName});
        long id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getLong(0);
        }
        cursor.close();
        return id;
    }

    // ==========================================
    // ATTENDANCE METHODS
    // ==========================================
    public long insertAttendance(long userId, String timeIn, String timeOut, String shiftType, String gpsLocation, String photoPath, String hrmoApproval) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("time_in", timeIn);
        values.put("time_out", timeOut);
        values.put("shift_type", shiftType);
        values.put("gps_location", gpsLocation);
        values.put("photo_path", photoPath);
        values.put("hrmo_approval", hrmoApproval != null ? hrmoApproval : "PENDING");
        values.put("approval_timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.insert("ATTENDANCE", null, values);
    }

    public boolean updateAttendanceTimeOut(long logId, String timeOut, String timeOutPhotoPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("time_out", timeOut);
        values.put("time_out_photo_path", timeOutPhotoPath);
        values.put("hrmo_approval", "Pending Coordinator");
        return db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public boolean updateAttendanceApproval(long logId, String approvalStatus) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("hrmo_approval", approvalStatus);
        values.put("approval_timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public boolean deleteAttendanceLog(long logId) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete("ATTENDANCE", "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public boolean resubmitAttendanceLog(long logId, String newPhotoPath, String newTimestamp) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("photo_path", newPhotoPath);
        values.put("time_in", newTimestamp);
        values.put("hrmo_approval", "Pending Coordinator");
        values.put("approval_timestamp", newTimestamp);
        return db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public Cursor getAttendanceForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT log_id, user_id, time_in, time_out, shift_type, gps_location, photo_path, time_out_photo_path, hrmo_approval, approval_timestamp " +
                "FROM ATTENDANCE WHERE user_id = ? ORDER BY log_id DESC", new String[]{String.valueOf(userId)});
    }

    public Cursor getAttendanceForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT a.log_id, a.user_id, u.full_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp " +
                "FROM ATTENDANCE a INNER JOIN USERS u ON a.user_id = u.user_id " +
                "WHERE u.barangay_id = ? ORDER BY a.log_id DESC", new String[]{String.valueOf(barangayId)});
    }

    public Cursor getAllAttendance() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT a.log_id, a.user_id, u.full_name, b.barangay_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp " +
                "FROM ATTENDANCE a INNER JOIN USERS u ON a.user_id = u.user_id LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "ORDER BY a.log_id DESC", null);
    }

    // ==========================================
    // MEMO METHODS
    // ==========================================
    public long insertMemo(String title, String message, String targetBarangay, String targetRole, String eventDatetime) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("message", message);
        values.put("target_barangay", targetBarangay);
        values.put("target_role", targetRole);
        values.put("event_datetime", eventDatetime);
        values.put("timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.insert("MEMOS", null, values);
    }

    public Cursor getMemosForUser(String barangayName, String roleCode) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT memo_id, title, message, target_barangay, target_role, event_datetime, timestamp FROM MEMOS " +
                "WHERE (target_barangay = 'ALL' OR target_barangay = ?) " +
                "AND (target_role = 'ALL' OR target_role = ?) ORDER BY memo_id DESC", new String[]{barangayName, roleCode});
    }

    public Cursor getAllMemos() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT memo_id, title, message, target_barangay, target_role, event_datetime, timestamp FROM MEMOS ORDER BY memo_id DESC", null);
    }

    // ==========================================
    // DTR & PAYROLL METHODS
    // ==========================================
    public long insertDtrRecord(long userId, String periodStart, String periodEnd, double totalHours, String status) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("period_start", periodStart);
        values.put("period_end", periodEnd);
        values.put("total_hours_rendered", totalHours);
        values.put("status", status != null ? status : "PENDING");
        return db.insert("DTR_RECORDS", null, values);
    }

    public Cursor getDtrForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT dtr_id, user_id, period_start, period_end, total_hours_rendered, status FROM DTR_RECORDS WHERE user_id = ? ORDER BY dtr_id DESC", new String[]{String.valueOf(userId)});
    }

    public Cursor getPayrollForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT p.payroll_id, p.dtr_id, p.user_id, p.rate_per_day, p.days_worked, p.gross_amount, p.disbursement_status, p.disbursed_at, d.period_start, d.period_end " +
                "FROM PAYROLL p INNER JOIN DTR_RECORDS d ON p.dtr_id = d.dtr_id WHERE p.user_id = ? ORDER BY p.payroll_id DESC", new String[]{String.valueOf(userId)});
    }

    public Cursor getPendingDtrsForCoordinator(long coordinatorBarangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT d.dtr_id, d.user_id, u.full_name, d.period_start, d.period_end, d.total_hours_rendered, d.status " +
                "FROM DTR_RECORDS d " +
                "INNER JOIN USERS u ON d.user_id = u.user_id " +
                "WHERE d.status = 'PENDING' AND u.barangay_id = ?";
        return db.rawQuery(query, new String[]{String.valueOf(coordinatorBarangayId)});
    }

    public boolean endorseDtr(long dtrId, long coordinatorId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("status", "ENDORSED");
        values.put("endorsed_by_coordinator_id", coordinatorId);
        return db.update("DTR_RECORDS", values, "dtr_id = ?", new String[]{String.valueOf(dtrId)}) > 0;
    }

    public long getUserBarangayId(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT barangay_id FROM USERS WHERE user_id = ?", new String[]{String.valueOf(userId)});
        long barangayId = -1;
        if (cursor.moveToFirst()) {
            barangayId = cursor.getLong(0);
        }
        cursor.close();
        return barangayId;
    }

    public Cursor getEndorsedDtrsForHrmo() {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT d.dtr_id, d.user_id, u.full_name, d.period_start, d.period_end, d.total_hours_rendered, d.status " +
                "FROM DTR_RECORDS d INNER JOIN USERS u ON d.user_id = u.user_id " +
                "WHERE d.status = 'ENDORSED'";
        return db.rawQuery(query, null);
    }

    public boolean approveDtrAndGeneratePayroll(long dtrId, long userId, double totalHours, double ratePerHour) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues dtrValues = new ContentValues();
            dtrValues.put("status", "APPROVED");
            db.update("DTR_RECORDS", dtrValues, "dtr_id = ?", new String[]{String.valueOf(dtrId)});

            double daysWorked = totalHours / 8.0;
            double grossAmount = daysWorked * ratePerHour;

            ContentValues payrollValues = new ContentValues();
            payrollValues.put("dtr_id", dtrId);
            payrollValues.put("user_id", userId);
            payrollValues.put("rate_per_day", ratePerHour);
            payrollValues.put("days_worked", daysWorked);
            payrollValues.put("gross_amount", grossAmount);
            payrollValues.put("disbursement_status", "RELEASED");
            payrollValues.put("disbursed_at", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));

            db.insert("PAYROLL", null, payrollValues);
            db.setTransactionSuccessful();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            db.endTransaction();
        }
    }

    // ==========================================
    // PASSWORD RESET
    // ==========================================
    public boolean updatePassword(String username, String newPassword) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("password_hash", newPassword);

        int rowsAffected = db.update("USERS", values, "username = ?", new String[]{username});
        return rowsAffected > 0;
    }
}
