package com.verdant.app.fragments;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.verdant.app.R;
import com.verdant.app.activities.EventDetailsActivity;
import com.verdant.app.adapters.HistoryEventAdapter;
import com.verdant.app.adapters.HistoryReadingAdapter;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.EventCategory;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.viewmodels.HistoryViewModel;
import com.verdant.app.views.SensorTrendChartView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Monitoring History screen featuring a native sensor trend chart, System Events view,
 * Sensor Readings view, and multi-criteria filtering by date, category, severity, and status.
 */
public class HistoryFragment extends Fragment {

    private HistoryViewModel viewModel;
    private SensorTrendChartView trendChart;
    private TextView tvChartPointsCount;
    private TextView tvHistoryResultCount;
    private View emptyView;
    private View layoutEventFilterSpinners;

    private MaterialButton btnModeEvents;
    private MaterialButton btnModeReadings;
    private MaterialButton btnPickCustomDate;

    private Spinner spinnerDateFilter;
    private Spinner spinnerCategoryFilter;
    private Spinner spinnerSeverityFilter;
    private Spinner spinnerStatusFilter;
    private ChipGroup chipGroupChartMetric;

    private RecyclerView rvHistory;
    private HistoryEventAdapter eventAdapter;
    private HistoryReadingAdapter readingAdapter;

    private boolean showEventsMode = true;
    private long customDayStartMs = 0L;
    private long customDayEndMs = 0L;

