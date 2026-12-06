package com.verdant.app.activities;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.verdant.app.R;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.EventTimelineEntry;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.repositories.MonitoringRepository;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

import java.util.List;
import java.util.Locale;

/**
 * Displays complete diagnostic information for a single monitoring event:
 * independent system signals, supporting sensor readings, timeline, and related notifications.
 */
public class EventDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_EVENT_ID = "extra_event_id";

    private MonitoringRepository repository;
    private String eventId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_details);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        repository = MonitoringRepository.getInstance(this);
        eventId = getIntent().getStringExtra(EXTRA_EVENT_ID);

        renderEvent();
        repository.getEvents().observe(this, events -> renderEvent());
        repository.getNotifications().observe(this, notifs -> renderRelatedNotifications());
    }

    private void renderEvent() {
        SystemEvent event = repository.getEventById(eventId);
        if (event == null) {
            TextView tvTitle = findViewById(R.id.tvEventDetailTitle);
            tvTitle.setText("Event record not found");
            return;
        }

        TextView tvSeverity = findViewById(R.id.tvEventDetailSeverity);
        TextView tvCategory = findViewById(R.id.tvEventDetailCategory);
        TextView tvStatus = findViewById(R.id.tvEventDetailStatus);
        TextView tvTitle = findViewById(R.id.tvEventDetailTitle);
        TextView tvSummary = findViewById(R.id.tvEventDetailSummary);
        TextView tvTimestamps = findViewById(R.id.tvEventDetailTimestamps);
        TextView tvSignals = findViewById(R.id.tvEventSupportingSignals);

        UiStyleUtils.styleStatusPill(
                tvSeverity,
                event.getSeverity().getLabel().toUpperCase(),
                UiStyleUtils.toneForSeverity(event.getSeverity()));
        UiStyleUtils.styleStatusPill(
                tvStatus,
                event.getStatus().getLabel().toUpperCase(),
                UiStyleUtils.toneForEventStatus(event.getStatus()));
        tvCategory.setText(event.getCategory().getLabel());
        tvTitle.setText(event.getTitle());
        tvSummary.setText(event.getSummary());

        String recoveryText = (event.getStatus() == EventStatus.RESOLVED && event.getRecoveryTime() > 0L)
                ? FormatUtils.formatTimestamp(event.getRecoveryTime())
                : "Ongoing (awaiting qualifying recovery evidence)";

        tvTimestamps.setText(String.format(Locale.US,
                "Event ID: %s\nStart Time: %s\nDetection Time: %s\nRecovery Time: %s",
                event.getEventId(),
                FormatUtils.formatTimestamp(event.getStartTime()),
                FormatUtils.formatTimestamp(event.getDetectionTime()),
                recoveryText));

        TelemetryPayload snap = event.getSupportingSnapshot();
        if (snap != null) {
            tvSignals.setText(String.format(Locale.US,
                    "Electrical Supply: %s\n"
                            + "NFT Pump Status: %s (motor state only)\n"
                            + "Circulation Status: %s · Flow Rate: %s\n"
                            + "Backup Feedback: %s (simulated feedback only)\n"
                            + "Connection Status: %s\n\n"
                            + "pH Level: %s\n"
                            + "Water Temperature: %s\n"
                            + "Water Level: %s\n"
                            + "Air Temperature: %s\n"
                            + "Relative Humidity: %s\n\n"
                            + "Snapshot Observed: %s (%s)",
                    snap.getElectricalSupply().getLabel(),
                    snap.getPumpStatus().getLabel(),
                    snap.getCirculationStatus().getLabel(),
                    FormatUtils.formatFlow(snap.getFlowRateLpm(), snap.isFlowValid()),
                    snap.getBackupStatus().getLabel(),
                    snap.getConnectionStatus().getLabel(),
                    FormatUtils.formatParameterValue(ParameterType.PH, snap.getPh(), snap.isPhValid()),
                    FormatUtils.formatParameterValue(ParameterType.WATER_TEMPERATURE, snap.getWaterTemperature(), snap.isWaterTemperatureValid()),
                    FormatUtils.formatParameterValue(ParameterType.WATER_LEVEL, snap.getWaterLevel(), snap.isWaterLevelValid()),
                    FormatUtils.formatParameterValue(ParameterType.AIR_TEMPERATURE, snap.getAirTemperature(), snap.isAirTemperatureValid()),
                    FormatUtils.formatParameterValue(ParameterType.HUMIDITY, snap.getHumidity(), snap.isHumidityValid()),
                    FormatUtils.formatTimestamp(snap.getObservationTimestamp()),
                    snap.isSimulated() ? "Simulated" : "ESP32 Hardware"
            ));
        } else {
            tvSignals.setText("No supporting telemetry snapshot recorded.");
        }

        renderTimeline(event.getTimeline());
        renderRelatedNotifications();
    }

    private void renderTimeline(List<EventTimelineEntry> entries) {
        LinearLayout container = findViewById(R.id.containerEventTimeline);
        container.removeAllViews();
        if (entries == null || entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No timeline entries recorded.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_muted));
            container.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (EventTimelineEntry entry : entries) {
            View row = inflater.inflate(R.layout.item_timeline_entry, container, false);
            View dot = row.findViewById(R.id.viewTimelineDot);
            TextView tvTitle = row.findViewById(R.id.tvTimelineTitle);
            TextView tvTime = row.findViewById(R.id.tvTimelineTime);
            TextView tvDetail = row.findViewById(R.id.tvTimelineDetail);

            tvTitle.setText(entry.getTitle());
            tvTime.setText(FormatUtils.formatShortTime(entry.getTimestamp()));
            tvDetail.setText(entry.getDetail());

            int colorRes = R.color.verdant_blue;
            if (entry.getSeverity() == AlertSeverity.CRITICAL) {
                colorRes = R.color.status_critical_dot;
            } else if (entry.getSeverity() == AlertSeverity.WARNING) {
                colorRes = R.color.status_warning_dot;
            } else if (entry.getSeverity() == AlertSeverity.RESOLVED) {
                colorRes = R.color.status_normal_dot;
            }
            dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
            container.addView(row);
        }
    }

    private void renderRelatedNotifications() {
        LinearLayout container = findViewById(R.id.containerRelatedNotifications);
        container.removeAllViews();
        List<VerdantNotification> related = repository.getNotificationsForEvent(eventId);
        if (related.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No notifications linked to this event.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_muted));
            empty.setTextSize(12f);
            container.addView(empty);
            return;
        }

        for (VerdantNotification n : related) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_input_box);
            int pad = Math.round(10 * getResources().getDisplayMetrics().density);
            row.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(6 * getResources().getDisplayMetrics().density);
            row.setLayoutParams(lp);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(n.getTitle() + " (" + (n.isRead() ? "Read" : "Unread") + ")");
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_primary));
            tvTitle.setTextSize(13f);
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvTitle);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(FormatUtils.formatTimestamp(n.getTimestamp()) + " · " + n.getDescription());
            tvDesc.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_secondary));
            tvDesc.setTextSize(11.5f);
            row.addView(tvDesc);

            if (!n.isRead()) {
                MaterialButton btnAck = new MaterialButton(
                        this, null, R.attr.materialButtonOutlinedStyle);
                btnAck.setText("Mark notification read");
                btnAck.setTextSize(11f);
                btnAck.setAllCaps(false);
                btnAck.setOnClickListener(v -> repository.markNotificationRead(n.getNotificationId()));
                row.addView(btnAck);
            }
            container.addView(row);
        }
    }
}
