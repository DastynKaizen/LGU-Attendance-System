package com.lgu.attendancesystem;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
    private Location lastLocation = null;

    private LinearLayout layoutWatchmanContent;
    private Button btnTabShifts, btnTabMemos, btnTimeIn;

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

        Button btnWatchmanPayroll = findViewById(R.id.btnWatchmanPayroll);
        if (btnWatchmanPayroll != null) {
            btnWatchmanPayroll.setOnClickListener(v -> {
                Intent intent = new Intent(WatchmanActivity.this, WorkerPayrollActivity.class);
                startActivity(intent);
            });
        }

        fetchWorkerBarangay();
        fetchLastKnownLocation();

        View btnBell = findViewById(R.id.btnNotificationBellWatchman);
        View badgeView = findViewById(R.id.badgeNotificationWatchman);
        if (btnBell != null) {
            btnBell.setOnClickListener(v -> checkAndShowNotifications("Watchman", badgeView, true));
        }

        loadCleanTray();
        updateShiftButtonState();
        checkAndShowNotifications("Watchman", badgeView, false);

        btnTabShifts.setOnClickListener(v -> {
            setTabActive(btnTabShifts, btnTabMemos);
            loadCleanTray();
        });

        btnTabMemos.setOnClickListener(v -> {
            setTabActive(btnTabMemos, btnTabShifts);
            loadMemos();
        });

        btnTimeIn.setOnClickListener(v -> {
            Cursor cursor = dbHelper.getAttendanceForUser(loggedInUserId);
            if (cursor != null && cursor.moveToFirst()) {
                String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
                String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));
                cursor.close();

                if (timeOut == null || timeOut.isEmpty()) {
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
        });

        btnLogout.setOnClickListener(v -> {
            sharedPreferences.edit().clear().apply();
            startActivity(new Intent(WatchmanActivity.this, MainActivity.class));
            finish();
        });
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
                btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#0093E9")));
            }
            cursor.close();
        } else {
            if (cursor != null) cursor.close();
            btnTimeIn.setText("Time In / Start Shift");
            btnTimeIn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#0093E9")));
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
        active.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#0093E9")));
        active.setTextColor(Color.WHITE);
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

            layoutWatchmanContent.addView(card);

            if (!shownPopup) {
                shownPopup = true;
                new AlertDialog.Builder(this)
                        .setTitle("📢 New HRMO Announcement")
                        .setMessage("Title: " + title + "\n\n" + message)
                        .setPositiveButton("OK", null)
                        .show();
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
            bg.setColor(Color.parseColor("#0093E9"));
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
            badgeBg.setColor(isCompleted ? Color.parseColor("#1565C0") : Color.parseColor("#006C4C"));
            badgeBg.setCornerRadius(16f);
            stageBadge.setBackground(badgeBg);
            card.addView(stageBadge);

            TextView tv = new TextView(this);
            String info = "Shift: " + (shiftType != null ? shiftType.replace("_", " ") : "Watchman Duty") +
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
                txtStatus.setTextColor(Color.parseColor("#0093E9"));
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
                lblStart.setTextColor(Color.parseColor("#0093E9"));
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
                LinearLayout actionLayout = new LinearLayout(this);
                actionLayout.setOrientation(LinearLayout.HORIZONTAL);
                actionLayout.setPadding(0, 24, 0, 0);

                GradientDrawable btnResubmitBg = new GradientDrawable();
                btnResubmitBg.setColor(Color.parseColor("#0093E9"));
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
                long currentLogId = logId;
                btnResubmit.setOnClickListener(v -> {
                    selectedLogIdForResubmit = currentLogId;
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
                btnDelete.setOnClickListener(v -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Delete Record?")
                            .setMessage("Are you sure you want to delete this rejected log?")
                            .setPositiveButton("Delete", (dialog, which) -> {
                                dbHelper.deleteAttendanceLog(currentLogId);
                                Toast.makeText(this, "Log deleted.", Toast.LENGTH_SHORT).show();
                                loadCleanTray();
                                updateShiftButtonState();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                });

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

    private void fetchLastKnownLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (locationManager != null) {
                try {
                    Location gpsLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                    Location netLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                    if (gpsLoc != null && netLoc != null) {
                        lastLocation = gpsLoc.getTime() > netLoc.getTime() ? gpsLoc : netLoc;
                    } else {
                        lastLocation = gpsLoc != null ? gpsLoc : netLoc;
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    private String captureFormattedLocation(String defaultPrefix) {
        fetchLastKnownLocation();
        if (lastLocation != null) {
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(lastLocation.getLatitude(), lastLocation.getLongitude(), 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address addr = addresses.get(0);
                    String feature = addr.getThoroughfare() != null ? addr.getThoroughfare() + ", " : "";
                    String locality = addr.getLocality() != null ? addr.getLocality() : workerBarangayName;
                    return String.format(Locale.getDefault(), "📍 %s%s (%.4f° N, %.4f° E)", feature, locality, lastLocation.getLatitude(), lastLocation.getLongitude());
                }
            } catch (Exception ignored) {}
            return String.format(Locale.getDefault(), "📍 %s (%.4f° N, %.4f° E)", workerBarangayName, lastLocation.getLatitude(), lastLocation.getLongitude());
        }
        return "📍 " + workerBarangayName + ", Valencia City";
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
                    String now = getCurrentDateTime();
                    dbHelper.resubmitAttendanceLog(selectedLogIdForResubmit, photoPath, now);
                    Toast.makeText(this, "📸 High-Res Photo Resubmitted! Sent back to Coordinator & HRMO Admin for approval.", Toast.LENGTH_LONG).show();
                    selectedLogIdForResubmit = -1;
                    loadCleanTray();
                    updateShiftButtonState();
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

                    if (hasActiveApprovedShift && activeLogId != -1) {
                        dbHelper.updateAttendanceTimeOut(activeLogId, now, photoPath);

                        // SYNC END SHIFT TO SUPABASE CLOUD
                        com.lgu.attendancesystem.model.Attendance endLog = new com.lgu.attendancesystem.model.Attendance((int) activeLogId, String.valueOf(loggedInUserId), workerFullName, "WATCHMAN", workerBarangayName, now, now, captureFormattedLocation("📍 End Shift Site"), photoPath, photoPath, "TIME_OUT", "Pending Coordinator");
                        com.lgu.attendancesystem.network.ApiClient.getClient().submitAttendance(endLog).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.Attendance>>() {
                            @Override public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.Attendance>> response) {}
                            @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, Throwable t) {}
                        });

                        Toast.makeText(this, "🎉 End Shift Submitted! Awaiting Coordinator & HRMO Admin approval.", Toast.LENGTH_LONG).show();
                    } else {
                        String checkInLocation = captureFormattedLocation("📍 Shift Site");
                        dbHelper.insertAttendance(loggedInUserId, now, null, "Watchman_Duty", checkInLocation, photoPath, "Pending Coordinator");
                        dbHelper.insertDtrRecord(loggedInUserId, now, now, 8.0, "PENDING");

                        // SYNC START SHIFT TO SUPABASE CLOUD
                        com.lgu.attendancesystem.model.Attendance startLog = new com.lgu.attendancesystem.model.Attendance(0, String.valueOf(loggedInUserId), workerFullName, "WATCHMAN", workerBarangayName, now, null, checkInLocation, photoPath, null, "TIME_IN", "Pending Coordinator");
                        com.lgu.attendancesystem.network.ApiClient.getClient().submitAttendance(startLog).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.Attendance>>() {
                            @Override public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.Attendance>> response) {}
                            @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.Attendance>> call, Throwable t) {}
                        });

                        Toast.makeText(this, "Shift Logged Successfully! Awaiting Coordinator & HRMO Admin approval.", Toast.LENGTH_LONG).show();
                    }

                    setTabActive(btnTabShifts, btnTabMemos);
                    loadCleanTray();
                    updateShiftButtonState();
                }
            } catch (Exception e) {
                Log.e("WatchmanActivity", "Error processing camera result", e);
            }
        }
    }
}
