package com.lgu.attendancesystem;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        TextPaint textPaint = new TextPaint(paint);

        // Map logs by day of month (1-31)
        Map<Integer, AttendanceLogInfo> dayLogMap = new HashMap<>();
        if (logs != null) {
            for (AttendanceLogInfo log : logs) {
                int day = getDayOfMonth(log.timeIn);
                if (day >= 1 && day <= 31) {
                    dayLogMap.put(day, log);
                }
            }
        }

        int currentY = 40;

        // Header Title
        paint.setTextSize(9f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC));
        paint.setColor(Color.DKGRAY);
        canvas.drawText("Civil Service Form No. 48", 47, currentY, paint);

        currentY += 20;
        paint.setTextSize(16f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        paint.setColor(Color.BLACK);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("DAILY TIME RECORD", pageWidth / 2f, currentY, paint);

        currentY += 14;
        paint.setTextSize(10f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText("----o0o----", pageWidth / 2f, currentY, paint);

        currentY += 22;
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(11f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        String nameStr = "NAME: " + (payslip.workerName != null ? payslip.workerName.toUpperCase() : "WORKER");
        canvas.drawText(nameStr, 47, currentY, paint);

        currentY += 16;
        paint.setTextSize(10f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        String periodStr = "For the period of: " + (payslip.periodStart != null ? payslip.periodStart : "N/A") +
                (payslip.periodEnd != null && !payslip.periodEnd.equals(payslip.periodStart) ? " to " + payslip.periodEnd : "");
        canvas.drawText(periodStr, 47, currentY, paint);

        currentY += 14;
        canvas.drawText("Official hours for arrival and departure:", 47, currentY, paint);
        currentY += 12;
        paint.setTextSize(8.5f);
        canvas.drawText("Regular days: 8:00 AM - 12:00 PM / 1:00 PM - 5:00 PM      Saturdays: As Required", 47, currentY, paint);

        // Table Coordinates
        currentY += 16;
        int tableLeft = 47;
        int[] colWidths = {35, 75, 75, 75, 75, 80, 85};
        String[] colHeaders = {"Day", "A.M. In", "A.M. Out", "P.M. In", "P.M. Out", "Undertime (H)", "Undertime (M)"};

        int tableWidth = 0;
        for (int w : colWidths) tableWidth += w;

        // Header Box
        int headerHeight = 22;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#E0E0E0"));
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(Color.BLACK);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(9f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);

        int curX = tableLeft;
        for (int i = 0; i < colHeaders.length; i++) {
            canvas.drawText(colHeaders[i], curX + colWidths[i] / 2f, currentY + 15, paint);
            curX += colWidths[i];
            if (i < colHeaders.length - 1) {
                canvas.drawLine(curX, currentY, curX, currentY + headerHeight, paint);
            }
        }

        currentY += headerHeight;
        int rowHeight = 13;

        // 31 Daily Rows
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(8f);

        for (int day = 1; day <= 31; day++) {
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, paint);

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
            canvas.drawText(String.valueOf(day), curX + colWidths[0] / 2f, currentY + 10, paint);
            curX += colWidths[0];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // AM In
            canvas.drawText(amIn, curX + colWidths[1] / 2f, currentY + 10, paint);
            curX += colWidths[1];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // AM Out
            canvas.drawText(amOut, curX + colWidths[2] / 2f, currentY + 10, paint);
            curX += colWidths[2];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // PM In
            canvas.drawText(pmIn, curX + colWidths[3] / 2f, currentY + 10, paint);
            curX += colWidths[3];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // PM Out
            canvas.drawText(pmOut, curX + colWidths[4] / 2f, currentY + 10, paint);
            curX += colWidths[4];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // Undertime H
            canvas.drawText("-", curX + colWidths[5] / 2f, currentY + 10, paint);
            curX += colWidths[5];
            canvas.drawLine(curX, currentY, curX, currentY + rowHeight, paint);

            // Undertime M
            canvas.drawText("-", curX + colWidths[6] / 2f, currentY + 10, paint);

            currentY += rowHeight;
        }

        // Summary Total Row
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 18, paint);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(String.format(Locale.getDefault(), "TOTAL HOURS RENDERED: %.1f hrs (%.1f Days)", payslip.totalHours, payslip.daysWorked), tableLeft + 10, currentY + 13, paint);

        currentY += 28;
        // Footer Certification
        paint.setTextSize(8.5f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC));
        String certText = "I CERTIFY on my honor that the above is a true and correct report of the hours of work performed, " +
                "record of which was made daily at the time of arrival and departure from office.";

        textPaint.setTextSize(8.5f);
        textPaint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC));
        StaticLayout staticLayout = new StaticLayout(certText, textPaint, tableWidth, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, false);
        canvas.save();
        canvas.translate(tableLeft, currentY);
        staticLayout.draw(canvas);
        canvas.restore();

        currentY += staticLayout.getHeight() + 25;

        // Signatures
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(9.5f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        paint.setTextAlign(Paint.Align.LEFT);

        // Employee Signature Line (Left)
        canvas.drawLine(47, currentY, 250, currentY, paint);
        canvas.drawText((payslip.workerName != null ? payslip.workerName.toUpperCase() : "WORKER SIGNATURE"), 47, currentY + 12, paint);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText("Employee Signature", 47, currentY + 24, paint);

        // Verification Signature Line (Right)
        canvas.drawLine(330, currentY, 547, currentY, paint);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        String coordName = payslip.coordinatorName != null ? payslip.coordinatorName : (payslip.hrmoName != null ? payslip.hrmoName : "BARANGAY COORDINATOR");
        canvas.drawText(coordName.toUpperCase(), 330, currentY + 12, paint);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText("VERIFIED: In Charge / Supervisor", 330, currentY + 24, paint);

        document.finishPage(page);

        File pdfFile = new File(context.getCacheDir(), "Form48_DTR_" + payslip.dtrId + ".pdf");
        FileOutputStream fos = new FileOutputStream(pdfFile);
        document.writeTo(fos);
        fos.close();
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

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        int currentY = 45;

        // Header Title
        paint.setTextSize(10f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        paint.setColor(Color.BLACK);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("REPUBLIC OF THE PHILIPPINES", pageWidth / 2f, currentY, paint);

        currentY += 14;
        paint.setTextSize(9.5f);
        canvas.drawText("PROVINCE OF BUKIDNON • CITY OF VALENCIA", pageWidth / 2f, currentY, paint);

        currentY += 14;
        canvas.drawText("LOCAL GOVERNMENT UNIT — FIELD DEPLOYMENT OFFICE", pageWidth / 2f, currentY, paint);

        currentY += 16;
        paint.setStrokeWidth(1.5f);
        canvas.drawLine(47, currentY, 548, currentY, paint);

        currentY += 24;
        paint.setTextSize(16f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        canvas.drawText("LGU ACCOMPLISHMENT REPORT", pageWidth / 2f, currentY, paint);

        currentY += 25;
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(10.5f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);

        canvas.drawText("NAME OF WORKER: " + (payslip.workerName != null ? payslip.workerName.toUpperCase() : "N/A"), 47, currentY, paint);
        canvas.drawText("DESIGNATION: " + (payslip.roleCode != null ? payslip.roleCode : "CFW Worker"), 320, currentY, paint);

        currentY += 16;
        canvas.drawText("OFFICE / STATION: " + (payslip.barangayName != null ? payslip.barangayName : "Valencia City"), 47, currentY, paint);
        String periodStr = (payslip.periodStart != null ? payslip.periodStart : "N/A") +
                (payslip.periodEnd != null && !payslip.periodEnd.equals(payslip.periodStart) ? " to " + payslip.periodEnd : "");
        canvas.drawText("COVERED PERIOD: " + periodStr, 320, currentY, paint);

        // Table Setup
        currentY += 22;
        int tableLeft = 47;
        int col1Width = 110;
        int col2Width = 300;
        int col3Width = 91;
        int tableWidth = col1Width + col2Width + col3Width;

        // Table Header
        int headerHeight = 22;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#E0E0E0"));
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(Color.BLACK);
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + headerHeight, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(9.5f);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));

        canvas.drawText("DATE", tableLeft + 15, currentY + 15, paint);
        canvas.drawText("WORK SITE & ACCOMPLISHMENT REMARKS", tableLeft + col1Width + 15, currentY + 15, paint);
        canvas.drawText("HOURS", tableLeft + col1Width + col2Width + 20, currentY + 15, paint);

        currentY += headerHeight;
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(9f);

        int rowHeight = 26;
        if (logs != null && !logs.isEmpty()) {
            for (AttendanceLogInfo log : logs) {
                if (currentY + rowHeight > pageHeight - 120) break;

                canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, paint);

                String dateStr = log.timeIn != null ? log.timeIn.split(" ")[0] : "N/A";
                String remarksStr = (log.shiftType != null ? log.shiftType : "Deployment Shift") +
                        (log.gpsLocation != null && !log.gpsLocation.isEmpty() ? " @ " + log.gpsLocation : "");

                if (remarksStr.length() > 50) {
                    remarksStr = remarksStr.substring(0, 47) + "...";
                }

                canvas.drawText(dateStr, tableLeft + 10, currentY + 17, paint);
                canvas.drawText(remarksStr, tableLeft + col1Width + 10, currentY + 17, paint);
                canvas.drawText("8.0 hrs", tableLeft + col1Width + col2Width + 20, currentY + 17, paint);

                currentY += rowHeight;
            }
        } else {
            canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + rowHeight, paint);
            canvas.drawText(payslip.periodStart != null ? payslip.periodStart : "N/A", tableLeft + 10, currentY + 17, paint);
            canvas.drawText("Community Field Work & Barangay LGU Patrol Services", tableLeft + col1Width + 10, currentY + 17, paint);
            canvas.drawText(String.format(Locale.getDefault(), "%.1f hrs", payslip.totalHours), tableLeft + col1Width + col2Width + 20, currentY + 17, paint);
            currentY += rowHeight;
        }

        // Total Row
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        canvas.drawRect(tableLeft, currentY, tableLeft + tableWidth, currentY + 22, paint);
        canvas.drawText("TOTAL NUMBER OF HOURS WORKED: " + String.format(Locale.getDefault(), "%.1f HRS (%.1f DAYS)", payslip.totalHours, payslip.daysWorked), tableLeft + 10, currentY + 15, paint);

        currentY += 50;

        // Signatures
        paint.setTextSize(9.5f);

        // Left Side: Employee
        canvas.drawLine(47, currentY, 250, currentY, paint);
        canvas.drawText((payslip.workerName != null ? payslip.workerName.toUpperCase() : "WORKER SIGNATURE"), 47, currentY + 14, paint);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText("PREPARED & SUBMITTED BY (Employee)", 47, currentY + 26, paint);

        // Right Side: Supervisor / HRMO
        canvas.drawLine(320, currentY, 548, currentY, paint);
        paint.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
        String supervisorName = payslip.coordinatorName != null ? payslip.coordinatorName : (payslip.hrmoName != null ? payslip.hrmoName : "HRMO ADMIN");
        canvas.drawText(supervisorName.toUpperCase(), 320, currentY + 14, paint);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText("CERTIFIED CORRECT BY (Head of Office)", 320, currentY + 26, paint);

        document.finishPage(page);

        File pdfFile = new File(context.getCacheDir(), "Accomplishment_Report_" + payslip.dtrId + ".pdf");
        FileOutputStream fos = new FileOutputStream(pdfFile);
        document.writeTo(fos);
        fos.close();
        document.close();

        return pdfFile;
    }

    private static String formatTime12Hr(String rawTime, String fallback) {
        if (rawTime == null || rawTime.trim().isEmpty()) return fallback;
        try {
            if (rawTime.contains(" ")) {
                String[] parts = rawTime.split(" ");
                if (parts.length >= 2) rawTime = parts[1];
            }
            if (rawTime.contains(":")) {
                String[] t = rawTime.split(":");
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
