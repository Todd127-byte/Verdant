package com.verdant.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.verdant.app.R;
import com.verdant.app.activities.EventDetailsActivity;
import com.verdant.app.adapters.NotificationAdapter;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.viewmodels.NotificationsViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Notifications screen displaying active/resolved alert history with read acknowledgement
 * and event navigation without auto-resolving operational events.
 */
public class NotificationsFragment extends Fragment implements NotificationAdapter.Callback {

    private NotificationsViewModel viewModel;
    private NotificationAdapter adapter;
    private TextView tvUnreadHeader;
    private View emptyView;
    private ChipGroup chipGroupFilter;

    private List<VerdantNotification> allNotifications = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(NotificationsViewModel.class);

        tvUnreadHeader = view.findViewById(R.id.tvNotifUnreadHeader);
        emptyView = view.findViewById(R.id.emptyNotificationsView);
        chipGroupFilter = view.findViewById(R.id.chipGroupNotifFilter);

        RecyclerView rv = view.findViewById(R.id.rvNotifications);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new NotificationAdapter(this);
        rv.setAdapter(adapter);

        view.findViewById(R.id.btnMarkAllRead).setOnClickListener(v -> viewModel.markAllRead());
        chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> applyFilter());

        viewModel.getNotifications().observe(getViewLifecycleOwner(), list -> {
            allNotifications = list != null ? list : new ArrayList<>();
            applyFilter();
        });
    }

    private void applyFilter() {
        int unread = 0;
        for (VerdantNotification n : allNotifications) {
            if (!n.isRead()) {
                unread++;
            }
        }
        tvUnreadHeader.setText(unread + " Unread Notifications");

        int checked = chipGroupFilter.getCheckedChipId();
        List<VerdantNotification> filtered = new ArrayList<>();
        for (VerdantNotification n : allNotifications) {
            if (checked == R.id.chipNotifUnread && n.isRead()) {
                continue;
            }
            if (checked == R.id.chipNotifCritical && n.getSeverity() != AlertSeverity.CRITICAL) {
                continue;
            }
            if (checked == R.id.chipNotifWarning && n.getSeverity() != AlertSeverity.WARNING) {
                continue;
            }
            if (checked == R.id.chipNotifResolved && n.getSeverity() != AlertSeverity.RESOLVED) {
                continue;
            }
            filtered.add(n);
        }

        adapter.submitList(filtered);
        emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onNotificationClicked(VerdantNotification notification) {
        if (!notification.isRead()) {
            viewModel.markRead(notification.getNotificationId());
        }
        String detail = "Severity: " + notification.getSeverity().getLabel()
                + "\nCategory: " + notification.getCategory().getLabel()
                + "\nTime: " + FormatUtils.formatTimestamp(notification.getTimestamp())
                + (notification.getRelatedEventId() != null
                ? "\nRelated Event: " + notification.getRelatedEventId() : "")
                + "\n\n" + notification.getDescription()
                + "\n\nNote: " + getString(R.string.rule_ack_note);

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
                .setTitle(notification.getTitle())
                .setMessage(detail)
                .setNegativeButton("Close", null);

        if (notification.getRelatedEventId() != null && !notification.getRelatedEventId().isEmpty()) {
            builder.setPositiveButton("Open Event Details", (d, w) -> openEvent(notification));
        }
        builder.show();
    }

    @Override
    public void onMarkReadClicked(VerdantNotification notification) {
        viewModel.markRead(notification.getNotificationId());
    }

    @Override
    public void onOpenEventClicked(VerdantNotification notification) {
        if (!notification.isRead()) {
            viewModel.markRead(notification.getNotificationId());
        }
        openEvent(notification);
    }

    private void openEvent(VerdantNotification notification) {
        if (notification.getRelatedEventId() == null) {
            return;
        }
        Intent intent = new Intent(requireContext(), EventDetailsActivity.class);
        intent.putExtra(EventDetailsActivity.EXTRA_EVENT_ID, notification.getRelatedEventId());
        startActivity(intent);
    }
}
