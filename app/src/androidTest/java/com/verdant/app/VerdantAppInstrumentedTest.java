package com.verdant.app;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.verdant.app.database.SettingsStore;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.ParameterType;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class VerdantAppInstrumentedTest {

    @Test
    public void appContextAndSettingsPersistence_work() {
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("com.verdant.app", appContext.getPackageName());

        SettingsStore store = new SettingsStore(appContext);
        AppSettings settings = AppSettings.createDefaults();
        settings.getThreshold(ParameterType.PH).setMinValue(5.7);
        store.save(settings);

        AppSettings reloaded = store.load();
        assertEquals(5.7, reloaded.getThreshold(ParameterType.PH).getMinValue(), 0.001);
    }
}
