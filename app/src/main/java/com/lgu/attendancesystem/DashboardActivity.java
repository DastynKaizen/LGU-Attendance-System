package com.lgu.attendancesystem;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.lgu.attendancesystem.model.Attendance;
import com.lgu.attendancesystem.model.NotificationItem;
import com.lgu.attendancesystem.network.ApiClient;
import com.squareup.picasso.Picasso;

import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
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

    private static final int MODE_DIRECTORY = 0;
    private static final int MODE_LOGS = 1;
    private static final int MODE_TEAM = 2;
    private static final int MODE_GALLERY = 3;
    private static final int MODE_MAP = 4;
    private int currentAdminMode = MODE_DIRECTORY;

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
            currentAdminMode = MODE_DIRECTORY;
            btnBackToBarangays.setVisibility(View.GONE);
            layoutTabs.setVisibility(View.GONE);
            loadBarangayDirectory();
        });
        if (navGallery != null) navGallery.setOnClickListener(v -> {
            currentAdminMode = MODE_GALLERY;
            loadGalleryView();
        });
        if (navMap != null) navMap.setOnClickListener(v -> {
            currentAdminMode = MODE_MAP;
            loadLocationsView();
        });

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
            currentAdminMode = MODE_DIRECTORY;
            btnBackToBarangays.setVisibility(View.GONE);
            layoutTabs.setVisibility(View.GONE);
            loadBarangayDirectory();
        });

        btnTabEndorsed.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Endorsed"; setTabActive(btnTabEndorsed); loadLogs(currentStatusFilter); });
        btnTabApproved.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Approved"; setTabActive(btnTabApproved); loadLogs(currentStatusFilter); });
        btnTabRejected.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Rejected"; setTabActive(btnTabRejected); loadLogs(currentStatusFilter); });
        btnTabTeam.setOnClickListener(v -> { currentAdminMode = MODE_TEAM; setTabActive(btnTabTeam); loadTeamRoster(); });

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
                            long newUserId = parsedCloudUserId > 0 ? parsedCloudUserId : (System.currentTimeMillis() % 1000000);
                            String workerName = (att.getEmployeeName() != null && !att.getEmployeeName().trim().isEmpty()) ? att.getEmployeeName() : "Worker";
                            dbHelper.upsertUserWithId(newUserId, workerName, att.getRole() != null ? att.getRole() : "WATCHMAN", (int) (brgyId != -1 ? brgyId : 1), 25, "Valencia City", "", "user_" + newUserId, "1234");
                            targetUserId = newUserId;
                        }

                        dbHelper.upsertAttendanceWithDetails(att.getLogId(), targetUserId, att.getTimestamp(), att.getTimeOut(), att.getType(), att.getLocation(), att.getPhotoUrl(), att.getTimeOutPhotoUrl(), att.getStatus());
                    }
                }
                refreshCurrentAdminUI();
            }

            @Override
            public void onFailure(Call<List<Attendance>> call, Throwable t) {
                refreshCurrentAdminUI();
            }
        });
    }

    private void refreshCurrentAdminUI() {
        if (currentAdminMode == MODE_TEAM) {
            long brgyId = currentViewBarangay != null ? dbHelper.getBarangayIdByName(currentViewBarangay) : -1;
            renderLocalTeamRoster(brgyId);
        } else if (currentAdminMode == MODE_LOGS) {
            loadLogs(currentStatusFilter);
        } else if (currentAdminMode == MODE_DIRECTORY) {
            loadBarangayDirectory();
        } else if (currentAdminMode == MODE_GALLERY) {
            loadGalleryView();
        } else if (currentAdminMode == MODE_MAP) {
            loadLocationsView();
        }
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

    private static final int REQUEST_CODE_PICK_ATTACHMENT = 8888;
    private String selectedAttachmentPath = null;
    private String selectedAttachmentName = null;
    private TextView tvSelectedAttachmentInfo = null;
    private Button btnRemoveAttachment = null;

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_PICK_ATTACHMENT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            saveAttachmentFromUri(data.getData());
        }
    }

    private void saveAttachmentFromUri(Uri uri) {
        try {
            String fileName = getFileNameFromUri(uri);
            if (fileName == null || fileName.isEmpty()) {
                fileName = "doc_" + System.currentTimeMillis() + ".pdf";
            }
            File docsDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
            if (docsDir != null && !docsDir.exists()) docsDir.mkdirs();

            File destFile = new File(docsDir, System.currentTimeMillis() + "_" + fileName);
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(destFile)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
            }

            selectedAttachmentPath = destFile.getAbsolutePath();
            selectedAttachmentName = fileName;

            if (tvSelectedAttachmentInfo != null) {
                tvSelectedAttachmentInfo.setText("📎 " + fileName);
                tvSelectedAttachmentInfo.setTextColor(Color.parseColor("#006C4C"));
            }
            if (btnRemoveAttachment != null) {
                btnRemoveAttachment.setVisibility(View.VISIBLE);
            }
            Toast.makeText(this, "Document attached: " + fileName, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to attach document: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String getFileNameFromUri(Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (result == null) {
            result = uri.getPath();
            if (result != null) {
                int cut = result.lastIndexOf('/');
                if (cut != -1) {
                    result = result.substring(cut + 1);
                }
            }
        }
        return result;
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

        // Attachment Section
        selectedAttachmentPath = null;
        selectedAttachmentName = null;

        TextView lblAttachment = new TextView(this);
        lblAttachment.setText("Document Attachment (Optional):");
        lblAttachment.setTextSize(13);
        lblAttachment.setTypeface(null, Typeface.BOLD);
        lblAttachment.setPadding(0, 16, 0, 8);
        layout.addView(lblAttachment);

        LinearLayout layoutAttach = new LinearLayout(this);
        layoutAttach.setOrientation(LinearLayout.HORIZONTAL);
        layoutAttach.setGravity(Gravity.CENTER_VERTICAL);

        Button btnAttach = new Button(this);
        btnAttach.setText("📎 Attach File / Doc");
        btnAttach.setTextSize(12);

        tvSelectedAttachmentInfo = new TextView(this);
        tvSelectedAttachmentInfo.setText("No document attached");
        tvSelectedAttachmentInfo.setTextSize(12);
        tvSelectedAttachmentInfo.setTextColor(Color.parseColor("#6B7280"));
        tvSelectedAttachmentInfo.setPadding(16, 0, 0, 0);
        tvSelectedAttachmentInfo.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        btnRemoveAttachment = new Button(this);
        btnRemoveAttachment.setText("❌");
        btnRemoveAttachment.setTextSize(12);
        btnRemoveAttachment.setVisibility(View.GONE);
        btnRemoveAttachment.setOnClickListener(v -> {
            selectedAttachmentPath = null;
            selectedAttachmentName = null;
            tvSelectedAttachmentInfo.setText("No document attached");
            tvSelectedAttachmentInfo.setTextColor(Color.parseColor("#6B7280"));
            btnRemoveAttachment.setVisibility(View.GONE);
        });

        btnAttach.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(intent, "Select Attachment Document"), REQUEST_CODE_PICK_ATTACHMENT);
        });

        layoutAttach.addView(btnAttach);
        layoutAttach.addView(tvSelectedAttachmentInfo);
        layoutAttach.addView(btnRemoveAttachment);
        layout.addView(layoutAttach);

        builder.setView(layout);

        builder.setPositiveButton("SEND BROADCAST", (dialog, which) -> {
            String title = etTitle.getText().toString();
            String eventDt = etEventDate.getText().toString();
            String message = etMessage.getText().toString();
            String roleInput = actvRole.getText().toString().trim();
            String targetRole = roleInput.equals("Coordinators Only") ? "COORDINATORS" : "ALL";
            String targetBrgy = actvBarangay.getText().toString().trim();
            if (targetBrgy.isEmpty()) targetBrgy = "ALL";

            dbHelper.insertMemo(title, message, targetBrgy, targetRole, eventDt, selectedAttachmentPath, selectedAttachmentName);
            selectedAttachmentPath = null;
            selectedAttachmentName = null;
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
        activeBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#1B5E20")));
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
            tvStatus.setText("🟢 ONLINE");
            tvStatus.setTextColor(Color.parseColor("#1B5E20"));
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

        if (itemsInRow == 1) {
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
        currentAdminMode = MODE_LOGS;
        currentStatusFilter = "Endorsed";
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

            String cleanGps = GpsLocationHelper.cleanLocationString(gps);
            String siteLabel = cleanGps.startsWith("📍") ? cleanGps : "📍 Site: " + cleanGps;

            tv.setText("👤 Worker: " + name +
                    "\nType: " + formattedType +
                    "\nStart Date/Time: " + (timeIn != null ? timeIn : "N/A") +
                    (isCompleted ? "\nEnd Date/Time: " + timeOut : "") +
                    "\n" + siteLabel);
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
                            dbHelper.upsertUserWithId(user.getUserId(), user.getFullName(), user.getRoleCode(), (int) user.getBarangayId(), user.getBirthday(), user.getAge(), user.getContactNumber(), user.getAddress(), user.getCivilStatus(), user.getProfilePhotoPath(), user.getUsername(), user.getPasswordHash());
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
        Cursor cursor = dbHelper.getWorkersForBarangay(brgyId);

        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No workers registered in " + (currentViewBarangay != null ? currentViewBarangay : "the system") + ".");
            empty.setPadding(0, 16, 0, 0);
            layoutContentContainer.addView(empty);
            return;
        }

        do {
            long targetUserId = cursor.getLong(cursor.getColumnIndexOrThrow("user_id"));
            String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
            String role = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
            String birthday = cursor.getString(cursor.getColumnIndexOrThrow("birthday"));
            int age = cursor.getInt(cursor.getColumnIndexOrThrow("age"));
            String contactNumber = cursor.getString(cursor.getColumnIndexOrThrow("contact_number"));
            String address = cursor.getString(cursor.getColumnIndexOrThrow("address"));
            String civilStatus = cursor.getString(cursor.getColumnIndexOrThrow("civil_status"));
            String profilePhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("profile_photo_path"));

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

            // Profile Photo Image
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

            if (profilePhotoPath != null && !profilePhotoPath.trim().isEmpty()) {
                if (profilePhotoPath.startsWith("http")) {
                    Picasso.get().load(profilePhotoPath).placeholder(android.R.drawable.ic_menu_camera).into(imgProfile);
                } else {
                    File imgFile = new File(profilePhotoPath);
                    if (imgFile.exists()) {
                        loadImageAsync(imgFile.getAbsolutePath(), imgProfile, 200);
                    } else {
                        imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
                    }
                }
            } else {
                imgProfile.setImageResource(android.R.drawable.ic_menu_camera);
            }

            // Details Layout
            LinearLayout detailsLayout = new LinearLayout(this);
            detailsLayout.setOrientation(LinearLayout.VERTICAL);
            detailsLayout.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

            TextView tvHeader = new TextView(this);
            tvHeader.setText("👤 " + (name != null ? name : "Unknown Worker"));
            tvHeader.setTextSize(15);
            tvHeader.setTypeface(null, Typeface.BOLD);
            tvHeader.setTextColor(Color.parseColor("#111827"));
            tvHeader.setPadding(0, 0, 0, 4);

            // Role Badge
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
            String normBday = DatabaseHelper.normalizeBirthday(birthday);
            int dynamicAge = DatabaseHelper.calculateAge(normBday);
            if (dynamicAge <= 0) dynamicAge = age;

            tvDetails.setText("Birthday: " + (!"N/A".equalsIgnoreCase(normBday) && !normBday.isEmpty() ? normBday : "N/A") +
                    "\nAge: " + (dynamicAge > 0 ? dynamicAge + " yrs" : "N/A") +
                    "\nContact No: " + (contactNumber != null && !contactNumber.isEmpty() ? contactNumber : "N/A") +
                    "\nAddress: " + (address != null && !address.isEmpty() ? address : "N/A") +
                    "\nCivil Status: " + (civilStatus != null && !civilStatus.isEmpty() ? civilStatus : "Single"));
            tvDetails.setTextSize(13);
            tvDetails.setTextColor(Color.parseColor("#4B5563"));
            tvDetails.setLineSpacing(3f, 1.1f);
            tvDetails.setPadding(0, 6, 0, 0);

            Button btnEditWorker = new Button(this);
            btnEditWorker.setText("✏️ Edit Info");
            btnEditWorker.setTextSize(12);
            btnEditWorker.setTextColor(Color.parseColor("#006C4C"));
            btnEditWorker.setBackgroundColor(Color.TRANSPARENT);
            btnEditWorker.setPadding(0, 8, 0, 0);

            final long workerIdToEdit = targetUserId;
            btnEditWorker.setOnClickListener(v -> showEditProfileDialogForUser(workerIdToEdit));

            detailsLayout.addView(tvHeader);
            detailsLayout.addView(tvRoleBadge);
            detailsLayout.addView(tvDetails);
            detailsLayout.addView(btnEditWorker);

            card.addView(imgProfile);
            card.addView(detailsLayout);

            layoutContentContainer.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void showEditProfileDialogForUser(long targetUserId) {
        Cursor cursor = dbHelper.getUserById(targetUserId);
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
        builder.setTitle("👤 Edit Worker Profile");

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

            boolean updated = dbHelper.updateUserProfile(targetUserId, newFullName, newBirthday, newAge, newContact, newAddress, newCivilStatus, currentPhotoPath);
            if (updated) {
                long brgyId = currentViewBarangay != null ? dbHelper.getBarangayIdByName(currentViewBarangay) : -1;
                renderLocalTeamRoster(brgyId);
                Toast.makeText(this, "Profile saved locally!", Toast.LENGTH_SHORT).show();

                String empType = "COORDINATOR".equals(currentRole) ? "LGU Employee" : ("WATCHMAN".equals(currentRole) ? "Security Personnel" : "Community Field Worker");
                com.lgu.attendancesystem.model.User cloudUser = new com.lgu.attendancesystem.model.User(targetUserId, newFullName, empType, currentRole, currentBrgyId, newBirthday, newAge, newContact, newAddress, newCivilStatus, currentPhotoPath, currentUsername, currentPassword);
                ApiClient.getClient().updateUser("eq." + targetUserId, cloudUser).enqueue(new Callback<List<com.lgu.attendancesystem.model.User>>() {
                    @Override
                    public void onResponse(Call<List<com.lgu.attendancesystem.model.User>> call, Response<List<com.lgu.attendancesystem.model.User>> response) {
                        if (response.isSuccessful()) {
                            Toast.makeText(DashboardActivity.this, "Profile updated & synced to cloud!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(DashboardActivity.this, "Profile saved locally (cloud sync error: " + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                        Toast.makeText(DashboardActivity.this, "Profile saved locally (network offline)", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                Toast.makeText(this, "Failed to update profile locally.", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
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

            String cleanGps = GpsLocationHelper.cleanLocationString(gps);
            String formattedSite = cleanGps.startsWith("📍") ? cleanGps : "📍 " + cleanGps;

            TextView tv = new TextView(this);
            tv.setText("👤 " + name + " (" + barangay + ")\n" + formattedSite + "\n⏰ Time: " + timestamp);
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
