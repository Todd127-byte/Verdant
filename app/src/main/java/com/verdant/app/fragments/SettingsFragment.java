package com.verdant.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.verdant.app.BuildConfig;
import com.verdant.app.R;
import com.verdant.app.activities.InformationActivity;
import com.verdant.app.activities.SimulationControlsActivity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.ThresholdConfig;
import com.verdant.app.utils.UiStyleUtils;
import com.verdant.app.viewmodels.SettingsViewModel;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Settings screen reproducing the desktop Monitoring Thresholds editor alongside
 * notification preferences, sampling/stale intervals, data source selection, and About info.
 */
public class SettingsFragment extends Fragment {

    private SettingsViewModel viewModel;

    private TextView tvActiveParametersPill;
    private final Map<ParameterType, ThresholdRowHolder> thresholdRows = new EnumMap<>(ParameterType.class);
    private EditText etMinNormalFlow;

    private SwitchMaterial switchNotificationsEnabled;
    private SwitchMaterial switchSystemNotifications;
    private SwitchMaterial switchCriticalOnly;
    private TextView tvNotificationPermissionStatus;

    private RadioGroup rgDataSourceMode;
    private RadioButton rbModeSimulation;
    private RadioButton rbModeFirebase;
    private TextView tvFirebaseStatusNote;

    private ChipGroup chipGroupSampling;
    private ChipGroup chipGroupStale;

    private TextView tvSimStateSummary;
    private TextView tvAboutInfo;

    private AppSettings loadedSettings;
    private boolean initializedForm = false;

    private static class ThresholdRowHolder {
        final EditText etMin;
        final EditText etMax;
        final SwitchMaterial swEnabled;

        ThresholdRowHolder(View root, ParameterType type) {
            TextView tvName = root.findViewById(R.id.tvEditParamName);
            TextView tvDesc = root.findViewById(R.id.tvEditParamDesc);
            tvName.setText(type.getDisplayName() + " (" + type.getUnit() + ")");
            tvDesc.setText(type.getDescription());
            this.etMin = root.findViewById(R.id.etMinThreshold);
            this.etMax = root.findViewById(R.id.etMaxThreshold);
            this.swEnabled = root.findViewById(R.id.switchParamEnabled);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);

        bindViews(view);
        setupListeners(view);

        viewModel.getSettings().observe(getViewLifecycleOwner(), settings -> {
            if (settings != null) {
                loadedSettings = settings.copy();
                if (!initializedForm) {
                    populateForm(loadedSettings);
                    initializedForm = true;
                }
                updateActiveParameterPill();
            }
        });

        viewModel.getSimulatorState().observe(getViewLifecycleOwner(), sim -> {
            if (sim != null) {
                tvSimStateSummary.setText("Simulator " + sim.getStatusLabel()
                        + " · Scenario: " + sim.getCurrentScenario().getTitle()
                        + " · Seq #" + sim.getSequenceNumber());
            }
        });
    }

    private void bindViews(View v) {
        tvActiveParametersPill = v.findViewById(R.id.tvActiveParametersPill);

        thresholdRows.put(ParameterType.PH,
                new ThresholdRowHolder(v.findViewById(R.id.rowPhThreshold), ParameterType.PH));
        thresholdRows.put(ParameterType.WATER_TEMPERATURE,
                new ThresholdRowHolder(v.findViewById(R.id.rowWaterTempThreshold), ParameterType.WATER_TEMPERATURE));
        thresholdRows.put(ParameterType.WATER_LEVEL,
                new ThresholdRowHolder(v.findViewById(R.id.rowWaterLevelThreshold), ParameterType.WATER_LEVEL));
        thresholdRows.put(ParameterType.AIR_TEMPERATURE,
                new ThresholdRowHolder(v.findViewById(R.id.rowAirTempThreshold), ParameterType.AIR_TEMPERATURE));
        thresholdRows.put(ParameterType.HUMIDITY,
                new ThresholdRowHolder(v.findViewById(R.id.rowHumidityThreshold), ParameterType.HUMIDITY));

        etMinNormalFlow = v.findViewById(R.id.etMinNormalFlow);

        switchNotificationsEnabled = v.findViewById(R.id.switchNotificationsEnabled);
        switchSystemNotifications = v.findViewById(R.id.switchSystemNotifications);
        switchCriticalOnly = v.findViewById(R.id.switchCriticalOnly);
        tvNotificationPermissionStatus = v.findViewById(R.id.tvNotificationPermissionStatus);

        rgDataSourceMode = v.findViewById(R.id.rgDataSourceMode);
        rbModeSimulation = v.findViewById(R.id.rbModeSimulation);
        rbModeFirebase = v.findViewById(R.id.rbModeFirebase);
        tvFirebaseStatusNote = v.findViewById(R.id.tvFirebaseStatusNote);

        chipGroupSampling = v.findViewById(R.id.chipGroupSampling);
        chipGroupStale = v.findViewById(R.id.chipGroupStale);

        tvSimStateSummary = v.findViewById(R.id.tvSimStateSummary);
        tvAboutInfo = v.findViewById(R.id.tvAboutInfo);
    }

