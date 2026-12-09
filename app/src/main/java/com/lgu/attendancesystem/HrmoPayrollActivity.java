package com.lgu.attendancesystem;

import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.lgu.attendancesystem.model.DtrRecord;

import java.util.ArrayList;
import java.util.List;

public class HrmoPayrollActivity extends AppCompatActivity {

    private RecyclerView rvHrmoPayroll;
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

                String displayName = fullName + (roleCode.isEmpty() ? "" : " • " + roleCode) + (barangayName == null || barangayName.isEmpty() ? "" : " (" + barangayName + ")");
                workerNames.add(displayName);
                dtrIds.add(dtrId);
                userIds.add(userId);
            } while (cursor.moveToNext());
            cursor.close();
        } else {
            if (cursor != null) cursor.close();
            Toast.makeText(this, "No pending DTRs awaiting HRMO approval.", Toast.LENGTH_SHORT).show();
        }

        adapter = new HrmoPayrollAdapter(endorsedDtrs, workerNames, this::generatePayroll);
        rvHrmoPayroll.setAdapter(adapter);
    }

    private void generatePayroll(DtrRecord record, double rate, int position) {
        if (position < dtrIds.size()) {
            long dtrId = dtrIds.get(position);
            long userId = userIds.get(position);

            boolean success = dbHelper.approveDtrAndGeneratePayroll(dtrId, userId, record.getTotalHours(), rate, loggedInHrmoId);
            if (success) {
                Toast.makeText(this, "Payroll Generated & Payslip Released Successfully!", Toast.LENGTH_SHORT).show();
                adapter.removeDtr(position);
                if (position < dtrIds.size()) {
                    dtrIds.remove(position);
                    userIds.remove(position);
                }
            } else {
                Toast.makeText(this, "Error generating payroll.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
