package com.lgu.attendancesystem;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.lgu.attendancesystem.model.NotificationItem;

import java.util.List;
import java.util.Locale;

public class NotificationHelper {

    public interface OnNotificationClickListener {
        void onNotificationClick(NotificationItem item);
    }

    /**
     * Display the creative Notification Sheet (BottomSheetDialog) when the bell icon is clicked.
     */
    public static void showNotificationSheet(Context context, String roleName, List<NotificationItem> notifications, OnNotificationClickListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);

        // Gradient header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, 32);

        TextView tvTitle = new TextView(context);
        String titleText = "🔔 " + (roleName != null ? roleName : "System") + " Notifications";
        tvTitle.setText(titleText);
        tvTitle.setTextSize(20);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#1A1C19"));
        LinearLayout.LayoutParams tParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        tvTitle.setLayoutParams(tParams);

        TextView tvBadge = new TextView(context);
        int unreadCount = 0;
        if (notifications != null) {
            for (NotificationItem item : notifications) {
                if (!item.isRead()) unreadCount++;
            }
        }
        tvBadge.setText(String.format(Locale.getDefault(), "%d New", unreadCount));
        tvBadge.setTextSize(12);
        tvBadge.setTextColor(Color.WHITE);
        tvBadge.setPadding(24, 8, 24, 8);
        
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(unreadCount > 0 ? Color.parseColor("#006C4C") : Color.parseColor("#737974"));
        badgeBg.setCornerRadius(20f);
        tvBadge.setBackground(badgeBg);

        header.addView(tvTitle);
        header.addView(tvBadge);
        root.addView(header);

