package com.verdant.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.verdant.app.R;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.repositories.MonitoringRepository;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

import java.util.Locale;

/**
 * Interactive Simulation Studio allowing full demonstration of all 9 NFT monitoring scenarios,
 * transport controls, speed/interval adjustments, and manual fault/threshold triggers.
 */
public class SimulationControlsActivity extends AppCompatActivity {

    private MonitoringRepository repository;
    private TextView tvBadge;
    private TextView tvRuntimeMeta;
    private MaterialButton btnPauseResume;
    private ChipGroup chipGroupSpeed;
    private ChipGroup chipGroupInterval;
    private SwitchMaterial switchPumpKeepAlive;
    private SwitchMaterial switchBackupAvailable;
    private LinearLayout containerScenarios;

    private boolean updatingChips = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_simulation_controls);

        repository = MonitoringRepository.getInstance(this);
        bindViews();
        buildScenarioCards();
        setupListeners();

        repository.getSimulatorState().observe(this, this::renderState);
        repository.getSettings().observe(this, this::renderTimingFromSettings);
    }

    private void bindViews() {
        findViewById(R.id.btnSimBack).setOnClickListener(v -> finish());
        tvBadge = findViewById(R.id.tvSimStudioBadge);
        tvRuntimeMeta = findViewById(R.id.tvSimRuntimeMeta);
        btnPauseResume = findViewById(R.id.btnSimPauseResume);
        chipGroupSpeed = findViewById(R.id.chipGroupSimSpeed);
        chipGroupInterval = findViewById(R.id.chipGroupSimInterval);
        switchPumpKeepAlive = findViewById(R.id.switchPumpKeepAliveBackup);
        switchBackupAvailable = findViewById(R.id.switchBackupAvailableOnOutage);
        containerScenarios = findViewById(R.id.containerScenarios);
    }

    private void setupListeners() {
        View root = findViewById(android.R.id.content);

        findViewById(R.id.btnSimStart).setOnClickListener(v -> {
            repository.startSimulation();
            Snackbar.make(root, "Simulation started.", Snackbar.LENGTH_SHORT).show();
        });

        btnPauseResume.setOnClickListener(v -> {
            SimulatorState s = repository.getSimulatorState().getValue();
            if (s != null && s.isPaused()) {
                repository.resumeSimulation();
                Snackbar.make(root, "Simulation resumed.", Snackbar.LENGTH_SHORT).show();
            } else {
                repository.pauseSimulation();
                Snackbar.make(root, "Simulation paused.", Snackbar.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnSimStep).setOnClickListener(v -> {
            repository.refreshNow();
            Snackbar.make(root, "Triggered telemetry packet.", Snackbar.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnSimStudioReset).setOnClickListener(v -> {
            repository.resetSimulation();
            Snackbar.make(root, "Simulator state and local history reset.", Snackbar.LENGTH_SHORT).show();
        });

        chipGroupSpeed.setOnCheckedChangeListener((g, id) -> {
            if (updatingChips) {
                return;
            }
            AppSettings s = repository.getSettings().getValue();
            long interval = s != null ? s.getSamplingIntervalMs() : 5000L;
            double speed = 1.0;
            if (id == R.id.chipSpeed05) {
                speed = 0.5;
            } else if (id == R.id.chipSpeed2) {
                speed = 2.0;
            } else if (id == R.id.chipSpeed5) {
                speed = 5.0;
            }
            repository.updateSimulationTiming(interval, speed);
        });

        chipGroupInterval.setOnCheckedChangeListener((g, id) -> {
            if (updatingChips) {
                return;
            }
            AppSettings s = repository.getSettings().getValue();
            double speed = s != null ? s.getSimulationSpeed() : 1.0;
            long interval = 5000L;
            if (id == R.id.chipSimInt2s) {
                interval = 2000L;
            } else if (id == R.id.chipSimInt10s) {
                interval = 10000L;
            } else if (id == R.id.chipSimInt30s) {
                interval = 30000L;
            }
            repository.updateSimulationTiming(interval, speed);
        });

        switchPumpKeepAlive.setOnCheckedChangeListener((b, checked) ->
                repository.setPumpKeepAliveOnBackup(checked));
        switchBackupAvailable.setOnCheckedChangeListener((b, checked) ->
                repository.setBackupAvailableOnOutage(checked));

        findViewById(R.id.btnTriggerTempSpike).setOnClickListener(v -> {
            repository.triggerWaterTempSpike();
            Snackbar.make(root, "Water temperature spike injected.", Snackbar.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnTriggerPhDrop).setOnClickListener(v -> {
            repository.triggerPhOutOfRange();
            Snackbar.make(root, "Low pH anomaly injected.", Snackbar.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnTriggerLowLevel).setOnClickListener(v -> {
            repository.triggerLowWaterLevel();
            Snackbar.make(root, "Low reservoir water level injected.", Snackbar.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnTriggerFlowFault).setOnClickListener(v -> {
            repository.toggleFlowSensorFault();
            Snackbar.make(root, "Flow sensor validity toggled.", Snackbar.LENGTH_SHORT).show();
        });
    }

    private void buildScenarioCards() {
        containerScenarios.removeAllViews();
        int pad = Math.round(14 * getResources().getDisplayMetrics().density);
        int gap = Math.round(10 * getResources().getDisplayMetrics().density);

        for (SimulationScenario scenario : SimulationScenario.values()) {
            LinearLayout card = new LinearLayout(this);
            card.setTag(scenario);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card_surface);
            card.setPadding(pad, pad, pad, pad);
            card.setClickable(true);
            card.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = gap;
            card.setLayoutParams(lp);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(scenario.getTitle());
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_primary));
            tvTitle.setTextSize(14.5f);
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tvTitle.setLayoutParams(titleLp);
            row.addView(tvTitle);

            TextView tvActivePill = new TextView(this);
            tvActivePill.setTag("pill");
            int pillPadH = Math.round(10 * getResources().getDisplayMetrics().density);
            int pillPadV = Math.round(4 * getResources().getDisplayMetrics().density);
            tvActivePill.setPadding(pillPadH, pillPadV, pillPadH, pillPadV);
            tvActivePill.setTextSize(10.5f);
            tvActivePill.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvActivePill);

            card.addView(row);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(scenario.getDescription());
            tvDesc.setTextColor(ContextCompat.getColor(this, R.color.verdant_text_secondary));
            tvDesc.setTextSize(12f);
            LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            descLp.topMargin = Math.round(4 * getResources().getDisplayMetrics().density);
            tvDesc.setLayoutParams(descLp);
            card.addView(tvDesc);

            card.setOnClickListener(v -> {
                repository.selectScenario(scenario);
                Snackbar.make(findViewById(android.R.id.content),
                        "Scenario activated: " + scenario.getTitle(),
                        Snackbar.LENGTH_SHORT).show();
            });

            containerScenarios.addView(card);
        }
    }

    private void renderState(SimulatorState state) {
        if (state == null) {
            return;
        }
        UiStyleUtils.Tone tone = !state.isRunning()
                ? UiStyleUtils.Tone.NEUTRAL
                : (!state.isNetworkConnected()
                ? UiStyleUtils.Tone.CRITICAL
                : (state.isPaused() ? UiStyleUtils.Tone.WARNING : UiStyleUtils.Tone.NORMAL));
        UiStyleUtils.styleStatusPill(tvBadge, state.getStatusLabel().toUpperCase(), tone);

        btnPauseResume.setText(state.isPaused() ? "Resume" : "Pause");
        switchPumpKeepAlive.setChecked(state.isPumpKeepAliveOnBackup());
        switchBackupAvailable.setChecked(state.isBackupAvailableOnOutage());

        tvRuntimeMeta.setText(String.format(Locale.US,
                "Scenario: %s\nBoot Session: %s · Seq #%d\nLast Emission: %s",
                state.getCurrentScenario().getTitle(),
                state.getBootSessionId(),
                state.getSequenceNumber(),
                FormatUtils.formatTimestamp(state.getLastPacketTimestamp())));

        for (int i = 0; i < containerScenarios.getChildCount(); i++) {
            View child = containerScenarios.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof SimulationScenario) {
                SimulationScenario s = (SimulationScenario) tag;
                TextView pill = child.findViewWithTag("pill");
                if (s == state.getCurrentScenario()) {
                    UiStyleUtils.styleStatusPill(pill, "ACTIVE", UiStyleUtils.Tone.INFO);
                } else {
                    UiStyleUtils.styleStatusPill(pill, "SELECT", UiStyleUtils.Tone.NEUTRAL);
                }
            }
        }
    }

    private void renderTimingFromSettings(AppSettings s) {
        if (s == null) {
            return;
        }
        updatingChips = true;
        double speed = s.getSimulationSpeed();
        if (speed <= 0.6) {
            chipGroupSpeed.check(R.id.chipSpeed05);
        } else if (speed >= 4.0) {
            chipGroupSpeed.check(R.id.chipSpeed5);
        } else if (speed >= 1.8) {
            chipGroupSpeed.check(R.id.chipSpeed2);
        } else {
            chipGroupSpeed.check(R.id.chipSpeed1);
        }

        long interval = s.getSamplingIntervalMs();
        if (interval <= 2000L) {
            chipGroupInterval.check(R.id.chipSimInt2s);
        } else if (interval <= 5000L) {
            chipGroupInterval.check(R.id.chipSimInt5s);
        } else if (interval <= 10000L) {
            chipGroupInterval.check(R.id.chipSimInt10s);
        } else {
            chipGroupInterval.check(R.id.chipSimInt30s);
        }
        updatingChips = false;
    }
}
