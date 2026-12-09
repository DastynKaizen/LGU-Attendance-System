package com.lgu.attendancesystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class WorkerPayrollActivity extends AppCompatActivity {

    private LinearLayout layoutContent;
    private DatabaseHelper dbHelper;
    private long loggedInUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_worker_payroll);

        dbHelper = DatabaseHelper.getInstance(this);
        SharedPreferences sharedPreferences = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        loggedInUserId = sharedPreferences.getLong("user_id", -1);

        layoutContent = findViewById(R.id.layoutWorkerPayrollContent);

        loadLocalPayslips();
    }

    private void loadLocalPayslips() {
        layoutContent.removeAllViews();

        Cursor cursor = dbHelper.getPayrollForUser(loggedInUserId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();
            TextView empty = new TextView(this);
            empty.setText("No official LGU payslips have been released by HRMO yet.");
            empty.setPadding(32, 32, 32, 32);
            empty.setTextSize(16);
            empty.setTextColor(Color.parseColor("#737974"));
            layoutContent.addView(empty);
            return;
        }

        do {
            long payrollId = cursor.getLong(cursor.getColumnIndexOrThrow("payroll_id"));
            long dtrId = cursor.getLong(cursor.getColumnIndexOrThrow("dtr_id"));
            double ratePerDay = cursor.getDouble(cursor.getColumnIndexOrThrow("rate_per_day"));
            double daysWorked = cursor.getDouble(cursor.getColumnIndexOrThrow("days_worked"));
            double grossAmount = cursor.getDouble(cursor.getColumnIndexOrThrow("gross_amount"));
            String status = cursor.getString(cursor.getColumnIndexOrThrow("disbursement_status"));
            String disbursedAt = cursor.getString(cursor.getColumnIndexOrThrow("disbursed_at"));
            String periodStart = cursor.getString(cursor.getColumnIndexOrThrow("period_start"));
            String periodEnd = cursor.getString(cursor.getColumnIndexOrThrow("period_end"));
            double totalHours = cursor.getColumnIndex("total_hours_rendered") != -1 ? cursor.getDouble(cursor.getColumnIndexOrThrow("total_hours_rendered")) : (daysWorked * 8.0);

            String fullName = cursor.getColumnIndex("full_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("full_name")) : "LGU Worker";
            String roleCode = cursor.getColumnIndex("role_code") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("role_code")) : "Community Worker";
            String barangayName = cursor.getColumnIndex("barangay_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("barangay_name")) : "Valencia City";
            String coordinatorName = cursor.getColumnIndex("coordinator_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("coordinator_name")) : null;
            String hrmoName = cursor.getColumnIndex("hrmo_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("hrmo_name")) : null;

            DtrPdfGenerator.PayslipInfo payslipInfo = new DtrPdfGenerator.PayslipInfo();
            payslipInfo.payrollId = payrollId;
            payslipInfo.dtrId = dtrId;
            payslipInfo.userId = loggedInUserId;
            payslipInfo.workerName = fullName;
            payslipInfo.roleCode = roleCode;
            payslipInfo.barangayName = barangayName;
            payslipInfo.periodStart = periodStart;
            payslipInfo.periodEnd = periodEnd;
            payslipInfo.totalHours = totalHours;
            payslipInfo.daysWorked = daysWorked;
            payslipInfo.ratePerDay = ratePerDay;
            payslipInfo.grossAmount = grossAmount;
            payslipInfo.disbursementStatus = status;
            payslipInfo.disbursedAt = disbursedAt;
            payslipInfo.coordinatorName = coordinatorName;
            payslipInfo.hrmoName = hrmoName;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(40, 40, 40, 40);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(32f);
            cardBg.setStroke(3, Color.parseColor("#006C4C"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, 32);
            card.setLayoutParams(params);

            TextView tvHeader = new TextView(this);
            tvHeader.setText("🏛️ LGU VALENCIA CITY — OFFICIAL PAYSLIP");
            tvHeader.setTextSize(15);
            tvHeader.setTypeface(null, Typeface.BOLD);
            tvHeader.setTextColor(Color.parseColor("#006C4C"));

            TextView tvCutoff = new TextView(this);
            String periodStr = (periodStart != null ? periodStart : "") + (periodEnd != null && !periodEnd.equals(periodStart) ? " to " + periodEnd : "");
            tvCutoff.setText(String.format("📅 Cut-off Period: %s\n📌 Disbursement Status: %s", 
                    periodStr.isEmpty() ? "Standard Shift" : periodStr,
                    status != null ? status.toUpperCase() : "RELEASED"));
            tvCutoff.setTextSize(13);
            tvCutoff.setTextColor(Color.parseColor("#737974"));
            tvCutoff.setPadding(0, 6, 0, 16);

            android.view.View divider1 = new android.view.View(this);
            divider1.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
            divider1.setBackgroundColor(Color.parseColor("#E0E0E0"));

            TextView tvEmployeeInfo = new TextView(this);
            tvEmployeeInfo.setText(String.format("👤 Employee: %s\n💼 Role: %s\n📍 Assigned Office/Barangay: %s", 
                    fullName, roleCode, barangayName != null ? barangayName : "Valencia City"));
            tvEmployeeInfo.setTextSize(14);
            tvEmployeeInfo.setTypeface(null, Typeface.BOLD);
            tvEmployeeInfo.setTextColor(Color.parseColor("#1A1C19"));
            tvEmployeeInfo.setPadding(0, 16, 0, 16);

            android.view.View divider2 = new android.view.View(this);
            divider2.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
            divider2.setBackgroundColor(Color.parseColor("#E0E0E0"));

            TextView tvBreakdown = new TextView(this);
            String breakdownText = String.format(Locale.getDefault(),
                    "⏱️ Total Shift Hours: %.1f hrs\n" +
                    "📅 Days Worked (Form 48): %.1f days\n" +
                    "💵 Rate per Day: ₱%.2f\n" +
                    "💰 Gross Salary Amount: ₱%.2f",
                    totalHours, daysWorked, ratePerDay, grossAmount);
            tvBreakdown.setText(breakdownText);
            tvBreakdown.setTextSize(14);
            tvBreakdown.setTextColor(Color.parseColor("#37474F"));
            tvBreakdown.setLineSpacing(3f, 1.2f);
            tvBreakdown.setPadding(0, 16, 0, 16);

            android.view.View divider3 = new android.view.View(this);
            divider3.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
            divider3.setBackgroundColor(Color.parseColor("#E0E0E0"));

            TextView tvTrail = new TextView(this);
            StringBuilder trailBuilder = new StringBuilder();
            trailBuilder.append("APPROVAL & VERIFICATION TRAIL:\n");
            trailBuilder.append("✓ Level 1: Verified & Endorsed by ").append(coordinatorName != null ? coordinatorName : "Barangay Coordinator").append("\n");
            trailBuilder.append("✓ Level 2: Approved & Disbursed by ").append(hrmoName != null ? hrmoName : "HRMO Admin");
            if (disbursedAt != null && !disbursedAt.isEmpty()) {
                trailBuilder.append("\n🕒 Disbursed at: ").append(disbursedAt);
            }
            tvTrail.setText(trailBuilder.toString());
            tvTrail.setTextSize(12);
            tvTrail.setTextColor(Color.parseColor("#006C4C"));
            tvTrail.setPadding(0, 16, 0, 16);

            // Action Buttons Container
            LinearLayout btnContainer = new LinearLayout(this);
            btnContainer.setOrientation(LinearLayout.HORIZONTAL);
            btnContainer.setPadding(0, 12, 0, 0);

            Button btnExportForm48 = new Button(this);
            btnExportForm48.setText("📄 Form 48 (DTR)");
            btnExportForm48.setTextSize(12f);
            btnExportForm48.setBackgroundColor(Color.parseColor("#006C4C"));
            btnExportForm48.setTextColor(Color.WHITE);
            LinearLayout.LayoutParams btnParams1 = new LinearLayout.LayoutParams(0, -2, 1f);
            btnParams1.setMargins(0, 0, 8, 0);
            btnExportForm48.setLayoutParams(btnParams1);

            Button btnExportAccomplishment = new Button(this);
            btnExportAccomplishment.setText("📋 Accomplishment");
            btnExportAccomplishment.setTextSize(12f);
            btnExportAccomplishment.setBackgroundColor(Color.parseColor("#388E3C"));
            btnExportAccomplishment.setTextColor(Color.WHITE);
            LinearLayout.LayoutParams btnParams2 = new LinearLayout.LayoutParams(0, -2, 1f);
            btnParams2.setMargins(8, 0, 0, 0);
            btnExportAccomplishment.setLayoutParams(btnParams2);

            btnExportForm48.setOnClickListener(v -> exportDocument(payslipInfo, true));
            btnExportAccomplishment.setOnClickListener(v -> exportDocument(payslipInfo, false));

            btnContainer.addView(btnExportForm48);
            btnContainer.addView(btnExportAccomplishment);

            card.addView(tvHeader);
            card.addView(tvCutoff);
            card.addView(divider1);
            card.addView(tvEmployeeInfo);
            card.addView(divider2);
            card.addView(tvBreakdown);
            card.addView(divider3);
            card.addView(tvTrail);
            card.addView(btnContainer);

            layoutContent.addView(card);
        } while (cursor.moveToNext());

        cursor.close();
    }

    private void exportDocument(DtrPdfGenerator.PayslipInfo payslip, boolean isForm48) {
        try {
            List<DtrPdfGenerator.AttendanceLogInfo> logsList = new ArrayList<>();
            Cursor attCursor = dbHelper.getAttendanceLogsForPeriod(loggedInUserId, payslip.periodStart, payslip.periodEnd);
            if (attCursor != null && attCursor.moveToFirst()) {
                do {
                    DtrPdfGenerator.AttendanceLogInfo att = new DtrPdfGenerator.AttendanceLogInfo();
                    att.logId = attCursor.getLong(attCursor.getColumnIndexOrThrow("log_id"));
                    att.timeIn = attCursor.getString(attCursor.getColumnIndexOrThrow("time_in"));
                    att.timeOut = attCursor.getString(attCursor.getColumnIndexOrThrow("time_out"));
                    att.shiftType = attCursor.getString(attCursor.getColumnIndexOrThrow("shift_type"));
                    att.gpsLocation = attCursor.getString(attCursor.getColumnIndexOrThrow("gps_location"));
                    att.hrmoApproval = attCursor.getString(attCursor.getColumnIndexOrThrow("hrmo_approval"));
                    att.approvalTimestamp = attCursor.getString(attCursor.getColumnIndexOrThrow("approval_timestamp"));
                    logsList.add(att);
                } while (attCursor.moveToNext());
                attCursor.close();
            } else if (attCursor != null) {
                attCursor.close();
            }

            File pdfFile = isForm48 ?
                    DtrPdfGenerator.generateForm48Pdf(this, payslip, logsList) :
                    DtrPdfGenerator.generateAccomplishmentReportPdf(this, payslip, logsList);

            Uri contentUri = FileProvider.getUriForFile(this, "com.lgu.attendancesystem.fileprovider", pdfFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, (isForm48 ? "Form 48 (DTR) — " : "Accomplishment Report — ") + payslip.workerName);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(shareIntent, isForm48 ? "Share / Print Civil Service Form 48" : "Share / Print Accomplishment Report"));
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to generate PDF document: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
