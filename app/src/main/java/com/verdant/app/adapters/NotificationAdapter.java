package com.verdant.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.verdant.app.R;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying persisted monitoring notifications with read state
 * and event navigation links.
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface Callback {
        void onNotificationClicked(VerdantNotification notification);

        void onMarkReadClicked(VerdantNotification notification);

        void onOpenEventClicked(VerdantNotification notification);
    }

    private final List<VerdantNotification> items = new ArrayList<>();
    private final Callback callback;

    public NotificationAdapter(Callback callback) {
        this.callback = callback;
    }

    public void submitList(List<VerdantNotification> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VerdantNotification item = items.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvDescription.setText(item.getDescription());
        holder.tvCategory.setText(item.getCategory().getLabel());
        holder.tvTime.setText(FormatUtils.formatTimestamp(item.getTimestamp()));

        UiStyleUtils.styleStatusPill(
                holder.tvSeverityPill,
                item.getSeverity().getLabel().toUpperCase(),
                UiStyleUtils.toneForSeverity(item.getSeverity()));

        holder.viewUnreadDot.setVisibility(item.isRead() ? View.GONE : View.VISIBLE);
        holder.btnMarkRead.setVisibility(item.isRead() ? View.GONE : View.VISIBLE);

        if (item.getRelatedEventId() != null && !item.getRelatedEventId().isEmpty()) {
            holder.tvEventRef.setText("Related event: " + item.getRelatedEventId());
            holder.btnViewEvent.setVisibility(View.VISIBLE);
        } else {
            holder.tvEventRef.setText("System notice");
            holder.btnViewEvent.setVisibility(View.GONE);
        }

        holder.itemView.setAlpha(item.isRead() ? 0.85f : 1.0f);
        holder.itemView.setOnClickListener(v -> callback.onNotificationClicked(item));
        holder.btnMarkRead.setOnClickListener(v -> callback.onMarkReadClicked(item));
        holder.btnViewEvent.setOnClickListener(v -> callback.onOpenEventClicked(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View viewUnreadDot;
        final TextView tvSeverityPill;
        final TextView tvCategory;
        final TextView tvTime;
        final TextView tvTitle;
        final TextView tvDescription;
        final TextView tvEventRef;
        final MaterialButton btnMarkRead;
        final MaterialButton btnViewEvent;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            viewUnreadDot = itemView.findViewById(R.id.viewUnreadDot);
            tvSeverityPill = itemView.findViewById(R.id.tvNotifSeverityPill);
            tvCategory = itemView.findViewById(R.id.tvNotifCategory);
            tvTime = itemView.findViewById(R.id.tvNotifTime);
            tvTitle = itemView.findViewById(R.id.tvNotifTitle);
            tvDescription = itemView.findViewById(R.id.tvNotifDescription);
            tvEventRef = itemView.findViewById(R.id.tvNotifEventRef);
            btnMarkRead = itemView.findViewById(R.id.btnNotifMarkRead);
            btnViewEvent = itemView.findViewById(R.id.btnNotifViewEvent);
        }
    }
}