    private void setupListeners(View v) {
        for (ThresholdRowHolder holder : thresholdRows.values()) {
            holder.swEnabled.setOnCheckedChangeListener((btn, checked) -> updateActiveParameterPill());
        }

        v.findViewById(R.id.btnSaveConfiguration).setOnClickListener(btn -> saveConfiguration(v));

        v.findViewById(R.id.btnResetDefaultThresholds).setOnClickListener(btn -> {
            AppSettings defaults = AppSettings.createDefaults();
            for (ParameterType type : ParameterType.values()) {
                ThresholdRowHolder h = thresholdRows.get(type);
                ThresholdConfig cfg = defaults.getThreshold(type);
                if (h != null && cfg != null) {
                    h.etMin.setText(formatInputNumber(type, cfg.getMinValue()));
                    h.etMax.setText(formatInputNumber(type, cfg.getMaxValue()));
                    h.swEnabled.setChecked(cfg.isEnabled());
                    h.etMin.setError(null);
                    h.etMax.setError(null);
                }
            }
            etMinNormalFlow.setText(String.format(Locale.US, "%.1f", defaults.getNormalMinFlowRateLpm()));
            updateActiveParameterPill();
            Snackbar.make(v, "Default thresholds loaded. Tap Save configuration to apply.",
                    Snackbar.LENGTH_SHORT).show();
        });

        v.findViewById(R.id.btnSimOpenStudio).setOnClickListener(btn ->
                startActivity(new Intent(requireContext(), SimulationControlsActivity.class)));

        v.findViewById(R.id.btnSimReset).setOnClickListener(btn -> {
            viewModel.resetSimulation();
            Snackbar.make(v, "Simulation reset to initial baseline.", Snackbar.LENGTH_SHORT).show();
        });

        v.findViewById(R.id.btnOpenInformationScreen).setOnClickListener(btn ->
                startActivity(new Intent(requireContext(), InformationActivity.class)));
    }

    private void populateForm(AppSettings s) {
        for (ParameterType type : ParameterType.values()) {
            ThresholdRowHolder h = thresholdRows.get(type);
            ThresholdConfig cfg = s.getThreshold(type);
            if (h != null && cfg != null) {
                h.etMin.setText(formatInputNumber(type, cfg.getMinValue()));
                h.etMax.setText(formatInputNumber(type, cfg.getMaxValue()));
                h.swEnabled.setChecked(cfg.isEnabled());
            }
        }
        etMinNormalFlow.setText(String.format(Locale.US, "%.2f", s.getNormalMinFlowRateLpm()));

        switchNotificationsEnabled.setChecked(s.isNotificationsEnabled());
        switchSystemNotifications.setChecked(s.isSystemNotificationsEnabled());
        switchCriticalOnly.setChecked(s.isCriticalOnlyNotifications());

        boolean permGranted = viewModel.hasNotificationPermission();
        tvNotificationPermissionStatus.setText(permGranted
                ? "Android Notification Permission: Granted"
                : "Android Notification Permission: Disabled in OS settings");

        if (s.getDataSourceMode() == DataSourceMode.FIREBASE) {
            rbModeFirebase.setChecked(true);
        } else {
            rbModeSimulation.setChecked(true);
        }

        boolean fbReady = viewModel.isFirebaseConfigured();
        tvFirebaseStatusNote.setText(fbReady
                ? "Firebase app configuration detected. Simulation mode publishes tagged simulator telemetry; Firebase mode listens for ESP32 telemetry. Authentication, rules, and connectivity are still unverified."
                : "Firebase app configuration (app/google-services.json) not found. Simulation remains local until Firebase is configured.");

        long interval = s.getSamplingIntervalMs();
        if (interval <= 2000L) {
            chipGroupSampling.check(R.id.chipSample2s);
        } else if (interval <= 5000L) {
            chipGroupSampling.check(R.id.chipSample5s);
        } else if (interval <= 10000L) {
            chipGroupSampling.check(R.id.chipSample10s);
        } else {
            chipGroupSampling.check(R.id.chipSample30s);
        }

        long stale = s.getStaleThresholdMs();
        if (stale <= 15000L) {
            chipGroupStale.check(R.id.chipStale15s);
        } else if (stale <= 25000L) {
            chipGroupStale.check(R.id.chipStale20s);
        } else {
            chipGroupStale.check(R.id.chipStale60s);
        }

        tvAboutInfo.setText(String.format(Locale.US,
                "Verdant v%s\nDevice ID: %s\nFacility: %s (%s)\nConfig Schema: v%s\nMode: Native Android Java · Simulated ESP32 Telemetry Phase",
                BuildConfig.VERSION_NAME,
                s.getDeviceId(),
                s.getFacilityName(),
                s.getFarmName(),
                s.getConfigurationVersion()));
    }

