package com.verdant.app;

import com.verdant.app.models.ParameterType;
import com.verdant.app.models.ThresholdConfig;

import org.junit.Test;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * Validates threshold min/max and physical range constraints.
 */
public class ThresholdConfigTest {

    @Test
    public void validThresholdConfig_passesValidation() {
        ThresholdConfig cfg = new ThresholdConfig(ParameterType.PH, 5.5, 6.5, true);
        assertNull(cfg.validate());
    }

    @Test
    public void minGreaterOrEqualMax_failsValidation() {
        ThresholdConfig equal = new ThresholdConfig(ParameterType.PH, 6.0, 6.0, true);
        assertNotNull(equal.validate());

        ThresholdConfig inverted = new ThresholdConfig(ParameterType.WATER_TEMPERATURE, 26.0, 20.0, true);
        assertNotNull(inverted.validate());
    }

    @Test
    public void outOfPhysicalBounds_failsValidation() {
        ThresholdConfig badPh = new ThresholdConfig(ParameterType.PH, -1.0, 15.0, true);
        assertNotNull(badPh.validate());

        ThresholdConfig badHumidity = new ThresholdConfig(ParameterType.HUMIDITY, 10.0, 105.0, true);
        assertNotNull(badHumidity.validate());
    }
}