    private List<TelemetryPayload> cachedReadings = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);

        bindViews(view);
        setupSpinners();
        setupActions();

        viewModel.getEvents().observe(getViewLifecycleOwner(), events -> refreshList());
        viewModel.getTelemetryHistory().observe(getViewLifecycleOwner(), readings -> {
            cachedReadings = readings != null ? readings : new ArrayList<>();
            updateChart();
            refreshList();
        });
    }

    private void bindViews(View v) {
        trendChart = v.findViewById(R.id.sensorTrendChart);
        tvChartPointsCount = v.findViewById(R.id.tvChartPointsCount);
        tvHistoryResultCount = v.findViewById(R.id.tvHistoryResultCount);
        emptyView = v.findViewById(R.id.emptyHistoryView);
        layoutEventFilterSpinners = v.findViewById(R.id.layoutEventFilterSpinners);

        btnModeEvents = v.findViewById(R.id.btnModeEvents);
        btnModeReadings = v.findViewById(R.id.btnModeReadings);
        btnPickCustomDate = v.findViewById(R.id.btnPickCustomDate);

        spinnerDateFilter = v.findViewById(R.id.spinnerDateFilter);
        spinnerCategoryFilter = v.findViewById(R.id.spinnerCategoryFilter);
        spinnerSeverityFilter = v.findViewById(R.id.spinnerSeverityFilter);
        spinnerStatusFilter = v.findViewById(R.id.spinnerStatusFilter);
        chipGroupChartMetric = v.findViewById(R.id.chipGroupChartMetric);

        rvHistory = v.findViewById(R.id.rvHistory);
        rvHistory.setLayoutManager(new LinearLayoutManager(requireContext()));

        eventAdapter = new HistoryEventAdapter(event -> {
            Intent intent = new Intent(requireContext(), EventDetailsActivity.class);
            intent.putExtra(EventDetailsActivity.EXTRA_EVENT_ID, event.getEventId());
            startActivity(intent);
        });

        readingAdapter = new HistoryReadingAdapter(this::showReadingDetailsDialog);
        rvHistory.setAdapter(eventAdapter);
    }

    private void setupSpinners() {
        ArrayAdapter<String> dateAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"All Dates", "Today", "Last 24 Hours", "Last 7 Days", "Custom Day"});
        spinnerDateFilter.setAdapter(dateAdapter);

        List<String> categories = new ArrayList<>();
        categories.add("All Categories");
        for (EventCategory c : EventCategory.values()) {
            categories.add(c.getLabel());
        }
        spinnerCategoryFilter.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, categories));

        List<String> severities = new ArrayList<>();
        severities.add("All Severities");
        for (AlertSeverity s : AlertSeverity.values()) {
            severities.add(s.getLabel());
        }
        spinnerSeverityFilter.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, severities));

        spinnerStatusFilter.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"All Statuses", "Active", "Resolved"}));

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (parent == spinnerDateFilter && pos != 4) {
                    btnPickCustomDate.setText("Pick Date");
                }
                refreshList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        spinnerDateFilter.setOnItemSelectedListener(listener);
        spinnerCategoryFilter.setOnItemSelectedListener(listener);
        spinnerSeverityFilter.setOnItemSelectedListener(listener);
        spinnerStatusFilter.setOnItemSelectedListener(listener);
    }

    private void setupActions() {
        btnModeEvents.setOnClickListener(v -> {
            showEventsMode = true;
            updateModeButtons();
            refreshList();
        });

        btnModeReadings.setOnClickListener(v -> {
            showEventsMode = false;
            updateModeButtons();
            refreshList();
        });

        chipGroupChartMetric.setOnCheckedChangeListener((group, checkedId) -> updateChart());

        btnPickCustomDate.setOnClickListener(v -> openDatePicker());
        updateModeButtons();
    }

    private void updateModeButtons() {
        if (getContext() == null) {
            return;
        }
        int blue = ContextCompat.getColor(requireContext(), R.color.verdant_blue);
        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int surface = ContextCompat.getColor(requireContext(), R.color.verdant_surface);

        if (showEventsMode) {
            btnModeEvents.setBackgroundColor(blue);
            btnModeEvents.setTextColor(white);
            btnModeReadings.setBackgroundColor(surface);
            btnModeReadings.setTextColor(blue);
            layoutEventFilterSpinners.setVisibility(View.VISIBLE);
            rvHistory.setAdapter(eventAdapter);
        } else {
            btnModeReadings.setBackgroundColor(blue);
            btnModeReadings.setTextColor(white);
            btnModeEvents.setBackgroundColor(surface);
            btnModeEvents.setTextColor(blue);
            layoutEventFilterSpinners.setVisibility(View.GONE);
            rvHistory.setAdapter(readingAdapter);
        }
    }

    private void openDatePicker() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (picker, year, month, dayOfMonth) -> {
                    Calendar start = Calendar.getInstance();
                    start.set(year, month, dayOfMonth, 0, 0, 0);
                    start.set(Calendar.MILLISECOND, 0);
                    customDayStartMs = start.getTimeInMillis();

                    Calendar end = (Calendar) start.clone();
                    end.set(Calendar.HOUR_OF_DAY, 23);
                    end.set(Calendar.MINUTE, 59);
                    end.set(Calendar.SECOND, 59);
                    end.set(Calendar.MILLISECOND, 999);
                    customDayEndMs = end.getTimeInMillis();

                    btnPickCustomDate.setText(FormatUtils.formatDateOnly(customDayStartMs));
                    spinnerDateFilter.setSelection(4);
                    refreshList();
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private long[] resolveDateBounds() {
        int pos = spinnerDateFilter.getSelectedItemPosition();
        long now = System.currentTimeMillis();
        if (pos == 1) { // Today
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return new long[]{cal.getTimeInMillis(), now};
        } else if (pos == 2) { // Last 24h
            return new long[]{now - 24L * 3600L * 1000L, now};
        } else if (pos == 3) { // Last 7d
            return new long[]{now - 7L * 24L * 3600L * 1000L, now};
        } else if (pos == 4 && customDayStartMs > 0L) {
            return new long[]{customDayStartMs, customDayEndMs};
        }
        return new long[]{0L, 0L};
    }

    private void refreshList() {
        if (!isAdded()) {
            return;
        }
        long[] bounds = resolveDateBounds();
        if (showEventsMode) {
            EventCategory cat = null;
            int catPos = spinnerCategoryFilter.getSelectedItemPosition();
            if (catPos > 0 && catPos - 1 < EventCategory.values().length) {
                cat = EventCategory.values()[catPos - 1];
            }

            AlertSeverity sev = null;
            int sevPos = spinnerSeverityFilter.getSelectedItemPosition();
            if (sevPos > 0 && sevPos - 1 < AlertSeverity.values().length) {
                sev = AlertSeverity.values()[sevPos - 1];
            }

            EventStatus st = null;
            int stPos = spinnerStatusFilter.getSelectedItemPosition();
            if (stPos == 1) {
                st = EventStatus.ACTIVE;
            } else if (stPos == 2) {
                st = EventStatus.RESOLVED;
            }

            List<SystemEvent> filtered = viewModel.queryEvents(cat, sev, st, bounds[0], bounds[1]);
            eventAdapter.submitList(filtered);
            tvHistoryResultCount.setText(filtered.size() + " SYSTEM EVENTS");
            emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        } else {
            List<TelemetryPayload> filtered = viewModel.queryHistory(150, bounds[0], bounds[1]);
            readingAdapter.submitList(filtered);
            tvHistoryResultCount.setText(filtered.size() + " SENSOR READINGS");
            emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void updateChart() {
        if (!isAdded()) {
            return;
        }
        int checked = chipGroupChartMetric.getCheckedChipId();
        List<TelemetryPayload> ordered = new ArrayList<>(cachedReadings);
        int maxPoints = Math.min(30, ordered.size());
        List<TelemetryPayload> recent = new ArrayList<>(ordered.subList(0, maxPoints));
        Collections.reverse(recent);

        List<SensorTrendChartView.DataPoint> pts = new ArrayList<>();
        String unit;
        for (TelemetryPayload p : recent) {
            Double val;
            if (checked == R.id.chipMetricPh) {
                val = p.isPhValid() ? p.getPh() : null;
            } else if (checked == R.id.chipMetricWaterLevel) {
                val = p.isWaterLevelValid() ? p.getWaterLevel() : null;
            } else if (checked == R.id.chipMetricAirTemp) {
                val = p.isAirTemperatureValid() ? p.getAirTemperature() : null;
            } else if (checked == R.id.chipMetricHumidity) {
                val = p.isHumidityValid() ? p.getHumidity() : null;
            } else if (checked == R.id.chipMetricFlow) {
                val = p.isFlowReadingValid() ? p.getFlowRateLpm() : null;
            } else {
                val = p.isWaterTemperatureValid() ? p.getWaterTemperature() : null;
            }
            pts.add(new SensorTrendChartView.DataPoint(p.getObservationTimestamp(), val));
        }

        if (checked == R.id.chipMetricPh) {
            unit = "pH";
        } else if (checked == R.id.chipMetricWaterLevel || checked == R.id.chipMetricHumidity) {
            unit = "%";
        } else if (checked == R.id.chipMetricFlow) {
            unit = "L/min";
        } else {
            unit = "°C";
        }

        tvChartPointsCount.setText(pts.size() + " pts");
        trendChart.setData(pts, unit);
    }

    private void showReadingDetailsDialog(TelemetryPayload p) {
        String msg = String.format(Locale.US,
                "Record ID: %s\nDevice: %s\nBoot Session: %s\nSequence: #%d\nSource: %s\n\n"
                        + "Observation Time: %s\nReceipt Time: %s\n\n"
                        + "pH Level: %s (valid=%s)\n"
                        + "Water Temp: %s (valid=%s)\n"
                        + "Water Level: %s (valid=%s)\n"
                        + "Air Temp: %s (valid=%s)\n"
                        + "Humidity: %s (valid=%s)\n"
                        + "Flow Rate: %s (valid=%s)\n\n"
                        + "Electrical Supply: %s\n"
                        + "NFT Pump: %s\n"
                        + "Circulation: %s\n"
                        + "Backup Feedback: %s\n"
                        + "Connection: %s",
                p.getRecordId(),
                p.getDeviceId(),
                p.getBootSessionId(),
                p.getSequenceNumber(),
                p.isSimulated() ? "IoT Simulator" : "Firebase / ESP32",
                FormatUtils.formatTimestamp(p.getObservationTimestamp()),
                FormatUtils.formatTimestamp(p.getReceiptTimestamp()),
                FormatUtils.formatParameterValue(ParameterType.PH, p.getPh(), p.isPhValid()),
                p.isPhValid(),
                FormatUtils.formatParameterValue(ParameterType.WATER_TEMPERATURE, p.getWaterTemperature(), p.isWaterTemperatureValid()),
                p.isWaterTemperatureValid(),
                FormatUtils.formatParameterValue(ParameterType.WATER_LEVEL, p.getWaterLevel(), p.isWaterLevelValid()),
                p.isWaterLevelValid(),
                FormatUtils.formatParameterValue(ParameterType.AIR_TEMPERATURE, p.getAirTemperature(), p.isAirTemperatureValid()),
                p.isAirTemperatureValid(),
                FormatUtils.formatParameterValue(ParameterType.HUMIDITY, p.getHumidity(), p.isHumidityValid()),
                p.isHumidityValid(),
                FormatUtils.formatFlow(p.getFlowRateLpm(), p.isFlowValid()),
                p.isFlowValid(),
                p.getElectricalSupply().getLabel(),
                p.getPumpStatus().getLabel(),
                p.getCirculationStatus().getLabel(),
                p.getBackupStatus().getLabel(),
                p.getConnectionStatus().getLabel()
        );

        new AlertDialog.Builder(requireContext())
                .setTitle("Telemetry Snapshot Details")
                .setMessage(msg)
                .setPositiveButton("Close", null)
                .show();
    }
}
