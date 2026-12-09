package com.lgu.attendancesystem;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class DtrPdfGenerator {

    public static class PayslipInfo {
        public long payrollId;
        public long dtrId;
        public long userId;
        public String workerName;
        public String roleCode;
        public String barangayName;
        public String periodStart;
        public String periodEnd;
        public double totalHours;
        public double daysWorked;
        public double ratePerDay;
        public double grossAmount;
        public String disbursementStatus;
        public String disbursedAt;
        public String coordinatorName;
        public String hrmoName;
    }

    public static class AttendanceLogInfo {
        public long logId;
        public String timeIn;
        public String timeOut;
        public String shiftType;
        public String gpsLocation;
        public String hrmoApproval;
        public String approvalTimestamp;
    }

    public static File generateForm48Pdf(Context context, PayslipInfo payslip, List<AttendanceLogInfo> logs) throws Exception {
        PdfDocument document = new PdfDocument();
        int pageWidth = 595;  // A4 Width in points
        int pageHeight = 842; // A4 Height in points

        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        // 1. Explicit Opaque White Page Background
        canvas.drawColor(Color.WHITE);

        // 2. Explicit Paint Objects
        Paint cellFillPaint = new Paint();
        cellFillPaint.setStyle(Paint.Style.FILL);
        cellFillPaint.setColor(Color.WHITE);

        Paint headerFillPaint = new Paint();
        headerFillPaint.setStyle(Paint.Style.FILL);
        headerFillPaint.setColor(Color.parseColor("#E5E7EB"));

        Paint altRowFillPaint = new Paint();
        altRowFillPaint.setStyle(Paint.Style.FILL);
        altRowFillPaint.setColor(Color.parseColor("#F9FAFB"));

        Paint borderPaint = new Paint();
        borderPaint.setAntiAlias(true);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.BLACK);
        borderPaint.setStrokeWidth(1f);

        TextPaint textPaint = new TextPaint();
        textPaint.setAntiAlias(true);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setColor(Color.BLACK);

        // Map valid (non-rejected) logs by day of month (1-31) and recompute valid hours
        Map<Integer, AttendanceLogInfo> dayLogMap = new HashMap<>();
        double computedTotalHours = 0.0;
        if (logs != null) {
            for (AttendanceLogInfo log : logs) {
                if ("Rejected".equalsIgnoreCase(log.hrmoApproval) || "REJECTED".equalsIgnoreCase(log.hrmoApproval)) {
                    continue;
                }
                int day = getDayOfMonth(log.timeIn);
                if (day >= 1 && day <= 31) {
                    dayLogMap.put(day, log);
                    computedTotalHours += calculateShiftHours(log.timeIn, log.timeOut);
                }
            }
        }

        double finalTotalHours = (computedTotalHours > 0) ? computedTotalHours : (payslip.totalHours > 0 ? payslip.totalHours : 0.0);
        double finalDaysWorked = finalTotalHours / 8.0;

        int currentY = 40;

        // Header Title
        textPaint.setTextSize(9f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        textPaint.setColor(Color.DKGRAY);
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Civil Service Form No. 48", 47, currentY, textPaint);

        currentY += 20;
        textPaint.setTextSize(16f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setColor(Color.BLACK);
        textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("DAILY TIME RECORD", pageWidth / 2f, currentY, textPaint);

        currentY += 14;
        textPaint.setTextSize(10f);
        textPaint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("----o0o----", pageWidth / 2f, currentY, textPaint);

        currentY += 22;
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(11f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        String nameStr = "NAME: " + (payslip.workerName != null ? payslip.workerName.toUpperCase(Locale.ROOT) : "WORKER");
        canvas.drawText(nameStr, 47, currentY, textPaint);

        currentY += 16;
        textPaint.setTextSize(10f);
        textPaint.setTypeface(Typeface.DEFAULT);
        String periodStr = "For the period of: " + (payslip.periodStart != null ? payslip.periodStart : "N/A") +
                (payslip.periodEnd != null && !Objects.equals(payslip.periodEnd, payslip.periodStart) ? " to " + payslip.periodEnd : "");
        canvas.drawText(periodStr, 47, currentY, textPaint);

        currentY += 14;
        canvas.drawText("Official hours for arrival and departure:", 47, currentY, textPaint);
        currentY += 12;
        textPaint.setTextSize(8.5f);
        canvas.drawText("Regular days: 8:00 AM - 12:00 PM / 1:00 PM - 5:00 PM      Saturdays: As Required", 47, currentY, textPaint);

        // Table Coordinates
        currentY += 16;
        int tableLeft = 47;
        int[] colWidths = {35, 75, 75, 75, 75, 80, 85};
        String[] colHeaders = {"Day", "A.M. In", "A.M. Out", "P.M. In", "P.M. Out", "Undertime (H)", "Undertime (M)"};

        int tableWidth = 0;
        for (int w : colWidths) tableWidth += w;

        // Header Box
        int headerHeight = 22;
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, headerFillPaint);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, borderPaint);

        textPaint.setTextSize(9f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);

        int curX = tableLeft;
        for (int i = 0; i < colHeaders.length; i++) {
            canvas.drawText(colHeaders[i], curX + colWidths[i] / 2f, currentY + 15, textPaint);
            curX += colWidths[i];
            if (i < colHeaders.length - 1) {
                canvas.drawLine(curX, currentY, curX, currentY + headerHeight, borderPaint);
            }
        }

        currentY += headerHeight;
        int rowHeight = 13;

        // 31 Daily Rows
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextSize(8f);

        for (int day = 1; day <= 31; day++) {
            Paint bgPaint = (day % 2 == 0) ? altRowFillPaint : cellFillPaint;
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, bgPaint);
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, borderPaint);

            AttendanceLogInfo log = dayLogMap.get(day);
            String amIn = "", amOut = "", pmIn = "", pmOut = "";
            if (log != null) {
                amIn = formatTime12Hr(log.timeIn, "08:00 AM");
                amOut = "12:00 PM";
                pmIn = "01:00 PM";
                pmOut = log.timeOut != null && !log.timeOut.isEmpty() ? formatTime12Hr(log.timeOut, "05:00 PM") : "05:00 PM";
            }

            curX = tableLeft;
            // Day Column
            canvas.drawText(String.valueOf(day), curX + colWidths[0] / 2f, currentY + 10, textPaint);
            curX += colWidths[0];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // AM In
            canvas.drawText(amIn, curX + colWidths[1] / 2f, currentY + 10, textPaint);
            curX += colWidths[1];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // AM Out
            canvas.drawText(amOut, curX + colWidths[2] / 2f, currentY + 10, textPaint);
            curX += colWidths[2];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // PM In
            canvas.drawText(pmIn, curX + colWidths[3] / 2f, currentY + 10, textPaint);
            curX += colWidths[3];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // PM Out
            canvas.drawText(pmOut, curX + colWidths[4] / 2f, currentY + 10, textPaint);
            curX += colWidths[4];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // Undertime H
            canvas.drawText("-", curX + colWidths[5] / 2f, currentY + 10, textPaint);
            curX += colWidths[5];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, borderPaint);

            // Undertime M
            canvas.drawText("-", curX + colWidths[6] / 2f, currentY + 10, textPaint);

            currentY += rowHeight;
        }

        // Summary Total Row
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 18, headerFillPaint);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 18, borderPaint);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(String.format(Locale.getDefault(), "TOTAL HOURS RENDERED: %.1f hrs (%.1f Days)", finalTotalHours, finalDaysWorked), tableLeft + 10, currentY + 13, textPaint);

        currentY += 28;
        // Footer Certification
        textPaint.setTextSize(8.5f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        String certText = "I CERTIFY on my honor that the above is a true and correct report of the hours of work performed, " +
                "record of which was made daily at the time of arrival and departure from office.";

        StaticLayout staticLayout = StaticLayout.Builder.obtain(certText, 0, certText.length(), textPaint, tableWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0.0f, 1.0f)
                .setIncludePad(false)
                .build();

        canvas.save();
        canvas.translate(tableLeft, currentY);
        staticLayout.draw(canvas);
        canvas.restore();

        currentY += staticLayout.getHeight() + 25;

        // Signatures
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTextSize(9.5f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.LEFT);

        // Employee Signature Line (Left)
        canvas.drawLine(47, currentY, 250, currentY, borderPaint);
        canvas.drawText((payslip.workerName != null ? payslip.workerName.toUpperCase(Locale.ROOT) : "WORKER SIGNATURE"), 47, currentY + 12, textPaint);
        textPaint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("Employee Signature", 47, currentY + 24, textPaint);

        // Verification Signature Line (Right)
        canvas.drawLine(330, currentY, 547, currentY, borderPaint);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        String coordName = payslip.coordinatorName != null ? payslip.coordinatorName : (payslip.hrmoName != null ? payslip.hrmoName : "BARANGAY COORDINATOR");
        canvas.drawText(coordName.toUpperCase(Locale.ROOT), 330, currentY + 12, textPaint);
        textPaint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("VERIFIED: In Charge / Supervisor", 330, currentY + 24, textPaint);

        document.finishPage(page);

        File pdfFile = new File(context.getCacheDir(), "Form48_DTR_" + payslip.dtrId + ".pdf");
        try (FileOutputStream fos = new FileOutputStream(pdfFile)) {
            document.writeTo(fos);
        }
        document.close();

        return pdfFile;
    }

    public static File generateAccomplishmentReportPdf(Context context, PayslipInfo payslip, List<AttendanceLogInfo> logs) throws Exception {
        PdfDocument document = new PdfDocument();
        int pageWidth = 595;
        int pageHeight = 842;

        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        // 1. Explicit Opaque White Page Background
        canvas.drawColor(Color.WHITE);

        // 2. Explicit Paint Objects
        Paint cellFillPaint = new Paint();
        cellFillPaint.setStyle(Paint.Style.FILL);
        cellFillPaint.setColor(Color.WHITE);

        Paint headerFillPaint = new Paint();
        headerFillPaint.setStyle(Paint.Style.FILL);
        headerFillPaint.setColor(Color.parseColor("#E5E7EB"));

        Paint altRowFillPaint = new Paint();
        altRowFillPaint.setStyle(Paint.Style.FILL);
        altRowFillPaint.setColor(Color.parseColor("#F9FAFB"));

        Paint borderPaint = new Paint();
        borderPaint.setAntiAlias(true);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.BLACK);
        borderPaint.setStrokeWidth(1f);

        TextPaint textPaint = new TextPaint();
        textPaint.setAntiAlias(true);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setColor(Color.BLACK);

        // Filter valid logs (exclude Rejected) and compute valid total hours
        List<AttendanceLogInfo> validLogs = new ArrayList<>();
        double computedTotalHours = 0.0;
        if (logs != null) {
            for (AttendanceLogInfo log : logs) {
                if ("Rejected".equalsIgnoreCase(log.hrmoApproval) || "REJECTED".equalsIgnoreCase(log.hrmoApproval)) {
                    continue;
                }
                validLogs.add(log);
                computedTotalHours += calculateShiftHours(log.timeIn, log.timeOut);
            }
        }

        double finalTotalHours = (computedTotalHours > 0) ? computedTotalHours : (payslip.totalHours > 0 ? payslip.totalHours : 0.0);
        double finalDaysWorked = finalTotalHours / 8.0;

        int currentY = 45;

        // Header Title
        textPaint.setTextSize(10f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("REPUBLIC OF THE PHILIPPINES", pageWidth / 2f, currentY, textPaint);

        currentY += 14;
        textPaint.setTextSize(9.5f);
        canvas.drawText("PROVINCE OF BUKIDNON • CITY OF VALENCIA", pageWidth / 2f, currentY, textPaint);

        currentY += 14;
        canvas.drawText("LOCAL GOVERNMENT UNIT — FIELD DEPLOYMENT OFFICE", pageWidth / 2f, currentY, textPaint);

        currentY += 16;
        borderPaint.setStrokeWidth(1.5f);
        canvas.drawLine(47, currentY, 548, currentY, borderPaint);
        borderPaint.setStrokeWidth(1.0f);

        currentY += 24;
        textPaint.setTextSize(16f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("LGU ACCOMPLISHMENT REPORT", pageWidth / 2f, currentY, textPaint);

        currentY += 25;
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(10.5f);
        textPaint.setTypeface(Typeface.DEFAULT);

        canvas.drawText("NAME OF WORKER: " + (payslip.workerName != null ? payslip.workerName.toUpperCase(Locale.ROOT) : "N/A"), 47, currentY, textPaint);
        canvas.drawText("DESIGNATION: " + (payslip.roleCode != null ? payslip.roleCode : "CFW Worker"), 320, currentY, textPaint);

        currentY += 16;
        canvas.drawText("OFFICE / STATION: " + (payslip.barangayName != null ? payslip.barangayName : "Valencia City"), 47, currentY, textPaint);
        String periodStr = (payslip.periodStart != null ? payslip.periodStart : "N/A") +
                (payslip.periodEnd != null && !Objects.equals(payslip.periodEnd, payslip.periodStart) ? " to " + payslip.periodEnd : "");
        canvas.drawText("COVERED PERIOD: " + periodStr, 320, currentY, textPaint);

        // Table Setup
        currentY += 22;
        int tableLeft = 47;
        int col1Width = 110;
        int col2Width = 300;
        int col3Width = 91;
        int tableWidth = col1Width + col2Width + col3Width;

        // Table Header
        int headerHeight = 22;
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, headerFillPaint);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, borderPaint);

        canvas.drawLine(tableLeft + col1Width, currentY, tableLeft + col1Width, currentY + headerHeight, borderPaint);
        canvas.drawLine(tableLeft + col1Width + col2Width, currentY, tableLeft + col1Width + col2Width, currentY + headerHeight, borderPaint);

        textPaint.setTextSize(9.5f);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        canvas.drawText("DATE", tableLeft + 15, currentY + 15, textPaint);
        canvas.drawText("WORK SITE & ACCOMPLISHMENT REMARKS", tableLeft + col1Width + 15, currentY + 15, textPaint);
        canvas.drawText("HOURS", tableLeft + col1Width + col2Width + 20, currentY + 15, textPaint);

        currentY += headerHeight;
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextSize(9f);

        int rowHeight = 26;
        int rowIndex = 0;
        if (!validLogs.isEmpty()) {
            for (AttendanceLogInfo log : validLogs) {
                // Multi-page overflow check
                if (currentY + rowHeight > pageHeight - 140) {
                    document.finishPage(page);
                    page = document.startPage(pageInfo);
                    canvas = page.getCanvas();
                    canvas.drawColor(Color.WHITE);
                    currentY = 45;

                    canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, headerFillPaint);
                    canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, borderPaint);

                    canvas.drawLine(tableLeft + col1Width, currentY, tableLeft + col1Width, currentY + headerHeight, borderPaint);
                    canvas.drawLine(tableLeft + col1Width + col2Width, currentY, tableLeft + col1Width + col2Width, currentY + headerHeight, borderPaint);

                    textPaint.setTextSize(9.5f);
                    textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                    canvas.drawText("DATE", tableLeft + 15, currentY + 15, textPaint);
                    canvas.drawText("WORK SITE & ACCOMPLISHMENT REMARKS", tableLeft + col1Width + 15, currentY + 15, textPaint);
                    canvas.drawText("HOURS", tableLeft + col1Width + col2Width + 20, currentY + 15, textPaint);
                    currentY += headerHeight;
                    textPaint.setTypeface(Typeface.DEFAULT);
                    textPaint.setTextSize(9f);
                }

                Paint bgPaint = (rowIndex % 2 == 0) ? cellFillPaint : altRowFillPaint;
                rowIndex++;

                canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, bgPaint);
                canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, borderPaint);

                canvas.drawLine(tableLeft + col1Width, currentY, tableLeft + col1Width, currentY + rowHeight, borderPaint);
                canvas.drawLine(tableLeft + col1Width + col2Width, currentY, tableLeft + col1Width + col2Width, currentY + rowHeight, borderPaint);

                String dateStr = log.timeIn != null ? log.timeIn.split(" ")[0] : "N/A";
                String remarksStr = (log.shiftType != null ? log.shiftType : "Deployment Shift") +
                        (log.gpsLocation != null && !log.gpsLocation.isEmpty() ? " @ " + log.gpsLocation : "");

                if (remarksStr.length() > 50) {
                    remarksStr = remarksStr.substring(0, 47) + "...";
                }

                double logHours = calculateShiftHours(log.timeIn, log.timeOut);
                canvas.drawText(dateStr, tableLeft + 10, currentY + 17, textPaint);
                canvas.drawText(remarksStr, tableLeft + col1Width + 10, currentY + 17, textPaint);
                canvas.drawText(String.format(Locale.getDefault(), "%.1f hrs", logHours), tableLeft + col1Width + col2Width + 20, currentY + 17, textPaint);

                currentY += rowHeight;
            }
        } else {
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, cellFillPaint);
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, borderPaint);
            canvas.drawLine(tableLeft + col1Width, currentY, tableLeft + col1Width, currentY + rowHeight, borderPaint);
            canvas.drawLine(tableLeft + col1Width + col2Width, currentY, tableLeft + col1Width + col2Width, currentY + rowHeight, borderPaint);

            canvas.drawText(payslip.periodStart != null ? payslip.periodStart : "N/A", tableLeft + 10, currentY + 17, textPaint);
            canvas.drawText("Community Field Work & Barangay LGU Patrol Services", tableLeft + col1Width + 10, currentY + 17, textPaint);
            canvas.drawText(String.format(Locale.getDefault(), "%.1f hrs", finalTotalHours), tableLeft + col1Width + col2Width + 20, currentY + 17, textPaint);
            currentY += rowHeight;
        }

        // Total Row
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 22, headerFillPaint);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 22, borderPaint);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("TOTAL NUMBER OF HOURS WORKED: " + String.format(Locale.getDefault(), "%.1f HRS (%.1f DAYS)", finalTotalHours, finalDaysWorked), tableLeft + 10, currentY + 15, textPaint);

        currentY += 50;

        // Signatures
        textPaint.setTextSize(9.5f);

        // Left Side: Employee
        canvas.drawLine(47, currentY, 250, currentY, borderPaint);
        canvas.drawText((payslip.workerName != null ? payslip.workerName.toUpperCase(Locale.ROOT) : "WORKER SIGNATURE"), 47, currentY + 14, textPaint);
        textPaint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("PREPARED & SUBMITTED BY (Employee)", 47, currentY + 26, textPaint);

        // Right Side: Supervisor / HRMO
        canvas.drawLine(320, currentY, 548, currentY, borderPaint);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        String supervisorName = payslip.coordinatorName != null ? payslip.coordinatorName : (payslip.hrmoName != null ? payslip.hrmoName : "HRMO ADMIN");
        canvas.drawText(supervisorName.toUpperCase(Locale.ROOT), 320, currentY + 14, textPaint);
        textPaint.setTypeface(Typeface.DEFAULT);
        canvas.drawText("CERTIFIED CORRECT BY (Head of Office)", 320, currentY + 26, textPaint);

        document.finishPage(page);

        File pdfFile = new File(context.getCacheDir(), "Accomplishment_Report_" + payslip.dtrId + ".pdf");
        try (FileOutputStream fos = new FileOutputStream(pdfFile)) {
            document.writeTo(fos);
        }
        document.close();

        return pdfFile;
    }

    private static double calculateShiftHours(String timeIn, String timeOut) {
        if (timeIn == null || timeIn.trim().isEmpty()) return 0.0;
        if (timeOut == null || timeOut.trim().isEmpty() || "N/A".equalsIgnoreCase(timeOut.trim())) {
            return 8.0; // Default completed shift hours
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            java.util.Date inDate = sdf.parse(timeIn.length() > 16 ? timeIn.substring(0, 16) : timeIn);
            java.util.Date outDate = sdf.parse(timeOut.length() > 16 ? timeOut.substring(0, 16) : timeOut);
            if (inDate != null && outDate != null) {
                long diffMs = outDate.getTime() - inDate.getTime();
                return Math.max(0.5, Math.min(12.0, diffMs / (1000.0 * 60.0 * 60.0)));
            }
        } catch (Exception ignored) {}
        return 8.0;
    }

    private static String formatTime12Hr(String rawTime, String fallback) {
        if (rawTime == null || rawTime.trim().isEmpty()) return fallback;
        String timeToParse = rawTime;
        try {
            if (timeToParse.contains(" ")) {
                String[] parts = timeToParse.split(" ");
                if (parts.length >= 2) timeToParse = parts[1];
            }
            if (timeToParse.contains(":")) {
                String[] t = timeToParse.split(":");
                int hour = Integer.parseInt(t[0]);
                int min = Integer.parseInt(t[1]);
                String ampm = hour >= 12 ? "PM" : "AM";
                int h12 = hour % 12;
                if (h12 == 0) h12 = 12;
                return String.format(Locale.getDefault(), "%02d:%02d %s", h12, min, ampm);
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    private static int getDayOfMonth(String rawDate) {
        if (rawDate == null || rawDate.trim().isEmpty()) return -1;
        try {
            String datePart = rawDate.split(" ")[0];
            String[] ymd = datePart.split("-");
            if (ymd.length == 3) {
                return Integer.parseInt(ymd[2]);
            }
        } catch (Exception ignored) {}
        return -1;
    }
}