    private void updateActiveParameterPill() {
        int activeCount = 0;
        for (ThresholdRowHolder h : thresholdRows.values()) {
            if (h.swEnabled.isChecked()) {
                activeCount++;
            }
        }
        UiStyleUtils.styleStatusPill(
                tvActiveParametersPill,
                activeCount + " ACTIVE PARAMETERS",
                activeCount > 0 ? UiStyleUtils.Tone.NORMAL : UiStyleUtils.Tone.NEUTRAL);
    }

    private void saveConfiguration(View root) {
        AppSettings updated = loadedSettings != null ? loadedSettings.copy() : AppSettings.createDefaults();
        Map<ParameterType, ThresholdConfig> newThresholds = new EnumMap<>(ParameterType.class);

        for (ParameterType type : ParameterType.values()) {
            ThresholdRowHolder h = thresholdRows.get(type);
            if (h == null) {
                continue;
            }
            h.etMin.setError(null);
            h.etMax.setError(null);

            String minStr = h.etMin.getText().toString().trim();
            String maxStr = h.etMax.getText().toString().trim();

            double minVal;
            double maxVal;
            try {
                minVal = Double.parseDouble(minStr);
            } catch (NumberFormatException e) {
                h.etMin.setError("Invalid number");
                showError(root, type.getDisplayName() + ": enter a valid minimum value.");
                return;
            }
            try {
                maxVal = Double.parseDouble(maxStr);
            } catch (NumberFormatException e) {
                h.etMax.setError("Invalid number");
                showError(root, type.getDisplayName() + ": enter a valid maximum value.");
                return;
            }

            ThresholdConfig cfg = new ThresholdConfig(type, minVal, maxVal, h.swEnabled.isChecked());
            String validationError = cfg.validate();
            if (validationError != null) {
                h.etMin.setError(validationError);
                showError(root, validationError);
                return;
            }
            newThresholds.put(type, cfg);
        }

        double minFlow;
        try {
            minFlow = Double.parseDouble(etMinNormalFlow.getText().toString().trim());
            if (minFlow <= 0.05 || minFlow > 20.0) {
                etMinNormalFlow.setError("Must be between 0.1 and 20.0 L/min");
                showError(root, "Minimum normal flow rate must be between 0.1 and 20.0 L/min.");
                return;
            }
        } catch (NumberFormatException e) {
            etMinNormalFlow.setError("Invalid number");
            showError(root, "Enter a valid minimum normal flow rate.");
            return;
        }

        updated.setThresholds(newThresholds);
        updated.setNormalMinFlowRateLpm(minFlow);
        updated.setNotificationsEnabled(switchNotificationsEnabled.isChecked());
        updated.setSystemNotificationsEnabled(switchSystemNotifications.isChecked());
        updated.setCriticalOnlyNotifications(switchCriticalOnly.isChecked());

        DataSourceMode selectedMode = (rgDataSourceMode.getCheckedRadioButtonId() == R.id.rbModeFirebase)
                ? DataSourceMode.FIREBASE : DataSourceMode.SIMULATION;
        updated.setDataSourceMode(selectedMode);

        int sampleId = chipGroupSampling.getCheckedChipId();
        if (sampleId == R.id.chipSample2s) {
            updated.setSamplingIntervalMs(2000L);
        } else if (sampleId == R.id.chipSample10s) {
            updated.setSamplingIntervalMs(10000L);
        } else if (sampleId == R.id.chipSample30s) {
            updated.setSamplingIntervalMs(30000L);
        } else {
            updated.setSamplingIntervalMs(5000L);
        }

        int staleId = chipGroupStale.getCheckedChipId();
        if (staleId == R.id.chipStale15s) {
            updated.setStaleThresholdMs(15000L);
        } else if (staleId == R.id.chipStale60s) {
            updated.setStaleThresholdMs(60000L);
        } else {
            updated.setStaleThresholdMs(20000L);
        }

        viewModel.saveSettings(updated);
        loadedSettings = updated.copy();

        if (selectedMode == DataSourceMode.FIREBASE && !viewModel.isFirebaseConfigured()) {
            Snackbar.make(root,
                    "Settings saved. Firebase credentials missing — safely running in Simulation mode.",
                    Snackbar.LENGTH_LONG).show();
        } else if (selectedMode == DataSourceMode.FIREBASE) {
            Snackbar.make(root,
                    "Firebase mode selected. Connection and access are checked at runtime; local simulation is used if unavailable.",
                    Snackbar.LENGTH_LONG).show();
        } else if (viewModel.isFirebaseConfigured()) {
            Snackbar.make(root,
                    "Simulation mode active. Tagged simulator telemetry will also publish to Firebase when access is allowed.",
                    Snackbar.LENGTH_LONG).show();
        } else {
            Snackbar.make(root, "Configuration saved. Simulation mode is active locally.",
                    Snackbar.LENGTH_SHORT).show();
        }
    }

    private void showError(View root, String message) {
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
    }

    private String formatInputNumber(ParameterType type, double value) {
        if (type == ParameterType.WATER_LEVEL || type == ParameterType.HUMIDITY) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.1f", value);
    }
}
