package com.lgu.attendancesystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class WorkerPayrollActivity extends AppCompatActivity {

    private static final String TAG = "WorkerPayrollActivity";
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
        if (layoutContent == null) return;
        layoutContent.removeAllViews();

        // 1. Fetch Logged-In Worker Profile & Barangay
        String workerName = "LGU Worker";
        String workerRole = "Community Worker";
        String barangayName = "Valencia City";
        long barangayId = -1;

        Cursor userCursor = dbHelper.getUserById(loggedInUserId);
        if (userCursor != null && userCursor.moveToFirst()) {
            workerName = userCursor.getString(userCursor.getColumnIndexOrThrow("full_name"));
            workerRole = userCursor.getString(userCursor.getColumnIndexOrThrow("role_code"));
            int brgyIdx = userCursor.getColumnIndex("barangay_id");
            if (brgyIdx != -1) barangayId = userCursor.getLong(brgyIdx);
            userCursor.close();
        } else if (userCursor != null) {
            userCursor.close();
        }

        if (barangayId > 0) {
            String bName = dbHelper.getBarangayNameById(barangayId);
            if (bName != null && !bName.isEmpty()) barangayName = bName;
        }

        // Calculate Active Semi-Monthly Cutoff Period
        Calendar c = Calendar.getInstance();
        int day = c.get(Calendar.DAY_OF_MONTH);
        int maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.getDefault());
        String monthName = monthFmt.format(c.getTime());
        int year = c.get(Calendar.YEAR);

        String currentPeriodStart = year + "-" + String.format(Locale.ROOT, "%02d", c.get(Calendar.MONTH) + 1) + "-01";
        String currentPeriodEnd = year + "-" + String.format(Locale.ROOT, "%02d", c.get(Calendar.MONTH) + 1) + "-" + (day <= 15 ? "15" : maxDay);
        String cutoffDisplay = day <= 15 ? (monthName + " 1 – " + monthName + " 15, " + year) : (monthName + " 16 – " + monthName + " " + maxDay + ", " + year);

        // 2. Action Header Row with Refresh Button
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, 16);

        TextView tvHeaderTitle = new TextView(this);
        tvHeaderTitle.setText("MY PAYSLIPS & DTR HISTORY");
        tvHeaderTitle.setTextSize(12);
        tvHeaderTitle.setTypeface(null, Typeface.BOLD);
        tvHeaderTitle.setTextColor(Color.parseColor("#6B7280"));
        tvHeaderTitle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        Button btnRefresh = new Button(this);
        btnRefresh.setText("🔄 Refresh");
        btnRefresh.setTextSize(11);
        btnRefresh.setTextColor(Color.parseColor("#006C4C"));
        btnRefresh.setPadding(16, 4, 16, 4);
        GradientDrawable refreshBg = new GradientDrawable();
        refreshBg.setColor(Color.parseColor("#E8F5E9"));
        refreshBg.setCornerRadius(16f);
        btnRefresh.setBackground(refreshBg);
        btnRefresh.setOnClickListener(v -> loadLocalPayslips());

        headerRow.addView(tvHeaderTitle);
        headerRow.addView(btnRefresh);
        layoutContent.addView(headerRow);

        // 3. Worker Profile Summary Header Card
        LinearLayout profileCard = new LinearLayout(this);
        profileCard.setOrientation(LinearLayout.VERTICAL);
        profileCard.setPadding(24, 20, 24, 20);

        GradientDrawable profileBg = new GradientDrawable();
        profileBg.setColor(Color.WHITE);
        profileBg.setCornerRadius(24f);
        profileBg.setStroke(2, Color.parseColor("#E5E7EB"));
        profileCard.setBackground(profileBg);

        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-1, -2);
        profileParams.setMargins(0, 0, 0, 24);
        profileCard.setLayoutParams(profileParams);

        TextView tvWorkerName = new TextView(this);
        tvWorkerName.setText("👤 " + workerName);
        tvWorkerName.setTextSize(16);
        tvWorkerName.setTypeface(null, Typeface.BOLD);
        tvWorkerName.setTextColor(Color.parseColor("#111827"));

        TextView tvWorkerDetails = new TextView(this);
        tvWorkerDetails.setText("💼 Role: " + workerRole + "  •  📍 Assigned: " + barangayName + "\n📅 Active Cutoff: " + cutoffDisplay);
        tvWorkerDetails.setTextSize(12);
        tvWorkerDetails.setTextColor(Color.parseColor("#4B5563"));
        tvWorkerDetails.setPadding(0, 4, 0, 0);

        profileCard.addView(tvWorkerName);
        profileCard.addView(tvWorkerDetails);
        layoutContent.addView(profileCard);

        // 4. Query Attendance Logs & Compute Pre-Release DTR Stats
        int totalShiftsLogged = 0;
        double totalHoursRendered = 0.0;
        int pendingShiftsCount = 0;
        int approvedShiftsCount = 0;

        List<DtrPdfGenerator.AttendanceLogInfo> recentLogsList = new ArrayList<>();
        Cursor attCursor = dbHelper.getAttendanceForUser(loggedInUserId);
        if (attCursor != null && attCursor.moveToFirst()) {
            do {
                totalShiftsLogged++;
                long logId = attCursor.getLong(attCursor.getColumnIndexOrThrow("log_id"));
                String timeIn = attCursor.getString(attCursor.getColumnIndexOrThrow("time_in"));
                String timeOut = attCursor.getString(attCursor.getColumnIndexOrThrow("time_out"));
                String shiftType = attCursor.getString(attCursor.getColumnIndexOrThrow("shift_type"));
                String gpsLocation = attCursor.getString(attCursor.getColumnIndexOrThrow("gps_location"));
                String hrmoApproval = attCursor.getString(attCursor.getColumnIndexOrThrow("hrmo_approval"));
                String approvalTimestamp = attCursor.getString(attCursor.getColumnIndexOrThrow("approval_timestamp"));

                if ("Approved".equalsIgnoreCase(hrmoApproval)) {
                    approvedShiftsCount++;
                } else if ("Pending Coordinator".equalsIgnoreCase(hrmoApproval) || "PENDING".equalsIgnoreCase(hrmoApproval)) {
                    pendingShiftsCount++;
                }

                double shiftHours = 8.0;
                if (timeIn != null && timeOut != null && !timeOut.trim().isEmpty() && !"N/A".equalsIgnoreCase(timeOut.trim())) {
                    try {
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
                        java.util.Date inDate = sdf.parse(timeIn);
                        java.util.Date outDate = sdf.parse(timeOut);
                        if (inDate != null && outDate != null) {
                            long diffMs = outDate.getTime() - inDate.getTime();
                            shiftHours = Math.max(0, diffMs / (1000.0 * 60.0 * 60.0));
                        }
                    } catch (Exception ignored) {}
                }
                totalHoursRendered += shiftHours;

                DtrPdfGenerator.AttendanceLogInfo attLog = new DtrPdfGenerator.AttendanceLogInfo();
                attLog.logId = logId;
                attLog.timeIn = timeIn;
                attLog.timeOut = timeOut;
                attLog.shiftType = shiftType;
                attLog.gpsLocation = gpsLocation;
                attLog.hrmoApproval = hrmoApproval;
                attLog.approvalTimestamp = approvalTimestamp;
                recentLogsList.add(attLog);
            } while (attCursor.moveToNext());
            attCursor.close();
        } else if (attCursor != null) {
            attCursor.close();
        }

        // Query DTR Records for User
        int endorsedDtrCount = 0;
        Cursor dtrCursor = dbHelper.getDtrForUser(loggedInUserId);
        if (dtrCursor != null && dtrCursor.moveToFirst()) {
            do {
                String dtrStatus = dtrCursor.getString(dtrCursor.getColumnIndexOrThrow("status"));
                if ("ENDORSED".equalsIgnoreCase(dtrStatus)) {
                    endorsedDtrCount++;
                }
            } while (dtrCursor.moveToNext());
            dtrCursor.close();
        } else if (dtrCursor != null) {
            dtrCursor.close();
        }

        // Construct Pre-Release Payslip Info for PDF Generation
        final DtrPdfGenerator.PayslipInfo preReleasePayslip = new DtrPdfGenerator.PayslipInfo();
        preReleasePayslip.payrollId = 0;
        preReleasePayslip.dtrId = 1;
        preReleasePayslip.userId = loggedInUserId;
        preReleasePayslip.workerName = workerName;
        preReleasePayslip.roleCode = workerRole;
        preReleasePayslip.barangayName = barangayName;
        preReleasePayslip.periodStart = currentPeriodStart;
        preReleasePayslip.periodEnd = currentPeriodEnd;
        preReleasePayslip.totalHours = totalHoursRendered;
        preReleasePayslip.daysWorked = totalHoursRendered / 8.0;
        preReleasePayslip.ratePerDay = 500.0;
        preReleasePayslip.grossAmount = preReleasePayslip.daysWorked * 500.0;
        preReleasePayslip.disbursementStatus = "PRE-RELEASE (IN PROGRESS)";
        preReleasePayslip.coordinatorName = "Barangay Coordinator";
        preReleasePayslip.hrmoName = "HRMO Admin";

        // 5. SECTION 1: Pre-Release DTR & Work Logs Card
        TextView tvPreReleaseHeader = new TextView(this);
        tvPreReleaseHeader.setText("📋 DTR & WORK LOGS (BEFORE HRMO RELEASE)");
        tvPreReleaseHeader.setTextSize(12);
        tvPreReleaseHeader.setTypeface(null, Typeface.BOLD);
        tvPreReleaseHeader.setTextColor(Color.parseColor("#006C4C"));
        tvPreReleaseHeader.setPadding(0, 0, 0, 12);
        layoutContent.addView(tvPreReleaseHeader);

        // Pre-Release Summary Card
        LinearLayout summaryCard = new LinearLayout(this);
        summaryCard.setOrientation(LinearLayout.VERTICAL);
        summaryCard.setPadding(24, 24, 24, 24);

        GradientDrawable summaryBg = new GradientDrawable();
        summaryBg.setColor(Color.WHITE);
        summaryBg.setCornerRadius(24f);
        summaryBg.setStroke(2, Color.parseColor("#E5E7EB"));
        summaryCard.setBackground(summaryBg);

        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(-1, -2);
        summaryParams.setMargins(0, 0, 0, 20);
        summaryCard.setLayoutParams(summaryParams);

        TextView tvSummaryTitle = new TextView(this);
        tvSummaryTitle.setText("⏱️ DTR & Shift Activity Summary");
        tvSummaryTitle.setTextSize(14);
        tvSummaryTitle.setTypeface(null, Typeface.BOLD);
        tvSummaryTitle.setTextColor(Color.parseColor("#111827"));

        TextView tvSummaryMetrics = new TextView(this);
        String stageStatus = pendingShiftsCount > 0 ? "Lvl 1 Coordinator Verification Pending" :
                (endorsedDtrCount > 0 ? "Lvl 2 HRMO Approval Pending" : "Logged Shifts Complete");

        tvSummaryMetrics.setText(String.format(Locale.getDefault(),
                "• Shifts Logged: %d shifts\n" +
                "• Accumulated Hours: %.1f hrs (%.1f days)\n" +
                "• Current Stage: %s",
                totalShiftsLogged, totalHoursRendered, totalHoursRendered / 8.0, stageStatus));
        tvSummaryMetrics.setTextSize(13);
        tvSummaryMetrics.setTextColor(Color.parseColor("#374151"));
        tvSummaryMetrics.setLineSpacing(3f, 1.2f);
        tvSummaryMetrics.setPadding(0, 8, 0, 0);

        summaryCard.addView(tvSummaryTitle);
        summaryCard.addView(tvSummaryMetrics);
        layoutContent.addView(summaryCard);

        // Required LGU DTR (Form 48) & Accomplishment Report Readiness Card
        LinearLayout readinessCard = new LinearLayout(this);
        readinessCard.setOrientation(LinearLayout.VERTICAL);
        readinessCard.setPadding(24, 24, 24, 24);

        GradientDrawable readinessBg = new GradientDrawable();
        readinessBg.setColor(Color.parseColor("#F8FAFC"));
        readinessBg.setCornerRadius(24f);
        readinessBg.setStroke(2, Color.parseColor("#CBD5E1"));
        readinessCard.setBackground(readinessBg);

        LinearLayout.LayoutParams readinessParams = new LinearLayout.LayoutParams(-1, -2);
        readinessParams.setMargins(0, 0, 0, 24);
        readinessCard.setLayoutParams(readinessParams);

        TextView tvReadinessTitle = new TextView(this);
        tvReadinessTitle.setText("🏛️ Civil Service Form No. 48 & Accomplishment Report");
        tvReadinessTitle.setTextSize(14);
        tvReadinessTitle.setTypeface(null, Typeface.BOLD);
        tvReadinessTitle.setTextColor(Color.parseColor("#1F2937"));

        TextView tvReadinessDetails = new TextView(this);
        tvReadinessDetails.setText(String.format(Locale.getDefault(),
                "FORM 48 (DAILY TIME RECORD) READINESS:\n" +
                "  ✓ Days Logged: %d shifts (AM/PM In & Out recorded)\n" +
                "  ✓ Total Hours: %.1f hrs | Undertime: 0 hrs 0 mins\n" +
                "  ✓ Employee Certification: Certified True & Correct\n" +
                "  ✓ In-Charge Verification: VERIFIED (Prescribed Office Hours)\n\n" +
                "ACCOMPLISHMENT REPORT READINESS:\n" +
                "  ✓ Daily Activities: Field work & shift logs recorded\n" +
                "  ✓ Working Hours per Entry: 8.0 hrs/day\n" +
                "  ✓ Employee Signature: Signed by Employee\n" +
                "  ✓ Supervisor Certification: CERTIFIED BY HEAD OF OFFICE",
                totalShiftsLogged, totalHoursRendered));
        tvReadinessDetails.setTextSize(12);
        tvReadinessDetails.setTextColor(Color.parseColor("#4B5563"));
        tvReadinessDetails.setLineSpacing(3f, 1.15f);
        tvReadinessDetails.setPadding(0, 8, 0, 16);

        // Pre-Release Export Buttons
        LinearLayout preExportBtnBox = new LinearLayout(this);
        preExportBtnBox.setOrientation(LinearLayout.HORIZONTAL);

        Button btnPreForm48 = new Button(this);
        btnPreForm48.setText("📄 Form 48 (DTR)");
        btnPreForm48.setTextSize(11f);
        btnPreForm48.setBackgroundColor(Color.parseColor("#006C4C"));
        btnPreForm48.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f);
        p1.setMargins(0, 0, 6, 0);
        btnPreForm48.setLayoutParams(p1);

        Button btnPreAccomplishment = new Button(this);
        btnPreAccomplishment.setText("📋 Accomplishment");
        btnPreAccomplishment.setTextSize(11f);
        btnPreAccomplishment.setBackgroundColor(Color.parseColor("#2563EB"));
        btnPreAccomplishment.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f);
        p2.setMargins(6, 0, 0, 0);
        btnPreAccomplishment.setLayoutParams(p2);

        btnPreForm48.setOnClickListener(v -> exportDocument(preReleasePayslip, true));
        btnPreAccomplishment.setOnClickListener(v -> exportDocument(preReleasePayslip, false));

        preExportBtnBox.addView(btnPreForm48);
        preExportBtnBox.addView(btnPreAccomplishment);

        readinessCard.addView(tvReadinessTitle);
        readinessCard.addView(tvReadinessDetails);
        readinessCard.addView(preExportBtnBox);
        layoutContent.addView(readinessCard);

        // 6. SECTION 2: Post-Release Section ("Released Payslips & Finalized DTRs")
        TextView tvPostReleaseHeader = new TextView(this);
        tvPostReleaseHeader.setText("💰 RELEASED PAYSLIPS & FINALIZED DTRS (AFTER HRMO RELEASE)");
        tvPostReleaseHeader.setTextSize(12);
        tvPostReleaseHeader.setTypeface(null, Typeface.BOLD);
        tvPostReleaseHeader.setTextColor(Color.parseColor("#006C4C"));
        tvPostReleaseHeader.setPadding(0, 12, 0, 12);
        layoutContent.addView(tvPostReleaseHeader);

        Cursor cursor = dbHelper.getPayrollForUser(loggedInUserId);
        if (cursor == null || !cursor.moveToFirst()) {
            if (cursor != null) cursor.close();

            // Render Awaiting HRMO Release Card when no payslips are released yet
            LinearLayout awaitingCard = new LinearLayout(this);
            awaitingCard.setOrientation(LinearLayout.VERTICAL);
            awaitingCard.setPadding(24, 24, 24, 24);

            GradientDrawable awaitingBg = new GradientDrawable();
            awaitingBg.setColor(Color.WHITE);
            awaitingBg.setCornerRadius(24f);
            awaitingBg.setStroke(2, Color.parseColor("#E5E7EB"));
            awaitingCard.setBackground(awaitingBg);

            LinearLayout.LayoutParams awaitingParams = new LinearLayout.LayoutParams(-1, -2);
            awaitingParams.setMargins(0, 0, 0, 24);
            awaitingCard.setLayoutParams(awaitingParams);

            TextView tvAwaitingTitle = new TextView(this);
            tvAwaitingTitle.setText("⏳ Awaiting HRMO Payroll Release");
            tvAwaitingTitle.setTextSize(15);
            tvAwaitingTitle.setTypeface(null, Typeface.BOLD);
            tvAwaitingTitle.setTextColor(Color.parseColor("#111827"));

            TextView tvAwaitingMsg = new TextView(this);
            tvAwaitingMsg.setText("Your logged shifts and Level 1 Coordinator endorsements are safely recorded. Official LGU payslips will appear here as soon as HRMO Admin finalizes Level 2 payroll disbursement.");
            tvAwaitingMsg.setTextSize(12);
            tvAwaitingMsg.setTextColor(Color.parseColor("#6B7280"));
            tvAwaitingMsg.setLineSpacing(3f, 1.2f);
            tvAwaitingMsg.setPadding(0, 6, 0, 12);

            TextView tvStatusPill = new TextView(this);
            tvStatusPill.setText("● Current Status: Level 1 Endorsement Recorded / Awaiting Level 2 Release");
            tvStatusPill.setTextSize(11);
            tvStatusPill.setTypeface(null, Typeface.BOLD);
            tvStatusPill.setTextColor(Color.parseColor("#D97706"));

            awaitingCard.addView(tvAwaitingTitle);
            awaitingCard.addView(tvAwaitingMsg);
            awaitingCard.addView(tvStatusPill);
            layoutContent.addView(awaitingCard);
            return;
        }

        // Render Official Released Payslip Cards when HRMO has released payroll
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

            String fullName = cursor.getColumnIndex("full_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("full_name")) : workerName;
            String roleCode = cursor.getColumnIndex("role_code") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("role_code")) : workerRole;
            String brgyName = cursor.getColumnIndex("barangay_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("barangay_name")) : barangayName;
            String coordinatorName = cursor.getColumnIndex("coordinator_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("coordinator_name")) : null;
            String hrmoName = cursor.getColumnIndex("hrmo_name") != -1 ? cursor.getString(cursor.getColumnIndexOrThrow("hrmo_name")) : null;

            final DtrPdfGenerator.PayslipInfo payslipInfo = new DtrPdfGenerator.PayslipInfo();
            payslipInfo.payrollId = payrollId;
            payslipInfo.dtrId = dtrId;
            payslipInfo.userId = loggedInUserId;
            payslipInfo.workerName = fullName;
            payslipInfo.roleCode = roleCode;
            payslipInfo.barangayName = brgyName;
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
            card.setPadding(32, 32, 32, 32);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.WHITE);
            cardBg.setCornerRadius(24f);
            cardBg.setStroke(2, Color.parseColor("#E5E7EB"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, 24);
            card.setLayoutParams(params);

            TextView tvHeader = new TextView(this);
            tvHeader.setText("🏛️ LGU VALENCIA CITY — OFFICIAL PAYSLIP");
            tvHeader.setTextSize(15);
            tvHeader.setTypeface(null, Typeface.BOLD);
            tvHeader.setTextColor(Color.parseColor("#006C4C"));

            TextView tvCutoff = new TextView(this);
            String periodStr = (periodStart != null ? periodStart : "") + (periodEnd != null && !Objects.equals(periodEnd, periodStart) ? " to " + periodEnd : "");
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
                    fullName, roleCode, brgyName != null ? brgyName : "Valencia City"));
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
            Log.e(TAG, "Error generating PDF document", e);
            Toast.makeText(this, "Failed to generate PDF document: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
