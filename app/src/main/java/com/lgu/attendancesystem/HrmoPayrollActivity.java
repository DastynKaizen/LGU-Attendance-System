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

public class HrmoPayrollActivity extends AppCompatActivity {

    private RecyclerView rvHrmoPayroll;
    private View layoutPayrollEmptyState;
    private TextView tvPayrollCutoffPeriod;
    private TextView tvActiveWorkersCount;
    private TextView tvShiftsInProgressCount;
    private TextView tvPendingEndorsementsCount;
    private TextView tvBarangaySummaryNote;

    private HrmoPayrollAdapter adapter;
    private final List<DtrRecord> endorsedDtrs = new ArrayList<>();
    private final List<String> workerNames = new ArrayList<>();
    private final List<Long> dtrIds = new ArrayList<>();
    private final List<Long> userIds = new ArrayList<>();
    private DatabaseHelper dbHelper;
    private long loggedInHrmoId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hrmo_payroll);

        dbHelper = DatabaseHelper.getInstance(this);
        SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        loggedInHrmoId = sharedPreferences.getLong("user_id", -1);

        rvHrmoPayroll = findViewById(R.id.rvHrmoPayroll);
        rvHrmoPayroll.setLayoutManager(new LinearLayoutManager(this));

        layoutPayrollEmptyState = findViewById(R.id.layoutPayrollEmptyState);
        tvPayrollCutoffPeriod = findViewById(R.id.tvPayrollCutoffPeriod);
        tvActiveWorkersCount = findViewById(R.id.tvActiveWorkersCount);
        tvShiftsInProgressCount = findViewById(R.id.tvShiftsInProgressCount);
        tvPendingEndorsementsCount = findViewById(R.id.tvPendingEndorsementsCount);
        tvBarangaySummaryNote = findViewById(R.id.tvBarangaySummaryNote);
        Button btnCheckAttendanceLogs = findViewById(R.id.btnCheckAttendanceLogs);
        Button btnRefreshPayrollStatus = findViewById(R.id.btnRefreshPayrollStatus);

        if (btnCheckAttendanceLogs != null) {
            btnCheckAttendanceLogs.setOnClickListener(v -> {
                Intent intent = new Intent(HrmoPayrollActivity.this, DashboardActivity.class);
                startActivity(intent);
            });
        }

        if (btnRefreshPayrollStatus != null) {
            btnRefreshPayrollStatus.setOnClickListener(v -> {
                loadEndorsedDtrs();
                Toast.makeText(HrmoPayrollActivity.this, "Payroll status updated", Toast.LENGTH_SHORT).show();
            });
        }

        loadEndorsedDtrs();
    }

    private void loadEndorsedDtrs() {
        endorsedDtrs.clear();
        workerNames.clear();
        dtrIds.clear();
        userIds.clear();

        Cursor cursor = dbHelper.getEndorsedDtrsForHrmo();
        if (cursor != null && cursor.moveToFirst()) {
            do {
                long dtrId = cursor.getLong(cursor.getColumnIndexOrThrow("dtr_id"));
                long userId = cursor.getLong(cursor.getColumnIndexOrThrow("user_id"));
                String fullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                String roleCode = cursor.getColumnIndex("role_code") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("role_code")) : "";
                String barangayName = cursor.getColumnIndex("barangay_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("barangay_name")) : "";

                String periodStart = cursor.getString(cursor.getColumnIndexOrThrow("period_start"));
                String periodEnd = cursor.getString(cursor.getColumnIndexOrThrow("period_end"));
                double totalHours = cursor.getDouble(cursor.getColumnIndexOrThrow("total_hours_rendered"));
                String status = cursor.getString(cursor.getColumnIndexOrThrow("status"));

                DtrRecord record = new DtrRecord((int) dtrId, (int) userId, periodStart, periodEnd, totalHours, status, 0, 0);
                endorsedDtrs.add(record);

                String displayName = fullName + (!roleCode.isEmpty() ? " • " + roleCode : "") + (barangayName != null && !barangayName.isEmpty() ? " (" + barangayName + ")" : "");
                workerNames.add(displayName);
                dtrIds.add(dtrId);
                userIds.add(userId);
            } while (cursor.moveToNext());
            cursor.close();
        } else {
            if (cursor != null) cursor.close();
        }

        adapter = new HrmoPayrollAdapter(endorsedDtrs, workerNames, this::generatePayroll);
        rvHrmoPayroll.setAdapter(adapter);

        updateEmptyStateAndSummary();
    }

    private void updateEmptyStateAndSummary() {
        if (endorsedDtrs.isEmpty()) {
            if (rvHrmoPayroll != null) rvHrmoPayroll.setVisibility(View.GONE);
            if (layoutPayrollEmptyState != null) layoutPayrollEmptyState.setVisibility(View.VISIBLE);

            // Compute active cutoff period string dynamically
            Calendar c = Calendar.getInstance();
            int day = c.get(Calendar.DAY_OF_MONTH);
            int maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH);
            SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.getDefault());
            String monthName = monthFmt.format(c.getTime());
            int year = c.get(Calendar.YEAR);

            String cutoffStr;
            if (day <= 15) {
                cutoffStr = "Current Cutoff: " + monthName + " 1 – " + monthName + " 15, " + year;
            } else {
                cutoffStr = "Current Cutoff: " + monthName + " 16 – " + monthName + " " + maxDay + ", " + year;
            }

            if (tvPayrollCutoffPeriod != null) {
                tvPayrollCutoffPeriod.setText(cutoffStr);
            }

            int activeWorkers = dbHelper.getActiveFieldWorkerCount();
            int shiftsInProgress = dbHelper.getActiveShiftsInProgressCount();
            int pendingEndorsed = dbHelper.getEndorsedPayrollCount();
            int barangaysWithEndorsed = dbHelper.getBarangaysWithEndorsedCount();

            if (tvActiveWorkersCount != null) tvActiveWorkersCount.setText(String.valueOf(activeWorkers));
            if (tvShiftsInProgressCount != null) tvShiftsInProgressCount.setText(String.valueOf(shiftsInProgress));
            if (tvPendingEndorsementsCount != null) tvPendingEndorsementsCount.setText(String.valueOf(pendingEndorsed));

            if (tvBarangaySummaryNote != null) {
                if (pendingEndorsed == 0) {
                    tvBarangaySummaryNote.setText("✓ All 31 Barangays up to date (0 pending endorsed DTRs)");
                } else {
                    tvBarangaySummaryNote.setText("• " + pendingEndorsed + " pending endorsed DTRs across " + barangaysWithEndorsed + " Barangays");
                }
            }
        } else {
            if (rvHrmoPayroll != null) rvHrmoPayroll.setVisibility(View.VISIBLE);
            if (layoutPayrollEmptyState != null) layoutPayrollEmptyState.setVisibility(View.GONE);
        }
    }

    private void generatePayroll(DtrRecord record, double rate, int position) {
        if (position >= 0 && position < dtrIds.size()) {
            long dtrId = dtrIds.get(position);
            long userId = userIds.get(position);

            boolean success = dbHelper.approveDtrAndGeneratePayroll(dtrId, userId, record.getTotalHours(), rate, loggedInHrmoId);
            if (success) {
                Toast.makeText(this, "Payroll Generated & Payslip Released Successfully!", Toast.LENGTH_SHORT).show();
                adapter.removeDtr(position);
                dtrIds.remove(position);
                userIds.remove(position);
                if (endorsedDtrs.isEmpty()) {
                    updateEmptyStateAndSummary();
                }
            } else {
                Toast.makeText(this, "Error generating payroll.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