        if (notifications == null || notifications.isEmpty()) {
            TextView emptyText = new TextView(context);
            emptyText.setText("✨ You're all caught up! No notifications right now.");
            emptyText.setTextSize(15);
            emptyText.setTextColor(Color.parseColor("#737974"));
            emptyText.setGravity(Gravity.CENTER);
            emptyText.setPadding(0, 64, 0, 64);
            root.addView(emptyText);
        } else {
            ScrollView scroll = new ScrollView(context);
            scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 800));

            LinearLayout listContainer = new LinearLayout(context);
            listContainer.setOrientation(LinearLayout.VERTICAL);

            for (NotificationItem item : notifications) {
                MaterialCardView card = new MaterialCardView(context);
                card.setCardElevation(0f);
                card.setStrokeWidth(2);
                card.setStrokeColor(item.isRead() ? Color.parseColor("#E1E3E0") : Color.parseColor("#006C4C"));
                card.setRadius(24f);
                card.setCardBackgroundColor(item.isRead() ? Color.parseColor("#F4F7F6") : Color.parseColor("#E8F5E9"));

                LinearLayout cardBody = new LinearLayout(context);
                cardBody.setOrientation(LinearLayout.VERTICAL);
                cardBody.setPadding(32, 24, 32, 24);

                TextView itemTitle = new TextView(context);
                String cardTitleText = getEmojiForCategory(item.getCategory()) + " " + item.getTitle();
                itemTitle.setText(cardTitleText);
                itemTitle.setTextSize(16);
                itemTitle.setTypeface(null, android.graphics.Typeface.BOLD);
                itemTitle.setTextColor(Color.parseColor("#1A1C19"));

                TextView itemMsg = new TextView(context);
                itemMsg.setText(item.getMessage());
                itemMsg.setTextSize(14);
                itemMsg.setTextColor(Color.parseColor("#404944"));
                itemMsg.setPadding(0, 8, 0, 8);

                TextView itemTime = new TextView(context);
                itemTime.setText(item.getTimestamp());
                itemTime.setTextSize(12);
                itemTime.setTextColor(Color.parseColor("#737974"));

                cardBody.addView(itemTitle);
                cardBody.addView(itemMsg);
                cardBody.addView(itemTime);
                card.addView(cardBody);

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
                cardParams.setMargins(0, 0, 0, 20);
                card.setLayoutParams(cardParams);

                card.setOnClickListener(v -> {
                    item.setRead(true);
                    dialog.dismiss();
                    showFullNotificationPopup(context, item, listener);
                });

                listContainer.addView(card);
            }

            scroll.addView(listContainer);
            root.addView(scroll);
        }

        MaterialButton btnClose = new MaterialButton(context);
        btnClose.setText("Close");
        btnClose.setCornerRadius(32);
        btnClose.setBackgroundColor(Color.parseColor("#F4F7F6"));
        btnClose.setTextColor(Color.parseColor("#404944"));
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(-1, -2);
        btnParams.setMargins(0, 24, 0, 0);
        btnClose.setLayoutParams(btnParams);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        root.addView(btnClose);

        dialog.setContentView(root);
        dialog.show();
    }

    /**
     * Show a detailed Pop-up Dialog when tapping a notification or for live notification pop-ups.
     */
    public static void showFullNotificationPopup(Context context, NotificationItem item, OnNotificationClickListener listener) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 48, 48, 48);

        TextView iconTv = new TextView(context);
        iconTv.setText(getEmojiForCategory(item.getCategory()));
        iconTv.setTextSize(36);
        iconTv.setGravity(Gravity.CENTER);
        iconTv.setPadding(0, 0, 0, 16);
        layout.addView(iconTv);

        TextView titleTv = new TextView(context);
        titleTv.setText(item.getTitle());
        titleTv.setTextSize(20);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        titleTv.setTextColor(Color.parseColor("#1A1C19"));
        titleTv.setGravity(Gravity.CENTER);
        layout.addView(titleTv);

        TextView timeTv = new TextView(context);
        timeTv.setText(item.getTimestamp() != null ? item.getTimestamp() : "Official LGU Update");
        timeTv.setTextSize(12);
        timeTv.setTextColor(Color.parseColor("#737974"));
        timeTv.setGravity(Gravity.CENTER);
        timeTv.setPadding(0, 4, 0, 24);
        layout.addView(timeTv);

        TextView msgTv = new TextView(context);
        msgTv.setText(item.getMessage());
        msgTv.setTextSize(15);
        msgTv.setTextColor(Color.parseColor("#404944"));
        msgTv.setGravity(Gravity.CENTER);
        msgTv.setPadding(0, 0, 0, 32);
        layout.addView(msgTv);

        MaterialButton btnAction = new MaterialButton(context);
        btnAction.setText("View Details");
        btnAction.setCornerRadius(32);
        btnAction.setBackgroundColor(Color.parseColor("#006C4C"));
        btnAction.setTextColor(Color.WHITE);

        builder.setView(layout);
        AlertDialog dialog = builder.create();

        btnAction.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) listener.onNotificationClick(item);
        });
        layout.addView(btnAction);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        
        // Custom background for pop-up card
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(32f);
        layout.setBackground(cardBg);

        dialog.show();
    }

    /**
     * Display a rich, modern Memo Details dialog when tapping a memo card.
     */
    public static void showMemoDetailDialog(Context context, String title, String message, String eventDatetime, String targetBarangay, String targetRole, String attachmentPath, String attachmentName, Runnable onAttachmentClick) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 48, 48, 48);

        // Header Category Badge
        LinearLayout topHeader = new LinearLayout(context);
        topHeader.setOrientation(LinearLayout.HORIZONTAL);
        topHeader.setGravity(Gravity.CENTER_VERTICAL);
        topHeader.setPadding(0, 0, 0, 16);

        TextView tvCategoryBadge = new TextView(context);
        String category = "GENERAL";
        String cleanTitle = title != null ? title : "Announcement";
        if (cleanTitle.startsWith("[")) {
            int closeIndex = cleanTitle.indexOf("]");
            if (closeIndex > 0) {
                category = cleanTitle.substring(1, closeIndex).trim();
                cleanTitle = cleanTitle.substring(closeIndex + 1).trim();
            }
        }

        tvCategoryBadge.setText("📢 " + category.toUpperCase(Locale.ROOT));
        tvCategoryBadge.setTextSize(11);
        tvCategoryBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCategoryBadge.setPadding(20, 8, 20, 8);

        GradientDrawable catBg = new GradientDrawable();
        if ("URGENT".equalsIgnoreCase(category) || "CRITICAL".equalsIgnoreCase(category)) {
            catBg.setColor(Color.parseColor("#FEE2E2"));
            tvCategoryBadge.setTextColor(Color.parseColor("#DC2626"));
        } else if ("EVENT".equalsIgnoreCase(category)) {
            catBg.setColor(Color.parseColor("#DBEAFE"));
            tvCategoryBadge.setTextColor(Color.parseColor("#2563EB"));
        } else if ("ADVISORY".equalsIgnoreCase(category)) {
            catBg.setColor(Color.parseColor("#FEF3C7"));
            tvCategoryBadge.setTextColor(Color.parseColor("#D97706"));
        } else {
            catBg.setColor(Color.parseColor("#E8F5E9"));
            tvCategoryBadge.setTextColor(Color.parseColor("#006C4C"));
        }
        catBg.setCornerRadius(16f);
        tvCategoryBadge.setBackground(catBg);

        topHeader.addView(tvCategoryBadge);
        layout.addView(topHeader);

        // Title
        TextView tvTitle = new TextView(context);
        tvTitle.setText(cleanTitle);
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setTextColor(Color.parseColor("#111827"));
        tvTitle.setPadding(0, 0, 0, 12);
        layout.addView(tvTitle);

        // Context Subtext (Target Audience / Barangay & Event Date)
        StringBuilder subInfo = new StringBuilder();
        if (targetBarangay != null && !targetBarangay.isEmpty()) {
            subInfo.append("📍 Target: ").append("ALL".equalsIgnoreCase(targetBarangay) ? "All Barangays" : targetBarangay);
        }
        if (targetRole != null && !targetRole.isEmpty()) {
            if (subInfo.length() > 0) subInfo.append(" • ");
            subInfo.append("👥 ").append("ALL".equalsIgnoreCase(targetRole) ? "All Personnel" : targetRole);
        }
        if (eventDatetime != null && !eventDatetime.isEmpty()) {
            if (subInfo.length() > 0) subInfo.append("\n");
            subInfo.append("📅 Event Date: ").append(eventDatetime);
        }

        if (subInfo.length() > 0) {
            TextView tvSubInfo = new TextView(context);
            tvSubInfo.setText(subInfo.toString());
            tvSubInfo.setTextSize(12);
            tvSubInfo.setTextColor(Color.parseColor("#6B7280"));
            tvSubInfo.setPadding(0, 0, 0, 16);
            layout.addView(tvSubInfo);
        }

        // Divider
        android.view.View divider = new android.view.View(context);
        divider.setLayoutParams(new LinearLayout.LayoutParams(-1, 2));
        divider.setBackgroundColor(Color.parseColor("#E5E7EB"));
        layout.addView(divider);

        // Full Message Body
        TextView tvMsg = new TextView(context);
        tvMsg.setText(message != null ? message : "");
        tvMsg.setTextSize(14);
        tvMsg.setTextColor(Color.parseColor("#374151"));
        tvMsg.setLineSpacing(4f, 1.2f);
        tvMsg.setPadding(0, 20, 0, 20);
        layout.addView(tvMsg);

        // Attachment Section if Present
        if (attachmentPath != null && !attachmentPath.trim().isEmpty()) {
            MaterialCardView attachCard = new MaterialCardView(context);
            attachCard.setCardElevation(0f);
            attachCard.setStrokeWidth(2);
            attachCard.setStrokeColor(Color.parseColor("#CBD5E1"));
            attachCard.setRadius(24f);
            attachCard.setCardBackgroundColor(Color.parseColor("#F8FAFC"));

            LinearLayout attachLayout = new LinearLayout(context);
            attachLayout.setOrientation(LinearLayout.VERTICAL);
            attachLayout.setPadding(24, 20, 24, 20);

            TextView tvAttachTitle = new TextView(context);
            String displayName = (attachmentName != null && !attachmentName.isEmpty()) ? attachmentName : "Attachment Document";
            tvAttachTitle.setText("📄 Attached File: " + displayName);
            tvAttachTitle.setTextSize(13);
            tvAttachTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            tvAttachTitle.setTextColor(Color.parseColor("#1F2937"));
            tvAttachTitle.setPadding(0, 0, 0, 12);

            MaterialButton btnOpen = new MaterialButton(context);
            btnOpen.setText("📥 View / Open Attachment");
            btnOpen.setCornerRadius(20);
            btnOpen.setBackgroundColor(Color.parseColor("#006C4C"));
            btnOpen.setTextColor(Color.WHITE);
            btnOpen.setTextSize(12);
            btnOpen.setOnClickListener(v -> {
                if (onAttachmentClick != null) onAttachmentClick.run();
            });

            attachLayout.addView(tvAttachTitle);
            attachLayout.addView(btnOpen);
            attachCard.addView(attachLayout);

            LinearLayout.LayoutParams attachParams = new LinearLayout.LayoutParams(-1, -2);
            attachParams.setMargins(0, 12, 0, 20);
            attachCard.setLayoutParams(attachParams);

            layout.addView(attachCard);
        }

        scroll.addView(layout);
        builder.setView(scroll);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.WHITE);
        dialogBg.setCornerRadius(32f);
        layout.setBackground(dialogBg);

        dialog.show();
    }

    /**
     * Pop-up banner dialog on login/entry if user has critical unread updates!
     */
    public static void showLivePopUpNotification(Context context, String title, String message, String category, OnNotificationClickListener listener) {
        NotificationItem item = new NotificationItem("live_" + System.currentTimeMillis(), title, message, "Just Now", category, false);
        showFullNotificationPopup(context, item, listener);
    }

    private static String getEmojiForCategory(String category) {
        if (category == null) return "📢";
        switch (category.toUpperCase()) {
            case "PAYSLIP": return "💰";
            case "SHIFT": return "🎉";
            case "MEMO": return "📢";
            case "DTR": return "📋";
            default: return "🔔";
        }
    }
}
