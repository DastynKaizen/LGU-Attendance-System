package com.lgu.attendancesystem;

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
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.lgu.attendancesystem.model.Attendance;
import com.lgu.attendancesystem.model.NotificationItem;
import com.lgu.attendancesystem.network.ApiClient;
import com.squareup.picasso.Picasso;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

        fetchCoordinatorBarangay(tvTitle);
        loadMemos();
        syncCloudAttendanceData();

        View btnBell = findViewById(R.id.btnNotificationBellCoord);
        View badgeView = findViewById(R.id.badgeNotificationCoord);
        if (btnBell != null) {
            btnBell.setOnClickListener(v -> checkAndShowNotifications("Barangay Coordinator", badgeView, true));
        }
        checkAndShowNotifications("Barangay Coordinator", badgeView, false);

        Button btnVerifyDtrs = findViewById(R.id.btnVerifyDtrs);
        if (btnVerifyDtrs != null) {
            btnVerifyDtrs.setOnClickListener(v -> {
                Intent intent = new Intent(CoordinatorActivity.this, CoordinatorDtrActivity.class);
                startActivity(intent);
            });
        }

        btnTabAnnouncements.setOnClickListener(v -> {
            setTabActive(btnTabAnnouncements, btnTabLogs, btnTabWorkers);
            loadMemos();
        });

        btnTabLogs.setOnClickListener(v -> {
            setTabActive(btnTabLogs, btnTabAnnouncements, btnTabWorkers);
            loadShiftLogs();
        });

        btnTabWorkers.setOnClickListener(v -> {
            setTabActive(btnTabWorkers, btnTabAnnouncements, btnTabLogs);
            syncCloudWorkersAndLoadRoster();
        });

        btnLogout.setOnClickListener(v -> {
            sharedPreferences.edit().clear().apply();
            startActivity(new Intent(CoordinatorActivity.this, MainActivity.class));
            finish();
        });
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
        ApiClient.getClient().getAttendanceLogs().enqueue(new Callback<List<Attendance>>() {
            @Override
            public void onResponse(Call<List<Attendance>> call, Response<List<Attendance>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (Attendance att : response.body()) {
                        long userId = 1;
                        try { userId = Long.parseLong(att.getUserId()); } catch (Exception ignored) {}
                        dbHelper.insertAttendance(userId, att.getTimestamp(), att.getTimeOut(), att.getType(), att.getLocation(), att.getPhotoUrl(), att.getStatus());
                    }
                }
                loadShiftLogs();
            }

            @Override
            public void onFailure(Call<List<Attendance>> call, Throwable t) {
                loadShiftLogs();
            }
        });
    }

    private void updateLogStatus(int logId, String newStatus) {
        dbHelper.updateAttendanceApproval(logId, newStatus);
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus);
        ApiClient.getClient().updateAttendanceStatus("eq." + logId, updates).enqueue(new Callback<List<Attendance>>() {
            @Override public void onResponse(Call<List<Attendance>> call, Response<List<Attendance>> response) {}
            @Override public void onFailure(Call<List<Attendance>> call, Throwable t) {}
        });
        Toast.makeText(this, "Log " + newStatus, Toast.LENGTH_SHORT).show();
        loadShiftLogs();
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
        active.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#0093E9")));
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
                        dbHelper.upsertUser(user.getFullName(), user.getRoleCode(), (int) user.getBarangayId(), user.getAge(), user.getAddress(), user.getProfilePhotoPath(), user.getUsername(), user.getPasswordHash());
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
            int age = cursor.getInt(cursor.getColumnIndexOrThrow("age"));
            String address = cursor.getString(cursor.getColumnIndexOrThrow("address"));
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("profile_photo_path"));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPadding(32, 40, 32, 40);
            card.setGravity(Gravity.CENTER_VERTICAL);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(48f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 32);
            card.setLayoutParams(params);

            ImageView imgProfile = new ImageView(this);
            LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(160, 160);
            imgParams.setMargins(0, 0, 32, 0);
            imgProfile.setLayoutParams(imgParams);
            imgProfile.setScaleType(ImageView.ScaleType.CENTER_CROP);

            GradientDrawable imgBorder = new GradientDrawable();
            imgBorder.setShape(GradientDrawable.OVAL);
            imgBorder.setStroke(4, Color.parseColor("#0093E9"));
            imgProfile.setBackground(imgBorder);
            imgProfile.setClipToOutline(true);

            if (photoPath != null && !photoPath.isEmpty()) {
                if (photoPath.startsWith("http://") || photoPath.startsWith("https://")) {
                    Picasso.get().load(photoPath).placeholder(android.R.drawable.ic_menu_camera).into(imgProfile);
                } else {
                    File imgFile = new File(photoPath);
                    if (imgFile.exists()) {
                        loadImageAsync(imgFile.getAbsolutePath(), imgProfile, 150);
                    } else {
                        imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
                    }
                }
                imgProfile.setOnClickListener(v -> showFullScreenImageDialog(photoPath));
            } else {
                imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
            }

            card.addView(imgProfile);

            TextView tv = new TextView(this);
            tv.setText(name + "\n" + (role != null ? role.replace("_", " ") : "Worker") +
                    "\nAddress: " + (address != null ? address : "N/A") +
                    "\nAge: " + age + " yrs");
            tv.setTextColor(Color.parseColor("#4B5563"));
            tv.setTextSize(14);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setLineSpacing(4f, 1.2f);
            card.addView(tv);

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
            badgeBg.setColor(isCompleted ? Color.parseColor("#1565C0") : Color.parseColor("#006C4C"));
            badgeBg.setCornerRadius(16f);
            stageBadge.setBackground(badgeBg);
            card.addView(stageBadge);

            TextView tv = new TextView(this);
            tv.setText("👤 Worker: " + name +
                    "\nType: " + (shiftType != null ? shiftType.replace("_", " ") : "Shift") +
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
                lblStart.setTextColor(Color.parseColor("#0093E9"));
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
                    txtStatus.setTextColor(Color.parseColor("#0093E9"));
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

        boolean shownPopup = false;
        do {
            String title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
            String msg = cursor.getString(cursor.getColumnIndexOrThrow("message"));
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
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextColor(Color.parseColor("#111827"));

            TextView tvMsg = new TextView(this);
            tvMsg.setText((msg != null ? msg : "") + (eventDate != null ? "\n\nEvent Date: " + eventDate : ""));
            tvMsg.setTextSize(14);
            tvMsg.setPadding(0, 16, 0, 0);
            tvMsg.setTextColor(Color.parseColor("#4B5563"));

            card.addView(tvTitle);
            card.addView(tvMsg);
            layoutContent.addView(card);

            if (!shownPopup) {
                shownPopup = true;
                new android.app.AlertDialog.Builder(this)
                        .setTitle("📢 New HRMO Announcement")
                        .setMessage("Title: " + title + "\n\n" + msg)
                        .setPositiveButton("OK", null)
                        .show();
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
                checkAndShowNotifications(role, badgeView, false);
            });
        }
    }
}
