package com.verdant.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.verdant.app.R;
import com.verdant.app.activities.EventDetailsActivity;
import com.verdant.app.activities.MainActivity;
import com.verdant.app.activities.SimulationControlsActivity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DashboardSnapshot;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.ParameterStatus;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.ThresholdConfig;
import com.verdant.app.models.TrendDirection;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;
import com.verdant.app.viewmodels.DashboardViewModel;

import java.util.List;

/**
 * Primary monitoring screen translating the Verdant desktop dashboard to mobile while keeping
 * sensor, power, pump, circulation, backup, and connection signals strictly independent.
 */
public class DashboardFragment extends Fragment {

    private DashboardViewModel viewModel;
    private SwipeRefreshLayout swipeRefresh;

    private TextView tvBannerSourceTag;
    private TextView tvBannerScenario;
    private TextView tvBannerDetail;
    private MaterialButton btnToggleSimRun;

    private View cardWaterTemp;
    private View cardPh;
    private View cardWaterLevel;
    private View cardAirTemp;
    private View cardHumidity;

    private View cardElectrical;
    private View cardPump;
    private View cardCirculation;
    private View cardBackup;
    private View cardConnection;

    private TextView tvActiveEventsCountPill;
    private LinearLayout containerActiveEvents;

    private View previewPh;
    private View previewWaterTemp;
    private View previewWaterLevel;
    private View previewAirTemp;
    private View previewHumidity;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        bindViews(view);
        setupActions(view);

