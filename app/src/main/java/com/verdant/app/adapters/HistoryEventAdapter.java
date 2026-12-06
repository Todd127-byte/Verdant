package com.verdant.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.verdant.app.R;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter rendering historical system events with severity, status, and timestamps.
 */
public class HistoryEventAdapter extends RecyclerView.Adapter<HistoryEventAdapter.ViewHolder> {

    public interface OnEventClickListener {
        void onEventClicked(SystemEvent event);
    }

    private final List<SystemEvent> events = new ArrayList<>();
    private final OnEventClickListener listener;

    public HistoryEventAdapter(OnEventClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SystemEvent> newEvents) {
        events.clear();
        if (newEvents != null) {
            events.addAll(newEvents);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_event, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SystemEvent e = events.get(position);
        holder.tvTitle.setText(e.getTitle());
        holder.tvSummary.setText(e.getSummary());
        holder.tvCategory.setText(e.getCategory().getLabel());

        UiStyleUtils.styleStatusPill(
                holder.tvSeverity,
                e.getSeverity().getLabel().toUpperCase(),
                UiStyleUtils.toneForSeverity(e.getSeverity()));
        UiStyleUtils.styleStatusPill(
                holder.tvStatus,
                e.getStatus().getLabel().toUpperCase(),
                UiStyleUtils.toneForEventStatus(e.getStatus()));

        String ts = "Detected: " + FormatUtils.formatTimestamp(e.getDetectionTime());
        if (e.getStatus() == EventStatus.RESOLVED && e.getRecoveryTime() > 0L) {
            ts += " · Recovered: " + FormatUtils.formatShortTime(e.getRecoveryTime());
        }
        holder.tvTimestamps.setText(ts);
        holder.itemView.setOnClickListener(v -> listener.onEventClicked(e));
    }

    @Override
    public int getItemCount() {
        return events.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvSeverity;
        final TextView tvCategory;
        final TextView tvStatus;
        final TextView tvTitle;
        final TextView tvSummary;
        final TextView tvTimestamps;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSeverity = itemView.findViewById(R.id.tvHistEventSeverity);
            tvCategory = itemView.findViewById(R.id.tvHistEventCategory);
            tvStatus = itemView.findViewById(R.id.tvHistEventStatus);
            tvTitle = itemView.findViewById(R.id.tvHistEventTitle);
            tvSummary = itemView.findViewById(R.id.tvHistEventSummary);
            tvTimestamps = itemView.findViewById(R.id.tvHistEventTimestamps);
        }
    }
}
