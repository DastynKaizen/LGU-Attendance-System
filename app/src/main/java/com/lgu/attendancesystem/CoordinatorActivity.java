package com.lgu.attendancesystem;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;

import com.lgu.attendancesystem.model.Attendance;
import com.lgu.attendancesystem.model.NotificationItem;
import com.lgu.attendancesystem.network.ApiClient;
import com.squareup.picasso.Picasso;

import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.webkit.MimeTypeMap;
import androidx.activity.OnBackPressedCallback;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CoordinatorActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private LinearLayout layoutContent;
    private long loggedInUserId;
    private long coordinatorBarangayId;
    private String coordinatorBarangayName = "";
    private Button btnTabAnnouncements, btnTabLogs, btnTabWorkers;

    private static final int TAB_ANNOUNCEMENTS = 1;
    private static final int TAB_LOGS = 2;
    private static final int TAB_WORKERS = 3;
    private int currentTab = TAB_ANNOUNCEMENTS;
    private static boolean isAnnouncementDialogShowing = false;

    private ExecutorService executorService = Executors.newFixedThreadPool(4);
    private Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private Runnable autoRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            syncCloudAttendanceData();
            autoRefreshHandler.postDelayed(this, 5000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coordinator);

        dbHelper = DatabaseHelper.getInstance(this);
        SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        loggedInUserId = sharedPreferences.getLong("user_id", -1);
        coordinatorBarangayId = sharedPreferences.getLong("barangay_id", -1);
        coordinatorBarangayName = sharedPreferences.getString("barangay_name", "");

        layoutContent = findViewById(R.id.layoutCoordinatorContent);
        TextView tvTitle = findViewById(R.id.tvCoordinatorTitle);
        btnTabAnnouncements = findViewById(R.id.btnTabAnnouncements);
        btnTabLogs = findViewById(R.id.btnTabLogs);
        btnTabWorkers = findViewById(R.id.btnTabWorkers);
        Button btnLogout = findViewById(R.id.btnLogoutCoord);
        Button btnEditProfile = findViewById(R.id.btnEditProfileCoord);

        if (btnEditProfile != null) {
            btnEditProfile.setOnClickListener(v -> showEditProfileDialog());
        }

        fetchCoordinatorBarangay(tvTitle);
        loadMemos();
        syncCloudAttendanceData();

        View btnBell = findViewById(R.id.btnNotificationBellCoord);
        View badgeView = findViewById(R.id.badgeNotificationCoord);
        if (btnBell != null) {
            btnBell.setOnClickListener(v -> checkAndShowNotifications("Barangay Coordinator", badgeView, true));
        }
        checkAndShowNotifications("Barangay Coordinator", badgeView, false);

        View btnHelp = findViewById(R.id.btnHelpCoord);
        if (btnHelp != null) {
            btnHelp.setOnClickListener(v -> UiTourHelper.checkAndShowTour(CoordinatorActivity.this, "Coordinator", true));
        }
        getWindow().getDecorView().post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                UiTourHelper.checkAndShowTour(CoordinatorActivity.this, "Coordinator", false);
            }
        });

        Button btnVerifyDtrs = findViewById(R.id.btnVerifyDtrs);
        if (btnVerifyDtrs != null) {
            btnVerifyDtrs.setOnClickListener(v -> {
                Intent intent = new Intent(CoordinatorActivity.this, CoordinatorDtrActivity.class);
                startActivity(intent);
            });
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentTab != TAB_ANNOUNCEMENTS) {
                    currentTab = TAB_ANNOUNCEMENTS;
                    setTabActive(btnTabAnnouncements, btnTabLogs, btnTabWorkers);
                    loadMemos();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (btnTabAnnouncements != null) {
            btnTabAnnouncements.setOnClickListener(v -> {
                currentTab = TAB_ANNOUNCEMENTS;
                setTabActive(btnTabAnnouncements, btnTabLogs, btnTabWorkers);
                loadMemos();
            });
        }

        if (btnTabLogs != null) {
            btnTabLogs.setOnClickListener(v -> {
                currentTab = TAB_LOGS;
                setTabActive(btnTabLogs, btnTabAnnouncements, btnTabWorkers);
                loadShiftLogs();
            });
        }

        if (btnTabWorkers != null) {
            btnTabWorkers.setOnClickListener(v -> {
                currentTab = TAB_WORKERS;
                setTabActive(btnTabWorkers, btnTabAnnouncements, btnTabLogs);
                syncCloudWorkersAndLoadRoster();
            });
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                sharedPreferences.edit().clear().apply();
                startActivity(new Intent(CoordinatorActivity.this, MainActivity.class));
                finish();
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        autoRefreshHandler.post(autoRefreshRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }

    private void syncCloudAttendanceData() {
        ApiClient.getClient().getAllUsers().enqueue(new Callback<List<com.lgu.attendancesystem.model.User>>() {
            @Override
            public void onResponse(Call<List<com.lgu.attendancesystem.model.User>> call, Response<List<com.lgu.attendancesystem.model.User>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (com.lgu.attendancesystem.model.User user : response.body()) {
                        dbHelper.upsertUserWithId(user.getUserId(), user.getFullName(), user.getRoleCode(), (int) user.getBarangayId(), user.getBirthday(), user.getAge(), user.getContactNumber(), user.getAddress(), user.getCivilStatus(), user.getProfilePhotoPath(), user.getUsername(), user.getPasswordHash());
                    }
                }
                fetchCloudAttendanceLogs();
            }

            @Override
            public void onFailure(Call<List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                fetchCloudAttendanceLogs();
            }
        });
    }

    private void fetchCloudAttendanceLogs() {
        ApiClient.getClient().getAttendanceLogs().enqueue(new Callback<List<Attendance>>() {
            @Override
            public void onResponse(Call<List<Attendance>> call, Response<List<Attendance>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (Attendance att : response.body()) {
                        long targetUserId = -1;
                        long parsedCloudUserId = -1;
                        try { parsedCloudUserId = Long.parseLong(att.getUserId()); } catch (Exception ignored) {}

                        if (parsedCloudUserId > 0) {
                            targetUserId = dbHelper.getUserIdByCloudIdOrUsername(parsedCloudUserId, null);
                        }

                        if (targetUserId == -1 && att.getEmployeeName() != null && !att.getEmployeeName().trim().isEmpty()) {
                            targetUserId = dbHelper.getUserIdByName(att.getEmployeeName());
                        }

                        if (targetUserId == -1) {
                            long brgyId = dbHelper.getBarangayIdByName(att.getBarangay());
                            if (brgyId == -1) brgyId = coordinatorBarangayId;
                            long newUserId = parsedCloudUserId > 0 ? parsedCloudUserId : (System.currentTimeMillis() % 1000000);
                            String workerName = (att.getEmployeeName() != null && !att.getEmployeeName().trim().isEmpty()) ? att.getEmployeeName() : "Worker";
                            dbHelper.upsertUserWithId(newUserId, workerName, att.getRole() != null ? att.getRole() : "WATCHMAN", (int) brgyId, 25, "Valencia City", "", "user_" + newUserId, "1234");
                            targetUserId = newUserId;
                        }

                        dbHelper.upsertAttendanceWithDetails(att.getLogId(), targetUserId, att.getTimestamp(), att.getTimeOut(), att.getType(), att.getLocation(), att.getPhotoUrl(), att.getTimeOutPhotoUrl(), att.getStatus());
                    }
                }
                refreshCurrentTabUI();
            }

            @Override
            public void onFailure(Call<List<Attendance>> call, Throwable t) {
                refreshCurrentTabUI();
            }
        });
    }

    private void refreshCurrentTabUI() {
        if (currentTab == TAB_LOGS) {
            loadShiftLogs();
        } else if (currentTab == TAB_WORKERS) {
            loadWorkerList();
        } else if (currentTab == TAB_ANNOUNCEMENTS) {
            loadMemos();
        }
    }

    private void updateLogStatus(int logId, String newStatus) {
        if ("Rejected".equalsIgnoreCase(newStatus) || "REJECTED".equalsIgnoreCase(newStatus)) {
            showRejectionReasonDialog(logId, -1, null, null, "COORDINATOR", this::loadShiftLogs);
            return;
        }

        dbHelper.updateAttendanceApproval(logId, -1, null, null, newStatus, "COORDINATOR", null, null);
        Map<String, Object> updates = new HashMap<>();
        updates.put("hrmo_approval", newStatus);
        updates.put("action_by_role", "COORDINATOR");
        updates.put("approval_timestamp", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date()));
        ApiClient.getClient().updateAttendanceStatus("eq." + logId, updates).enqueue(new Callback<List<Attendance>>() {
            @Override public void onResponse(Call<List<Attendance>> call, Response<List<Attendance>> response) {}
            @Override public void onFailure(Call<List<Attendance>> call, Throwable t) {}
        });
        Toast.makeText(this, "Log " + newStatus, Toast.LENGTH_SHORT).show();
        loadShiftLogs();
    }

    private void showRejectionReasonDialog(long logId, long userId, String timeIn, String timeOut, String actorRole, Runnable onRejectedCallback) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("❌ Reject Shift Submission");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 32);

        TextView tvSubtitle = new TextView(this);
        tvSubtitle.setText("Select or type the reason for rejecting this worker's shift submission:");
        tvSubtitle.setTextSize(13);
        tvSubtitle.setTextColor(Color.parseColor("#4B5563"));
        tvSubtitle.setPadding(0, 0, 0, 16);
        layout.addView(tvSubtitle);

        final com.google.android.material.textfield.TextInputLayout tilReason = new com.google.android.material.textfield.TextInputLayout(this, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        tilReason.setHint("Custom Rejection Reason");

        final com.google.android.material.textfield.TextInputEditText etReason = new com.google.android.material.textfield.TextInputEditText(tilReason.getContext());
        etReason.setTextSize(14);
        etReason.setHint("e.g. Blurry photo, please retake...");
        tilReason.addView(etReason);

        com.google.android.material.chip.ChipGroup chipGroup = new com.google.android.material.chip.ChipGroup(this);
        chipGroup.setSingleSelection(true);
        chipGroup.setPadding(0, 0, 0, 16);

        String[] quickReasons = {
            "📷 Blurry Check-In Photo",
            "📷 Blurry End Shift Photo",
            "🌙 Unclear / Dark Photo",
            "⚠️ Incomplete Shift Details"
        };

        for (String r : quickReasons) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this, null, com.google.android.material.R.style.Widget_MaterialComponents_Chip_Choice);
            chip.setText(r);
            chip.setTextSize(11f);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setOnClickListener(v -> etReason.setText(r.replaceAll("^[^\\w]+", "").trim()));
            chipGroup.addView(chip);
        }

        layout.addView(chipGroup);
        layout.addView(tilReason);

        builder.setView(layout);
        builder.setPositiveButton("REJECT LOG", (dialog, which) -> {
            String typedReason = etReason.getText() != null ? etReason.getText().toString().trim() : "";
            if (typedReason.isEmpty()) {
                typedReason = "Shift proof photos or details rejected by " + actorRole;
            }

            String photoTarget = "BOTH";
            if (typedReason.toLowerCase(Locale.ROOT).contains("check-in") || typedReason.toLowerCase(Locale.ROOT).contains("time-in")) {
                photoTarget = "CHECK_IN";
            } else if (typedReason.toLowerCase(Locale.ROOT).contains("end shift") || typedReason.toLowerCase(Locale.ROOT).contains("time-out")) {
                photoTarget = "TIME_OUT";
            }

            dbHelper.updateAttendanceApproval(logId, userId, timeOut, timeIn, "Rejected", actorRole, typedReason, photoTarget);

            Map<String, Object> updates = new HashMap<>();
            updates.put("hrmo_approval", "Rejected");
            updates.put("rejection_reason", typedReason);
            updates.put("action_by_role", actorRole);
            updates.put("approval_timestamp", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date()));

            if (logId > 0) {
                ApiClient.getClient().updateAttendanceStatus("eq." + logId, updates).enqueue(new Callback<List<Attendance>>() {
                    @Override public void onResponse(@NonNull Call<List<Attendance>> call, @NonNull Response<List<Attendance>> response) {}
                    @Override public void onFailure(@NonNull Call<List<Attendance>> call, @NonNull Throwable t) {}
                });
            }

            Toast.makeText(this, "Log Rejected!", Toast.LENGTH_SHORT).show();
            if (onRejectedCallback != null) onRejectedCallback.run();
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void fetchCoordinatorBarangay(TextView tvTitle) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT b.barangay_name FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id WHERE u.user_id = ?", new String[]{String.valueOf(loggedInUserId)});
        if (cursor.moveToFirst()) {
            coordinatorBarangayName = cursor.getString(0) != null ? cursor.getString(0) : "";
            tvTitle.setText(coordinatorBarangayName + " Coordinator");
        }
        cursor.close();
    }

    private void setTabActive(Button active, Button inactive1, Button inactive2) {
        inactive1.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        inactive1.setTextColor(Color.parseColor("#4B5563"));
        inactive2.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        inactive2.setTextColor(Color.parseColor("#4B5563"));
        active.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#1B5E20")));
        active.setTextColor(Color.WHITE);
    }

    private void loadImageAsync(String filePath, ImageView imageView, int reqSize) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        executorService.execute(() -> {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(filePath, options);
            int inSampleSize = 1;
            if (options.outHeight > reqSize || options.outWidth > reqSize) {
                final int halfHeight = options.outHeight / 2;
                final int halfWidth = options.outWidth / 2;
                while ((halfHeight / inSampleSize) >= reqSize && (halfWidth / inSampleSize) >= reqSize) {
                    inSampleSize *= 2;
                }
            }
            options.inJustDecodeBounds = false;
            options.inSampleSize = inSampleSize;
            Bitmap bitmap = BitmapFactory.decodeFile(filePath, options);

            mainHandler.post(() -> {
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                }
            });
        });
    }

    private void syncCloudWorkersAndLoadRoster() {
        ApiClient.getClient().getUsersByBarangay("eq." + coordinatorBarangayId).enqueue(new Callback<List<com.lgu.attendancesystem.model.User>>() {
            @Override
            public void onResponse(Call<List<com.lgu.attendancesystem.model.User>> call, Response<List<com.lgu.attendancesystem.model.User>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (com.lgu.attendancesystem.model.User user : response.body()) {
                        dbHelper.upsertUserWithId(user.getUserId(), user.getFullName(), user.getRoleCode(), (int) user.getBarangayId(), user.getBirthday(), user.getAge(), user.getContactNumber(), user.getAddress(), user.getCivilStatus(), user.getProfilePhotoPath(), user.getUsername(), user.getPasswordHash());
                    }
                }
                loadWorkerList();
            }

            @Override
            public void onFailure(Call<List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                loadWorkerList();
            }
        });
    }

    private void loadWorkerList() {
        layoutContent.removeAllViews();
        Cursor cursor = dbHelper.getWorkersForBarangay(coordinatorBarangayId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No workers registered in " + coordinatorBarangayName + ".");
            empty.setPadding(0, 16, 0, 0);
            layoutContent.addView(empty);
            return;
        }

        do {
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String role = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
            String birthday = cursor.getString(cursor.getColumnIndexOrThrow("birthday"));
            int age = cursor.getInt(cursor.getColumnIndexOrThrow("age"));
            String contactNumber = cursor.getString(cursor.getColumnIndexOrThrow("contact_number"));
            String address = cursor.getString(cursor.getColumnIndexOrThrow("address"));
            String civilStatus = cursor.getString(cursor.getColumnIndexOrThrow("civil_status"));
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("profile_photo_path"));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPadding(28, 28, 28, 28);
            card.setGravity(Gravity.CENTER_VERTICAL);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(32f);
            cardBg.setStroke(2, "COORDINATOR".equalsIgnoreCase(role) ? Color.parseColor("#006C4C") : Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 12, 16, 12);
            card.setLayoutParams(params);

            ImageView imgProfile = new ImageView(this);
            LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(200, 200);
            imgParams.setMargins(0, 0, 24, 0);
            imgProfile.setLayoutParams(imgParams);
            imgProfile.setScaleType(ImageView.ScaleType.CENTER_CROP);

            GradientDrawable imgBorder = new GradientDrawable();
            imgBorder.setCornerRadius(100f);
            imgBorder.setColor(Color.parseColor("#E5E7EB"));
            imgProfile.setBackground(imgBorder);
            imgProfile.setClipToOutline(true);

            if (photoPath != null && !photoPath.trim().isEmpty()) {
                if (photoPath.startsWith("http://") || photoPath.startsWith("https://")) {
                    Picasso.get().load(photoPath).placeholder(android.R.drawable.ic_menu_camera).into(imgProfile);
                } else {
                    File imgFile = new File(photoPath);
                    if (imgFile.exists()) {
                        loadImageAsync(imgFile.getAbsolutePath(), imgProfile, 200);
                    } else {
                        imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
                    }
                }
                imgProfile.setOnClickListener(v -> showFullScreenImageDialog(photoPath));
            } else {
                imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
            }

            LinearLayout detailsLayout = new LinearLayout(this);
            detailsLayout.setOrientation(LinearLayout.VERTICAL);
            detailsLayout.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

            TextView tvHeader = new TextView(this);
            tvHeader.setText("👤 " + (name != null ? name : "Unknown Worker"));
            tvHeader.setTextSize(15);
            tvHeader.setTypeface(null, Typeface.BOLD);
            tvHeader.setTextColor(Color.parseColor("#111827"));
            tvHeader.setPadding(0, 0, 0, 4);

            TextView tvRoleBadge = new TextView(this);
            String roleDisplay = role != null ? role.replace("_", " ") : "WORKER";
            tvRoleBadge.setText(roleDisplay);
            tvRoleBadge.setTextSize(11);
            tvRoleBadge.setTypeface(null, Typeface.BOLD);
            tvRoleBadge.setPadding(16, 4, 16, 4);
            tvRoleBadge.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            GradientDrawable roleBg = new GradientDrawable();
            if ("COORDINATOR".equalsIgnoreCase(role)) {
                roleBg.setColor(Color.parseColor("#006C4C"));
                tvRoleBadge.setTextColor(Color.WHITE);
            } else if ("WATCHMAN".equalsIgnoreCase(role)) {
                roleBg.setColor(Color.parseColor("#003300"));
                tvRoleBadge.setTextColor(Color.WHITE);
            } else {
                roleBg.setColor(Color.parseColor("#F3F4F6"));
                tvRoleBadge.setTextColor(Color.parseColor("#374151"));
            }
            roleBg.setCornerRadius(12f);
            tvRoleBadge.setBackground(roleBg);

            TextView tvDetails = new TextView(this);
            tvDetails.setText("Birthday: " + (birthday != null && !birthday.isEmpty() ? birthday : "N/A") +
                    "\nAge: " + (age > 0 ? age + " yrs" : "N/A") +
                    "\nContact No: " + (contactNumber != null && !contactNumber.isEmpty() ? contactNumber : "N/A") +
                    "\nAddress: " + (address != null && !address.isEmpty() ? address : "N/A") +
                    "\nCivil Status: " + (civilStatus != null && !civilStatus.isEmpty() ? civilStatus : "Single"));
            tvDetails.setTextSize(13);
            tvDetails.setTextColor(Color.parseColor("#4B5563"));
            tvDetails.setLineSpacing(3f, 1.1f);
            tvDetails.setPadding(0, 6, 0, 0);

            detailsLayout.addView(tvHeader);
            detailsLayout.addView(tvRoleBadge);
            detailsLayout.addView(tvDetails);

            card.addView(imgProfile);
            card.addView(detailsLayout);

            layoutContent.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void loadShiftLogs() {
        layoutContent.removeAllViews();
        Cursor cursor = dbHelper.getAttendanceForBarangay(coordinatorBarangayId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No deployment records found for " + coordinatorBarangayName + ".");
            empty.setPadding(0, 16, 0, 0);
            layoutContent.addView(empty);
            return;
        }

        do {
            long logId = cursor.getLong(cursor.getColumnIndexOrThrow("log_id"));
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String timeIn = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));
            String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
            String shiftType = cursor.getString(cursor.getColumnIndexOrThrow("shift_type"));
            String gps = cursor.getString(cursor.getColumnIndexOrThrow("gps_location"));
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("photo_path"));
            String timeOutPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("time_out_photo_path"));
            String status = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));

            if (gps == null) gps = "No GPS Recorded";
            boolean isCompleted = timeOut != null && !timeOut.isEmpty();

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 40, 32, 40);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(48f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 32);
            card.setLayoutParams(params);

            // Shift Stage Badge
            TextView stageBadge = new TextView(this);
            stageBadge.setText(isCompleted ? "🏁 TIME_OUT / SHIFT COMPLETED" : "🟢 TIME_IN / START SHIFT");
            stageBadge.setTextSize(12);
            stageBadge.setTypeface(null, Typeface.BOLD);
            stageBadge.setTextColor(Color.WHITE);
            stageBadge.setPadding(24, 8, 24, 8);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(isCompleted ? Color.parseColor("#003300") : Color.parseColor("#006C4C"));
            badgeBg.setCornerRadius(16f);
            stageBadge.setBackground(badgeBg);
            card.addView(stageBadge);

            TextView tv = new TextView(this);
            String formattedType = (shiftType != null) ? shiftType.replace("_", " ") : "Shift";
            if (shiftType != null && shiftType.contains("Night")) {
                if (!formattedType.contains("5:00 PM")) {
                    formattedType = "🌙 " + formattedType + " (5:00 PM - 5:00 AM)";
                } else {
                    formattedType = "🌙 " + formattedType;
                }
            } else if (shiftType != null && shiftType.contains("Day")) {
                if (!formattedType.contains("6:00 AM")) {
                    formattedType = "☀️ " + formattedType + " (6:00 AM - 5:00 PM)";
                } else {
                    formattedType = "☀️ " + formattedType;
                }
            }

            tv.setText("👤 Worker: " + name +
                    "\nType: " + formattedType +
                    "\nStart Date/Time: " + (timeIn != null ? timeIn : "N/A") +
                    (isCompleted ? "\nEnd Date/Time: " + timeOut : "") +
                    "\n" + (gps.startsWith("📍") ? gps : "📍 Site: " + gps));
            tv.setTextSize(14);
            tv.setTextColor(Color.parseColor("#111827"));
            tv.setTypeface(null, Typeface.BOLD);
            tv.setLineSpacing(4f, 1.2f);
            tv.setPadding(0, 16, 0, 0);
            card.addView(tv);

            // Check-In Photo
            if (photoPath != null && !photoPath.isEmpty()) {
                TextView lblStart = new TextView(this);
                lblStart.setText("📸 Check-In Photo (Start Shift):");
                lblStart.setTextColor(Color.parseColor("#1B5E20"));
                lblStart.setTypeface(null, Typeface.BOLD);
                lblStart.setPadding(0, 24, 0, 8);
                card.addView(lblStart);

                ImageView imgStart = new ImageView(this);
                LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(-1, 500);
                imgStart.setLayoutParams(imgParams);
                imgStart.setScaleType(ImageView.ScaleType.CENTER_CROP);

                if (photoPath.startsWith("http://") || photoPath.startsWith("https://")) {
                    Picasso.get().load(photoPath).placeholder(android.R.drawable.ic_menu_gallery).into(imgStart);
                } else {
                    File imgFile = new File(photoPath);
                    if (imgFile.exists()) {
                        loadImageAsync(imgFile.getAbsolutePath(), imgStart, 500);
                    }
                }
                imgStart.setOnClickListener(v -> showFullScreenImageDialog(photoPath));
                card.addView(imgStart);
            }

            // End Shift Photo
            if (timeOutPhotoPath != null && !timeOutPhotoPath.isEmpty()) {
                TextView lblEnd = new TextView(this);
                lblEnd.setText("🏁 End Shift Photo (Complete Shift):");
                lblEnd.setTextColor(Color.parseColor("#006C4C"));
                lblEnd.setTypeface(null, Typeface.BOLD);
                lblEnd.setPadding(0, 24, 0, 8);
                card.addView(lblEnd);

                ImageView imgEnd = new ImageView(this);
                LinearLayout.LayoutParams imgParamsEnd = new LinearLayout.LayoutParams(-1, 500);
                imgEnd.setLayoutParams(imgParamsEnd);
                imgEnd.setScaleType(ImageView.ScaleType.CENTER_CROP);

                if (timeOutPhotoPath.startsWith("http://") || timeOutPhotoPath.startsWith("https://")) {
                    Picasso.get().load(timeOutPhotoPath).placeholder(android.R.drawable.ic_menu_gallery).into(imgEnd);
                } else {
                    File imgFileEnd = new File(timeOutPhotoPath);
                    if (imgFileEnd.exists()) {
                        loadImageAsync(imgFileEnd.getAbsolutePath(), imgEnd, 500);
                    }
                }
                imgEnd.setOnClickListener(v -> showFullScreenImageDialog(timeOutPhotoPath));
                card.addView(imgEnd);
            }

            if ("Pending Coordinator".equals(status) || "PENDING".equalsIgnoreCase(status)) {
                LinearLayout actionLayout = new LinearLayout(this);
                actionLayout.setOrientation(LinearLayout.HORIZONTAL);
                actionLayout.setPadding(0, 24, 0, 0);

                GradientDrawable btnEndorseBg = new GradientDrawable();
                btnEndorseBg.setColor(Color.parseColor("#2E7D32"));
                btnEndorseBg.setCornerRadius(20f);
                Button btnEndorse = new Button(this);
                btnEndorse.setText("Lvl 1 ENDORSE");
                btnEndorse.setBackground(btnEndorseBg);
                btnEndorse.setTextColor(Color.WHITE);
                LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, 120, 1f);
                bp1.setMargins(0, 0, 12, 0);
                btnEndorse.setLayoutParams(bp1);
                btnEndorse.setOnClickListener(v -> updateLogStatus((int) logId, "Endorsed"));

                GradientDrawable btnRejectBg = new GradientDrawable();
                btnRejectBg.setColor(Color.parseColor("#D32F2F"));
                btnRejectBg.setCornerRadius(20f);
                Button btnReject = new Button(this);
                btnReject.setText("REJECT");
                btnReject.setBackground(btnRejectBg);
                btnReject.setTextColor(Color.WHITE);
                LinearLayout.LayoutParams bp2 = new LinearLayout.LayoutParams(0, 120, 1f);
                bp2.setMargins(12, 0, 0, 0);
                btnReject.setLayoutParams(bp2);
                btnReject.setOnClickListener(v -> updateLogStatus((int) logId, "Rejected"));

                actionLayout.addView(btnEndorse);
                actionLayout.addView(btnReject);
                card.addView(actionLayout);
            } else {
                TextView txtStatus = new TextView(this);
                txtStatus.setText("Status: " + (status != null ? status.toUpperCase() : "N/A"));
                txtStatus.setTextSize(12);
                txtStatus.setTypeface(null, Typeface.BOLD);
                txtStatus.setPadding(0, 16, 0, 0);

                if ("Approved".equalsIgnoreCase(status) || "Endorsed".equalsIgnoreCase(status)) {
                    txtStatus.setTextColor(Color.parseColor("#1B5E20"));
                } else if (status != null && status.contains("Pending")) {
                    txtStatus.setTextColor(Color.parseColor("#F59E0B"));
                } else {
                    txtStatus.setTextColor(Color.parseColor("#EF4444"));
                }

                txtStatus.setGravity(Gravity.END);
                card.addView(txtStatus);
            }

            layoutContent.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void openOrDownloadFile(String filePath, String fileName) {
        if (filePath == null || filePath.trim().isEmpty()) {
            Toast.makeText(this, "Invalid file path.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (filePath.startsWith("http://") || filePath.startsWith("https://")) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(filePath));
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Unable to open link: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
            return;
        }

        File file = new File(filePath);
        if (!file.exists()) {
            Toast.makeText(this, "Attachment file not found on device.", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Uri fileUri;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                fileUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            } else {
                fileUri = Uri.fromFile(file);
            }

            String extension = MimeTypeMap.getFileExtensionFromUrl(Uri.fromFile(file).toString());
            String mimeType = null;
            if (extension != null) {
                mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase(Locale.ROOT));
            }
            if (mimeType == null) {
                mimeType = "*/*";
            }

            Intent openIntent = new Intent(Intent.ACTION_VIEW);
            openIntent.setDataAndType(fileUri, mimeType);
            openIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            Intent chooser = Intent.createChooser(openIntent, "Open Document");
            startActivity(chooser);
            Toast.makeText(this, "Opening " + (fileName != null ? fileName : "document") + "...", Toast.LENGTH_SHORT).show();
            return;
        } catch (Exception ignored) {}

        try {
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (downloadsDir != null && !downloadsDir.exists()) downloadsDir.mkdirs();

            String saveName = (fileName != null && !fileName.isEmpty()) ? fileName : file.getName();
            File destFile = new File(downloadsDir, saveName);

            try (InputStream in = new FileInputStream(file);
                 OutputStream out = new FileOutputStream(destFile)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            Toast.makeText(this, "📁 File downloaded to Downloads folder: " + saveName, Toast.LENGTH_LONG).show();
        } catch (Exception ex) {
            Toast.makeText(this, "Unable to open or download file: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadMemos() {
        layoutContent.removeAllViews();
        Cursor cursor = dbHelper.getMemosForUser(coordinatorBarangayName, "COORDINATOR");
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No announcements found.");
            empty.setPadding(0, 16, 0, 0);
            layoutContent.addView(empty);
            return;
        }

        do {
            String title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
            String msg = cursor.getString(cursor.getColumnIndexOrThrow("message"));
            String eventDate = cursor.getString(cursor.getColumnIndexOrThrow("event_datetime"));
            int attachPathIdx = cursor.getColumnIndex("attachment_path");
            int attachNameIdx = cursor.getColumnIndex("attachment_name");
            String attachmentPath = attachPathIdx != -1 ? cursor.getString(attachPathIdx) : null;
            String attachmentName = attachNameIdx != -1 ? cursor.getString(attachNameIdx) : null;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 40, 32, 40);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(48f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 32);
            card.setLayoutParams(params);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(title);
            tvTitle.setTextSize(16);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextColor(Color.parseColor("#111827"));

            TextView tvMsg = new TextView(this);
            tvMsg.setText((msg != null ? msg : "") + (eventDate != null ? "\n\nEvent Date: " + eventDate : ""));
            tvMsg.setTextSize(14);
            tvMsg.setPadding(0, 16, 0, 0);
            tvMsg.setTextColor(Color.parseColor("#4B5563"));

            card.addView(tvTitle);
            card.addView(tvMsg);

            int targetBrgyIdx = cursor.getColumnIndex("target_barangay");
            int targetRoleIdx = cursor.getColumnIndex("target_role");
            String targetBrgy = targetBrgyIdx != -1 ? cursor.getString(targetBrgyIdx) : null;
            String targetRole = targetRoleIdx != -1 ? cursor.getString(targetRoleIdx) : null;

            final String fTitle = title;
            final String fMsg = msg;
            final String fEventDate = eventDate;
            final String fBrgy = targetBrgy;
            final String fRole = targetRole;
            final String fAttachPath = attachmentPath;
            final String fAttachName = attachmentName;

            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> NotificationHelper.showMemoDetailDialog(this, fTitle, fMsg, fEventDate, fBrgy, fRole, fAttachPath, fAttachName, () -> openOrDownloadFile(fAttachPath, fAttachName)));

            if (attachmentPath != null && !attachmentPath.trim().isEmpty()) {
                LinearLayout attachmentBox = new LinearLayout(this);
                attachmentBox.setOrientation(LinearLayout.HORIZONTAL);
                attachmentBox.setGravity(Gravity.CENTER_VERTICAL);
                attachmentBox.setPadding(24, 20, 24, 20);

                GradientDrawable attachBg = new GradientDrawable();
                attachBg.setColor(Color.parseColor("#F3F4F6"));
                attachBg.setCornerRadius(24f);
                attachBg.setStroke(2, Color.parseColor("#D1D5DB"));
                attachmentBox.setBackground(attachBg);

                LinearLayout.LayoutParams attachParams = new LinearLayout.LayoutParams(-1, -2);
                attachParams.setMargins(0, 20, 0, 0);
                attachmentBox.setLayoutParams(attachParams);

                TextView tvFileName = new TextView(this);
                String displayName = (attachmentName != null && !attachmentName.isEmpty()) ? attachmentName : "Attachment Document";
                tvFileName.setText("📄 " + displayName);
                tvFileName.setTextSize(13);
                tvFileName.setTypeface(null, Typeface.BOLD);
                tvFileName.setTextColor(Color.parseColor("#1F2937"));
                tvFileName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

                Button btnOpen = new Button(this);
                btnOpen.setText("📥 OPEN / DOWNLOAD");
                btnOpen.setTextSize(11);
                btnOpen.setTextColor(Color.WHITE);
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setColor(Color.parseColor("#006C4C"));
                btnBg.setCornerRadius(16f);
                btnOpen.setBackground(btnBg);
                btnOpen.setPadding(20, 8, 20, 8);

                final String finalPath = attachmentPath;
                final String finalName = displayName;
                btnOpen.setOnClickListener(v -> openOrDownloadFile(finalPath, finalName));

                attachmentBox.addView(tvFileName);
                attachmentBox.addView(btnOpen);
                card.addView(attachmentBox);
            }

            layoutContent.addView(card);

            long memoId = cursor.getColumnIndex("memo_id") != -1 ? cursor.getLong(cursor.getColumnIndexOrThrow("memo_id")) : -1;
            SharedPreferences notifPrefs = getSharedPreferences("LGU_Notifications", MODE_PRIVATE);
            boolean popupSeen = memoId > 0 && notifPrefs.getBoolean("popup_seen_memo_" + memoId, false);

            if (!popupSeen && !isAnnouncementDialogShowing && memoId > 0) {
                isAnnouncementDialogShowing = true;
                notifPrefs.edit().putBoolean("popup_seen_memo_" + memoId, true).apply();

                android.app.AlertDialog.Builder popupBuilder = new android.app.AlertDialog.Builder(this)
                        .setTitle("📢 New HRMO Announcement")
                        .setMessage("Title: " + title + "\n\n" + msg + (attachmentName != null && !attachmentName.isEmpty() ? "\n\n📎 Attachment: " + attachmentName : ""))
                        .setPositiveButton("OK", (d, w) -> isAnnouncementDialogShowing = false)
                        .setOnDismissListener(d -> isAnnouncementDialogShowing = false);

                if (attachmentPath != null && !attachmentPath.trim().isEmpty()) {
                    final String p = attachmentPath;
                    final String n = attachmentName;
                    popupBuilder.setNeutralButton("Open Attachment", (d, w) -> {
                        isAnnouncementDialogShowing = false;
                        openOrDownloadFile(p, n);
                    });
                }
                popupBuilder.show();
            }
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void showFullScreenImageDialog(String photoUrlOrPath) {
        if (photoUrlOrPath == null || photoUrlOrPath.isEmpty()) return;

        android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView imageView = new ImageView(this);
        imageView.setLayoutParams(new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setBackgroundColor(Color.BLACK);

        if (photoUrlOrPath.startsWith("http://") || photoUrlOrPath.startsWith("https://")) {
            Picasso.get().load(photoUrlOrPath).into(imageView);
        } else {
            File imgFile = new File(photoUrlOrPath);
            if (imgFile.exists()) {
                loadImageAsync(imgFile.getAbsolutePath(), imageView, 1080);
            }
        }

        imageView.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(imageView);
        dialog.show();
    }

    private void checkAndShowNotifications(String role, View badgeView, boolean openSheetOnClick) {
        List<NotificationItem> items = new ArrayList<>();
        SharedPreferences prefs = getSharedPreferences("LGU_Notifications", MODE_PRIVATE);

        Cursor pendingAtt = dbHelper.getAttendanceForBarangay(coordinatorBarangayId);
        int pendingAttCount = 0;
        if (pendingAtt != null) {
            while (pendingAtt.moveToNext()) {
                String status = pendingAtt.getString(pendingAtt.getColumnIndexOrThrow("hrmo_approval"));
                if ("Pending Coordinator".equalsIgnoreCase(status) || "PENDING".equalsIgnoreCase(status)) {
                    pendingAttCount++;
                }
            }
            pendingAtt.close();
        }
        if (pendingAttCount > 0) {
            boolean read = prefs.getBoolean("read_coord_att", false);
            items.add(new NotificationItem("coord_att", "Pending Shift Proofs", pendingAttCount + " worker shift photo submissions awaiting your Level 1 verification!", "Action Required", "SHIFT", read));
        }

        Cursor pendingDtr = dbHelper.getPendingDtrsForCoordinator(coordinatorBarangayId);
        int pendingDtrCount = 0;
        if (pendingDtr != null) {
            pendingDtrCount = pendingDtr.getCount();
            pendingDtr.close();
        }
        if (pendingDtrCount > 0) {
            boolean read = prefs.getBoolean("read_coord_dtr", false);
            items.add(new NotificationItem("coord_dtr", "Pending DTR Endorsements", pendingDtrCount + " worker DTR records awaiting your Level 1 verification & endorsement!", "Action Required", "DTR", read));
        }

        Cursor memoCursor = dbHelper.getMemosForUser(coordinatorBarangayName, role);
        if (memoCursor != null) {
            while (memoCursor.moveToNext()) {
                long memoId = memoCursor.getLong(memoCursor.getColumnIndexOrThrow("memo_id"));
                String title = memoCursor.getString(memoCursor.getColumnIndexOrThrow("title"));
                String content = memoCursor.getString(memoCursor.getColumnIndexOrThrow("message"));
                String date = memoCursor.getString(memoCursor.getColumnIndexOrThrow("event_datetime"));
                boolean read = prefs.getBoolean("read_memo_" + memoId, false);
                items.add(new NotificationItem("memo_" + memoId, title, content, date != null ? date : "Notice", "MEMO", read));
            }
            memoCursor.close();
        }

        boolean unreadCount = false;
        for (NotificationItem item : items) {
            if (!item.isRead()) { unreadCount = true; break; }
        }
        if (badgeView != null) {
            badgeView.setVisibility(unreadCount ? View.VISIBLE : View.GONE);
        }

        if (openSheetOnClick) {
            NotificationHelper.showNotificationSheet(this, role, items, item -> {
                prefs.edit().putBoolean("read_" + item.getId(), true).apply();
                if (item.getId().startsWith("memo_")) {
                    String rawId = item.getId().replace("memo_", "");
                    prefs.edit().putBoolean("popup_seen_memo_" + rawId, true).apply();
                }
                checkAndShowNotifications(role, badgeView, false);
                if ("MEMO".equalsIgnoreCase(item.getCategory()) || item.getId().startsWith("memo_")) {
                    currentTab = TAB_ANNOUNCEMENTS;
                    setTabActive(btnTabAnnouncements, btnTabLogs, btnTabWorkers);
                    loadMemos();
                } else if ("SHIFT".equalsIgnoreCase(item.getCategory()) || item.getId().startsWith("coord_att")) {
                    currentTab = TAB_LOGS;
                    setTabActive(btnTabLogs, btnTabAnnouncements, btnTabWorkers);
                    loadShiftLogs();
                } else if ("DTR".equalsIgnoreCase(item.getCategory()) || item.getId().startsWith("coord_dtr")) {
                    Intent intent = new Intent(CoordinatorActivity.this, CoordinatorDtrActivity.class);
                    startActivity(intent);
                }
            });
        }
    }

    private void showEditProfileDialog() {
        Cursor cursor = dbHelper.getUserById(loggedInUserId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            Toast.makeText(this, "Unable to load user profile.", Toast.LENGTH_SHORT).show();
            return;
        }

        String currentFullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
        String currentBirthday = cursor.getString(cursor.getColumnIndexOrThrow("birthday"));
        int currentAge = cursor.getInt(cursor.getColumnIndexOrThrow("age"));
        String currentContact = cursor.getString(cursor.getColumnIndexOrThrow("contact_number"));
        String currentAddress = cursor.getString(cursor.getColumnIndexOrThrow("address"));
        String currentCivilStatus = cursor.getString(cursor.getColumnIndexOrThrow("civil_status"));
        String currentRole = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
        long currentBrgyId = cursor.getLong(cursor.getColumnIndexOrThrow("barangay_id"));
        String currentPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("profile_photo_path"));
        String currentUsername = cursor.getString(cursor.getColumnIndexOrThrow("username"));
        String currentPassword = cursor.getString(cursor.getColumnIndexOrThrow("password_hash"));
        cursor.close();

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("👤 Edit Personal Information");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 24, 40, 24);

        final EditText etFullName = new EditText(this);
        etFullName.setHint("Full Name");
        etFullName.setText(currentFullName);
        layout.addView(etFullName);

        final EditText etBirthday = new EditText(this);
        etBirthday.setHint("Date of Birth (YYYY-MM-DD)");
        String normBday = DatabaseHelper.normalizeBirthday(currentBirthday);
        etBirthday.setText(!"N/A".equals(normBday) ? normBday : "");
        layout.addView(etBirthday);

        final EditText etAge = new EditText(this);
        etAge.setHint("Age (Auto-calculated)");
        etAge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        int calcAge = DatabaseHelper.calculateAge(normBday);
        etAge.setText(calcAge > 0 ? String.valueOf(calcAge) : (currentAge > 0 ? String.valueOf(currentAge) : ""));
        etAge.setFocusable(false);
        etAge.setClickable(false);
        layout.addView(etAge);

        etBirthday.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            int year = 2000;
            int month = 0;
            int day = 1;

            String currentInput = etBirthday.getText().toString().trim();
            String norm = DatabaseHelper.normalizeBirthday(currentInput);
            if (!"N/A".equals(norm) && norm.length() == 10) {
                try {
                    year = Integer.parseInt(norm.substring(0, 4));
                    month = Integer.parseInt(norm.substring(5, 7)) - 1;
                    day = Integer.parseInt(norm.substring(8, 10));
                } catch (Exception ignored) {}
            }

            DatePickerDialog dpd = new DatePickerDialog(this, (view, selectedYear, selectedMonth, selectedDay) -> {
                String bdayStr = String.format(Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay);
                etBirthday.setText(bdayStr);
                int age = DatabaseHelper.calculateAge(bdayStr);
                etAge.setText(String.valueOf(age));
            }, year, month, day);
            dpd.show();
        });

        etBirthday.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                String raw = s.toString().trim();
                String norm = DatabaseHelper.normalizeBirthday(raw);
                int age = DatabaseHelper.calculateAge(norm);
                if (age > 0) {
                    etAge.setText(String.valueOf(age));
                }
            }
        });

        final EditText etContact = new EditText(this);
        etContact.setHint("Contact Number");
        etContact.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        etContact.setText(currentContact != null && !"N/A".equals(currentContact) ? currentContact : "");
        layout.addView(etContact);

        final EditText etAddress = new EditText(this);
        etAddress.setHint("Address");
        etAddress.setText(currentAddress);
        layout.addView(etAddress);

        TextView lblCivil = new TextView(this);
        lblCivil.setText("Civil Status:");
        lblCivil.setPadding(0, 16, 0, 8);
        layout.addView(lblCivil);

        final Spinner spinnerCivilStatus = new Spinner(this);
        String[] statuses = {"Single", "Married", "Widowed", "Separated"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, statuses);
        spinnerCivilStatus.setAdapter(adapter);
        if (currentCivilStatus != null) {
            for (int i = 0; i < statuses.length; i++) {
                if (statuses[i].equalsIgnoreCase(currentCivilStatus)) {
                    spinnerCivilStatus.setSelection(i);
                    break;
                }
            }
        }
        layout.addView(spinnerCivilStatus);

        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        scrollView.addView(layout);
        builder.setView(scrollView);

        builder.setPositiveButton("SAVE & UPDATE", (dialog, which) -> {
            String newFullName = etFullName.getText().toString().trim();
            String rawBirthday = etBirthday.getText().toString().trim();
            String newBirthday = DatabaseHelper.normalizeBirthday(rawBirthday);
            int newAge = DatabaseHelper.calculateAge(newBirthday);

            String newContact = etContact.getText().toString().trim();
            String newAddress = etAddress.getText().toString().trim();
            String newCivilStatus = spinnerCivilStatus.getSelectedItem().toString();

            if (newFullName.isEmpty() || newAddress.isEmpty()) {
                Toast.makeText(this, "Full Name and Address are required!", Toast.LENGTH_SHORT).show();
                return;
            }

            boolean updated = dbHelper.updateUserProfile(loggedInUserId, newFullName, newBirthday, newAge, newContact, newAddress, newCivilStatus, currentPhotoPath);
            if (updated) {
                // Update local session
                SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
                sharedPreferences.edit().putString("full_name", newFullName).apply();

                Toast.makeText(this, "Profile saved locally!", Toast.LENGTH_SHORT).show();

                // Sync to Cloud
                String empType = "COORDINATOR".equals(currentRole) ? "LGU Employee" : ("WATCHMAN".equals(currentRole) ? "Security Personnel" : "Community Field Worker");
                com.lgu.attendancesystem.model.User cloudUser = new com.lgu.attendancesystem.model.User(loggedInUserId, newFullName, empType, currentRole, currentBrgyId, newBirthday, newAge, newContact, newAddress, newCivilStatus, currentPhotoPath, currentUsername, currentPassword);
                com.lgu.attendancesystem.network.ApiClient.getClient().updateUser("eq." + loggedInUserId, cloudUser).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.User>>() {
                    @Override
                    public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.User>> response) {
                        if (response.isSuccessful()) {
                            Toast.makeText(CoordinatorActivity.this, "Profile updated & synced to cloud!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(CoordinatorActivity.this, "Profile saved locally (cloud sync error: " + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override
                    public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                        Toast.makeText(CoordinatorActivity.this, "Profile saved locally (network offline)", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                Toast.makeText(this, "Failed to update profile locally.", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }
}
