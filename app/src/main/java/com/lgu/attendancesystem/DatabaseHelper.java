package com.lgu.attendancesystem;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "LGU_Attendance_Payment.db";
    private static final int DATABASE_VERSION = 20; // V20: Added memo document attachment columns

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
            try {
                SQLiteDatabase db = instance.getWritableDatabase();
                instance.seedInitialDemoData(db);
            } catch (Exception e) {
                e.printStackTrace();
            }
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
                "birthday TEXT, " +
                "age INTEGER, " +
                "contact_number TEXT, " +
                "address TEXT, " +
                "civil_status TEXT, " +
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
                "timestamp TEXT, " +
                "attachment_path TEXT, " +
                "attachment_name TEXT)");

        // Insert Default HRMO Admin ONLY
        db.execSQL("INSERT INTO USERS (full_name, employee_type, role_code, barangay_id, birthday, age, contact_number, address, civil_status, profile_photo_path, username, password_hash) VALUES ('HRMO Admin', 'LGU Employee', 'HRMO_ADMIN', 23, '1984-05-15', 40, '09171234567', 'Valencia City Hall', 'Married', '', 'admin', '1234')");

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
        if (oldVersion < 19) {
            try { db.execSQL("ALTER TABLE USERS ADD COLUMN birthday TEXT"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE USERS ADD COLUMN contact_number TEXT"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE USERS ADD COLUMN civil_status TEXT"); } catch (Exception ignored) {}
        }
        if (oldVersion < 20) {
            try { db.execSQL("ALTER TABLE MEMOS ADD COLUMN attachment_path TEXT"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE MEMOS ADD COLUMN attachment_name TEXT"); } catch (Exception ignored) {}
        }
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
        return db.rawQuery("SELECT u.user_id, u.full_name, u.employee_type, u.role_code, u.barangay_id, b.barangay_name, u.birthday, u.age, u.contact_number, u.address, u.civil_status, u.profile_photo_path " +
                "FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "WHERE u.username = ? AND u.password_hash = ? AND u.is_active = 1", new String[]{username, password});
    }

    public boolean insertUser(String fullName, String role, int barangayId, String birthday, int age, String contactNumber, String address, String civilStatus, String profilePhotoPath, String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("full_name", fullName);
        values.put("employee_type", "COORDINATOR".equals(role) ? "LGU Employee" : ("WATCHMAN".equals(role) ? "Security Personnel" : "Community Field Worker"));
        values.put("role_code", role);
        values.put("barangay_id", barangayId);
        values.put("birthday", birthday != null ? birthday : "N/A");
        values.put("age", age);
        values.put("contact_number", contactNumber != null ? contactNumber : "N/A");
        values.put("address", address);
        values.put("civil_status", civilStatus != null ? civilStatus : "Single");
        values.put("profile_photo_path", profilePhotoPath);
        values.put("username", username);
        values.put("password_hash", password);
        values.put("is_active", 1);
        return db.insert("USERS", null, values) != -1;
    }

    public boolean insertUser(String fullName, String role, int barangayId, int age, String address, String profilePhotoPath, String username, String password) {
        return insertUser(fullName, role, barangayId, "N/A", age, "N/A", address, "Single", profilePhotoPath, username, password);
    }

    public boolean upsertUser(String fullName, String role, int barangayId, String birthday, int age, String contactNumber, String address, String civilStatus, String profilePhotoPath, String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();

        String existingName = "";
        String existingRole = "";
        int existingBrgy = barangayId;
        String existingBday = "";
        int existingAge = 0;
        String existingContact = "";
        String existingAddress = "";
        String existingCivil = "";
        String existingPhoto = "";
        String existingPass = "";

        Cursor checkCursor = db.rawQuery("SELECT full_name, role_code, barangay_id, birthday, age, contact_number, address, civil_status, profile_photo_path, password_hash FROM USERS WHERE username = ?", new String[]{username});
        if (checkCursor.moveToFirst()) {
            existingName = checkCursor.getString(0);
            existingRole = checkCursor.getString(1);
            existingBrgy = checkCursor.getInt(2);
            existingBday = checkCursor.getString(3);
            existingAge = checkCursor.getInt(4);
            existingContact = checkCursor.getString(5);
            existingAddress = checkCursor.getString(6);
            existingCivil = checkCursor.getString(7);
            existingPhoto = checkCursor.getString(8);
            existingPass = checkCursor.getString(9);
        }
        checkCursor.close();

        ContentValues values = new ContentValues();
        String finalName = (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : (existingName != null ? existingName : "Worker");
        values.put("full_name", finalName);

        String finalRole = (role != null && !role.trim().isEmpty()) ? role.trim() : (existingRole != null && !existingRole.isEmpty() ? existingRole : "CFW_WORKER");
        values.put("role_code", finalRole);
        values.put("employee_type", "COORDINATOR".equals(finalRole) ? "LGU Employee" : ("WATCHMAN".equals(finalRole) ? "Security Personnel" : "Community Field Worker"));

        int finalBrgy = (barangayId > 0) ? barangayId : (existingBrgy > 0 ? existingBrgy : 23);
        values.put("barangay_id", finalBrgy);

        String finalBday = (birthday != null && !birthday.trim().isEmpty() && !"N/A".equalsIgnoreCase(birthday.trim())) ? birthday.trim() : (existingBday != null && !existingBday.isEmpty() ? existingBday : "N/A");
        values.put("birthday", finalBday);

        int finalAge = (age > 0) ? age : existingAge;
        values.put("age", finalAge);

        String finalContact = (contactNumber != null && !contactNumber.trim().isEmpty() && !"N/A".equalsIgnoreCase(contactNumber.trim())) ? contactNumber.trim() : (existingContact != null && !existingContact.isEmpty() ? existingContact : "N/A");
        values.put("contact_number", finalContact);

        String finalAddress = (address != null && !address.trim().isEmpty() && !"N/A".equalsIgnoreCase(address.trim())) ? address.trim() : (existingAddress != null ? existingAddress : "");
        values.put("address", finalAddress);

        String finalCivil = (civilStatus != null && !civilStatus.trim().isEmpty() && !"N/A".equalsIgnoreCase(civilStatus.trim())) ? civilStatus.trim() : (existingCivil != null && !existingCivil.isEmpty() ? existingCivil : "Single");
        values.put("civil_status", finalCivil);

        String finalPhoto = (profilePhotoPath != null && !profilePhotoPath.trim().isEmpty()) ? profilePhotoPath.trim() : (existingPhoto != null ? existingPhoto : "");
        values.put("profile_photo_path", finalPhoto);

        values.put("username", username);

        String finalPass = (password != null && !password.trim().isEmpty()) ? password.trim() : (existingPass != null && !existingPass.isEmpty() ? existingPass : "1234");
        values.put("password_hash", finalPass);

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

    public boolean upsertUser(String fullName, String role, int barangayId, int age, String address, String profilePhotoPath, String username, String password) {
        return upsertUser(fullName, role, barangayId, "N/A", age, "N/A", address, "Single", profilePhotoPath, username, password);
    }

    public boolean upsertUserWithId(long userId, String fullName, String role, int barangayId, String birthday, int age, String contactNumber, String address, String civilStatus, String profilePhotoPath, String username, String password) {
        SQLiteDatabase db = this.getWritableDatabase();

        String existingName = "";
        String existingRole = "";
        int existingBrgy = barangayId;
        String existingBday = "";
        int existingAge = 0;
        String existingContact = "";
        String existingAddress = "";
        String existingCivil = "";
        String existingPhoto = "";
        String existingUser = "";
        String existingPass = "";

        Cursor checkCursor = db.rawQuery("SELECT full_name, role_code, barangay_id, birthday, age, contact_number, address, civil_status, profile_photo_path, username, password_hash FROM USERS WHERE user_id = ?", new String[]{String.valueOf(userId)});
        if (checkCursor.moveToFirst()) {
            existingName = checkCursor.getString(0);
            existingRole = checkCursor.getString(1);
            existingBrgy = checkCursor.getInt(2);
            existingBday = checkCursor.getString(3);
            existingAge = checkCursor.getInt(4);
            existingContact = checkCursor.getString(5);
            existingAddress = checkCursor.getString(6);
            existingCivil = checkCursor.getString(7);
            existingPhoto = checkCursor.getString(8);
            existingUser = checkCursor.getString(9);
            existingPass = checkCursor.getString(10);
        }
        checkCursor.close();

        ContentValues values = new ContentValues();
        values.put("user_id", userId);

        String finalName = (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : (existingName != null ? existingName : "Worker");
        values.put("full_name", finalName);

        String finalRole = (role != null && !role.trim().isEmpty()) ? role.trim() : (existingRole != null && !existingRole.isEmpty() ? existingRole : "CFW_WORKER");
        values.put("role_code", finalRole);
        values.put("employee_type", "COORDINATOR".equals(finalRole) ? "LGU Employee" : ("WATCHMAN".equals(finalRole) ? "Security Personnel" : "Community Field Worker"));

        int finalBrgy = (barangayId > 0) ? barangayId : (existingBrgy > 0 ? existingBrgy : 23);
        values.put("barangay_id", finalBrgy);

        String rawBday = (birthday != null && !birthday.trim().isEmpty() && !"N/A".equalsIgnoreCase(birthday.trim())) ? birthday.trim() : (existingBday != null && !existingBday.isEmpty() ? existingBday : "N/A");
        String finalBday = normalizeBirthday(rawBday);
        values.put("birthday", finalBday);

        int computedAge = calculateAge(finalBday);
        int finalAge = (computedAge > 0) ? computedAge : ((age > 0) ? age : existingAge);
        values.put("age", finalAge);

        String finalContact = (contactNumber != null && !contactNumber.trim().isEmpty() && !"N/A".equalsIgnoreCase(contactNumber.trim())) ? contactNumber.trim() : (existingContact != null && !existingContact.isEmpty() ? existingContact : "N/A");
        values.put("contact_number", finalContact);

        String finalAddress = (address != null && !address.trim().isEmpty() && !"N/A".equalsIgnoreCase(address.trim())) ? address.trim() : (existingAddress != null ? existingAddress : "");
        values.put("address", finalAddress);

        String finalCivil = (civilStatus != null && !civilStatus.trim().isEmpty() && !"N/A".equalsIgnoreCase(civilStatus.trim())) ? civilStatus.trim() : (existingCivil != null && !existingCivil.isEmpty() ? existingCivil : "Single");
        values.put("civil_status", finalCivil);

        String finalPhoto = (profilePhotoPath != null && !profilePhotoPath.trim().isEmpty()) ? profilePhotoPath.trim() : (existingPhoto != null ? existingPhoto : "");
        values.put("profile_photo_path", finalPhoto);

        String finalUser = (username != null && !username.trim().isEmpty()) ? username.trim() : (existingUser != null && !existingUser.isEmpty() ? existingUser : ("user_" + userId));
        values.put("username", finalUser);

        String finalPass = (password != null && !password.trim().isEmpty()) ? password.trim() : (existingPass != null && !existingPass.isEmpty() ? existingPass : "1234");
        values.put("password_hash", finalPass);

        values.put("is_active", 1);

        Cursor cursor = db.rawQuery("SELECT user_id FROM USERS WHERE user_id = ? OR (username IS NOT NULL AND username = ?)", new String[]{String.valueOf(userId), finalUser});
        boolean success;
        if (cursor.moveToFirst()) {
            long existingId = cursor.getLong(0);
            cursor.close();
            success = db.update("USERS", values, "user_id = ?", new String[]{String.valueOf(existingId)}) > 0;
        } else {
            cursor.close();
            success = db.insert("USERS", null, values) != -1;
        }
        return success;
    }

    public boolean upsertUserWithId(long userId, String fullName, String role, int barangayId, int age, String address, String profilePhotoPath, String username, String password) {
        return upsertUserWithId(userId, fullName, role, barangayId, "N/A", age, "N/A", address, "Single", profilePhotoPath, username, password);
    }

    public Cursor getUserById(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT user_id, full_name, role_code, employee_type, barangay_id, birthday, age, contact_number, address, civil_status, profile_photo_path, username, password_hash FROM USERS WHERE user_id = ?", new String[]{String.valueOf(userId)});
    }

    public boolean updateUserProfile(long userId, String fullName, String birthday, int age, String contactNumber, String address, String civilStatus, String profilePhotoPath) {
        SQLiteDatabase db = this.getWritableDatabase();

        String existingName = "";
        String existingBday = "";
        int existingAge = 0;
        String existingContact = "";
        String existingAddress = "";
        String existingCivil = "";
        String existingPhoto = "";

        Cursor checkCursor = db.rawQuery("SELECT full_name, birthday, age, contact_number, address, civil_status, profile_photo_path FROM USERS WHERE user_id = ?", new String[]{String.valueOf(userId)});
        if (checkCursor.moveToFirst()) {
            existingName = checkCursor.getString(0);
            existingBday = checkCursor.getString(1);
            existingAge = checkCursor.getInt(2);
            existingContact = checkCursor.getString(3);
            existingAddress = checkCursor.getString(4);
            existingCivil = checkCursor.getString(5);
            existingPhoto = checkCursor.getString(6);
        }
        checkCursor.close();

        ContentValues values = new ContentValues();
        String finalName = (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : (existingName != null ? existingName : "");
        values.put("full_name", finalName);

        String rawBday = (birthday != null && !birthday.trim().isEmpty() && !"N/A".equalsIgnoreCase(birthday.trim())) ? birthday.trim() : (existingBday != null && !existingBday.isEmpty() ? existingBday : "N/A");
        String finalBday = normalizeBirthday(rawBday);
        values.put("birthday", finalBday);

        int computedAge = calculateAge(finalBday);
        int finalAge = (computedAge > 0) ? computedAge : ((age > 0) ? age : existingAge);
        values.put("age", finalAge);

        String finalContact = (contactNumber != null && !contactNumber.trim().isEmpty() && !"N/A".equalsIgnoreCase(contactNumber.trim())) ? contactNumber.trim() : (existingContact != null && !existingContact.isEmpty() ? existingContact : "N/A");
        values.put("contact_number", finalContact);

        String finalAddress = (address != null && !address.trim().isEmpty()) ? address.trim() : (existingAddress != null ? existingAddress : "");
        values.put("address", finalAddress);

        String finalCivil = (civilStatus != null && !civilStatus.trim().isEmpty() && !"N/A".equalsIgnoreCase(civilStatus.trim())) ? civilStatus.trim() : (existingCivil != null && !existingCivil.isEmpty() ? existingCivil : "Single");
        values.put("civil_status", finalCivil);

        String finalPhoto = (profilePhotoPath != null && !profilePhotoPath.trim().isEmpty()) ? profilePhotoPath.trim() : (existingPhoto != null ? existingPhoto : "");
        values.put("profile_photo_path", finalPhoto);

        return db.update("USERS", values, "user_id = ?", new String[]{String.valueOf(userId)}) > 0;
    }

    public static String normalizeBirthday(String input) {
        if (input == null || input.trim().isEmpty() || "N/A".equalsIgnoreCase(input.trim())) {
            return "N/A";
        }
        String trimmed = input.trim();

        String[] patterns = new String[]{
                "yyyy-MM-dd",
                "yyyy/MM/dd",
                "MM/dd/yyyy",
                "MM-dd-yyyy",
                "MMMM-d-yyyy",
                "MMMM d, yyyy",
                "MMMM d yyyy",
                "MMM d, yyyy",
                "MMM d yyyy",
                "d MMMM yyyy",
                "d-MMMM-yyyy",
                "dd-MM-yyyy",
                "dd/MM/yyyy"
        };

        for (String pattern : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
                sdf.setLenient(false);
                Date date = sdf.parse(trimmed);
                if (date != null) {
                    SimpleDateFormat outSdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    return outSdf.format(date);
                }
            } catch (Exception ignored) {}
        }

        String replaced = trimmed.replace("-", " ").replace("/", " ");
        for (String pattern : new String[]{"MMMM d yyyy", "MMM d yyyy", "d MMMM yyyy", "yyyy MM dd", "MM dd yyyy"}) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
                sdf.setLenient(false);
                Date date = sdf.parse(replaced);
                if (date != null) {
                    SimpleDateFormat outSdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    return outSdf.format(date);
                }
            } catch (Exception ignored) {}
        }

        return trimmed;
    }

    public static int calculateAge(String birthdayStr) {
        String normalized = normalizeBirthday(birthdayStr);
        if ("N/A".equalsIgnoreCase(normalized) || normalized.isEmpty()) {
            return 0;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date bday = sdf.parse(normalized);
            if (bday == null) return 0;

            Calendar birthCal = Calendar.getInstance();
            birthCal.setTime(bday);

            Calendar today = Calendar.getInstance();
            int age = today.get(Calendar.YEAR) - birthCal.get(Calendar.YEAR);
            if (today.get(Calendar.MONTH) < birthCal.get(Calendar.MONTH) ||
               (today.get(Calendar.MONTH) == birthCal.get(Calendar.MONTH) && today.get(Calendar.DAY_OF_MONTH) < birthCal.get(Calendar.DAY_OF_MONTH))) {
                age--;
            }
            return Math.max(0, age);
        } catch (Exception e) {
            return 0;
        }
    }

    public Cursor getWorkersForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query;
        if (barangayId == -1) {
            query = "SELECT user_id, full_name, role_code, employee_type, birthday, age, contact_number, address, civil_status, profile_photo_path " +
                    "FROM USERS ORDER BY CASE role_code " +
                    "WHEN 'COORDINATOR' THEN 1 " +
                    "WHEN 'WATCHMAN' THEN 2 " +
                    "WHEN 'CFW_WORKER' THEN 3 " +
                    "ELSE 4 END ASC, full_name ASC";
            return db.rawQuery(query, null);
        }
        query = "SELECT user_id, full_name, role_code, employee_type, birthday, age, contact_number, address, civil_status, profile_photo_path " +
                "FROM USERS WHERE barangay_id = ? ORDER BY CASE role_code " +
                "WHEN 'COORDINATOR' THEN 1 " +
                "WHEN 'WATCHMAN' THEN 2 " +
                "WHEN 'CFW_WORKER' THEN 3 " +
                "ELSE 4 END ASC, full_name ASC";
        return db.rawQuery(query, new String[]{String.valueOf(barangayId)});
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
        if (barangayName == null || barangayName.trim().isEmpty()) return -1;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT barangay_id FROM BARANGAYS WHERE barangay_name = ?", new String[]{barangayName.trim()});
        long id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getLong(0);
        }
        cursor.close();
        return id;
    }

    public long getUserIdByName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) return -1;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT user_id FROM USERS WHERE LOWER(TRIM(full_name)) = LOWER(TRIM(?))", new String[]{fullName.trim()});
        long id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getLong(0);
        }
        cursor.close();
        return id;
    }

    public long getUserIdByCloudIdOrUsername(long userId, String username) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT user_id FROM USERS WHERE user_id = ? OR (username IS NOT NULL AND username = ?)", new String[]{String.valueOf(userId), username != null ? username : ""});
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
        values.put("time_in", timeIn != null ? timeIn : "");
        values.put("time_out", timeOut);
        values.put("shift_type", shiftType);
        values.put("gps_location", GpsLocationHelper.cleanLocationString(gpsLocation));
        values.put("photo_path", photoPath);
        values.put("hrmo_approval", hrmoApproval != null ? hrmoApproval : "PENDING");
        values.put("approval_timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.insert("ATTENDANCE", null, values);
    }

    public boolean upsertAttendanceWithDetails(long logId, long userId, String timeIn, String timeOut, String shiftType, String gpsLocation, String photoPath, String timeOutPhotoPath, String hrmoApproval) {
        SQLiteDatabase db = this.getWritableDatabase();
        String safeTimeIn = timeIn != null ? timeIn : "";

        Cursor cursor = null;
        if (logId > 0) {
            cursor = db.rawQuery("SELECT log_id, hrmo_approval FROM ATTENDANCE WHERE log_id = ?", new String[]{String.valueOf(logId)});
        }
        if ((cursor == null || !cursor.moveToFirst()) && timeOut != null && !timeOut.trim().isEmpty()) {
            if (cursor != null) cursor.close();
            cursor = db.rawQuery("SELECT log_id, hrmo_approval FROM ATTENDANCE WHERE user_id = ? AND TRIM(time_out) = TRIM(?)", new String[]{String.valueOf(userId), timeOut.trim()});
        }
        if ((cursor == null || !cursor.moveToFirst()) && !safeTimeIn.trim().isEmpty() && !"N/A".equalsIgnoreCase(safeTimeIn.trim())) {
            if (cursor != null) cursor.close();
            cursor = db.rawQuery("SELECT log_id, hrmo_approval FROM ATTENDANCE WHERE user_id = ? AND TRIM(time_in) = TRIM(?)", new String[]{String.valueOf(userId), safeTimeIn.trim()});
        }

        long existingId = -1;
        String existingLocalStatus = null;
        if (cursor != null && cursor.moveToFirst()) {
            existingId = cursor.getLong(0);
            int statusIdx = cursor.getColumnIndex("hrmo_approval");
            if (statusIdx != -1) {
                existingLocalStatus = cursor.getString(statusIdx);
            }
            cursor.close();
        }

        boolean isLocalFinalized = existingLocalStatus != null && (
                "APPROVED".equalsIgnoreCase(existingLocalStatus) ||
                "Approved".equalsIgnoreCase(existingLocalStatus) ||
                "APPROVED_PAYROLL".equalsIgnoreCase(existingLocalStatus) ||
                "REJECTED".equalsIgnoreCase(existingLocalStatus) ||
                "Rejected".equalsIgnoreCase(existingLocalStatus)
        );

        boolean isIncomingUnfinalized = hrmoApproval == null ||
                "ENDORSED".equalsIgnoreCase(hrmoApproval) ||
                "Endorsed".equalsIgnoreCase(hrmoApproval) ||
                "PENDING".equalsIgnoreCase(hrmoApproval) ||
                "Pending Coordinator".equalsIgnoreCase(hrmoApproval);

        String finalStatus;
        if (isLocalFinalized && isIncomingUnfinalized) {
            finalStatus = existingLocalStatus;
        } else {
            finalStatus = hrmoApproval != null ? hrmoApproval : "PENDING";
        }

        ContentValues values = new ContentValues();
        if (logId > 0) values.put("log_id", logId);
        values.put("user_id", userId);
        if (!safeTimeIn.trim().isEmpty() && !"N/A".equalsIgnoreCase(safeTimeIn.trim())) {
            values.put("time_in", safeTimeIn);
        }
        values.put("time_out", timeOut);
        values.put("shift_type", shiftType);
        values.put("gps_location", GpsLocationHelper.cleanLocationString(gpsLocation));
        values.put("photo_path", photoPath);
        values.put("time_out_photo_path", timeOutPhotoPath);
        values.put("hrmo_approval", finalStatus);
        values.put("approval_timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));

        boolean success;
        if (existingId > 0) {
            success = db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(existingId)}) > 0;
        } else {
            success = db.insert("ATTENDANCE", null, values) != -1;
        }
        return success;
    }

    public boolean updateAttendanceTimeOut(long logId, String timeOut, String timeOutPhotoPath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("time_out", timeOut);
        values.put("time_out_photo_path", timeOutPhotoPath);
        values.put("hrmo_approval", "Pending Coordinator");
        return db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public void ensureAttendanceExtendedColumns(SQLiteDatabase db) {
        try { db.execSQL("ALTER TABLE ATTENDANCE ADD COLUMN rejection_reason TEXT"); } catch (Exception ignored) {}
        try { db.execSQL("ALTER TABLE ATTENDANCE ADD COLUMN action_by_role TEXT"); } catch (Exception ignored) {}
        try { db.execSQL("ALTER TABLE ATTENDANCE ADD COLUMN action_timestamp TEXT"); } catch (Exception ignored) {}
        try { db.execSQL("ALTER TABLE ATTENDANCE ADD COLUMN photo_target TEXT"); } catch (Exception ignored) {}
    }

    public boolean updateAttendanceApproval(long logId, String approvalStatus) {
        return updateAttendanceApproval(logId, -1, null, null, approvalStatus, null, null, null);
    }

    public boolean updateAttendanceApproval(long logId, long userId, String timeOut, String timeIn, String approvalStatus) {
        return updateAttendanceApproval(logId, userId, timeOut, timeIn, approvalStatus, null, null, null);
    }

    public boolean updateAttendanceApproval(long logId, long userId, String timeOut, String timeIn, String approvalStatus, String actionByRole, String rejectionReason, String photoTarget) {
        SQLiteDatabase db = this.getWritableDatabase();
        ensureAttendanceExtendedColumns(db);
        ContentValues values = new ContentValues();
        values.put("hrmo_approval", approvalStatus);
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
        values.put("approval_timestamp", now);
        values.put("action_timestamp", now);
        if (actionByRole != null && !actionByRole.trim().isEmpty()) {
            values.put("action_by_role", actionByRole);
        }
        if (rejectionReason != null && !rejectionReason.trim().isEmpty()) {
            values.put("rejection_reason", rejectionReason);
        }
        if (photoTarget != null && !photoTarget.trim().isEmpty()) {
            values.put("photo_target", photoTarget);
        }

        int updatedRows = 0;
        if (logId > 0) {
            updatedRows += db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)});
        }
        if (userId > 0 && timeOut != null && !timeOut.trim().isEmpty()) {
            updatedRows += db.update("ATTENDANCE", values, "user_id = ? AND TRIM(time_out) = TRIM(?)", new String[]{String.valueOf(userId), timeOut.trim()});
        }
        if (userId > 0 && timeIn != null && !timeIn.trim().isEmpty() && !"N/A".equalsIgnoreCase(timeIn.trim())) {
            updatedRows += db.update("ATTENDANCE", values, "user_id = ? AND TRIM(time_in) = TRIM(?)", new String[]{String.valueOf(userId), timeIn.trim()});
        }
        return updatedRows > 0;
    }

    public boolean deleteAttendanceLog(long logId) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete("ATTENDANCE", "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public boolean resubmitAttendanceLog(long logId, String newPhotoPath, String newTimestamp) {
        SQLiteDatabase db = this.getWritableDatabase();
        ensureAttendanceExtendedColumns(db);
        ContentValues values = new ContentValues();
        values.put("photo_path", newPhotoPath);
        values.put("time_in", newTimestamp);
        values.put("hrmo_approval", "Pending Coordinator");
        values.put("approval_timestamp", newTimestamp);
        values.put("rejection_reason", "");
        values.put("action_by_role", "");
        values.put("photo_target", "");
        return db.update("ATTENDANCE", values, "log_id = ?", new String[]{String.valueOf(logId)}) > 0;
    }

    public Cursor getAttendanceForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        ensureAttendanceExtendedColumns(db);
        try {
            return db.rawQuery("SELECT log_id, user_id, time_in, time_out, shift_type, gps_location, photo_path, time_out_photo_path, hrmo_approval, approval_timestamp, rejection_reason, action_by_role, action_timestamp, photo_target " +
                    "FROM ATTENDANCE WHERE user_id = ? ORDER BY log_id DESC", new String[]{String.valueOf(userId)});
        } catch (Exception e) {
            return db.rawQuery("SELECT log_id, user_id, time_in, time_out, shift_type, gps_location, photo_path, time_out_photo_path, hrmo_approval, approval_timestamp " +
                    "FROM ATTENDANCE WHERE user_id = ? ORDER BY log_id DESC", new String[]{String.valueOf(userId)});
        }
    }

    public Cursor getAttendanceLogsForPeriod(long userId, String periodStart, String periodEnd) {
        SQLiteDatabase db = this.getReadableDatabase();
        if (periodStart == null || periodStart.trim().isEmpty()) {
            return getAttendanceForUser(userId);
        }
        String pStart = periodStart.trim();
        String pEnd = (periodEnd != null && !periodEnd.trim().isEmpty()) ? periodEnd.trim() : pStart;

        String query = "SELECT log_id, user_id, time_in, time_out, shift_type, gps_location, photo_path, time_out_photo_path, hrmo_approval, approval_timestamp " +
                "FROM ATTENDANCE " +
                "WHERE user_id = ? AND (substr(time_in, 1, 10) >= substr(?, 1, 10) AND substr(time_in, 1, 10) <= substr(?, 1, 10)) " +
                "ORDER BY time_in ASC";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(userId), pStart, pEnd});
        if (cursor != null && cursor.getCount() > 0) {
            return cursor;
        }
        if (cursor != null) cursor.close();
        return getAttendanceForUser(userId);
    }

    public Cursor getAttendanceForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        ensureAttendanceExtendedColumns(db);
        String barangayName = getBarangayNameById(barangayId);
        try {
            return db.rawQuery("SELECT a.log_id, a.user_id, COALESCE(u.full_name, 'Worker') AS full_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp, a.rejection_reason, a.action_by_role, a.action_timestamp, a.photo_target " +
                    "FROM ATTENDANCE a LEFT JOIN USERS u ON a.user_id = u.user_id " +
                    "WHERE u.barangay_id = ? OR (a.gps_location IS NOT NULL AND a.gps_location LIKE '%' || ? || '%') " +
                    "ORDER BY a.log_id DESC", new String[]{String.valueOf(barangayId), barangayName});
        } catch (Exception e) {
            return db.rawQuery("SELECT a.log_id, a.user_id, COALESCE(u.full_name, 'Worker') AS full_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp " +
                    "FROM ATTENDANCE a LEFT JOIN USERS u ON a.user_id = u.user_id " +
                    "WHERE u.barangay_id = ? OR (a.gps_location IS NOT NULL AND a.gps_location LIKE '%' || ? || '%') " +
                    "ORDER BY a.log_id DESC", new String[]{String.valueOf(barangayId), barangayName});
        }
    }

    public Cursor getAllAttendance() {
        SQLiteDatabase db = this.getReadableDatabase();
        ensureAttendanceExtendedColumns(db);
        try {
            return db.rawQuery("SELECT a.log_id, a.user_id, COALESCE(u.full_name, 'Worker') AS full_name, COALESCE(b.barangay_name, '') AS barangay_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp, a.rejection_reason, a.action_by_role, a.action_timestamp, a.photo_target " +
                    "FROM ATTENDANCE a LEFT JOIN USERS u ON a.user_id = u.user_id LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                    "ORDER BY a.log_id DESC", null);
        } catch (Exception e) {
            return db.rawQuery("SELECT a.log_id, a.user_id, COALESCE(u.full_name, 'Worker') AS full_name, COALESCE(b.barangay_name, '') AS barangay_name, a.time_in, a.time_out, a.shift_type, a.gps_location, a.photo_path, a.time_out_photo_path, a.hrmo_approval, a.approval_timestamp " +
                    "FROM ATTENDANCE a LEFT JOIN USERS u ON a.user_id = u.user_id LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                    "ORDER BY a.log_id DESC", null);
        }
    }

    // ==========================================
    // MEMO METHODS
    // ==========================================
    public long insertMemo(String title, String message, String targetBarangay, String targetRole, String eventDatetime, String attachmentPath, String attachmentName) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("message", message);
        values.put("target_barangay", targetBarangay);
        values.put("target_role", targetRole);
        values.put("event_datetime", eventDatetime);
        values.put("attachment_path", attachmentPath);
        values.put("attachment_name", attachmentName);
        values.put("timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));
        return db.insert("MEMOS", null, values);
    }

    public long insertMemo(String title, String message, String targetBarangay, String targetRole, String eventDatetime) {
        return insertMemo(title, message, targetBarangay, targetRole, eventDatetime, null, null);
    }

    public Cursor getMemosForUser(String barangayName, String roleCode) {
        SQLiteDatabase db = this.getReadableDatabase();
        try {
            return db.rawQuery("SELECT memo_id, title, message, target_barangay, target_role, event_datetime, timestamp, attachment_path, attachment_name FROM MEMOS " +
                    "WHERE (target_barangay = 'ALL' OR target_barangay = ?) " +
                    "AND (target_role = 'ALL' OR target_role = ?) ORDER BY memo_id DESC", new String[]{barangayName, roleCode});
        } catch (Exception e) {
            return db.rawQuery("SELECT memo_id, title, message, target_barangay, target_role, event_datetime, timestamp, NULL AS attachment_path, NULL AS attachment_name FROM MEMOS " +
                    "WHERE (target_barangay = 'ALL' OR target_barangay = ?) " +
                    "AND (target_role = 'ALL' OR target_role = ?) ORDER BY memo_id DESC", new String[]{barangayName, roleCode});
        }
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

    public long createOrUpdatePendingDtr(long userId, String dateStr, double shiftHours) {
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.rawQuery("SELECT dtr_id, period_start, period_end, total_hours_rendered FROM DTR_RECORDS WHERE user_id = ? AND status = 'PENDING' ORDER BY dtr_id DESC LIMIT 1", new String[]{String.valueOf(userId)});
        if (cursor != null && cursor.moveToFirst()) {
            long dtrId = cursor.getLong(cursor.getColumnIndexOrThrow("dtr_id"));
            double existingHours = cursor.getDouble(cursor.getColumnIndexOrThrow("total_hours_rendered"));
            cursor.close();

            ContentValues values = new ContentValues();
            values.put("period_end", dateStr);
            values.put("total_hours_rendered", existingHours + shiftHours);
            db.update("DTR_RECORDS", values, "dtr_id = ?", new String[]{String.valueOf(dtrId)});
            return dtrId;
        } else {
            if (cursor != null) cursor.close();
            ContentValues values = new ContentValues();
            values.put("user_id", userId);
            values.put("period_start", dateStr);
            values.put("period_end", dateStr);
            values.put("total_hours_rendered", shiftHours);
            values.put("status", "PENDING");
            return db.insert("DTR_RECORDS", null, values);
        }
    }

    public Cursor getDtrForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.rawQuery("SELECT dtr_id, user_id, period_start, period_end, total_hours_rendered, status FROM DTR_RECORDS WHERE user_id = ? ORDER BY dtr_id DESC", new String[]{String.valueOf(userId)});
    }

    public Cursor getPayrollForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT p.payroll_id, p.dtr_id, p.user_id, p.rate_per_day, p.days_worked, p.gross_amount, " +
                "p.disbursement_status, p.disbursed_at, " +
                "d.period_start, d.period_end, d.total_hours_rendered, d.status AS dtr_status, " +
                "d.endorsed_by_coordinator_id, d.approved_by_hrmo_id, " +
                "u.full_name, u.role_code, u.employee_type, b.barangay_name, " +
                "c.full_name AS coordinator_name, h.full_name AS hrmo_name " +
                "FROM PAYROLL p " +
                "INNER JOIN DTR_RECORDS d ON p.dtr_id = d.dtr_id " +
                "INNER JOIN USERS u ON p.user_id = u.user_id " +
                "LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "LEFT JOIN USERS c ON d.endorsed_by_coordinator_id = c.user_id " +
                "LEFT JOIN USERS h ON d.approved_by_hrmo_id = h.user_id " +
                "WHERE p.user_id = ? " +
                "ORDER BY p.payroll_id DESC";
        return db.rawQuery(query, new String[]{String.valueOf(userId)});
    }

    public Cursor getPendingDtrsForCoordinator(long coordinatorBarangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT d.dtr_id, d.user_id, u.full_name, u.role_code, d.period_start, d.period_end, d.total_hours_rendered, d.status " +
                "FROM DTR_RECORDS d " +
                "INNER JOIN USERS u ON d.user_id = u.user_id " +
                "WHERE d.status = 'PENDING' AND u.barangay_id = ? " +
                "ORDER BY d.dtr_id DESC";
        return db.rawQuery(query, new String[]{String.valueOf(coordinatorBarangayId)});
    }

    public boolean endorseDtr(long dtrId, long coordinatorId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("status", "ENDORSED");
        values.put("endorsed_by_coordinator_id", coordinatorId);
        return db.update("DTR_RECORDS", values, "dtr_id = ?", new String[]{String.valueOf(dtrId)}) > 0;
    }

    public Cursor getEndorsedDtrsForHrmo() {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT d.dtr_id, d.user_id, u.full_name, u.role_code, u.barangay_id, b.barangay_name, d.period_start, d.period_end, d.total_hours_rendered, d.status " +
                "FROM DTR_RECORDS d " +
                "INNER JOIN USERS u ON d.user_id = u.user_id " +
                "LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id " +
                "WHERE d.status = 'ENDORSED' " +
                "ORDER BY d.dtr_id DESC";
        return db.rawQuery(query, null);
    }

    public boolean approveDtrAndGeneratePayroll(long dtrId, long userId, double totalHours, double ratePerDay, long hrmoId) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues dtrValues = new ContentValues();
            dtrValues.put("status", "APPROVED");
            if (hrmoId > 0) {
                dtrValues.put("approved_by_hrmo_id", hrmoId);
            }
            db.update("DTR_RECORDS", dtrValues, "dtr_id = ?", new String[]{String.valueOf(dtrId)});

            double daysWorked = totalHours / 8.0;
            double grossAmount = daysWorked * ratePerDay;

            ContentValues payrollValues = new ContentValues();
            payrollValues.put("dtr_id", dtrId);
            payrollValues.put("user_id", userId);
            payrollValues.put("rate_per_day", ratePerDay);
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

    public boolean approveDtrAndGeneratePayroll(long dtrId, long userId, double totalHours, double ratePerDay) {
        return approveDtrAndGeneratePayroll(dtrId, userId, totalHours, ratePerDay, 0);
    }

    public int getActiveFieldWorkerCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM USERS WHERE UPPER(role_code) IN ('CFW_WORKER', 'WATCHMAN', 'WORKER', 'FIELD_WORKER', 'CFW') OR UPPER(role_code) LIKE '%WORKER%' OR UPPER(role_code) LIKE '%WATCH%'", null)) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getActiveShiftsInProgressCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM ATTENDANCE WHERE (time_out IS NULL OR time_out = '' OR time_out = 'N/A') AND time_in IS NOT NULL AND time_in != ''", null)) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getEndorsedPayrollCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM DTR_RECORDS WHERE status = 'ENDORSED'", null)) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getBarangaysWithEndorsedCount() {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(DISTINCT u.barangay_id) FROM DTR_RECORDS d INNER JOIN USERS u ON d.user_id = u.user_id WHERE d.status = 'ENDORSED' AND u.barangay_id > 0", null)) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getActiveFieldWorkerCountForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM USERS WHERE barangay_id = ? AND (UPPER(role_code) IN ('CFW_WORKER', 'WATCHMAN', 'WORKER', 'FIELD_WORKER', 'CFW') OR UPPER(role_code) LIKE '%WORKER%' OR UPPER(role_code) LIKE '%WATCH%')", new String[]{String.valueOf(barangayId)})) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getActiveShiftsInProgressCountForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM ATTENDANCE a INNER JOIN USERS u ON a.user_id = u.user_id WHERE u.barangay_id = ? AND (a.time_out IS NULL OR a.time_out = '' OR a.time_out = 'N/A') AND a.time_in IS NOT NULL AND a.time_in != ''", new String[]{String.valueOf(barangayId)})) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public int getPendingDtrCountForBarangay(long barangayId) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM DTR_RECORDS d INNER JOIN USERS u ON d.user_id = u.user_id WHERE u.barangay_id = ? AND d.status = 'PENDING'", new String[]{String.valueOf(barangayId)})) {
            if (c != null && c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    // ==========================================
    // DEMO DATA SEEDER ACROSS ALL 31 BARANGAYS
    // ==========================================
    public void seedInitialDemoData(SQLiteDatabase db) {
        ensureAttendanceExtendedColumns(db);

        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM USERS WHERE username LIKE 'coord_%' OR username LIKE 'cfw_%'", null)) {
            if (c != null && c.moveToFirst() && c.getInt(0) >= 30) {
                return; // Already seeded
            }
        } catch (Exception ignored) {}

        String[] barangays = {
                "Bagontaas", "Banlag", "Barobo", "Batangan", "Catumbalon", "Colonia", "Concepcion",
                "Dagat-Kidavao", "Guinoyuran", "Kahapunan", "Laligan", "Lilingayon",
                "Lourdes", "Lumbayao", "Lumbo", "Lurogan (Lurugan)", "Maapag",
                "Mabuhay", "Mailag", "Mount Nebo (Mt. Nebo)", "Nabago", "Pinatilan",
                "Poblacion (City Proper)", "San Carlos", "San Isidro", "Sinabuagan",
                "Sinayawan", "Sugod", "Tongantongan", "Tugaya", "Vintar"
        };

        String[] coordNames = {
                "Maria Santos", "Roberto Dela Cruz", "Elena Flores", "Francisco Garcia", "Teresa Ramos",
                "Antonio Mendoza", "Lourdes Castillo", "Jose Reyes", "Carmelita Fernandez", "Manuel Aquino",
                "Rosario Bautista", "Eduardo Torres", "Josefina Navarro", "Ramon Gutierrez", "Corazon Soriano",
                "Dominador Roxas", "Esperanza Ocampo", "Hernando Salazar", "Imelda Valenzuela", "Jaime Mercado",
                "Leonora Villa", "Marcelo Villanueva", "Norma Escudero", "Orlando Legaspi", "Priscila Magno",
                "Quintin Macapagal", "Remedios Padolina", "Salvador Tolentino", "Teodora Alcantara", "Vicente Beltran", "Zenaida Corpus"
        };

        String[] cfwNames = {
                "Juanito Mercado", "Anita Reyes", "Benjamin Torralba", "Carmela Villanueva", "Danilo Pineda",
                "Estelita Soriano", "Felipe Dizon", "Gloria Abad", "Hector Corpuz", "Ireneo Sison",
                "Julita De Leon", "Kenneth Samson", "Lilia Borja", "Mario Ponce", "Nenita Serrano",
                "Oscar Dimaguiba", "Pacita Agoncillo", "Quirino Ventura", "Rosalia Miranda", "Simeon De Guzman",
                "Tomasita Palma", "Urbano Balagtas", "Virginia Guinto", "Wilfredo Lazaro", "Xenia Solis",
                "Yolanda Rivas", "Zosimo Nepomuceno", "Amalia Manalo", "Bernardo Fajardo", "Cecilia Domingo", "Dionisio Javier"
        };

        String[] watchNames = {
                "Danilo Mendoza", "Eduardo Naval", "Gabriel Ordoñez", "Herminio Pineda", "Ismael Rivera",
                "Joaquin Sy", "Lauro Tuazon", "Mariano Umali", "Nicanor Vento", "Oliver Yabut",
                "Pedro Zamora", "Rogelio Arceo", "Santiago Bonifacio", "Teodoro Calderon", "Ulysses De Castro",
                "Victorino Evangelista", "Walfrido Galang", "Xavier Hipolito", "Ysidro Ignacio", "Zeus Joya",
                "Agapito Katigbak", "Bartolome Laurel", "Crispin Mabini", "Diego Malvar", "Emilio Matapang",
                "Fabian Natividad", "Gregorio Pastrana", "Hilario Recto", "Ignacio Silang", "Tiburcio Tecson", "Valeriano Zabala"
        };

        db.beginTransaction();
        try {
            for (int i = 0; i < barangays.length; i++) {
                String bName = barangays[i];
                int brgyId = i + 1;
                String slug = bName.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", "").replaceAll("[^a-z0-9]", "");
                if (slug.isEmpty()) slug = "brgy" + brgyId;

                String coordUser = "coord_" + slug;
                String cfwUser = "cfw_" + slug;
                String watchUser = "watch_" + slug;

                long coordId = getOrInsertDemoUser(db, coordNames[i], "COORDINATOR", "LGU Employee", brgyId, "1988-04-12", 38, "0917" + String.format(Locale.ROOT, "%07d", 1000000 + i), "Purok 1, " + bName + ", Valencia City", "Married", coordUser, "1234");
                long cfwId = getOrInsertDemoUser(db, cfwNames[i], "CFW_WORKER", "Community Field Worker", brgyId, "1995-08-20", 31, "0918" + String.format(Locale.ROOT, "%07d", 2000000 + i), "Purok 3, " + bName + ", Valencia City", "Single", cfwUser, "1234");
                long watchId = getOrInsertDemoUser(db, watchNames[i], "WATCHMAN", "Security Personnel", brgyId, "1990-11-05", 36, "0919" + String.format(Locale.ROOT, "%07d", 3000000 + i), "Purok 5, " + bName + ", Valencia City", "Married", watchUser, "1234");

                seedWorkerHistoricalShifts(db, cfwId, coordId, "CFW_CLEANING_DRIVE", bName, i);
                seedWorkerHistoricalShifts(db, watchId, coordId, "WATCHMAN_DAY_DUTY", bName, i);

                if (i < 4) {
                    seedActiveQueueShifts(db, cfwId, coordId, "CFW_COMMUNITY_LOGISTICS", bName, i);
                    seedActiveQueueShifts(db, watchId, coordId, "WATCHMAN_NIGHT_SHIFT", bName, i);
                }
            }

            try (Cursor mc = db.rawQuery("SELECT COUNT(*) FROM MEMOS", null)) {
                if (mc != null && mc.moveToFirst() && mc.getInt(0) == 0) {
                    db.execSQL("INSERT INTO MEMOS (title, message, target_barangay, target_role, event_datetime, timestamp) VALUES " +
                            "('[URGENT] Year-End Field Deployment & Accomplishment Report Submission', 'All Barangay Coordinators, CFW Workers, and Watchmen are advised to finalize and submit all Level 1 shift verifications and Form 48 accomplishment logs for the active cutoff period by Dec 15, 2026.', 'ALL', 'ALL', '2026-12-15 17:00', '2026-12-01 08:00:00')");
                    db.execSQL("INSERT INTO MEMOS (title, message, target_barangay, target_role, event_datetime, timestamp) VALUES " +
                            "('[EVENT] Valencia City LGU Command Center General Assembly', 'Mandatory coordination assembly for all Barangay Coordinators at the Valencia City Gymnasium tomorrow at 9:00 AM. Please bring your field logs and endorsement master lists.', 'ALL', 'COORDINATORS', '2026-12-12 09:00', '2026-12-03 10:00:00')");
                    db.execSQL("INSERT INTO MEMOS (title, message, target_barangay, target_role, event_datetime, timestamp) VALUES " +
                            "('[ADVISORY] Weather Advisory & Night Duty Safety Protocol', 'Notice to all assigned Watchmen and Field Workers: Please observe safety protocols during night shifts and upload high-resolution site photo proofs.', 'ALL', 'ALL', '2026-12-10 18:00', '2026-12-04 14:00:00')");
                }
            } catch (Exception ignored) {}

            db.setTransactionSuccessful();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            db.endTransaction();
        }
    }

    private long getOrInsertDemoUser(SQLiteDatabase db, String fullName, String role, String empType, int barangayId, String birthday, int age, String contact, String address, String civilStatus, String username, String password) {
        try (Cursor c = db.rawQuery("SELECT user_id FROM USERS WHERE username = ?", new String[]{username})) {
            if (c != null && c.moveToFirst()) {
                return c.getLong(0);
            }
        }
        ContentValues cv = new ContentValues();
        cv.put("full_name", fullName);
        cv.put("employee_type", empType);
        cv.put("role_code", role);
        cv.put("barangay_id", barangayId);
        cv.put("birthday", birthday);
        cv.put("age", age);
        cv.put("contact_number", contact);
        cv.put("address", address);
        cv.put("civil_status", civilStatus);
        cv.put("username", username);
        cv.put("password_hash", password);
        cv.put("is_active", 1);
        return db.insert("USERS", null, cv);
    }

    private void seedWorkerHistoricalShifts(SQLiteDatabase db, long userId, long coordId, String shiftType, String barangayName, int bIdx) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM ATTENDANCE WHERE user_id = ?", new String[]{String.valueOf(userId)})) {
            if (c != null && c.moveToFirst() && c.getInt(0) > 0) return;
        } catch (Exception ignored) {}

        double lat = 7.9000 + (bIdx * 0.005);
        double lon = 125.0900 + (bIdx * 0.005);

        for (int d = 1; d <= 5; d++) {
            String dateStr = "2026-12-0" + d;
            ContentValues cv = new ContentValues();
            cv.put("user_id", userId);
            cv.put("time_in", dateStr + " 08:00");
            cv.put("time_out", dateStr + " 17:00");
            cv.put("shift_type", shiftType);
            cv.put("gps_location", "Purok " + (d % 5 + 1) + ", " + barangayName + ", Valencia City, Bukidnon (" + String.format(Locale.ROOT, "%.4f", lat) + ", " + String.format(Locale.ROOT, "%.4f", lon) + ")");
            cv.put("hrmo_approval", "Approved");
            cv.put("approval_timestamp", dateStr + " 17:05:00");
            cv.put("action_by_role", "HRMO");
            db.insert("ATTENDANCE", null, cv);
        }

        ContentValues dtrCv = new ContentValues();
        dtrCv.put("user_id", userId);
        dtrCv.put("period_start", "2026-12-01");
        dtrCv.put("period_end", "2026-12-05");
        dtrCv.put("total_hours_rendered", 40.0);
        dtrCv.put("status", "APPROVED");
        dtrCv.put("endorsed_by_coordinator_id", coordId);
        dtrCv.put("approved_by_hrmo_id", 1);
        long dtrId = db.insert("DTR_RECORDS", null, dtrCv);

        if (dtrId > 0) {
            ContentValues payCv = new ContentValues();
            payCv.put("dtr_id", dtrId);
            payCv.put("user_id", userId);
            payCv.put("rate_per_day", 500.0);
            payCv.put("days_worked", 5.0);
            payCv.put("gross_amount", 2500.0);
            payCv.put("disbursement_status", "RELEASED");
            payCv.put("disbursed_at", "2026-12-05 17:30:00");
            db.insert("PAYROLL", null, payCv);
        }
    }

    private void seedActiveQueueShifts(SQLiteDatabase db, long userId, long coordId, String shiftType, String barangayName, int bIdx) {
        double lat = 7.9000 + (bIdx * 0.005);
        double lon = 125.0900 + (bIdx * 0.005);

        ContentValues cv1 = new ContentValues();
        cv1.put("user_id", userId);
        cv1.put("time_in", "2026-12-06 08:00");
        cv1.put("time_out", "2026-12-06 17:00");
        cv1.put("shift_type", shiftType);
        cv1.put("gps_location", "Purok 2, " + barangayName + ", Valencia City (" + String.format(Locale.ROOT, "%.4f", lat) + ", " + String.format(Locale.ROOT, "%.4f", lon) + ")");
        cv1.put("hrmo_approval", "Pending Coordinator");
        db.insert("ATTENDANCE", null, cv1);

        ContentValues dtrCv1 = new ContentValues();
        dtrCv1.put("user_id", userId);
        dtrCv1.put("period_start", "2026-12-06");
        dtrCv1.put("period_end", "2026-12-09");
        dtrCv1.put("total_hours_rendered", 8.0);
        dtrCv1.put("status", "PENDING");
        db.insert("DTR_RECORDS", null, dtrCv1);

        ContentValues cv2 = new ContentValues();
        cv2.put("user_id", userId);
        cv2.put("time_in", "2026-12-07 08:00");
        cv2.put("time_out", "2026-12-07 17:00");
        cv2.put("shift_type", shiftType);
        cv2.put("gps_location", "Purok 4, " + barangayName + ", Valencia City (" + String.format(Locale.ROOT, "%.4f", lat) + ", " + String.format(Locale.ROOT, "%.4f", lon) + ")");
        cv2.put("hrmo_approval", "Endorsed");
        cv2.put("approval_timestamp", "2026-12-07 17:15:00");
        cv2.put("action_by_role", "COORDINATOR");
        db.insert("ATTENDANCE", null, cv2);

        ContentValues dtrCv2 = new ContentValues();
        dtrCv2.put("user_id", userId);
        dtrCv2.put("period_start", "2026-12-06");
        dtrCv2.put("period_end", "2026-12-09");
        dtrCv2.put("total_hours_rendered", 16.0);
        dtrCv2.put("status", "ENDORSED");
        dtrCv2.put("endorsed_by_coordinator_id", coordId);
        db.insert("DTR_RECORDS", null, dtrCv2);

        ContentValues cv3 = new ContentValues();
        cv3.put("user_id", userId);
        cv3.put("time_in", "2026-12-08 08:00");
        cv3.put("time_out", "2026-12-08 17:00");
        cv3.put("shift_type", shiftType);
        cv3.put("gps_location", "Purok 6, " + barangayName + ", Valencia City (" + String.format(Locale.ROOT, "%.4f", lat) + ", " + String.format(Locale.ROOT, "%.4f", lon) + ")");
        cv3.put("hrmo_approval", "Rejected");
        cv3.put("action_by_role", "COORDINATOR");
        cv3.put("rejection_reason", "Blurry check-in photo, please retake");
        cv3.put("photo_target", "CHECK_IN");
        cv3.put("approval_timestamp", "2026-12-08 17:20:00");
        db.insert("ATTENDANCE", null, cv3);
    }


}
