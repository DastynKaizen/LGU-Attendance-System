package com.lgu.attendancesystem;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.lgu.attendancesystem.model.DtrRecord;
import java.util.List;

public class DtrAdapter extends RecyclerView.Adapter<DtrAdapter.DtrViewHolder> {

    private final List<DtrRecord> dtrList;
    private final List<String> workerNames;
    private final OnEndorseClickListener listener;

    public interface OnEndorseClickListener {
        void onEndorseClick(DtrRecord record, int position);
    }

    public DtrAdapter(List<DtrRecord> dtrList, List<String> workerNames, OnEndorseClickListener listener) {
        this.dtrList = dtrList;
        this.workerNames = workerNames;
        this.listener = listener;
    }

    @NonNull
    @Override
    public DtrViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dtr, parent, false);
        return new DtrViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DtrViewHolder holder, int position) {
        DtrRecord record = dtrList.get(position);
        String name = workerNames.get(position);

        holder.tvWorkerName.setText(name);
        String periodText = "Period: " + record.getPeriodStart() + " to " + record.getPeriodEnd();
        holder.tvPeriod.setText(periodText);

        String hoursText = "Total Hours: " + record.getTotalHoursRendered();
        holder.tvTotalHours.setText(hoursText);

        holder.btnEndorse.setOnClickListener(v -> {
            if (listener != null) listener.onEndorseClick(record, position);
        });
    }

    @Override
    public int getItemCount() {
        return dtrList.size();
    }

    public void removeDtr(int position) {
        dtrList.remove(position);
        workerNames.remove(position);
        notifyItemRemoved(position);
    }

    public static class DtrViewHolder extends RecyclerView.ViewHolder {
        TextView tvWorkerName, tvPeriod, tvTotalHours;
        Button btnEndorse;

        public DtrViewHolder(@NonNull View itemView) {
            super(itemView);
            tvWorkerName = itemView.findViewById(R.id.tvWorkerName);
            tvPeriod = itemView.findViewById(R.id.tvPeriod);
            tvTotalHours = itemView.findViewById(R.id.tvTotalHours);
            btnEndorse = itemView.findViewById(R.id.btnEndorse);
        }
    }
}
