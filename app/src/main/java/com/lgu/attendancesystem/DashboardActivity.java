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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;
import android.util.LruCache;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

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
    private int currentTabToken = 0;
    private String lastRenderedSignature = "";
    private ScrollView mainScrollView = null;

    private final LruCache<String, Bitmap> bitmapCache = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 8)) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount() / 1024;
        }
    };

    private ExecutorService executorService = Executors.newFixedThreadPool(4);
    private Handler mainHandler = new Handler(Looper.getMainLooper());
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
        if (layoutContentContainer != null && layoutContentContainer.getParent() instanceof ScrollView) {
            mainScrollView = (ScrollView) layoutContentContainer.getParent();
        }

        View bottomNav = findViewById(R.id.bottomNav);
        if (bottomNav != null) {
            ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, windowInsets) -> {
                Insets navBarInsets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
                android.view.ViewGroup.MarginLayoutParams lp = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
                if (lp != null) {
                    lp.bottomMargin = navBarInsets.bottom;
                    v.setLayoutParams(lp);
                }
                return windowInsets;
            });
        }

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

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentViewBarangay != null) {
                    currentViewBarangay = null;
                    currentAdminMode = MODE_DIRECTORY;
                    if (layoutTabs != null) layoutTabs.setVisibility(View.GONE);
                    if (btnBackToBarangays != null) btnBackToBarangays.setVisibility(View.GONE);
                    loadBarangayDirectory();
                } else if (currentAdminMode != MODE_DIRECTORY) {
                    currentAdminMode = MODE_DIRECTORY;
                    if (layoutTabs != null) layoutTabs.setVisibility(View.GONE);
                    if (btnBackToBarangays != null) btnBackToBarangays.setVisibility(View.GONE);
                    loadBarangayDirectory();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        View btnHelp = findViewById(R.id.btnHelpDashboard);
        if (btnHelp != null) {
            btnHelp.setOnClickListener(v -> UiTourHelper.checkAndShowTour(DashboardActivity.this, "HRMO", true));
        }
        getWindow().getDecorView().post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                UiTourHelper.checkAndShowTour(DashboardActivity.this, "HRMO", false);
            }
        });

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

        if (btnBackToBarangays != null) {
            btnBackToBarangays.setOnClickListener(v -> {
                TextView tvTitle = findViewById(R.id.tvTitle);
                if (tvTitle != null) tvTitle.setText("Command Center");
                currentViewBarangay = null;
                currentAdminMode = MODE_DIRECTORY;
                btnBackToBarangays.setVisibility(View.GONE);
                if (layoutTabs != null) layoutTabs.setVisibility(View.GONE);
                loadBarangayDirectory();
            });
        }

        if (btnTabEndorsed != null) btnTabEndorsed.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Endorsed"; setTabActive(btnTabEndorsed); loadLogs(currentStatusFilter); });
        if (btnTabApproved != null) btnTabApproved.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Approved"; setTabActive(btnTabApproved); loadLogs(currentStatusFilter); });
        if (btnTabRejected != null) btnTabRejected.setOnClickListener(v -> { currentAdminMode = MODE_LOGS; currentStatusFilter = "Rejected"; setTabActive(btnTabRejected); loadLogs(currentStatusFilter); });
        if (btnTabTeam != null) btnTabTeam.setOnClickListener(v -> { currentAdminMode = MODE_TEAM; setTabActive(btnTabTeam); loadTeamRoster(); });

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
                sharedPreferences.edit().clear().apply();
                startActivity(new Intent(DashboardActivity.this, MainActivity.class));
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
                            long newUserId = parsedCloudUserId > 0 ? parsedCloudUserId : (System.currentTimeMillis() % 1000000);
                            String workerName = (att.getEmployeeName() != null && !att.getEmployeeName().trim().isEmpty()) ? att.getEmployeeName() : "Worker";
                            dbHelper.upsertUserWithId(newUserId, workerName, att.getRole() != null ? att.getRole() : "WATCHMAN", (int) (brgyId != -1 ? brgyId : 1), 25, "Valencia City", "", "user_" + newUserId, "1234");
                            targetUserId = newUserId;
                        }

                        String safeTimeIn = att.getTimestamp() != null ? att.getTimestamp() : "N/A";
                        dbHelper.upsertAttendanceWithDetails(att.getLogId(), targetUserId, safeTimeIn, att.getTimeOut(), att.getType(), att.getLocation(), att.getPhotoUrl(), att.getTimeOutPhotoUrl(), att.getStatus());
                    }
                }
                refreshCurrentAdminUI(true);
            }

            @Override
            public void onFailure(Call<List<Attendance>> call, Throwable t) {
                refreshCurrentAdminUI(true);
            }
        });
    }

    private void refreshCurrentAdminUI() {
        refreshCurrentAdminUI(false);
    }

    private String computeDataSignature() {
        try {
            SQLiteDatabase db = dbHelper.getReadableDatabase();
            try (Cursor c = db.rawQuery("SELECT COUNT(*), MAX(log_id), MAX(approval_timestamp) FROM ATTENDANCE", null)) {
                if (c != null && c.moveToFirst()) {
                    return c.getInt(0) + "_" + c.getLong(1) + "_" + c.getString(2) + "_" + currentAdminMode + "_" + (currentViewBarangay != null ? currentViewBarangay : "") + "_" + (currentStatusFilter != null ? currentStatusFilter : "");
                }
            }
        } catch (Exception ignored) {}
        return String.valueOf(System.currentTimeMillis());
    }

    private void refreshCurrentAdminUI(boolean isAutoPoll) {
        if (isAutoPoll) {
            if (currentAdminMode == MODE_GALLERY || currentAdminMode == MODE_MAP) {
                return;
            }
            String newSig = computeDataSignature();
            if (newSig.equals(lastRenderedSignature)) {
                return;
            }
            lastRenderedSignature = newSig;
        } else {
            lastRenderedSignature = computeDataSignature();
        }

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

    private void updateCloudAttendanceStatus(long logId, long userId, String timeIn, String timeOut, String newStatus) {
        updateCloudAttendanceStatus(logId, userId, timeIn, timeOut, newStatus, null, "HRMO");
    }

    private void updateCloudAttendanceStatus(long logId, long userId, String timeIn, String timeOut, String newStatus, String rejectionReason, String actionByRole) {
        dbHelper.updateAttendanceApproval(logId, userId, timeOut, timeIn, newStatus, actionByRole, rejectionReason, null);

        Map<String, Object> updates = new HashMap<>();
        updates.put("hrmo_approval", newStatus);
        String now = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date());
        updates.put("approval_timestamp", now);
        if (actionByRole != null && !actionByRole.isEmpty()) updates.put("action_by_role", actionByRole);
        if (rejectionReason != null && !rejectionReason.isEmpty()) updates.put("rejection_reason", rejectionReason);

        Callback<List<Attendance>> syncCallback = new Callback<List<Attendance>>() {
            @Override
            public void onResponse(@NonNull Call<List<Attendance>> call, @NonNull Response<List<Attendance>> response) {
                if (response.isSuccessful()) {
                    Log.d("DashboardActivity", "Cloud status updated successfully! Code: " + response.code());
                } else {
                    String err = "";
                    try { if (response.errorBody() != null) err = response.errorBody().string(); } catch (Exception ignored) {}
                    Log.e("DashboardActivity", "Cloud status update HTTP " + response.code() + ": " + err);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Attendance>> call, @NonNull Throwable t) {
                Log.e("DashboardActivity", "Failed to update cloud attendance status", t);
            }
        };

        if (logId > 0) {
            ApiClient.getClient().updateAttendanceStatus("eq." + logId, updates).enqueue(syncCallback);
            ApiClient.getClient().updateAttendanceLogById("eq." + logId, updates).enqueue(syncCallback);
        }

        if (userId > 0 && timeOut != null && !timeOut.trim().isEmpty()) {
            ApiClient.getClient().updateAttendanceByTimeOut("eq." + userId, "eq." + timeOut.trim(), updates).enqueue(syncCallback);
        }
        if (userId > 0 && timeIn != null && !timeIn.trim().isEmpty() && !"N/A".equalsIgnoreCase(timeIn.trim())) {
            ApiClient.getClient().updateAttendanceByTimeIn("eq." + userId, "eq." + timeIn.trim(), updates).enqueue(syncCallback);
        }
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

            updateCloudAttendanceStatus(logId, userId, timeIn, timeOut, "Rejected", typedReason, actorRole);
            Toast.makeText(this, "Log Rejected!", Toast.LENGTH_SHORT).show();
            if (onRejectedCallback != null) onRejectedCallback.run();
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void loadImageAsync(String filePath, ImageView imageView, int reqSize) {
        loadImageAsync(filePath, imageView, reqSize, reqSize);
    }

    private void loadImageAsync(String filePath, ImageView imageView, int reqWidth, int reqHeight) {
        final int token = currentTabToken;
        executorService.execute(() -> {
            Bitmap bitmap = decodeSampledBitmap(filePath, reqWidth, reqHeight);
            mainHandler.post(() -> {
                if (token == currentTabToken && bitmap != null && imageView != null) {
                    imageView.setImageBitmap(bitmap);
                }
            });
        });
    }

    private Bitmap decodeSampledBitmap(String photoSource, int reqWidth, int reqHeight) {
        if (photoSource == null || photoSource.trim().isEmpty()) return null;

        String cacheKey = photoSource + "_" + reqWidth + "x" + reqHeight;
        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        try {
            Bitmap decoded = null;
            if (photoSource.startsWith("data:image") || photoSource.length() > 500 && !photoSource.startsWith("/") && !photoSource.startsWith("http")) {
                try {
                    String cleanBase64 = photoSource.contains(",") ? photoSource.substring(photoSource.indexOf(",") + 1) : photoSource;
                    byte[] bytes = android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT);

                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);

                    options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
                    options.inJustDecodeBounds = false;
                    options.inPreferredConfig = Bitmap.Config.RGB_565;
                    decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                } catch (Throwable ignored) {}
            } else {
                java.io.File file = new java.io.File(photoSource);
                if (file.exists() && file.length() > 0) {
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(file.getAbsolutePath(), options);

                    options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
                    options.inJustDecodeBounds = false;
                    options.inPreferredConfig = Bitmap.Config.RGB_565;
                    decoded = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                }
            }

            if (decoded != null) {
                bitmapCache.put(cacheKey, decoded);
            }
            return decoded;
        } catch (Throwable t) {
            Log.e("DashboardActivity", "Error decoding sampled bitmap", t);
            return null;
        }
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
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
    private View btnRemoveAttachment = null;
    private com.google.android.material.chip.Chip chipAttachedFile = null;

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

            if (chipAttachedFile != null) {
                chipAttachedFile.setText("📄 " + fileName);
                chipAttachedFile.setVisibility(View.VISIBLE);
            }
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
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_broadcast_announcement, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        View btnCancelHeader = dialogView.findViewById(R.id.btnCancelHeader);
        View btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnSubmitMemo = dialogView.findViewById(R.id.btnSubmitMemo);

        EditText etTitle = dialogView.findViewById(R.id.etMemoTitle);
        EditText etEventDate = dialogView.findViewById(R.id.etMemoDateTime);
        EditText etMessage = dialogView.findViewById(R.id.etMemoMessage);

        AutoCompleteTextView actvRole = dialogView.findViewById(R.id.actvTargetRole);
        AutoCompleteTextView actvBarangay = dialogView.findViewById(R.id.actvTargetBarangay);
        TextView badgeTargetReach = dialogView.findViewById(R.id.badgeTargetReach);

        com.google.android.material.chip.ChipGroup chipGroupCategory = dialogView.findViewById(R.id.chipGroupCategory);
        com.google.android.material.chip.Chip chipCritical = dialogView.findViewById(R.id.chipCritical);
        com.google.android.material.chip.Chip chipGeneral = dialogView.findViewById(R.id.chipGeneral);
        com.google.android.material.chip.Chip chipEvent = dialogView.findViewById(R.id.chipEvent);
        com.google.android.material.chip.Chip chipAdvisory = dialogView.findViewById(R.id.chipAdvisory);
        TextView tvSelectedCategoryBadge = dialogView.findViewById(R.id.tvSelectedCategoryBadge);

        Runnable updateChipStyles = () -> {
            boolean isCritical = chipCritical != null && chipCritical.isChecked();
            boolean isGeneral = chipGeneral != null && chipGeneral.isChecked();
            boolean isEvent = chipEvent != null && chipEvent.isChecked();
            boolean isAdvisory = chipAdvisory != null && chipAdvisory.isChecked();

            if (chipCritical != null) {
                chipCritical.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(isCritical ? Color.parseColor("#DC2626") : Color.parseColor("#FEE2E2")));
                chipCritical.setTextColor(isCritical ? Color.WHITE : Color.parseColor("#DC2626"));
                chipCritical.setChipStrokeWidth(isCritical ? 0 : 2);
                chipCritical.setChipStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#FCA5A5")));
                if (chipCritical.getCheckedIcon() != null) chipCritical.getCheckedIcon().setTint(Color.WHITE);
            }
            if (chipGeneral != null) {
                chipGeneral.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(isGeneral ? Color.parseColor("#006C4C") : Color.parseColor("#E8F5E9")));
                chipGeneral.setTextColor(isGeneral ? Color.WHITE : Color.parseColor("#006C4C"));
                chipGeneral.setChipStrokeWidth(isGeneral ? 0 : 2);
                chipGeneral.setChipStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#A7F3D0")));
                if (chipGeneral.getCheckedIcon() != null) chipGeneral.getCheckedIcon().setTint(Color.WHITE);
            }
            if (chipEvent != null) {
                chipEvent.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(isEvent ? Color.parseColor("#2563EB") : Color.parseColor("#DBEAFE")));
                chipEvent.setTextColor(isEvent ? Color.WHITE : Color.parseColor("#2563EB"));
                chipEvent.setChipStrokeWidth(isEvent ? 0 : 2);
                chipEvent.setChipStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#93C5FD")));
                if (chipEvent.getCheckedIcon() != null) chipEvent.getCheckedIcon().setTint(Color.WHITE);
            }
            if (chipAdvisory != null) {
                chipAdvisory.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(isAdvisory ? Color.parseColor("#D97706") : Color.parseColor("#FEF3C7")));
                chipAdvisory.setTextColor(isAdvisory ? Color.WHITE : Color.parseColor("#D97706"));
                chipAdvisory.setChipStrokeWidth(isAdvisory ? 0 : 2);
                chipAdvisory.setChipStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#FCD34D")));
                if (chipAdvisory.getCheckedIcon() != null) chipAdvisory.getCheckedIcon().setTint(Color.WHITE);
            }

            if (tvSelectedCategoryBadge != null) {
                if (isCritical) {
                    tvSelectedCategoryBadge.setText("• Selected: CRITICAL / URGENT");
                    tvSelectedCategoryBadge.setTextColor(Color.parseColor("#DC2626"));
                } else if (isEvent) {
                    tvSelectedCategoryBadge.setText("• Selected: EVENT / MEETING");
                    tvSelectedCategoryBadge.setTextColor(Color.parseColor("#2563EB"));
                } else if (isAdvisory) {
                    tvSelectedCategoryBadge.setText("• Selected: ADVISORY");
                    tvSelectedCategoryBadge.setTextColor(Color.parseColor("#D97706"));
                } else {
                    tvSelectedCategoryBadge.setText("• Selected: GENERAL MEMO");
                    tvSelectedCategoryBadge.setTextColor(Color.parseColor("#006C4C"));
                }
            }
        };

        if (chipCritical != null) chipCritical.setOnClickListener(v -> updateChipStyles.run());
        if (chipGeneral != null) chipGeneral.setOnClickListener(v -> updateChipStyles.run());
        if (chipEvent != null) chipEvent.setOnClickListener(v -> updateChipStyles.run());
        if (chipAdvisory != null) chipAdvisory.setOnClickListener(v -> updateChipStyles.run());
        updateChipStyles.run();

        chipAttachedFile = dialogView.findViewById(R.id.chipAttachedFile);
        tvSelectedAttachmentInfo = dialogView.findViewById(R.id.tvSelectedAttachmentInfo);
        btnRemoveAttachment = dialogView.findViewById(R.id.btnRemoveAttachment);
        View btnAttach = dialogView.findViewById(R.id.btnAttachFile);

        // Reset attachment state
        selectedAttachmentPath = null;
        selectedAttachmentName = null;

        // Target Audience Dropdown
        String[] roles = {"All Personnel", "CFW Workers", "Watchmen", "Coordinators"};
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, roles);
        if (actvRole != null) {
            actvRole.setAdapter(roleAdapter);
            actvRole.setText("All Personnel", false);
        }

        // Target Barangay Dropdown & Dynamic Reach Counter
        List<String> brgyOptions = new ArrayList<>();
        brgyOptions.add("All 31 Barangays");
        if (barangayList != null) {
            for (String b : barangayList) {
                if (!"ALL".equalsIgnoreCase(b)) {
                    brgyOptions.add(b);
                }
            }
        }
        ArrayAdapter<String> brgyAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, brgyOptions);
        if (actvBarangay != null) {
            actvBarangay.setAdapter(brgyAdapter);
            actvBarangay.setText("All 31 Barangays", false);
            actvBarangay.setOnItemClickListener((parent, view, position, id) -> {
                String selected = brgyAdapter.getItem(position);
                if (badgeTargetReach != null) {
                    if (selected == null || selected.contains("All")) {
                        badgeTargetReach.setText("✓ Reaching ~450 active personnel across Valencia City");
                    } else {
                        badgeTargetReach.setText("✓ Reaching active personnel in " + selected);
                    }
                }
            });
        }

        // Event Date & Time Picker
        if (etEventDate != null) {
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
        }

        // Attachment Buttons & Chip
        if (btnAttach != null) {
            btnAttach.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(intent, "Select Attachment Document"), REQUEST_CODE_PICK_ATTACHMENT);
            });
        }

        Runnable clearAttachment = () -> {
            selectedAttachmentPath = null;
            selectedAttachmentName = null;
            if (chipAttachedFile != null) chipAttachedFile.setVisibility(View.GONE);
            if (tvSelectedAttachmentInfo != null) {
                tvSelectedAttachmentInfo.setText("No document attached");
                tvSelectedAttachmentInfo.setTextColor(Color.parseColor("#6B7280"));
            }
            if (btnRemoveAttachment != null) btnRemoveAttachment.setVisibility(View.GONE);
        };

        if (btnRemoveAttachment != null) {
            btnRemoveAttachment.setOnClickListener(v -> clearAttachment.run());
        }

        if (chipAttachedFile != null) {
            chipAttachedFile.setOnCloseIconClickListener(v -> clearAttachment.run());
        }

        // Dialog Dismiss Controls
        if (btnCancelHeader != null) {
            btnCancelHeader.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        // Submit Memo / Broadcast Action
        if (btnSubmitMemo != null) {
            btnSubmitMemo.setOnClickListener(v -> {
                String title = etTitle != null ? etTitle.getText().toString().trim() : "";
                String eventDt = etEventDate != null ? etEventDate.getText().toString().trim() : "";
                String message = etMessage != null ? etMessage.getText().toString().trim() : "";

                if (title.isEmpty() || message.isEmpty()) {
                    Toast.makeText(this, "Please enter Announcement Title and Detailed Message!", Toast.LENGTH_SHORT).show();
                    return;
                }

                String roleInput = actvRole != null ? actvRole.getText().toString().trim() : "All Personnel";
                String targetRole = "ALL";
                if (roleInput.contains("Coordinators")) targetRole = "COORDINATORS";
                else if (roleInput.contains("CFW")) targetRole = "CFW_WORKER";
                else if (roleInput.contains("Watchmen")) targetRole = "WATCHMAN";

                String targetBrgy = actvBarangay != null ? actvBarangay.getText().toString().trim() : "ALL";
                if (targetBrgy.contains("All") || targetBrgy.isEmpty()) targetBrgy = "ALL";

                // Category Prefix
                String categoryPrefix = "[GENERAL] ";
                if (chipCritical != null && chipCritical.isChecked()) categoryPrefix = "[URGENT] ";
                else if (chipEvent != null && chipEvent.isChecked()) categoryPrefix = "[EVENT] ";
                else if (chipAdvisory != null && chipAdvisory.isChecked()) categoryPrefix = "[ADVISORY] ";

                String fullTitle = categoryPrefix + title;

                dbHelper.insertMemo(fullTitle, message, targetBrgy, targetRole, eventDt, selectedAttachmentPath, selectedAttachmentName);
                selectedAttachmentPath = null;
                selectedAttachmentName = null;

                Toast.makeText(this, "📢 Broadcast Sent to Personnel!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        dialog.show();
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
        currentTabToken++;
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
        currentTabToken++;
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
            long cardUserId = cursor.getColumnIndex("user_id") != -1 ? cursor.getLong(cursor.getColumnIndexOrThrow("user_id")) : -1;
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
                final long currentLogId = logId;
                final long currentUserId = cardUserId;
                final String currentLogTimeIn = timeIn;
                final String currentLogTimeOut = timeOut;

                btnApprove.setOnClickListener(v -> {
                    updateCloudAttendanceStatus(currentLogId, currentUserId, currentLogTimeIn, currentLogTimeOut, "Approved");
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
                    showRejectionReasonDialog(currentLogId, currentUserId, currentLogTimeIn, currentLogTimeOut, "HRMO", () -> loadLogs(statusFilter));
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
        currentTabToken++;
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
        final int token = ++currentTabToken;

        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText("Photo Gallery");
        btnBackToBarangays.setVisibility(View.VISIBLE);
        layoutTabs.setVisibility(View.GONE);
        layoutContentContainer.removeAllViews();

        ProgressBar progressBar = new ProgressBar(this);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(-2, -2);
        pbParams.gravity = Gravity.CENTER_HORIZONTAL;
        pbParams.setMargins(0, 48, 0, 0);
        progressBar.setLayoutParams(pbParams);
        layoutContentContainer.addView(progressBar);

        TextView loadingText = new TextView(this);
        loadingText.setText("Loading gallery photos...");
        loadingText.setTextSize(14);
        loadingText.setTextColor(Color.parseColor("#6B7280"));
        loadingText.setGravity(Gravity.CENTER);
        loadingText.setPadding(0, 16, 0, 0);
        layoutContentContainer.addView(loadingText);

        executorService.execute(() -> {
            List<GalleryItem> items = new ArrayList<>();
            Cursor cursor = dbHelper.getAllAttendance();
            if (cursor != null) {
                try {
                    while (cursor.moveToNext()) {
                        String photoPath = cursor.getString(cursor.getColumnIndexOrThrow("photo_path"));
                        String timeOutPhotoPath = cursor.getString(cursor.getColumnIndexOrThrow("time_out_photo_path"));
                        String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                        String barangay = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
                        String timeIn = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));
                        String timeOut = cursor.getString(cursor.getColumnIndexOrThrow("time_out"));

                        if (photoPath != null && !photoPath.trim().isEmpty()) {
                            items.add(new GalleryItem(name, barangay, "Check-In: " + (timeIn != null ? timeIn : "N/A"), photoPath));
                        }
                        if (timeOutPhotoPath != null && !timeOutPhotoPath.trim().isEmpty()) {
                            items.add(new GalleryItem(name, barangay, "End Shift: " + (timeOut != null ? timeOut : "N/A"), timeOutPhotoPath));
                        }
                    }
                } finally {
                    cursor.close();
                }
            }

            mainHandler.post(() -> {
                if (token != currentTabToken) return;

                layoutContentContainer.removeAllViews();
                if (items.isEmpty()) {
                    TextView emptyText = new TextView(DashboardActivity.this);
                    emptyText.setText("No photos found.");
                    emptyText.setTextSize(14);
                    emptyText.setTextColor(Color.parseColor("#6B7280"));
                    emptyText.setPadding(0, 32, 0, 0);
                    layoutContentContainer.addView(emptyText);
                    return;
                }

                for (GalleryItem item : items) {
                    LinearLayout card = new LinearLayout(DashboardActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(32, 32, 32, 32);

                    GradientDrawable cardBg = new GradientDrawable();
                    cardBg.setColor(Color.WHITE);
                    cardBg.setCornerRadius(24f);
                    cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
                    card.setBackground(cardBg);

                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                    params.setMargins(0, 0, 0, 24);
                    card.setLayoutParams(params);

                    TextView txtDetails = new TextView(DashboardActivity.this);
                    txtDetails.setText("👤 " + item.name + "\n📍 " + item.barangay + "\n⏰ " + item.timestamp);
                    txtDetails.setTextSize(14);
                    txtDetails.setTextColor(Color.parseColor("#111827"));
                    txtDetails.setTypeface(null, Typeface.BOLD);
                    card.addView(txtDetails);

                    ImageView imgPhoto = new ImageView(DashboardActivity.this);
                    LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(-1, 500);
                    imgParams.setMargins(0, 24, 0, 0);
                    imgPhoto.setLayoutParams(imgParams);
                    imgPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);

                    if (item.photoPath.startsWith("http")) {
                        Picasso.get().load(item.photoPath).placeholder(android.R.drawable.ic_menu_camera).into(imgPhoto);
                    } else {
                        loadImageAsync(item.photoPath, imgPhoto, 600, 400);
                    }
                    imgPhoto.setOnClickListener(v -> showFullScreenImageDialog(item.photoPath));
                    card.addView(imgPhoto);

                    layoutContentContainer.addView(card);
                }
            });
        });
    }

    private static class GalleryItem {
        String name;
        String barangay;
        String timestamp;
        String photoPath;

        GalleryItem(String name, String barangay, String timestamp, String photoPath) {
            this.name = name != null ? name : "Worker";
            this.barangay = barangay != null ? barangay : "Valencia City";
            this.timestamp = timestamp;
            this.photoPath = photoPath;
        }
    }

    private void loadLocationsView() {
        final int token = ++currentTabToken;

        TextView tvTitle = findViewById(R.id.tvTitle);
        if (tvTitle != null) tvTitle.setText("GPS Tracking");
        btnBackToBarangays.setVisibility(View.VISIBLE);
        layoutTabs.setVisibility(View.GONE);
        layoutContentContainer.removeAllViews();

        ProgressBar progressBar = new ProgressBar(this);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(-2, -2);
        pbParams.gravity = Gravity.CENTER_HORIZONTAL;
        pbParams.setMargins(0, 48, 0, 0);
        progressBar.setLayoutParams(pbParams);
        layoutContentContainer.addView(progressBar);

        executorService.execute(() -> {
            List<LocationItem> items = new ArrayList<>();
            Cursor cursor = dbHelper.getAllAttendance();
            if (cursor != null) {
                try {
                    while (cursor.moveToNext()) {
                        String gps = cursor.getString(cursor.getColumnIndexOrThrow("gps_location"));
                        String name = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                        String barangay = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
                        String timestamp = cursor.getString(cursor.getColumnIndexOrThrow("time_in"));

                        if (gps != null && !gps.trim().isEmpty()) {
                            items.add(new LocationItem(name, barangay, timestamp, gps));
                        }
                    }
                } finally {
                    cursor.close();
                }
            }

            mainHandler.post(() -> {
                if (token != currentTabToken) return;

                layoutContentContainer.removeAllViews();
                if (items.isEmpty()) {
                    TextView emptyText = new TextView(DashboardActivity.this);
                    emptyText.setText("No locations found.");
                    emptyText.setTextSize(14);
                    emptyText.setTextColor(Color.parseColor("#6B7280"));
                    emptyText.setPadding(0, 32, 0, 0);
                    layoutContentContainer.addView(emptyText);
                    return;
                }

                for (LocationItem item : items) {
                    LinearLayout card = new LinearLayout(DashboardActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(32, 32, 32, 32);

                    GradientDrawable cardBg = new GradientDrawable();
                    cardBg.setColor(Color.WHITE);
                    cardBg.setCornerRadius(24f);
                    cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
                    card.setBackground(cardBg);

                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                    params.setMargins(0, 0, 0, 16);
                    card.setLayoutParams(params);

                    String cleanGps = GpsLocationHelper.cleanLocationString(item.gps);
                    String formattedSite = cleanGps.startsWith("📍") ? cleanGps : "📍 " + cleanGps;

                    TextView tv = new TextView(DashboardActivity.this);
                    tv.setText("👤 " + item.name + " (" + item.barangay + ")\n" + formattedSite + "\n⏰ Time: " + (item.timestamp != null ? item.timestamp : "N/A"));
                    tv.setTextSize(14);
                    tv.setTextColor(Color.parseColor("#111827"));
                    tv.setTypeface(null, Typeface.BOLD);
                    card.addView(tv);

                    layoutContentContainer.addView(card);
                }
            });
        });
    }

    private static class LocationItem {
        String name;
        String barangay;
        String timestamp;
        String gps;

        LocationItem(String name, String barangay, String timestamp, String gps) {
            this.name = name != null ? name : "Worker";
            this.barangay = barangay != null ? barangay : "Valencia City";
            this.timestamp = timestamp;
            this.gps = gps;
        }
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