        viewModel.getDashboardSnapshot().observe(getViewLifecycleOwner(), snapshot -> {
            if (swipeRefresh != null) {
                swipeRefresh.setRefreshing(false);
            }
            renderSnapshot(snapshot);
        });
    }

    private void bindViews(View v) {
        swipeRefresh = v.findViewById(R.id.swipeRefresh);
        tvBannerSourceTag = v.findViewById(R.id.tvBannerSourceTag);
        tvBannerScenario = v.findViewById(R.id.tvBannerScenario);
        tvBannerDetail = v.findViewById(R.id.tvBannerDetail);
        btnToggleSimRun = v.findViewById(R.id.btnToggleSimRun);

        cardWaterTemp = v.findViewById(R.id.cardWaterTemp);
        cardPh = v.findViewById(R.id.cardPh);
        cardWaterLevel = v.findViewById(R.id.cardWaterLevel);
        cardAirTemp = v.findViewById(R.id.cardAirTemp);
        cardHumidity = v.findViewById(R.id.cardHumidity);

        cardElectrical = v.findViewById(R.id.cardElectrical);
        cardPump = v.findViewById(R.id.cardPump);
        cardCirculation = v.findViewById(R.id.cardCirculation);
        cardBackup = v.findViewById(R.id.cardBackup);
        cardConnection = v.findViewById(R.id.cardConnection);

        tvActiveEventsCountPill = v.findViewById(R.id.tvActiveEventsCountPill);
        containerActiveEvents = v.findViewById(R.id.containerActiveEvents);

        previewPh = v.findViewById(R.id.previewPh);
        previewWaterTemp = v.findViewById(R.id.previewWaterTemp);
        previewWaterLevel = v.findViewById(R.id.previewWaterLevel);
        previewAirTemp = v.findViewById(R.id.previewAirTemp);
        previewHumidity = v.findViewById(R.id.previewHumidity);
    }

    private void setupActions(View v) {
        swipeRefresh.setOnRefreshListener(() -> viewModel.refreshNow());

        v.findViewById(R.id.btnRefreshNow).setOnClickListener(btn -> {
            viewModel.refreshNow();
            Snackbar.make(v, "Telemetry refreshed.", Snackbar.LENGTH_SHORT).show();
        });

        v.findViewById(R.id.btnOpenSimStudio).setOnClickListener(btn ->
                startActivity(new Intent(requireContext(), SimulationControlsActivity.class)));

        btnToggleSimRun.setOnClickListener(btn -> {
            DashboardSnapshot snap = viewModel.getDashboardSnapshot().getValue();
            SimulatorState sim = snap != null ? snap.getSimulatorState() : null;
            if (sim != null) {
                viewModel.togglePauseResume(sim.isPaused(), sim.isRunning());
            }
        });

        v.findViewById(R.id.btnQuickNotifications).setOnClickListener(btn -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_notifications);
            }
        });

        v.findViewById(R.id.btnQuickHistory).setOnClickListener(btn -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_history);
            }
        });

        v.findViewById(R.id.btnOpenSettingsShortcut).setOnClickListener(btn -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_settings);
            }
        });

        View.OnClickListener openHistory = btn -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_history);
            }
        };
        cardWaterTemp.setOnClickListener(openHistory);
        cardPh.setOnClickListener(openHistory);
        cardWaterLevel.setOnClickListener(openHistory);
        cardAirTemp.setOnClickListener(openHistory);
        cardHumidity.setOnClickListener(openHistory);
    }

    private void renderSnapshot(DashboardSnapshot snapshot) {
        if (snapshot == null || getContext() == null) {
            return;
        }
        TelemetryPayload payload = snapshot.getLatestTelemetry();
        AppSettings settings = snapshot.getSettings();
        SimulatorState sim = snapshot.getSimulatorState();
        long now = snapshot.getEvaluatedAtTimestamp() > 0
                ? snapshot.getEvaluatedAtTimestamp() : System.currentTimeMillis();

        renderSourceBanner(snapshot, payload, settings, sim, now);
        renderCropConditions(snapshot, payload, settings);
        renderSystemStatusCards(snapshot, payload, now);
        renderActiveEvents(snapshot.getActiveEvents());
        renderSettingsPreview(settings);
    }

    private void renderSourceBanner(
            DashboardSnapshot snapshot,
            TelemetryPayload payload,
            AppSettings settings,
            SimulatorState sim,
            long now) {
        DeviceConnectionStatus conn = snapshot.getEffectiveConnectionStatus();
        boolean simulated = payload == null || payload.isSimulated();

        if (snapshot.isDataStale()) {
            UiStyleUtils.styleStatusPill(tvBannerSourceTag, "STALE DATA", UiStyleUtils.Tone.WARNING);
            long obs = payload != null ? payload.getObservationTimestamp() : 0L;
            tvBannerScenario.setText("Last received " + FormatUtils.formatRelativeTime(obs, now));
            tvBannerDetail.setText("Updates paused or delayed beyond "
                    + (settings != null ? settings.getStaleThresholdMs() / 1000L : 20L)
                    + "s threshold. Showing last known readings from "
                    + FormatUtils.formatTimestamp(obs) + ".");
        } else if (conn == DeviceConnectionStatus.OFFLINE) {
            UiStyleUtils.styleStatusPill(tvBannerSourceTag, "OFFLINE", UiStyleUtils.Tone.CRITICAL);
            tvBannerScenario.setText(sim != null ? sim.getCurrentScenario().getTitle() : "Offline");
            long obs = payload != null ? payload.getObservationTimestamp() : 0L;
            tvBannerDetail.setText("Device disconnected. Retaining last known readings from "
                    + FormatUtils.formatTimestamp(obs) + ".");
        } else if (simulated) {
            UiStyleUtils.styleStatusPill(tvBannerSourceTag, "SIMULATED IOT", UiStyleUtils.Tone.INFO);
            String scenarioTitle = sim != null ? sim.getCurrentScenario().getTitle() : "Normal Operation";
            String simStatus = sim != null ? sim.getStatusLabel() : "Running";
            tvBannerScenario.setText(scenarioTitle + " · " + simStatus);
            long obs = payload != null ? payload.getObservationTimestamp() : 0L;
            tvBannerDetail.setText("Simulated ESP32 telemetry (" + simStatus
                    + "). Last observed: " + FormatUtils.formatShortTime(obs)
                    + " · Physical hardware not connected.");
        } else {
            UiStyleUtils.styleStatusPill(tvBannerSourceTag, "FIREBASE LIVE", UiStyleUtils.Tone.NORMAL);
            tvBannerScenario.setText("ESP32 Cloud Telemetry");
            long obs = payload != null ? payload.getObservationTimestamp() : 0L;
            tvBannerDetail.setText("Live readings via Firebase Realtime Database · Observed "
                    + FormatUtils.formatTimestamp(obs));
        }

        if (sim != null) {
            if (!sim.isRunning()) {
                btnToggleSimRun.setText("Start Sim");
            } else if (sim.isPaused()) {
                btnToggleSimRun.setText("Resume Sim");
            } else {
                btnToggleSimRun.setText("Pause Sim");
            }
        }
    }

    private void renderCropConditions(
            DashboardSnapshot snapshot, TelemetryPayload payload, AppSettings settings) {
        bindParameterCard(
                cardWaterTemp,
                ParameterType.WATER_TEMPERATURE,
                R.drawable.ic_thermometer,
                R.color.icon_water_temp_bg,
                R.color.icon_water_temp_fg,
                payload,
                snapshot.getParameterStatus(ParameterType.WATER_TEMPERATURE),
                snapshot.getParameterTrend(ParameterType.WATER_TEMPERATURE),
                settings != null ? settings.getThreshold(ParameterType.WATER_TEMPERATURE) : null,
                false
        );

        bindParameterCard(
                cardPh,
                ParameterType.PH,
                R.drawable.ic_ph,
                R.color.icon_ph_bg,
                R.color.icon_ph_fg,
                payload,
                snapshot.getParameterStatus(ParameterType.PH),
                snapshot.getParameterTrend(ParameterType.PH),
                settings != null ? settings.getThreshold(ParameterType.PH) : null,
                false
        );

        bindParameterCard(
                cardWaterLevel,
                ParameterType.WATER_LEVEL,
                R.drawable.ic_water_level,
                R.color.icon_water_level_bg,
                R.color.icon_water_level_fg,
                payload,
                snapshot.getParameterStatus(ParameterType.WATER_LEVEL),
                snapshot.getParameterTrend(ParameterType.WATER_LEVEL),
                settings != null ? settings.getThreshold(ParameterType.WATER_LEVEL) : null,
                true
        );

        bindParameterCard(
                cardAirTemp,
                ParameterType.AIR_TEMPERATURE,
                R.drawable.ic_thermometer,
                R.color.icon_air_temp_bg,
                R.color.icon_air_temp_fg,
                payload,
                snapshot.getParameterStatus(ParameterType.AIR_TEMPERATURE),
                snapshot.getParameterTrend(ParameterType.AIR_TEMPERATURE),
                settings != null ? settings.getThreshold(ParameterType.AIR_TEMPERATURE) : null,
                false
        );

        bindParameterCard(
                cardHumidity,
                ParameterType.HUMIDITY,
                R.drawable.ic_water_drop,
                R.color.icon_humidity_bg,
                R.color.icon_humidity_fg,
                payload,
                snapshot.getParameterStatus(ParameterType.HUMIDITY),
                snapshot.getParameterTrend(ParameterType.HUMIDITY),
                settings != null ? settings.getThreshold(ParameterType.HUMIDITY) : null,
                false
        );
    }

    private void bindParameterCard(
            View card,
            ParameterType type,
            int iconRes,
            int iconBgRes,
            int iconFgRes,
            TelemetryPayload payload,
            ParameterStatus status,
            TrendDirection trend,
            ThresholdConfig config,
            boolean showLevelBar) {
        ImageView ivIcon = card.findViewById(R.id.ivSensorIcon);
        TextView tvStatus = card.findViewById(R.id.tvSensorStatusPill);
        TextView tvLabel = card.findViewById(R.id.tvSensorLabel);
        TextView tvValue = card.findViewById(R.id.tvSensorValue);
        TextView tvUnit = card.findViewById(R.id.tvSensorUnit);
        TextView tvTrend = card.findViewById(R.id.tvSensorTrend);
        TextView tvRange = card.findViewById(R.id.tvSensorRange);
        LinearProgressIndicator progress = card.findViewById(R.id.progressWaterLevel);

        ivIcon.setImageResource(iconRes);
        UiStyleUtils.styleCustomIconBadge(ivIcon, iconBgRes, iconFgRes);
        tvLabel.setText(type.getDisplayName());

        boolean valid = payload != null && payload.isReadingValid(type);
        Double reading = payload != null ? payload.getReading(type) : null;

        if (valid && reading != null) {
            tvValue.setText(FormatUtils.formatParameterNumber(type, reading, true));
            tvUnit.setText(type.getUnit());
        } else {
            tvValue.setText("Unavailable");
            tvUnit.setText("");
        }

        UiStyleUtils.styleStatusPill(
                tvStatus,
                status.getLabel().toUpperCase(),
                UiStyleUtils.toneForParameter(status));

        if (!valid) {
            tvTrend.setText("No valid signal");
        } else if (trend == TrendDirection.UP) {
            tvTrend.setText("↑ Rising");
        } else if (trend == TrendDirection.DOWN) {
            tvTrend.setText("↓ Falling");
        } else if (trend == TrendDirection.STEADY) {
            tvTrend.setText("→ Steady");
        } else {
            tvTrend.setText("");
        }

        if (showLevelBar) {
            progress.setVisibility(View.VISIBLE);
            if (valid && reading != null) {
                int pct = (int) Math.max(0, Math.min(100, Math.round(reading)));
                progress.setProgress(pct);
            } else {
                progress.setProgress(0);
            }
        } else {
            progress.setVisibility(View.GONE);
        }

        String prefix = (config != null && !config.isEnabled()) ? "Disabled · Range: " : "Target: ";
        tvRange.setText(prefix + FormatUtils.formatRange(config));
    }

    private void renderSystemStatusCards(
            DashboardSnapshot snapshot, TelemetryPayload payload, long now) {
        ElectricalStatus elec = payload != null ? payload.getElectricalSupply() : ElectricalStatus.UNKNOWN;
        bindSystemCard(
                cardElectrical,
                R.drawable.ic_power,
                "Electrical Supply",
                elec.getLabel(),
                elec == ElectricalStatus.INTERRUPTED
                        ? "Utility grid outage detected"
                        : (elec == ElectricalStatus.AVAILABLE
                        ? "Primary utility feed detected" : "Supply state unmeasured"),
                elec.getLabel().toUpperCase(),
                UiStyleUtils.toneForElectrical(elec)
        );

        PumpStatus pump = payload != null ? payload.getPumpStatus() : PumpStatus.UNKNOWN;
        bindSystemCard(
                cardPump,
                R.drawable.ic_pump,
                "NFT Pump",
                pump.getLabel(),
                getString(R.string.rule_pump_circulation_note),
                pump.getLabel().toUpperCase(),
                UiStyleUtils.toneForPump(pump)
        );

        CirculationStatus circ = payload != null ? payload.getCirculationStatus() : CirculationStatus.UNKNOWN;
        String flowText = (payload != null && payload.isFlowReadingValid())
                ? "Flow sensor: " + FormatUtils.formatFlow(payload.getFlowRateLpm(), true)
                : "Flow sensor unavailable — cannot confirm circulation";
        bindSystemCard(
                cardCirculation,
                R.drawable.ic_circulation,
                "Nutrient Solution Circulation",
                circ.getLabel(),
                flowText,
                circ.getLabel().toUpperCase(),
                UiStyleUtils.toneForCirculation(circ)
        );

        BackupStatus backup = payload != null ? payload.getBackupStatus() : BackupStatus.UNAVAILABLE;
        bindSystemCard(
                cardBackup,
                R.drawable.ic_backup,
                "Temporary Backup Power",
                backup.getLabel(),
                getString(R.string.rule_backup_feedback_note),
                backup.getLabel().toUpperCase(),
                UiStyleUtils.toneForBackup(backup)
        );

        DeviceConnectionStatus conn = snapshot.getEffectiveConnectionStatus();
        String connSub;
        if (payload == null) {
            connSub = "Awaiting first telemetry packet";
        } else if (conn == DeviceConnectionStatus.STALE) {
            connSub = "Stale · Last packet "
                    + FormatUtils.formatRelativeTime(payload.getObservationTimestamp(), now);
        } else if (conn == DeviceConnectionStatus.OFFLINE) {
            connSub = "Offline · Last seen "
                    + FormatUtils.formatTimestamp(payload.getObservationTimestamp());
        } else {
            connSub = payload.getDeviceId() + " · "
                    + (payload.isSimulated() ? "Simulated" : "ESP32 Firebase")
                    + " · " + FormatUtils.formatRelativeTime(payload.getObservationTimestamp(), now);
        }
        bindSystemCard(
                cardConnection,
                R.drawable.ic_connection,
                "Device / Connection Status",
                conn.getLabel(),
                connSub,
                conn.getLabel().toUpperCase(),
                UiStyleUtils.toneForConnection(conn)
        );
    }

    private void bindSystemCard(
            View card,
            int iconRes,
            String label,
            String stateText,
            String subtext,
            String pillText,
            UiStyleUtils.Tone tone) {
        ImageView ivIcon = card.findViewById(R.id.ivSystemIcon);
        TextView tvLabel = card.findViewById(R.id.tvSystemLabel);
        TextView tvState = card.findViewById(R.id.tvSystemState);
        TextView tvSubtext = card.findViewById(R.id.tvSystemSubtext);
        TextView tvPill = card.findViewById(R.id.tvSystemPill);

        ivIcon.setImageResource(iconRes);
        UiStyleUtils.styleIconBadge(ivIcon, tone);
        tvLabel.setText(label);
        tvState.setText(stateText);
        tvSubtext.setText(subtext);
        UiStyleUtils.styleStatusPill(tvPill, pillText, tone);
    }

    private void renderActiveEvents(List<SystemEvent> activeEvents) {
        containerActiveEvents.removeAllViews();
        int count = activeEvents != null ? activeEvents.size() : 0;
        if (count == 0) {
            UiStyleUtils.styleStatusPill(tvActiveEventsCountPill, "ALL NORMAL", UiStyleUtils.Tone.NORMAL);
            TextView empty = new TextView(requireContext());
            empty.setText("No active operational events. Independent signals are within normal limits.");
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.verdant_text_muted));
            empty.setTextSize(12f);
            containerActiveEvents.addView(empty);
            return;
        }

        UiStyleUtils.styleStatusPill(
                tvActiveEventsCountPill, count + " ACTIVE", UiStyleUtils.Tone.CRITICAL);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int shown = Math.min(count, 4);
        for (int i = 0; i < shown; i++) {
            SystemEvent event = activeEvents.get(i);
            View row = inflater.inflate(R.layout.item_event_compact, containerActiveEvents, false);
            TextView tvTitle = row.findViewById(R.id.tvCompactEventTitle);
            TextView tvMeta = row.findViewById(R.id.tvCompactEventMeta);
            TextView tvSeverity = row.findViewById(R.id.tvCompactEventSeverity);

            tvTitle.setText(event.getTitle());
            tvMeta.setText(event.getCategory().getLabel() + " · Detected "
                    + FormatUtils.formatShortTime(event.getDetectionTime()));
            UiStyleUtils.styleStatusPill(
                    tvSeverity,
                    event.getSeverity().getLabel().toUpperCase(),
                    UiStyleUtils.toneForSeverity(event.getSeverity()));

            row.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), EventDetailsActivity.class);
                intent.putExtra(EventDetailsActivity.EXTRA_EVENT_ID, event.getEventId());
                startActivity(intent);
            });
            containerActiveEvents.addView(row);
        }
    }

    private void renderSettingsPreview(AppSettings settings) {
        if (settings == null) {
            return;
        }
        bindPreviewRow(previewPh, settings.getThreshold(ParameterType.PH));
        bindPreviewRow(previewWaterTemp, settings.getThreshold(ParameterType.WATER_TEMPERATURE));
        bindPreviewRow(previewWaterLevel, settings.getThreshold(ParameterType.WATER_LEVEL));
        bindPreviewRow(previewAirTemp, settings.getThreshold(ParameterType.AIR_TEMPERATURE));
        bindPreviewRow(previewHumidity, settings.getThreshold(ParameterType.HUMIDITY));
    }

    private void bindPreviewRow(View row, ThresholdConfig cfg) {
        if (cfg == null || cfg.getParameterType() == null) {
            return;
        }
        TextView tvName = row.findViewById(R.id.tvPreviewParamName);
        TextView tvUnit = row.findViewById(R.id.tvPreviewParamUnit);
        TextView tvRange = row.findViewById(R.id.tvPreviewRange);
        TextView tvState = row.findViewById(R.id.tvPreviewEnabledPill);

        tvName.setText(cfg.getParameterType().getDisplayName());
        tvUnit.setText(cfg.getParameterType().getUnit());
        tvRange.setText(FormatUtils.formatRange(cfg));
        if (cfg.isEnabled()) {
            UiStyleUtils.styleStatusPill(tvState, "ENABLED", UiStyleUtils.Tone.INFO);
        } else {
            UiStyleUtils.styleStatusPill(tvState, "DISABLED", UiStyleUtils.Tone.NEUTRAL);
        }
    }
}
