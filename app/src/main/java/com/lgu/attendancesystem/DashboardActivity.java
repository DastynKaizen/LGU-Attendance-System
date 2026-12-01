package com.lgu.attendancesystem;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ContentValues;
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
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private LinearLayout layoutContentContainer;
    private View layoutTabs;
    private Button btnTabEndorsed, btnTabApproved, btnTabRejected, btnTabTeam, btnBackToBarangays;
    private String currentViewBarangay = null;
    private String currentStatusFilter = "Endorsed";
    private ArrayList<String> barangayList;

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
        setContentView(R.layout.activity_dashboard);

        dbHelper = DatabaseHelper.getInstance(this);
        layoutContentContainer = findViewById(R.id.layoutContentContainer);
        layoutTabs = findViewById(R.id.layoutTabs);
        btnTabEndorsed = findViewById(R.id.btnTabEndorsed);
        btnTabApproved = findViewById(R.id.btnTabApproved);
        btnTabRejected = findViewById(R.id.btnTabRejected);
        btnTabTeam = findViewById(R.id.btnTabTeam);
        btnBackToBarangays = findViewById(R.id.btnBackToBarangays);
        View btnLogout = findViewById(R.id.btnLogoutDashboard);
        Button btnCreateMemo = findViewById(R.id.btnCreateMemo);

        loadBarangayList();
        syncCloudAttendanceData();

        View btnBell = findViewById(R.id.btnNotificationBellDashboard);
        View badgeView = findViewById(R.id.badgeNotificationDashboard);
        if (btnBell != null) {
            btnBell.setOnClickListener(v -> checkAndShowNotifications("HRMO Admin", badgeView, true));
        }
        checkAndShowNotifications("HRMO Admin", badgeView, false);

        View navMemos = findViewById(R.id.navMemos);
        View navDirectory = findViewById(R.id.navDirectory);
        View navGallery = findViewById(R.id.navGallery);
        View navMap = findViewById(R.id.navMap);

        if (navMemos != null) navMemos.setOnClickListener(v -> showMemoDialog());
        if (navDirectory != null) navDirectory.setOnClickListener(v -> {
            TextView tvTitle = findViewById(R.id.tvTitle);
            if (tvTitle != null) tvTitle.setText("Command Center");
            btnBackToBarangays.setVisibility(View.GONE);
            layoutTabs.setVisibility(View.GONE);
            loadBarangayDirectory();
        });
        if (navGallery != null) navGallery.setOnClickListener(v -> loadGalleryView());
        if (navMap != null) navMap.setOnClickListener(v -> loadLocationsView());

        if (btnCreateMemo != null) btnCreateMemo.setOnClickListener(v -> showMemoDialog());

        Button btnLvl2Payroll = findViewById(R.id.btnLvl2Payroll);
        if (btnLvl2Payroll != null) {
            btnLvl2Payroll.setOnClickListener(v -> {
                Intent intent = new Intent(DashboardActivity.this, HrmoPayrollActivity.class);
                startActivity(intent);
            });
        }

        btnBackToBarangays.setOnClickListener(v -> {
            TextView tvTitle = findViewById(R.id.tvTitle);
            if (tvTitle != null) tvTitle.setText("Command Center");
            currentViewBarangay = null;
            btnBackToBarangays.setVisibility(View.GONE);
            layoutTabs.setVisibility(View.GONE);
            loadBarangayDirectory();
        });

        btnTabEndorsed.setOnClickListener(v -> { currentStatusFilter = "Endorsed"; setTabActive(btnTabEndorsed); loadLogs(currentStatusFilter); });
        btnTabApproved.setOnClickListener(v -> { currentStatusFilter = "Approved"; setTabActive(btnTabApproved); loadLogs(currentStatusFilter); });
        btnTabRejected.setOnClickListener(v -> { currentStatusFilter = "Rejected"; setTabActive(btnTabRejected); loadLogs(currentStatusFilter); });
        btnTabTeam.setOnClickListener(v -> { setTabActive(btnTabTeam); loadTeamRoster(); });

        btnLogout.setOnClickListener(v -> {
            SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
            sharedPreferences.edit().clear().apply();
            startActivity(new Intent(DashboardActivity.this, MainActivity.class));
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
                if (currentViewBarangay != null) {
                    loadLogs(currentStatusFilter);
                } else {
                    loadBarangayDirectory();
                }
            }

            @Override
            public void onFailure(Call<List<Attendance>> call, Throwable t) {
                if (currentViewBarangay != null) {
                    loadLogs(currentStatusFilter);
                } else {
                    loadBarangayDirectory();
                }
            }
        });
    }

    private void updateCloudAttendanceStatus(int logId, String newStatus) {
        dbHelper.updateAttendanceApproval(logId, newStatus);
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus);
        ApiClient.getClient().updateAttendanceStatus("eq." + logId, updates).enqueue(new Callback<List<Attendance>>() {
            @Override public void onResponse(Call<List<Attendance>> call, Response<List<Attendance>> response) {}
            @Override public void onFailure(Call<List<Attendance>> call, Throwable t) {}
        });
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

    private void loadBarangayList() {
        barangayList = new ArrayList<>();
        barangayList.add("ALL");
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT barangay_name FROM BARANGAYS ORDER BY barangay_name ASC", null);
        while (cursor.moveToNext()) {
            barangayList.add(cursor.getString(0));
        }
        cursor.close();
    }

    private void showMemoDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Broadcast Announcement");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        final EditText etTitle = new EditText(this);
        etTitle.setHint("Announcement Title");
        layout.addView(etTitle);

        final EditText etEventDate = new EditText(this);
        etEventDate.setHint("Tap to select Event Date & Time");
        etEventDate.setFocusable(false);
        etEventDate.setClickable(true);
        etEventDate.setOnClickListener(v -> {
            final Calendar c = Calendar.getInstance();
            int currentYear = c.get(Calendar.YEAR);
            int currentMonth = c.get(Calendar.MONTH);
            int currentDay = c.get(Calendar.DAY_OF_MONTH);

            DatePickerDialog datePickerDialog = new DatePickerDialog(DashboardActivity.this,
                    (view, year, monthOfYear, dayOfMonth) -> {
                        int currentHour = c.get(Calendar.HOUR_OF_DAY);
                        int currentMinute = c.get(Calendar.MINUTE);
                        TimePickerDialog timePickerDialog = new TimePickerDialog(DashboardActivity.this,
                                (timeView, hourOfDay, minuteOfHour) -> {
                                    Calendar selectedDateTime = Calendar.getInstance();
                                    selectedDateTime.set(year, monthOfYear, dayOfMonth, hourOfDay, minuteOfHour);
                                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
                                    etEventDate.setText(sdf.format(selectedDateTime.getTime()));
                                }, currentHour, currentMinute, false);
                        timePickerDialog.show();
                    }, currentYear, currentMonth, currentDay);
            datePickerDialog.show();
        });
        layout.addView(etEventDate);

        final EditText etMessage = new EditText(this);
        etMessage.setHint("Detailed Message or Instructions...");
        etMessage.setMinLines(3);
        layout.addView(etMessage);

        final AutoCompleteTextView actvRole = new AutoCompleteTextView(this);
        actvRole.setHint("Target Audience");
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, new String[]{"Everyone", "Coordinators Only"});
        actvRole.setAdapter(roleAdapter);
        actvRole.setThreshold(1);
        layout.addView(actvRole);

        final AutoCompleteTextView actvBarangay = new AutoCompleteTextView(this);
        actvBarangay.setHint("Target Barangay (or 'ALL')");
        ArrayAdapter<String> brgyAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, barangayList);
        actvBarangay.setAdapter(brgyAdapter);
        actvBarangay.setThreshold(1);
        layout.addView(actvBarangay);

        builder.setView(layout);

        builder.setPositiveButton("SEND BROADCAST", (dialog, which) -> {
            String title = etTitle.getText().toString();
            String eventDt = etEventDate.getText().toString();
            String message = etMessage.getText().toString();
            String roleInput = actvRole.getText().toString().trim();
            String targetRole = roleInput.equals("Coordinators Only") ? "COORDINATORS" : "ALL";
            String targetBrgy = actvBarangay.getText().toString().trim();
            if (targetBrgy.isEmpty()) targetBrgy = "ALL";

            dbHelper.insertMemo(title, message, targetBrgy, targetRole, eventDt);
            Toast.makeText(this, "📢 Broadcast Sent to Database!", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void setTabActive(Button activeBtn) {
        Button[] tabs = {btnTabEndorsed, btnTabApproved, btnTabRejected, btnTabTeam};
        for (Button btn : tabs) {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            btn.setTextColor(Color.parseColor("#4B5563"));
        }
        activeBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#0093E9")));
        activeBtn.setTextColor(Color.WHITE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }

    private View createBarangayCard(String bName, int pendingCount) {
        LinearLayout cardWrapper = new LinearLayout(this);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(0, -2, 1f);
        wrapperParams.setMargins(16, 16, 16, 16);
        cardWrapper.setLayoutParams(wrapperParams);
        cardWrapper.setOrientation(LinearLayout.VERTICAL);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(32, 40, 32, 40);
        card.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.RECTANGLE);
        cardBg.setCornerRadius(48f);
        cardBg.setColor(Color.WHITE);

        TextView tvName = new TextView(this);
        tvName.setText(bName);
        tvName.setTextSize(16);
        tvName.setTypeface(null, Typeface.BOLD);
        tvName.setTextColor(Color.parseColor("#111827"));
        tvName.setPadding(0, 0, 0, 8);

        TextView tvStatus = new TextView(this);
        tvStatus.setTextSize(12);
        tvStatus.setTypeface(null, Typeface.BOLD);

        ImageView ivIcon = new ImageView(this);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(160, 160);
        iconParams.setMargins(0, 24, 0, 0);
        iconParams.gravity = Gravity.CENTER_HORIZONTAL;
        ivIcon.setLayoutParams(iconParams);
        ivIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);

        if (pendingCount > 0) {
            tvStatus.setText("🔴 " + pendingCount + " ACTION REQ");
            tvStatus.setTextColor(Color.parseColor("#EF4444"));
            cardBg.setStroke(4, Color.parseColor("#EF4444"));
            ivIcon.setImageResource(android.R.drawable.ic_dialog_alert);
            ivIcon.setColorFilter(Color.parseColor("#EF4444"));
        } else {
            tvStatus.setText("🔵 ONLINE");
            tvStatus.setTextColor(Color.parseColor("#0093E9"));
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            ivIcon.setImageResource(android.R.drawable.ic_menu_mylocation);
            ivIcon.setColorFilter(Color.parseColor("#4B5563"));
        }

        card.setBackground(cardBg);
        card.addView(tvName);
        card.addView(tvStatus);
        card.addView(ivIcon);

        cardWrapper.addView(card);
        cardWrapper.setOnClickListener(v -> openBarangay(bName));
        return cardWrapper;
    }

    private void loadBarangayDirectory() {
        layoutContentContainer.removeAllViews();

        Map<String, Integer> counts = new HashMap<>();
        Cursor cursor = dbHelper.getAllAttendance();
        if (cursor != null && cursor.moveToFirst()) {
            do {
                String bName = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
                String status = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));
                if (bName != null && ("Endorsed".equalsIgnoreCase(status) || "Pending Coordinator".equalsIgnoreCase(status) || "PENDING".equalsIgnoreCase(status))) {
                    counts.put(bName, counts.getOrDefault(bName, 0) + 1);
                }
            } while (cursor.moveToNext());
            cursor.close();
        }
        renderBarangayCards(counts);
    }

    private void renderBarangayCards(Map<String, Integer> counts) {
        layoutContentContainer.removeAllViews();
        LinearLayout currentRow = null;
        int itemsInRow = 0;

        if (barangayList == null) loadBarangayList();

        for (String bName : barangayList) {
            if ("ALL".equalsIgnoreCase(bName)) continue;

            int pendingCount = counts.getOrDefault(bName, 0);

            if (itemsInRow == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
                layoutContentContainer.addView(currentRow);
            }

            View card = createBarangayCard(bName, pendingCount);
            currentRow.addView(card);

            itemsInRow++;
            if (itemsInRow == 2) {
                itemsInRow = 0;
            }
        }

        if (itemsInRow == 1 && currentRow != null) {
            View spacer = new View(this);
            LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(0, -2, 1f);
            spacerParams.setMargins(16, 16, 16, 16);
            spacer.setLayoutParams(spacerParams);
            currentRow.addView(spacer);
        }
    }

    private void openBarangay(String bName) {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText(bName + " Center");
        currentViewBarangay = bName;
        btnBackToBarangays.setVisibility(View.VISIBLE);
        layoutTabs.setVisibility(View.VISIBLE);
        setTabActive(btnTabEndorsed);
        loadLogs("Endorsed");
    }

    private void loadLogs(String statusFilter) {
        layoutContentContainer.removeAllViews();

        long brgyId = currentViewBarangay != null ? dbHelper.getBarangayIdByName(currentViewBarangay) : -1;
        Cursor cursor = brgyId != -1 ? dbHelper.getAttendanceForBarangay(brgyId) : dbHelper.getAllAttendance();

        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No records found.");
            empty.setPadding(0, 16, 0, 0);
            layoutContentContainer.addView(empty);
            return;
        }

        boolean hasRecords = false;

        do {
            long logId = cursor.getLong(cursor.getColumnIndexOrThrow("log_id"));
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String timeIn = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));
            String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));
            String shiftType = cursor.getString(cursor.getColumnIndexOrThrow("shift_type"));
            String gps = cursor.getString(cursor.getColumnIndexOrThrow("gps_location"));
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("photo_path"));
            String timeOutPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("time_out_photo_path"));
            String approval = cursor.getString(cursor.getColumnIndexOrThrow("hrmo_approval"));

            if (statusFilter != null && !statusFilter.equalsIgnoreCase(approval)) {
                if ("Endorsed".equalsIgnoreCase(statusFilter) && !("Endorsed".equalsIgnoreCase(approval) || "Pending Coordinator".equalsIgnoreCase(approval) || "PENDING".equalsIgnoreCase(approval))) {
                    continue;
                } else if (!"Endorsed".equalsIgnoreCase(statusFilter) && !statusFilter.equalsIgnoreCase(approval)) {
                    continue;
                }
            }

            hasRecords = true;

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
                    "\n" + (gps != null && gps.startsWith("📍") ? gps : "📍 Site: " + (gps != null ? gps : "N/A")));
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

                if (photoPath.startsWith("http")) {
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

                if (timeOutPhotoPath.startsWith("http")) {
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

            if ("Endorsed".equalsIgnoreCase(approval) || "Pending Coordinator".equalsIgnoreCase(approval) || "PENDING".equalsIgnoreCase(approval)) {
                LinearLayout actionLayout = new LinearLayout(this);
                actionLayout.setOrientation(LinearLayout.HORIZONTAL);
                actionLayout.setPadding(0, 24, 0, 0);

                GradientDrawable btnApproveBg = new GradientDrawable();
                btnApproveBg.setColor(Color.parseColor("#006C4C"));
                btnApproveBg.setCornerRadius(20f);
                Button btnApprove = new Button(this);
                btnApprove.setText("Lvl 2 APPROVE");
                btnApprove.setBackground(btnApproveBg);
                btnApprove.setTextColor(Color.WHITE);
                LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, 120, 1f);
                bp1.setMargins(0, 0, 12, 0);
                btnApprove.setLayoutParams(bp1);
                btnApprove.setOnClickListener(v -> {
                    updateCloudAttendanceStatus((int) logId, "Approved");
                    Toast.makeText(this, "Log Approved!", Toast.LENGTH_SHORT).show();
                    loadLogs(statusFilter);
                });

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
                btnReject.setOnClickListener(v -> {
                    updateCloudAttendanceStatus((int) logId, "Rejected");
                    Toast.makeText(this, "Log Rejected!", Toast.LENGTH_SHORT).show();
                    loadLogs(statusFilter);
                });

                actionLayout.addView(btnApprove);
                actionLayout.addView(btnReject);
                card.addView(actionLayout);
            } else {
                TextView txtStatus = new TextView(this);
                txtStatus.setText("Status: " + approval.toUpperCase());
                txtStatus.setTextSize(12);
                txtStatus.setTypeface(null, Typeface.BOLD);
                txtStatus.setPadding(0, 16, 0, 0);
                txtStatus.setTextColor("Approved".equalsIgnoreCase(approval) ? Color.parseColor("#006C4C") : Color.parseColor("#D32F2F"));
                txtStatus.setGravity(Gravity.END);
                card.addView(txtStatus);
            }

            layoutContentContainer.addView(card);
        } while (cursor.moveToNext());

        cursor.close();

        if (!hasRecords) {
            TextView empty = new TextView(this);
            empty.setText("No " + statusFilter.toLowerCase() + " records found.");
            empty.setPadding(0, 16, 0, 0);
            layoutContentContainer.addView(empty);
        }
    }

    private void loadTeamRoster() {
        layoutContentContainer.removeAllViews();
        long brgyId = currentViewBarangay != null ? dbHelper.getBarangayIdByName(currentViewBarangay) : -1;

        if (brgyId != -1) {
            ApiClient.getClient().getUsersByBarangay("eq." + brgyId).enqueue(new Callback<List<com.lgu.attendancesystem.model.User>>() {
                @Override
                public void onResponse(Call<List<com.lgu.attendancesystem.model.User>> call, Response<List<com.lgu.attendancesystem.model.User>> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        for (com.lgu.attendancesystem.model.User user : response.body()) {
                            dbHelper.upsertUser(user.getFullName(), user.getRoleCode(), (int) user.getBarangayId(), user.getAge(), user.getAddress(), user.getProfilePhotoPath(), user.getUsername(), user.getPasswordHash());
                        }
                    }
                    renderLocalTeamRoster(brgyId);
                }

                @Override
                public void onFailure(Call<List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                    renderLocalTeamRoster(brgyId);
                }
            });
        } else {
            renderLocalTeamRoster(brgyId);
        }
    }

    private void renderLocalTeamRoster(long brgyId) {
        layoutContentContainer.removeAllViews();
        Cursor cursor = brgyId != -1 ? dbHelper.getWorkersForBarangay(brgyId) : null;

        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No workers registered in " + (currentViewBarangay != null ? currentViewBarangay : "Barangay") + ".");
            empty.setPadding(0, 16, 0, 0);
            layoutContentContainer.addView(empty);
            return;
        }

        do {
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String role = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
            int age = cursor.getInt(cursor.getColumnIndexOrThrow("age"));
            String address = cursor.getString(cursor.getColumnIndexOrThrow("address"));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 32, 32, 32);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(32f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 16);
            card.setLayoutParams(params);

            TextView tv = new TextView(this);
            tv.setText("👤 " + name + "\nRole: " + (role != null ? role.replace("_", " ") : "Worker") + "\nAddress: " + address + "\nAge: " + age + " yrs");
            tv.setTextSize(14);
            tv.setTextColor(Color.parseColor("#111827"));
            tv.setTypeface(null, Typeface.BOLD);
            card.addView(tv);

            layoutContentContainer.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void loadGalleryView() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText("Photo Gallery");
        btnBackToBarangays.setVisibility(View.VISIBLE);
        layoutTabs.setVisibility(View.GONE);
        layoutContentContainer.removeAllViews();

        Cursor cursor = dbHelper.getAllAttendance();
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView emptyText = new TextView(this);
            emptyText.setText("No photos found.");
            emptyText.setPadding(0, 32, 0, 0);
            layoutContentContainer.addView(emptyText);
            return;
        }

        do {
            String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("photo_path"));
            if (photoPath == null || photoPath.isEmpty()) continue;

            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String barangay = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
            String timestamp = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(40, 40, 40, 40);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(48f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 32);
            card.setLayoutParams(params);

            TextView txtDetails = new TextView(this);
            txtDetails.setText("👤 " + name + "\n📍 " + barangay + "\n⏰ " + timestamp);
            txtDetails.setTextSize(14);
            txtDetails.setTextColor(Color.parseColor("#111827"));
            txtDetails.setTypeface(null, Typeface.BOLD);
            card.addView(txtDetails);

            ImageView imgPhoto = new ImageView(this);
            LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(-1, 600);
            imgParams.setMargins(0, 32, 0, 0);
            imgPhoto.setLayoutParams(imgParams);
            imgPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);

            if (photoPath.startsWith("http")) {
                Picasso.get().load(photoPath).placeholder(android.R.drawable.ic_menu_camera).into(imgPhoto);
            } else {
                File imgFile = new File(photoPath);
                if (imgFile.exists()) {
                    loadImageAsync(imgFile.getAbsolutePath(), imgPhoto, 600);
                }
            }
            imgPhoto.setOnClickListener(v -> showFullScreenImageDialog(photoPath));
            card.addView(imgPhoto);

            layoutContentContainer.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void loadLocationsView() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText("GPS Tracking");
        btnBackToBarangays.setVisibility(View.VISIBLE);
        layoutTabs.setVisibility(View.GONE);
        layoutContentContainer.removeAllViews();

        Cursor cursor = dbHelper.getAllAttendance();
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView emptyText = new TextView(this);
            emptyText.setText("No locations found.");
            emptyText.setPadding(0, 32, 0, 0);
            layoutContentContainer.addView(emptyText);
            return;
        }

        do {
            String gps = cursor.getString(cursor.getColumnIndexOrThrow("gps_location"));
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String barangay = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
            String timestamp = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 32, 32, 32);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(32f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(16, 16, 16, 16);
            card.setLayoutParams(params);

            TextView tv = new TextView(this);
            tv.setText("👤 " + name + " (" + barangay + ")\n📍 GPS Site: " + (gps != null ? gps : "N/A") + "\n⏰ Time: " + timestamp);
            tv.setTextSize(14);
            tv.setTextColor(Color.parseColor("#111827"));
            tv.setTypeface(null, Typeface.BOLD);
            card.addView(tv);

            layoutContentContainer.addView(card);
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

        Cursor cursor = dbHelper.getEndorsedDtrsForHrmo();
        int pendingDtrCount = cursor != null ? cursor.getCount() : 0;
        if (cursor != null) cursor.close();

        if (pendingDtrCount > 0) {
            boolean read = prefs.getBoolean("read_hrmo_dtr", false);
            items.add(new NotificationItem("hrmo_dtr", "Pending Level 2 Payroll Approvals", pendingDtrCount + " endorsed DTR submissions awaiting your HRMO Level 2 approval & payroll release!", "Action Required", "PAYSLIP", read));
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
