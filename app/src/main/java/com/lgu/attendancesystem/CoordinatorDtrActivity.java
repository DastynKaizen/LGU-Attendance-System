package com.lgu.attendancesystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.lgu.attendancesystem.model.DtrRecord;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class CoordinatorDtrActivity extends AppCompatActivity {

    private RecyclerView rvPendingDtrs;
    private View layoutCoordinatorDtrEmptyState;
    private TextView tvCoordCutoffPeriod;
    private TextView tvCoordActiveWorkersCount;
    private TextView tvCoordShiftsInProgressCount;
    private TextView tvCoordPendingEndorsementsCount;
    private TextView tvCoordActivityNote;

    private DtrAdapter adapter;
    private final List<DtrRecord> pendingDtrs = new ArrayList<>();
    private final List<String> workerNames = new ArrayList<>();
    private final List<Long> dtrIds = new ArrayList<>();
    private DatabaseHelper dbHelper;
    private long loggedInUserId;
    private long coordinatorBarangayId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coordinator_dtr);

        dbHelper = DatabaseHelper.getInstance(this);
        SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        loggedInUserId = sharedPreferences.getLong("user_id", -1);
        coordinatorBarangayId = sharedPreferences.getLong("barangay_id", -1);

        rvPendingDtrs = findViewById(R.id.rvPendingDtrs);
        rvPendingDtrs.setLayoutManager(new LinearLayoutManager(this));

        layoutCoordinatorDtrEmptyState = findViewById(R.id.layoutCoordinatorDtrEmptyState);
        tvCoordCutoffPeriod = findViewById(R.id.tvCoordCutoffPeriod);
        tvCoordActiveWorkersCount = findViewById(R.id.tvCoordActiveWorkersCount);
        tvCoordShiftsInProgressCount = findViewById(R.id.tvCoordShiftsInProgressCount);
        tvCoordPendingEndorsementsCount = findViewById(R.id.tvCoordPendingEndorsementsCount);
        tvCoordActivityNote = findViewById(R.id.tvCoordActivityNote);

        Button btnCoordCheckShiftLogs = findViewById(R.id.btnCoordCheckShiftLogs);
        Button btnCoordRefreshDtrStatus = findViewById(R.id.btnCoordRefreshDtrStatus);

        if (btnCoordCheckShiftLogs != null) {
            btnCoordCheckShiftLogs.setOnClickListener(v -> finish());
        }

        if (btnCoordRefreshDtrStatus != null) {
            btnCoordRefreshDtrStatus.setOnClickListener(v -> {
                loadPendingDtrs();
                Toast.makeText(CoordinatorDtrActivity.this, "DTR status updated", Toast.LENGTH_SHORT).show();
            });
        }

        loadPendingDtrs();
    }

    private void loadPendingDtrs() {
        pendingDtrs.clear();
        workerNames.clear();
        dtrIds.clear();

        Cursor cursor = dbHelper.getPendingDtrsForCoordinator(coordinatorBarangayId);
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long dtrId = cursor.getLong(cursor.getColumnIndexOrThrow("dtr_id"));
                long userId = cursor.getLong(cursor.getColumnIndexOrThrow("user_id"));
                String fullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                String roleCode = cursor.getColumnIndex("role_code") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("role_code")) : "";
                String periodStart = cursor.getString(cursor.getColumnIndexOrThrow("period_start"));
                String periodEnd = cursor.getString(cursor.getColumnIndexOrThrow("period_end"));
                double totalHours = cursor.getDouble(cursor.getColumnIndexOrThrow("total_hours_rendered"));
                String status = cursor.getString(cursor.getColumnIndexOrThrow("status"));

                DtrRecord record = new DtrRecord((int) dtrId, (int) userId, periodStart, periodEnd, totalHours, status, 0, 0);

                pendingDtrs.add(record);
                String displayName = fullName + (roleCode.isEmpty() ? "" : " • " + roleCode);
                workerNames.add(displayName);
                dtrIds.add(dtrId);
            } while (cursor.moveToNext());
            cursor.close();
        } else {
            if (cursor != null) cursor.close();
        }

        adapter = new DtrAdapter(pendingDtrs, workerNames, this::endorseRecord);
        rvPendingDtrs.setAdapter(adapter);

        updateEmptyStateAndSummary();
    }

    private void updateEmptyStateAndSummary() {
        if (pendingDtrs.isEmpty()) {
            if (rvPendingDtrs != null) rvPendingDtrs.setVisibility(View.GONE);
            if (layoutCoordinatorDtrEmptyState != null) layoutCoordinatorDtrEmptyState.setVisibility(View.VISIBLE);

            Calendar c = Calendar.getInstance();
            int day = c.get(Calendar.DAY_OF_MONTH);
            int maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH);
            SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.getDefault());
            String monthName = monthFmt.format(c.getTime()).toUpperCase(Locale.ROOT);
            int year = c.get(Calendar.YEAR);

            String cutoffStr;
            if (day <= 15) {
                cutoffStr = "ACTIVE PERIOD: " + monthName + " 1–15, " + year;
            } else {
                cutoffStr = "ACTIVE PERIOD: " + monthName + " 16–" + maxDay + ", " + year;
            }

            if (tvCoordCutoffPeriod != null) {
                tvCoordCutoffPeriod.setText(cutoffStr);
            }

            int assignedWorkers = dbHelper.getActiveFieldWorkerCountForBarangay(coordinatorBarangayId);
            int shiftsInProgress = dbHelper.getActiveShiftsInProgressCountForBarangay(coordinatorBarangayId);
            int pendingDtrsCount = dbHelper.getPendingDtrCountForBarangay(coordinatorBarangayId);

            if (tvCoordActiveWorkersCount != null) tvCoordActiveWorkersCount.setText(String.valueOf(assignedWorkers));
            if (tvCoordShiftsInProgressCount != null) tvCoordShiftsInProgressCount.setText(String.valueOf(shiftsInProgress));
            if (tvCoordPendingEndorsementsCount != null) tvCoordPendingEndorsementsCount.setText(String.valueOf(pendingDtrsCount));

            if (tvCoordActivityNote != null) {
                if (pendingDtrsCount == 0) {
                    tvCoordActivityNote.setText("✓ All worker shifts in your barangay are up to date");
                } else {
                    tvCoordActivityNote.setText("• " + pendingDtrsCount + " DTR records awaiting your Level 1 endorsement");
                }
            }
        } else {
            if (rvPendingDtrs != null) rvPendingDtrs.setVisibility(View.VISIBLE);
            if (layoutCoordinatorDtrEmptyState != null) layoutCoordinatorDtrEmptyState.setVisibility(View.GONE);
        }
    }

    private void endorseRecord(DtrRecord record, int position) {
        if (position < dtrIds.size()) {
            long dtrId = dtrIds.get(position);
            boolean success = dbHelper.endorseDtr(dtrId, loggedInUserId);
            if (success) {
                // SYNC DTR ENDORSEMENT TO SUPABASE CLOUD
                java.util.Map<String, Object> updates = new java.util.HashMap<>();
                updates.put("status", "ENDORSED");
                updates.put("endorsed_by_coordinator_id", loggedInUserId);
                com.lgu.attendancesystem.network.ApiClient.getClient().updateDtrRecord("eq." + dtrId, updates).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.DtrRecord>>() {
                    @Override public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> response) {}
                    @Override public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.DtrRecord>> call, Throwable t) {}
                });

                Toast.makeText(this, "DTR Endorsed to HRMO successfully!", Toast.LENGTH_SHORT).show();
                adapter.removeDtr(position);
                if (position < dtrIds.size()) {
                    dtrIds.remove(position);
                }
                if (pendingDtrs.isEmpty()) {
                    updateEmptyStateAndSummary();
                }
            } else {
                Toast.makeText(this, "Failed to endorse DTR.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
