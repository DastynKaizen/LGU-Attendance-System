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

public class CoordinatorDtrActivity extends AppCompatActivity {

    private RecyclerView rvPendingDtrs;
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
            Toast.makeText(this, "No pending DTRs to endorse.", Toast.LENGTH_SHORT).show();
        }

        adapter = new DtrAdapter(pendingDtrs, workerNames, this::endorseRecord);
        rvPendingDtrs.setAdapter(adapter);
    }

    private void endorseRecord(DtrRecord record, int position) {
        if (position < dtrIds.size()) {
            long dtrId = dtrIds.get(position);
            boolean success = dbHelper.endorseDtr(dtrId, loggedInUserId);
            if (success) {
                Toast.makeText(this, "DTR Endorsed to HRMO successfully!", Toast.LENGTH_SHORT).show();
                adapter.removeDtr(position);
                if (position < dtrIds.size()) {
                    dtrIds.remove(position);
                }
            } else {
                Toast.makeText(this, "Failed to endorse DTR.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
