package com.verdant.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.verdant.app.R;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter rendering historical telemetry snapshots without replacing missing sensors with zero.
 */
public class HistoryReadingAdapter extends RecyclerView.Adapter<HistoryReadingAdapter.ViewHolder> {

    public interface OnReadingClickListener {
        void onReadingClicked(TelemetryPayload payload);
    }

    private final List<TelemetryPayload> readings = new ArrayList<>();
    private final OnReadingClickListener listener;

    public HistoryReadingAdapter(OnReadingClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<TelemetryPayload> newReadings) {
        readings.clear();
        if (newReadings != null) {
            readings.addAll(newReadings);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_reading, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TelemetryPayload p = readings.get(position);
        holder.tvTimestamp.setText(FormatUtils.formatTimestamp(p.getObservationTimestamp()));
        UiStyleUtils.styleStatusPill(
                holder.tvSeq,
                (p.isSimulated() ? "SIM #" : "ESP #") + p.getSequenceNumber(),
                p.isSimulated() ? UiStyleUtils.Tone.INFO : UiStyleUtils.Tone.NORMAL);

        String sensors = String.format(Locale.US,
                "pH: %s | Water: %s | Level: %s | Air: %s | RH: %s",
                FormatUtils.formatParameterValue(ParameterType.PH, p.getPh(), p.isPhValid()),
                FormatUtils.formatParameterValue(ParameterType.WATER_TEMPERATURE, p.getWaterTemperature(), p.isWaterTemperatureValid()),
                FormatUtils.formatParameterValue(ParameterType.WATER_LEVEL, p.getWaterLevel(), p.isWaterLevelValid()),
                FormatUtils.formatParameterValue(ParameterType.AIR_TEMPERATURE, p.getAirTemperature(), p.isAirTemperatureValid()),
                FormatUtils.formatParameterValue(ParameterType.HUMIDITY, p.getHumidity(), p.isHumidityValid()));
        holder.tvSensors.setText(sensors);

        String states = String.format(Locale.US,
                "Power: %s | Pump: %s | Flow: %s (%s) | Backup: %s",
                p.getElectricalSupply().getLabel(),
                p.getPumpStatus().getLabel(),
                FormatUtils.formatFlow(p.getFlowRateLpm(), p.isFlowValid()),
                p.getCirculationStatus().getLabel(),
                p.getBackupStatus().getLabel());
        holder.tvStates.setText(states);

        holder.itemView.setOnClickListener(v -> listener.onReadingClicked(p));
    }

    @Override
    public int getItemCount() {
        return readings.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTimestamp;
        final TextView tvSeq;
        final TextView tvSensors;
        final TextView tvStates;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTimestamp = itemView.findViewById(R.id.tvReadingTimestamp);
            tvSeq = itemView.findViewById(R.id.tvReadingSeq);
            tvSensors = itemView.findViewById(R.id.tvReadingSensors);
            tvStates = itemView.findViewById(R.id.tvReadingStates);
        }
    }
}
