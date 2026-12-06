package com.verdant.app.models;

/**
 * Built-in simulation scenarios matching real NFT monitoring and failure conditions.
 */
public enum SimulationScenario {
    NORMAL_OPERATION(
            "Normal Operation",
            "Utility power available, NFT pump running, normal flow confirmed, backup inactive, and all crop parameters within limits."
    ),
    POWER_INTERRUPTION(
            "Power Interruption",
            "Utility supply drops out, pump stops or loses feedback, backup stays unavailable/inactive, and flow decays independently."
    ),
    BACKUP_ACTIVATION(
            "Backup Activation",
            "Utility supply interrupted while temporary backup feedback reports active. Flow remains independently measured."
    ),
    PUMP_FAILURE(
            "Pump Failure",
            "Utility supply remains available, but NFT pump reports stopped and nutrient circulation drops or stops."
    ),
    REDUCED_CIRCULATION(
            "Reduced Circulation",
            "NFT pump still reports running, yet independent flow rate drops below the configured normal flow threshold."
    ),
    NO_CIRCULATION(
            "No Circulation",
            "Valid flow sensor confirms zero flow (0.0 L/min) regardless of reported pump state, triggering a critical alert."
    ),
    SENSOR_FAILURE(
            "Sensor Failure",
            "Selected nutrient/flow sensor readings become unavailable (null with valid=false) without substituting zero."
    ),
    NETWORK_DISCONNECTION(
            "Network Disconnection",
            "Device loses connectivity and stops telemetry updates; dashboard retains last known values until stale threshold expires."
    ),
    RECOVERY(
            "Recovery",
            "Restores utility supply, device connectivity, valid sensors, and normal flow evidence to resolve active operational events."
    );

    private final String title;
    private final String description;

    SimulationScenario(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }
}
