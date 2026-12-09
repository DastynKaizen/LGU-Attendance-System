package com.lgu.attendancesystem;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.appcompat.app.AlertDialog;

public class UiTourHelper {

    private static final String TAG = "UiTourHelper";
    private static final String PREF_NAME = "LGU_Session";

    public static void checkAndShowTour(Context context, String role, boolean forceReplay) {
        try {
            if (context == null || role == null) return;

            if (!(context instanceof Activity)) {
                Log.w(TAG, "checkAndShowTour: Context is not an instance of Activity");
                return;
            }

            Activity activity = (Activity) context;
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }

            SharedPreferences prefs = activity.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            String prefKey = "has_seen_tour_" + role.toLowerCase().replace(" ", "_");

            if (!forceReplay && prefs.getBoolean(prefKey, false)) {
                return;
            }

            showStep(activity, role, 1, prefKey);
        } catch (Throwable t) {
            Log.e(TAG, "Unhandled exception in checkAndShowTour", t);
        }
    }

    private static void showStep(Activity activity, String role, int step, String prefKey) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        try {
            String title;
            String message;
            String positiveText;

            switch (role) {
                case "CFW":
                    if (step == 1) {
                        title = "📍 CFW Portal Overview (Step 1/3)";
                        message = "Welcome! Use this portal to view your daily deployment assignments, shift schedules, and official LGU memos.";
                        positiveText = "Next →";
                    } else if (step == 2) {
                        title = "⏱️ Check-In & Deployment (Step 2/3)";
                        message = "Tap 'Check-In / Start Deployment' at the bottom to record your location and start tracking your work hours.";
                        positiveText = "Next →";
                    } else {
                        title = "📄 Payslips & Profile (Step 3/3)";
                        message = "Tap 'View My Payslips' to inspect approved payroll details or download official Form 48 PDF documents. Replay this tour anytime by tapping 'Help'.";
                        positiveText = "Got it!";
                    }
                    break;

                case "Watchman":
                    if (step == 1) {
                        title = "🛡️ Watchman Portal Overview (Step 1/3)";
                        message = "Welcome! Monitor facility shifts, view assigned duty schedules, and stay updated with LGU announcements.";
                        positiveText = "Next →";
                    } else if (step == 2) {
                        title = "⏱️ Time In & Out (Step 2/3)";
                        message = "Tap 'Time In / Start Shift' to log your attendance with photo and location verification.";
                        positiveText = "Next →";
                    } else {
                        title = "💳 Payslips & Help (Step 3/3)";
                        message = "Check your payslips from the bottom button or manage your profile from the top bar. Tap 'Help' anytime for guidance.";
                        positiveText = "Got it!";
                    }
                    break;

                case "Coordinator":
                    if (step == 1) {
                        title = "📋 Coordinator Command (Step 1/3)";
                        message = "Welcome! As Barangay Coordinator, you manage field workers, verify shift logs, and issue announcements.";
                        positiveText = "Next →";
                    } else if (step == 2) {
                        title = "✅ Level 1 DTR Verification (Step 2/3)";
                        message = "Tap 'Lvl 1: Verify & Endorse DTRs' to review completed worker hours and forward verified DTRs to HRMO.";
                        positiveText = "Next →";
                    } else {
                        title = "📊 Team & Log Tabs (Step 3/3)";
                        message = "Switch between Memos, Logs, and Team tabs to monitor active workers in your Barangay. Replay this tour anytime via 'Help'.";
                        positiveText = "Got it!";
                    }
                    break;

                case "HRMO":
                case "Admin":
                default:
                    if (step == 1) {
                        title = "🏛️ LGU Command Center (Step 1/3)";
                        message = "Welcome to the LGU Command Center! Oversee all 31 Barangays across Valencia City in real time.";
                        positiveText = "Next →";
                    } else if (step == 2) {
                        title = "📢 Memos & Level 2 Payroll (Step 2/3)";
                        message = "Broadcast announcements with '+ Broadcast Memo' or navigate to 'Search HRMO Payroll' for Level 2 disbursements.";
                        positiveText = "Next →";
                    } else {
                        title = "🗺️ Navigation & Directory (Step 3/3)";
                        message = "Use the bottom navigation bar to browse Directory, Memos, Photo Gallery, and Map view. Replay this tour anytime via 'Help'.";
                        positiveText = "Got it!";
                    }
                    break;
            }

            AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton(positiveText, (dialog, which) -> {
                        if (step < 3) {
                            showStep(activity, role, step + 1, prefKey);
                        } else {
                            try {
                                activity.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                                        .edit()
                                        .putBoolean(prefKey, true)
                                        .apply();
                            } catch (Exception e) {
                                Log.e(TAG, "Error saving tour preference", e);
                            }
                        }
                    });

            if (step > 1) {
                builder.setNegativeButton("← Back", (dialog, which) -> showStep(activity, role, step - 1, prefKey));
            }

            builder.show();
        } catch (Throwable t) {
            Log.e(TAG, "Error displaying UI tour step dialog", t);
        }
    }
}
