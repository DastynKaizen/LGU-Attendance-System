package com.lgu.attendancesystem;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.app.DatePickerDialog;
import android.webkit.MimeTypeMap;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;

import com.lgu.attendancesystem.model.NotificationItem;
import com.squareup.picasso.Picasso;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WatchmanActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private int loggedInUserId;
    private String workerBarangayName = "";

    private LinearLayout layoutWatchmanContent;
    private Button btnTabShifts, btnTabMemos, btnTimeIn;
    private boolean isMemosTabActive = false;

    private static final int CAMERA_START_CODE = 101;
    private static final int CAMERA_RESUBMIT_CODE = 103;
    private String currentStatusFilter = "ALL";
    private long selectedLogIdForResubmit = -1;
    private String workerFullName = "";

    private File currentCameraPhotoFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_watchman);

        dbHelper = DatabaseHelper.getInstance(this);
        SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        loggedInUserId = (int) sharedPreferences.getLong("user_id", -1);
        workerFullName = sharedPreferences.getString("full_name", "Watchman");
        workerBarangayName = sharedPreferences.getString("barangay_name", "");

        layoutWatchmanContent = findViewById(R.id.layoutWatchmanContent);
        btnTabShifts = findViewById(R.id.btnTabShifts);
        btnTabMemos = findViewById(R.id.btnTabMemos);
        btnTimeIn = findViewById(R.id.btnTimeIn);
        Button btnLogout = findViewById(R.id.btnLogoutWatchman);
        Button btnEditProfile = findViewById(R.id.btnEditProfileWatchman);

        if (btnEditProfile != null) {
            btnEditProfile.setOnClickListener(v -> showEditProfileDialog());
        }

        Button btnWatchmanPayroll = findViewById(R.id.btnWatchmanPayroll);
        if (btnWatchmanPayroll != null) {
            btnWatchmanPayroll.setOnClickListener(v -> {
                Intent intent = new Intent(WatchmanActivity.this, WorkerPayrollActivity.class);
                startActivity(intent);
            });
        }

        fetchWorkerBarangay();

        View btnBell = findViewById(R.id.btnNotificationBellWatchman);
        View badgeView = findViewById(R.id.badgeNotificationWatchman);
        if (btnBell != null) {
            btnBell.setOnClickListener(v -> checkAndShowNotifications("Watchman", badgeView, true));
        }

        View btnHelp = findViewById(R.id.btnHelpWatchman);
        if (btnHelp != null) {
            btnHelp.setOnClickListener(v -> UiTourHelper.checkAndShowTour(WatchmanActivity.this, "Watchman", true));
        }

        loadCleanTray();
        updateShiftButtonState();
        checkAndShowNotifications("Watchman", badgeView, false);
        getWindow().getDecorView().post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                UiTourHelper.checkAndShowTour(WatchmanActivity.this, "Watchman", false);
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isMemosTabActive) {
                    isMemosTabActive = false;
                    setTabActive(btnTabShifts, btnTabMemos);
                    loadCleanTray();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (btnTabShifts != null) {
            btnTabShifts.setOnClickListener(v -> {
                isMemosTabActive = false;
                setTabActive(btnTabShifts, btnTabMemos);
                loadCleanTray();
            });
        }

        if (btnTabMemos != null) {
            btnTabMemos.setOnClickListener(v -> {
                isMemosTabActive = true;
                setTabActive(btnTabMemos, btnTabShifts);
                loadMemos();
            });
        }

        if (btnTimeIn != null) {
            btnTimeIn.setOnClickListener(v -> {
                Cursor cursor = dbHelper.getAttendanceForUser(loggedInUserId);
                boolean hasActiveShift = false;
                if (cursor != null && cursor.moveToFirst()) {
                    String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
                    String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));
                    cursor.close();

                    if (timeOut == null || timeOut.isEmpty()) {
                        hasActiveShift = true;
                        if (!"Approved".equalsIgnoreCase(approval)) {
                            new AlertDialog.Builder(this)
                                    .setTitle("🔒 HRMO Approval Required")
                                    .setMessage("Your initial Check-In shift is currently awaiting HRMO Admin approval. You cannot complete End Shift until HRMO Admin officially approves your start shift!")
                                    .setPositiveButton("OK", null)
                                    .show();
                            return;
                        }
                    }
                } else {
                    if (cursor != null) cursor.close();
                }

                if (hasActiveShift) {
                    checkAndLaunchCameraForShift();
                } else {
                    showShiftSelectionDialog();
                }
            });
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                sharedPreferences.edit().clear().apply();
                startActivity(new Intent(WatchmanActivity.this, MainActivity.class));
                finish();
            });
        }
    }

    private void showShiftSelectionDialog() {
        String[] shiftOptions = {"☀️ Day Shift (6:00 AM - 5:00 PM)", "🌙 Night Shift (5:00 PM - 5:00 AM)"};
        final String[] shiftValues = {"Watchman_Day_Shift", "Watchman_Night_Shift"};

        new AlertDialog.Builder(this)
                .setTitle("⏱️ Select Watchman Shift")
                .setSingleChoiceItems(shiftOptions, 0, null)
                .setPositiveButton("Proceed to Time In", (dialog, which) -> {
                    int selectedPosition = ((AlertDialog) dialog).getListView().getCheckedItemPosition();
                    if (selectedPosition < 0 || selectedPosition >= shiftValues.length) {
                        selectedPosition = 0;
                    }
                    String selectedShift = shiftValues[selectedPosition];
                    SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
                    sharedPreferences.edit().putString("pending_watchman_shift", selectedShift).apply();

                    checkAndLaunchCameraForShift();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void checkAndLaunchCameraForShift() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, CAMERA_START_CODE);
        } else {
            launchHighResCamera(CAMERA_START_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_START_CODE) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                launchHighResCamera(CAMERA_START_CODE);
            } else {
                Toast.makeText(this, "Camera and Location permissions are required to record shift.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void launchHighResCamera(int requestCode) {
        try {
            currentCameraPhotoFile = new File(getCacheDir(), "watchman_highres_" + System.currentTimeMillis() + ".jpg");
            Uri photoUri = FileProvider.getUriForFile(this, "com.lgu.attendancesystem.fileprovider", currentCameraPhotoFile);

            Intent cameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            cameraIntent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri);
            cameraIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(cameraIntent, requestCode);
        } catch (Exception e) {
            Log.e("WatchmanActivity", "Error launching high res camera", e);
            Intent fallback = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            startActivityForResult(fallback, requestCode);
        }
    }

    private void updateShiftButtonState() {
        if (btnTimeIn == null) return;
        Cursor cursor = dbHelper.getAttendanceForUser(loggedInUserId);
        if (cursor != null && cursor.moveToFirst()) {
            String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
            String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));

            if (timeOut == null || timeOut.isEmpty()) {
                if ("Approved".equalsIgnoreCase(approval)) {
                    btnTimeIn.setText("End Shift / Complete Shift");
                    btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#006C4C")));
                } else {
                    btnTimeIn.setText("End Shift (Awaiting HRMO Approval)");
                    btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F59E0B")));
                }
            } else {
                btnTimeIn.setText("Time In / Start Shift");
                btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#1B5E20")));
            }
            cursor.close();
        } else {
            if (cursor != null) cursor.close();
            btnTimeIn.setText("Time In / Start Shift");
            btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#1B5E20")));
        }
    }

    private void fetchWorkerBarangay() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT u.full_name, b.barangay_name FROM USERS u LEFT JOIN BARANGAYS b ON u.barangay_id = b.barangay_id WHERE u.user_id = ?", new String[]{String.valueOf(loggedInUserId)});
        if (cursor.moveToFirst()) {
            workerFullName = cursor.getString(0);
            workerBarangayName = cursor.getString(1) != null ? cursor.getString(1) : "";
        }
        cursor.close();
    }

    private void setTabActive(Button active, Button inactive) {
        inactive.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        inactive.setTextColor(Color.parseColor("#4B5563"));
        active.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#1B5E20")));
        active.setTextColor(Color.WHITE);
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
            Uri fileUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);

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
            if (downloadsDir != null && !downloadsDir.exists()) {
                boolean created = downloadsDir.mkdirs();
                if (!created) {
                    Log.w("WatchmanActivity", "Could not create downloads directory");
                }
            }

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
        layoutWatchmanContent.removeAllViews();
        Cursor cursor = dbHelper.getMemosForUser(workerBarangayName, "WATCHMAN");
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No announcements from HRMO.");
            empty.setPadding(0, 16, 0, 0);
            layoutWatchmanContent.addView(empty);
            return;
        }

        boolean shownPopup = false;
        do {
            String title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
            String message = cursor.getString(cursor.getColumnIndexOrThrow("message"));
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
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTitle.setTextColor(Color.parseColor("#111827"));
            card.addView(tvTitle);

            TextView tvMsg = new TextView(this);
            String fullMsg = (message != null ? message : "") + (eventDate != null ? "\n\nEvent Date: " + eventDate : "");
            tvMsg.setText(fullMsg);
            tvMsg.setTextSize(14);
            tvMsg.setPadding(0, 16, 0, 0);
            tvMsg.setTextColor(Color.parseColor("#4B5563"));
            card.addView(tvMsg);

            int targetBrgyIdx = cursor.getColumnIndex("target_barangay");
            int targetRoleIdx = cursor.getColumnIndex("target_role");
            String targetBrgy = targetBrgyIdx != -1 ? cursor.getString(targetBrgyIdx) : null;
            String targetRole = targetRoleIdx != -1 ? cursor.getString(targetRoleIdx) : null;

            final String fTitle = title;
            final String fMsg = message;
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
                attachmentBox.setGravity(android.view.Gravity.CENTER_VERTICAL);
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
                tvFileName.setTypeface(null, android.graphics.Typeface.BOLD);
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

            layoutWatchmanContent.addView(card);

            if (!shownPopup) {
                shownPopup = true;
                AlertDialog.Builder popupBuilder = new AlertDialog.Builder(this)
                        .setTitle("📢 New HRMO Announcement")
                        .setMessage("Title: " + title + "\n\n" + message + (attachmentName != null && !attachmentName.isEmpty() ? "\n\n📎 Attachment: " + attachmentName : ""))
                        .setPositiveButton("OK", null);
                if (attachmentPath != null && !attachmentPath.trim().isEmpty()) {
                    final String p = attachmentPath;
                    final String n = attachmentName;
                    popupBuilder.setNeutralButton("Open Attachment", (d, w) -> openOrDownloadFile(p, n));
                }
                popupBuilder.show();
            }
        } while (cursor.moveToNext());
        cursor.close();
    }

    private Button createFilterButton(String text, boolean isActive) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(12f);
        btn.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(30f);
        if (isActive) {
            bg.setColor(Color.parseColor("#1B5E20"));
            btn.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(2, Color.parseColor("#D1D5DB"));
            btn.setTextColor(Color.parseColor("#4B5563"));
        }
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 96, 1f);
        lp.setMargins(6, 0, 6, 16);
        btn.setLayoutParams(lp);
        return btn;
    }

    private void loadCleanTray() {
        layoutWatchmanContent.removeAllViews();

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, 8);

        Button btnFilterAll = createFilterButton("All Logs", "ALL".equalsIgnoreCase(currentStatusFilter));
        Button btnFilterApproved = createFilterButton("Approved", "APPROVED".equalsIgnoreCase(currentStatusFilter));
        Button btnFilterRejected = createFilterButton("Rejected", "REJECTED".equalsIgnoreCase(currentStatusFilter));

        btnFilterAll.setOnClickListener(v -> { currentStatusFilter = "ALL"; loadCleanTray(); });
        btnFilterApproved.setOnClickListener(v -> { currentStatusFilter = "APPROVED"; loadCleanTray(); });
        btnFilterRejected.setOnClickListener(v -> { currentStatusFilter = "REJECTED"; loadCleanTray(); });

        filterRow.addView(btnFilterAll);
        filterRow.addView(btnFilterApproved);
        filterRow.addView(btnFilterRejected);
        layoutWatchmanContent.addView(filterRow);

        Cursor cursor = dbHelper.getAttendanceForUser(loggedInUserId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No watchman shift records found.");
            empty.setPadding(0, 16, 0, 0);
            layoutWatchmanContent.addView(empty);
            return;
        }

        boolean hasMatchingDocs = false;

        do {
            long logId = cursor.getLong(cursor.getColumnIndexOrThrow("log_id"));
            String timeIn = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));
            String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
            String shiftType = cursor.getString(cursor.getColumnIndexOrThrow("shift_type"));
            String gps = cursor.getString(cursor.getColumnIndexOrThrow("gps_location"));
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("photo_path"));
            String timeOutPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("time_out_photo_path"));
            String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));
            if (approval == null) approval = "Pending Coordinator";

            int reasonIdx = cursor.getColumnIndex("rejection_reason");
            int roleIdx = cursor.getColumnIndex("action_by_role");
            String rejectionReason = reasonIdx != -1 ? cursor.getString(reasonIdx) : null;
            String actionByRole = roleIdx != -1 ? cursor.getString(roleIdx) : null;

            if ("APPROVED".equalsIgnoreCase(currentStatusFilter) && !"Approved".equalsIgnoreCase(approval)) {
                continue;
            }
            if ("REJECTED".equalsIgnoreCase(currentStatusFilter) && !"Rejected".equalsIgnoreCase(approval)) {
                continue;
            }

            hasMatchingDocs = true;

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
            boolean isCompleted = timeOut != null && !timeOut.isEmpty();
            TextView stageBadge = new TextView(this);
            stageBadge.setText(isCompleted ? "🏁 TIME_OUT / SHIFT COMPLETED" : "🟢 TIME_IN / START SHIFT");
            stageBadge.setTextSize(12);
            stageBadge.setTypeface(null, android.graphics.Typeface.BOLD);
            stageBadge.setTextColor(Color.WHITE);
            stageBadge.setPadding(24, 8, 24, 8);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(isCompleted ? Color.parseColor("#003300") : Color.parseColor("#006C4C"));
            badgeBg.setCornerRadius(16f);
            stageBadge.setBackground(badgeBg);
            card.addView(stageBadge);

            TextView tv = new TextView(this);
            String formattedType = (shiftType != null) ? shiftType.replace("_", " ") : "Watchman Duty";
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

            String info = "Shift: " + formattedType +
                    "\nStart Date/Time: " + (timeIn != null ? timeIn : "N/A") +
                    (isCompleted ? "\nEnd Date/Time: " + timeOut : "") +
                    "\nSite: " + (gps != null ? gps : "N/A");
            tv.setText(info);
            tv.setTextSize(14);
            tv.setTextColor(Color.parseColor("#111827"));
            tv.setTypeface(null, android.graphics.Typeface.BOLD);
            tv.setLineSpacing(4f, 1.2f);
            tv.setPadding(0, 16, 0, 0);
            card.addView(tv);

            TextView txtStatus = new TextView(this);
            String statusStr = "Status: " + approval.toUpperCase();
            txtStatus.setText(statusStr);
            txtStatus.setTextSize(12);
            txtStatus.setTypeface(null, android.graphics.Typeface.BOLD);
            txtStatus.setPadding(0, 16, 0, 0);

            if ("Approved".equalsIgnoreCase(approval)) {
                txtStatus.setTextColor(Color.parseColor("#1B5E20"));
            } else if (approval.contains("Pending") || approval.contains("Endorsed")) {
                txtStatus.setTextColor(Color.parseColor("#F59E0B"));
            } else {
                txtStatus.setTextColor(Color.parseColor("#EF4444"));
            }

            txtStatus.setGravity(android.view.Gravity.END);
            card.addView(txtStatus);

            // Check-In Photo
            if (photoPath != null && !photoPath.isEmpty()) {
                TextView lblStart = new TextView(this);
                lblStart.setText("📸 Check-In Photo (Start Shift):");
                lblStart.setTextColor(Color.parseColor("#1B5E20"));
                lblStart.setTypeface(null, android.graphics.Typeface.BOLD);
                lblStart.setPadding(0, 16, 0, 8);
                card.addView(lblStart);

                ImageView img = new ImageView(this);
                LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(-1, 400);
                imgLp.setMargins(0, 0, 0, 16);
                img.setLayoutParams(imgLp);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);

                if (photoPath.startsWith("http")) {
                    Picasso.get().load(photoPath).placeholder(R.drawable.ic_launcher_background).into(img);
                } else {
                    File file = new File(photoPath);
                    if (file.exists()) Picasso.get().load(file).into(img);
                }
                card.addView(img);
            }

            // End Shift Photo
            if (timeOutPhotoPath != null && !timeOutPhotoPath.isEmpty()) {
                TextView lblEnd = new TextView(this);
                lblEnd.setText("🏁 End Shift Photo (Complete Shift):");
                lblEnd.setTextColor(Color.parseColor("#006C4C"));
                lblEnd.setTypeface(null, android.graphics.Typeface.BOLD);
                lblEnd.setPadding(0, 16, 0, 8);
                card.addView(lblEnd);

                ImageView imgEnd = new ImageView(this);
                LinearLayout.LayoutParams imgLpEnd = new LinearLayout.LayoutParams(-1, 400);
                imgLpEnd.setMargins(0, 0, 0, 16);
                imgEnd.setLayoutParams(imgLpEnd);
                imgEnd.setScaleType(ImageView.ScaleType.CENTER_CROP);

                if (timeOutPhotoPath.startsWith("http")) {
                    Picasso.get().load(timeOutPhotoPath).placeholder(R.drawable.ic_launcher_background).into(imgEnd);
                } else {
                    File fileEnd = new File(timeOutPhotoPath);
                    if (fileEnd.exists()) Picasso.get().load(fileEnd).into(imgEnd);
                }
                card.addView(imgEnd);
            }

            if ("Rejected".equalsIgnoreCase(approval)) {
                LinearLayout reasonBox = new LinearLayout(this);
                reasonBox.setOrientation(LinearLayout.VERTICAL);
                reasonBox.setPadding(24, 20, 24, 20);

                GradientDrawable reasonBg = new GradientDrawable();
                reasonBg.setColor(Color.parseColor("#FEE2E2"));
                reasonBg.setCornerRadius(20f);
                reasonBg.setStroke(2, Color.parseColor("#FCA5A5"));
                reasonBox.setBackground(reasonBg);

                LinearLayout.LayoutParams reasonParams = new LinearLayout.LayoutParams(-1, -2);
                reasonParams.setMargins(0, 16, 0, 0);
                reasonBox.setLayoutParams(reasonParams);

                TextView tvReasonHeader = new TextView(this);
                String actor = (actionByRole != null && !actionByRole.isEmpty()) ? actionByRole.toUpperCase(Locale.ROOT) : "COORDINATOR / HRMO";
                tvReasonHeader.setText("❌ REJECTED BY " + actor);
                tvReasonHeader.setTextSize(12);
                tvReasonHeader.setTypeface(null, android.graphics.Typeface.BOLD);
                tvReasonHeader.setTextColor(Color.parseColor("#DC2626"));

                TextView tvReasonBody = new TextView(this);
                String displayReason = (rejectionReason != null && !rejectionReason.trim().isEmpty()) ? rejectionReason : "Shift proof photo or details rejected. Please retake photo.";
                tvReasonBody.setText("⚠️ Reason: " + displayReason);
                tvReasonBody.setTextSize(13);
                tvReasonBody.setTextColor(Color.parseColor("#991B1B"));
                tvReasonBody.setPadding(0, 4, 0, 0);

                reasonBox.addView(tvReasonHeader);
                reasonBox.addView(tvReasonBody);
                card.addView(reasonBox);

                LinearLayout actionLayout = new LinearLayout(this);
                actionLayout.setOrientation(LinearLayout.HORIZONTAL);
                actionLayout.setPadding(0, 24, 0, 0);

                GradientDrawable btnResubmitBg = new GradientDrawable();
                btnResubmitBg.setColor(Color.parseColor("#1B5E20"));
                btnResubmitBg.setCornerRadius(20f);
                Button btnResubmit = new Button(this);
                btnResubmit.setText("📷 Retake Photo & Resubmit");
                btnResubmit.setBackground(btnResubmitBg);
                btnResubmit.setTextColor(Color.WHITE);
                btnResubmit.setTextSize(11f);
                btnResubmit.setAllCaps(false);
                LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, 110, 1.2f);
                bp1.setMargins(0, 0, 12, 0);
                btnResubmit.setLayoutParams(bp1);
                btnResubmit.setOnClickListener(v -> {
                    selectedLogIdForResubmit = logId;
                    if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_RESUBMIT_CODE);
                    } else {
                        launchHighResCamera(CAMERA_RESUBMIT_CODE);
                    }
                });

                GradientDrawable btnDeleteBg = new GradientDrawable();
                btnDeleteBg.setColor(Color.parseColor("#D32F2F"));
                btnDeleteBg.setCornerRadius(20f);
                Button btnDelete = new Button(this);
                btnDelete.setText("🗑️ Delete");
                btnDelete.setBackground(btnDeleteBg);
                btnDelete.setTextColor(Color.WHITE);
                btnDelete.setTextSize(11f);
                btnDelete.setAllCaps(false);
                LinearLayout.LayoutParams bp2 = new LinearLayout.LayoutParams(0, 110, 0.8f);
                btnDelete.setLayoutParams(bp2);
                btnDelete.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Delete Record?")
                        .setMessage("Are you sure you want to delete this rejected log?")
                        .setPositiveButton("Delete", (dialog, which) -> {
                            dbHelper.deleteAttendanceLog(logId);
                            Toast.makeText(this, "Log deleted.", Toast.LENGTH_SHORT).show();
                            loadCleanTray();
                            updateShiftButtonState();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

                actionLayout.addView(btnResubmit);
                actionLayout.addView(btnDelete);
                card.addView(actionLayout);
            }

            layoutWatchmanContent.addView(card);
        } while (cursor.moveToNext());

        cursor.close();

        if (!hasMatchingDocs) {
            TextView empty = new TextView(this);
            empty.setText("No " + currentStatusFilter.toLowerCase() + " records found.");
            empty.setPadding(0, 16, 0, 0);
            layoutWatchmanContent.addView(empty);
        }
    }



    private String getCurrentDateTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        return sdf.format(new Date());
    }

    private void checkAndShowNotifications(String role, View badgeView, boolean openSheetOnClick) {
        List<NotificationItem> items = new ArrayList<>();
        SharedPreferences prefs = getSharedPreferences("LGU_Notifications", MODE_PRIVATE);

        Cursor attCursor = dbHelper.getAttendanceForUser(loggedInUserId);
        if (attCursor != null && attCursor.moveToFirst()) {
            String timeOut = attCursor.getString(attCursor.getColumnIndexOrThrow("time_out"));
            String approval = attCursor.getString(attCursor.getColumnIndexOrThrow("hrmo_approval"));
            long logId = attCursor.getLong(attCursor.getColumnIndexOrThrow("log_id"));
            attCursor.close();

            if ((timeOut == null || timeOut.isEmpty()) && "Approved".equalsIgnoreCase(approval)) {
                boolean read = prefs.getBoolean("read_shift_approved_" + logId, false);
                items.add(new NotificationItem("shift_approved_" + logId, "Check-In Approved by HRMO", "Your Check-In shift has been officially APPROVED by HRMO Admin! You are now good to proceed with your End Shift.", "Action Ready", "SHIFT", read));
            }
        } else {
            if (attCursor != null) attCursor.close();
        }

        Cursor dtrCursor = dbHelper.getDtrForUser(loggedInUserId);
        if (dtrCursor != null) {
            while (dtrCursor.moveToNext()) {
                String status = dtrCursor.getString(dtrCursor.getColumnIndexOrThrow("status"));
                if ("APPROVED".equalsIgnoreCase(status) || "APPROVED_PAYROLL".equalsIgnoreCase(status)) {
                    boolean read = prefs.getBoolean("read_payslip_" + loggedInUserId, false);
                    items.add(new NotificationItem("payslip_" + loggedInUserId, "New Approved Payslip", "Your LGU payslip has been approved by HRMO and is ready to view!", "Recent", "PAYSLIP", read));
                    break;
                }
            }
            dtrCursor.close();
        }

        Cursor memoCursor = dbHelper.getMemosForUser(workerBarangayName, role);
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
                checkAndShowNotifications(role, badgeView, false);
            });
        }
    }

    private interface OnPhotoUploadedCallback {
        void onUploaded(String photoUrl);
    }

    private void uploadPhotoToImgBBAndExecute(String localPhotoPath, OnPhotoUploadedCallback callback) {
        if (localPhotoPath == null || localPhotoPath.isEmpty() || localPhotoPath.startsWith("http://") || localPhotoPath.startsWith("https://")) {
            callback.onUploaded(localPhotoPath != null ? localPhotoPath : "");
            return;
        }

        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(localPhotoPath, options);

            int reqWidth = 1024;
            int reqHeight = 1024;
            int inSampleSize = 1;
            if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
                final int halfHeight = options.outHeight / 2;
                final int halfWidth = options.outWidth / 2;
                while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2;
                }
            }
            options.inJustDecodeBounds = false;
            options.inSampleSize = inSampleSize;
            Bitmap bitmap = BitmapFactory.decodeFile(localPhotoPath, options);

            if (bitmap == null) {
                callback.onUploaded(localPhotoPath);
                return;
            }

            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64Image = android.util.Base64.encodeToString(imageBytes, android.util.Base64.DEFAULT);

            com.lgu.attendancesystem.network.ImgBBApi api = com.lgu.attendancesystem.network.ImgBBClient.getClient().create(com.lgu.attendancesystem.network.ImgBBApi.class);
            api.uploadImage(com.lgu.attendancesystem.network.ImgBBClient.API_KEY, base64Image).enqueue(new retrofit2.Callback<>() {
                @Override
                public void onResponse(retrofit2.Call<com.lgu.attendancesystem.network.ImgBBResponse> call, retrofit2.Response<com.lgu.attendancesystem.network.ImgBBResponse> response) {
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess() && response.body().getData() != null && response.body().getData().getUrl() != null) {
                        callback.onUploaded(response.body().getData().getUrl());
                    } else {
                        callback.onUploaded(localPhotoPath);
                    }
                }

                @Override
                public void onFailure(retrofit2.Call<com.lgu.attendancesystem.network.ImgBBResponse> call, Throwable t) {
                    callback.onUploaded(localPhotoPath);
                }
            });
        } catch (Exception e) {
            callback.onUploaded(localPhotoPath);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        File capturedFile = (currentCameraPhotoFile != null && currentCameraPhotoFile.exists() && currentCameraPhotoFile.length() > 0) ? currentCameraPhotoFile : null;

        if (requestCode == CAMERA_RESUBMIT_CODE && resultCode == RESULT_OK) {
            try {
                String photoPath = "";
                if (capturedFile != null) {
                    photoPath = capturedFile.getAbsolutePath();
                } else if (data != null && data.getExtras() != null) {
                    Bitmap imageBitmap = (Bitmap) data.getExtras().get("data");
                    if (imageBitmap != null) {
                        File photoFile = new File(getCacheDir(), "resubmit_" + System.currentTimeMillis() + ".jpg");
                        FileOutputStream fos = new FileOutputStream(photoFile);
                        imageBitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                        fos.close();
                        photoPath = photoFile.getAbsolutePath();
                    }
                }

                if (!photoPath.isEmpty() && selectedLogIdForResubmit != -1) {
                    Toast.makeText(this, "Uploading photo to cloud...", Toast.LENGTH_SHORT).show();
                    uploadPhotoToImgBBAndExecute(photoPath, cloudPhotoUrl -> {
                        String now = getCurrentDateTime();
                        dbHelper.resubmitAttendanceLog(selectedLogIdForResubmit, cloudPhotoUrl, now);
                        Toast.makeText(WatchmanActivity.this, "📸 Photo Resubmitted & Synced to Cloud!", Toast.LENGTH_LONG).show();
                        selectedLogIdForResubmit = -1;
                        loadCleanTray();
                        updateShiftButtonState();
                    });
                }
            } catch (Exception e) {
                Log.e("WatchmanActivity", "Error resubmitting photo", e);
            }
        }

        if (requestCode == CAMERA_START_CODE && resultCode == RESULT_OK) {
            try {
                String photoPath = "";
                if (capturedFile != null) {
                    photoPath = capturedFile.getAbsolutePath();
                } else if (data != null && data.getExtras() != null) {
                    Bitmap imageBitmap = (Bitmap) data.getExtras().get("data");
                    if (imageBitmap != null) {
                        File photoFile = new File(getCacheDir(), "watchman_" + System.currentTimeMillis() + ".jpg");
                        FileOutputStream fos = new FileOutputStream(photoFile);
                        imageBitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                        fos.close();
                        photoPath = photoFile.getAbsolutePath();
                    }
                }

                if (!photoPath.isEmpty()) {
                    final String localPath = photoPath;
                    Toast.makeText(this, "Uploading photo to cloud...", Toast.LENGTH_SHORT).show();
                    uploadPhotoToImgBBAndExecute(localPath, cloudPhotoUrl -> {
                        String now = getCurrentDateTime();
                        Cursor cursor = dbHelper.getAttendanceForUser(loggedInUserId);
                        boolean hasActiveApprovedShift = false;
                        long activeLogId = -1;

                        if (cursor != null && cursor.moveToFirst()) {
                            String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
                            String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));
                            if ((timeOut == null || timeOut.isEmpty()) && "Approved".equalsIgnoreCase(approval)) {
                                hasActiveApprovedShift = true;
                                activeLogId = cursor.getLong(cursor.getColumnIndexOrThrow("log_id"));
                            }
                            cursor.close();
                        } else {
                            if (cursor != null) cursor.close();
                        }

                        final boolean isEndShift = hasActiveApprovedShift && activeLogId != -1;
                        final long targetLogId = activeLogId;

                        GpsLocationHelper.captureFormattedLocationAsync(WatchmanActivity.this, workerBarangayName, capturedLocation -> {
                            if (isEndShift) {
                                dbHelper.updateAttendanceTimeOut(targetLogId, now, cloudPhotoUrl);

                                // SYNC END SHIFT TO SUPABASE CLOUD (PATCH existing row)
                                java.util.Map<String, Object> updates = new java.util.HashMap<>();
                                updates.put("time_out", now);
                                updates.put("time_out_photo_path", cloudPhotoUrl);
                                updates.put("hrmo_approval", "Pending Coordinator");

                                com.lgu.attendancesystem.network.ApiClient.getClient().updateAttendanceLog("eq." + targetLogId, updates).enqueue(new retrofit2.Callback<>() {
                                    @Override public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.Attendance>> response) {}
                                    @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, Throwable t) {}
                                });

                                Toast.makeText(WatchmanActivity.this, "🎉 End Shift Submitted & Photo Uploaded!", Toast.LENGTH_LONG).show();
                            } else {
                                SharedPreferences prefs = getSharedPreferences("LGU_Session", MODE_PRIVATE);
                                String chosenShift = prefs.getString("pending_watchman_shift", "Watchman_Day_Shift");

                                dbHelper.insertAttendance(loggedInUserId, now, null, chosenShift, capturedLocation, cloudPhotoUrl, "Pending Coordinator");
                                long dtrId = dbHelper.createOrUpdatePendingDtr(loggedInUserId, now, 8.0);

                                // SYNC START SHIFT TO SUPABASE CLOUD (POST new row)
                                com.lgu.attendancesystem.model.Attendance startLog = new com.lgu.attendancesystem.model.Attendance(null, (long) loggedInUserId, workerFullName, "WATCHMAN", workerBarangayName, now, null, capturedLocation, cloudPhotoUrl, null, chosenShift, "Pending Coordinator");
                                com.lgu.attendancesystem.network.ApiClient.getClient().submitAttendance(startLog).enqueue(new retrofit2.Callback<>() {
                                    @Override
                                    public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.Attendance>> response) {
                                        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                                            com.lgu.attendancesystem.model.Attendance created = response.body().get(0);
                                            if (created.getLogIdLong() != null) {
                                                dbHelper.upsertAttendanceWithDetails(created.getLogIdLong(), loggedInUserId, now, created.getTimeOut(), created.getShiftType(), created.getGpsLocation(), created.getPhotoPath(), created.getTimeOutPhotoPath(), created.getHrmoApproval());
                                            }
                                        }
                                    }
                                    @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, Throwable t) {}
                                });

                                if (dtrId > 0) {
                                    com.lgu.attendancesystem.model.DtrRecord dtrRecord = new com.lgu.attendancesystem.model.DtrRecord((int) dtrId, loggedInUserId, now, now, 8.0, "PENDING", 0, 0);
                                    com.lgu.attendancesystem.network.ApiClient.getClient().submitDtrRecord(dtrRecord).enqueue(new retrofit2.Callback<>() {
                                        @Override public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> response) {}
                                        @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> call, Throwable t) {}
                                    });
                                }

                                Toast.makeText(WatchmanActivity.this, "Shift Logged & Photo Uploaded Successfully!", Toast.LENGTH_LONG).show();
                            }

                            setTabActive(btnTabShifts, btnTabMemos);
                            loadCleanTray();
                            updateShiftButtonState();
                        });
                    });
                }
            } catch (Exception e) {
                Log.e("WatchmanActivity", "Error processing camera result", e);
            }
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

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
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

        ScrollView scrollView = new ScrollView(this);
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

                workerFullName = newFullName;
                loadCleanTray();
                Toast.makeText(this, "Profile saved locally!", Toast.LENGTH_SHORT).show();

                // Sync to Cloud
                String empType = "COORDINATOR".equals(currentRole) ? "LGU Employee" : ("WATCHMAN".equals(currentRole) ? "Security Personnel" : "Community Field Worker");
                com.lgu.attendancesystem.model.User cloudUser = new com.lgu.attendancesystem.model.User((long) loggedInUserId, newFullName, empType, currentRole, currentBrgyId, newBirthday, newAge, newContact, newAddress, newCivilStatus, currentPhotoPath, currentUsername, currentPassword);
                com.lgu.attendancesystem.network.ApiClient.getClient().updateUser("eq." + loggedInUserId, cloudUser).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.User>>() {
                    @Override
                    public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.User>> response) {
                        if (response.isSuccessful()) {
                            Toast.makeText(WatchmanActivity.this, "Profile updated & synced to cloud!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(WatchmanActivity.this, "Profile saved locally (cloud sync error: " + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override
                    public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                        Toast.makeText(WatchmanActivity.this, "Profile saved locally (network offline)", Toast.LENGTH_SHORT).show();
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
