package com.lgu.attendancesystem;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.lgu.attendancesystem.model.DtrRecord;
import java.util.List;

public class HrmoPayrollAdapter extends RecyclerView.Adapter<HrmoPayrollAdapter.ViewHolder> {

    private List<DtrRecord> endorsedDtrs;
    private List<String> workerNames;
    private OnPayrollGenerateListener listener;
    private final double DEFAULT_RATE_PER_HOUR = 60.00; // Define LGU hourly rate

    public interface OnPayrollGenerateListener {
        void onGenerateClick(DtrRecord record, double rate, int position);
    }

    public HrmoPayrollAdapter(List<DtrRecord> endorsedDtrs, List<String> workerNames, OnPayrollGenerateListener listener) {
        this.endorsedDtrs = endorsedDtrs;
        this.workerNames = workerNames;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Creating layout programmatically for clean copy-pasting
        android.widget.LinearLayout card = new android.widget.LinearLayout(parent.getContext());
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setPadding(40, 40, 40, 40);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.WHITE);
        bg.setCornerRadius(24f);
        bg.setStroke(2, android.graphics.Color.parseColor("#E0E0E0"));
        card.setBackground(bg);

        RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, 24);
        card.setLayoutParams(params);

        TextView tvDetails = new TextView(parent.getContext());
        tvDetails.setId(View.generateViewId());
        tvDetails.setTextColor(android.graphics.Color.parseColor("#37474F"));
        tvDetails.setTextSize(15f);
        tvDetails.setLineSpacing(2f, 1.2f);
        card.addView(tvDetails);

        Button btnApprove = new Button(parent.getContext());
        btnApprove.setId(View.generateViewId());
        btnApprove.setText("Approve & Generate Payroll");
        btnApprove.setBackgroundColor(android.graphics.Color.parseColor("#1565C0"));
        btnApprove.setTextColor(android.graphics.Color.WHITE);
        android.widget.LinearLayout.LayoutParams btnParams = new android.widget.LinearLayout.LayoutParams(-1, -2);
        btnParams.setMargins(0, 24, 0, 0);
        btnApprove.setLayoutParams(btnParams);
        card.addView(btnApprove);

        return new ViewHolder(card, tvDetails, btnApprove);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DtrRecord record = endorsedDtrs.get(position);
        String workerName = workerNames.get(position);

        double estimatedSalary = record.getTotalHours() * DEFAULT_RATE_PER_HOUR;

        holder.tvDetails.setText("👤 Worker: " + workerName +
                "\n📅 Period: " + record.getPeriodStart() + " to " + record.getPeriodEnd() +
                "\n⏱️ Total Hours: " + record.getTotalHours() + " hrs" +
                "\n\n💰 Estimated Payout: ₱" + String.format("%.2f", estimatedSalary));

        holder.btnApprove.setOnClickListener(v -> listener.onGenerateClick(record, DEFAULT_RATE_PER_HOUR, position));
    }

    @Override
    public int getItemCount() {
        return endorsedDtrs.size();
    }

    public void removeDtr(int position) {
        endorsedDtrs.remove(position);
        workerNames.remove(position);
        notifyItemRemoved(position);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDetails;
        Button btnApprove;

        public ViewHolder(@NonNull View itemView, TextView tvDetails, Button btnApprove) {
            super(itemView);
            this.tvDetails = tvDetails;
            this.btnApprove = btnApprove;
        }
    }
}