package com.verdant.app.activities;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.verdant.app.R;
import com.verdant.app.fragments.DashboardFragment;
import com.verdant.app.fragments.HistoryFragment;
import com.verdant.app.fragments.NotificationsFragment;
import com.verdant.app.fragments.SettingsFragment;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.DashboardSnapshot;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.notifications.VerdantNotificationManager;
import com.verdant.app.repositories.MonitoringRepository;
import com.verdant.app.utils.FormatUtils;
import com.verdant.app.utils.UiStyleUtils;

/**
 * Primary mobile host activity implementing the 4-tab bottom navigation structure
 * while preserving Verdant's dark navy-blue brand bar and status context header.
 */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_TAB = "extra_open_tab";
    public static final String TAB_DASHBOARD = "dashboard";
    public static final String TAB_NOTIFICATIONS = "notifications";
    public static final String TAB_HISTORY = "history";
    public static final String TAB_SETTINGS = "settings";

    private static final int REQ_NOTIFICATION_PERMISSION = 1001;

    private BottomNavigationView bottomNav;
    private TextView tvScreenTitle;
    private TextView tvHeaderBreadcrumb;
    private TextView tvHeaderLivePill;
    private TextView tvHeaderLastUpdated;
    private TextView tvTopFacilityBadge;
    private TextView tvBrandFacilitySub;

    private int currentTabId = R.id.nav_dashboard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindHeaderViews();
        setupNavigation(savedInstanceState);
        observeHeaderState();
        requestNotificationPermissionIfNeeded();
        handleTabIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleTabIntent(intent);
    }

    private void bindHeaderViews() {
        tvScreenTitle = findViewById(R.id.tvScreenTitle);
        tvHeaderBreadcrumb = findViewById(R.id.tvHeaderBreadcrumb);
        tvHeaderLivePill = findViewById(R.id.tvHeaderLivePill);
        tvHeaderLastUpdated = findViewById(R.id.tvHeaderLastUpdated);
        tvTopFacilityBadge = findViewById(R.id.tvTopFacilityBadge);
        tvBrandFacilitySub = findViewById(R.id.tvBrandFacilitySub);
        bottomNav = findViewById(R.id.bottomNavigation);

        View btnSimulator = findViewById(R.id.btnOpenSimulator);
        btnSimulator.setOnClickListener(v ->
                startActivity(new Intent(this, SimulationControlsActivity.class)));

        View btnInfo = findViewById(R.id.btnOpenInfo);
        btnInfo.setOnClickListener(v ->
                startActivity(new Intent(this, InformationActivity.class)));
    }

    private void setupNavigation(Bundle savedInstanceState) {
        bottomNav.setOnItemSelectedListener(item -> {
            selectTab(item.getItemId());
            return true;
        });

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt("current_tab", R.id.nav_dashboard);
        }
        bottomNav.setSelectedItemId(currentTabId);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("current_tab", currentTabId);
    }

    public void navigateToTab(int navItemId) {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(navItemId);
        }
    }

    private void handleTabIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String tab = intent.getStringExtra(EXTRA_OPEN_TAB);
        if (TAB_NOTIFICATIONS.equals(tab)) {
            navigateToTab(R.id.nav_notifications);
        } else if (TAB_HISTORY.equals(tab)) {
            navigateToTab(R.id.nav_history);
        } else if (TAB_SETTINGS.equals(tab)) {
            navigateToTab(R.id.nav_settings);
        } else if (TAB_DASHBOARD.equals(tab)) {
            navigateToTab(R.id.nav_dashboard);
        }
    }

    private void selectTab(int itemId) {
        currentTabId = itemId;
        Fragment target;
        String title;
        if (itemId == R.id.nav_notifications) {
            target = new NotificationsFragment();
            title = getString(R.string.title_notifications);
        } else if (itemId == R.id.nav_history) {
            target = new HistoryFragment();
            title = getString(R.string.title_history);
        } else if (itemId == R.id.nav_settings) {
            target = new SettingsFragment();
            title = getString(R.string.title_settings);
        } else {
            target = new DashboardFragment();
            title = getString(R.string.title_live_dashboard);
        }

        tvScreenTitle.setText(title);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, target)
                .commit();
    }

    private void observeHeaderState() {
        MonitoringRepository repo = MonitoringRepository.getInstance(this);
        repo.getDashboardSnapshot().observe(this, this::renderHeaderSnapshot);
    }

    private void renderHeaderSnapshot(DashboardSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        AppSettings settings = snapshot.getSettings();
        if (settings != null) {
            tvTopFacilityBadge.setText(settings.getFacilityName());
            tvBrandFacilitySub.setText("HYDROPONICS · " + settings.getFarmName().toUpperCase());
            tvHeaderBreadcrumb.setText("VERDANT NFT MONITOR / " + settings.getFacilityName().toUpperCase());
        }

        TelemetryPayload telemetry = snapshot.getLatestTelemetry();
        long now = snapshot.getEvaluatedAtTimestamp() > 0
                ? snapshot.getEvaluatedAtTimestamp() : System.currentTimeMillis();

        if (telemetry != null) {
            tvHeaderLastUpdated.setText("Updated "
                    + FormatUtils.formatRelativeTime(telemetry.getObservationTimestamp(), now));
        } else {
            tvHeaderLastUpdated.setText("Waiting for data");
        }

        DeviceConnectionStatus conn = snapshot.getEffectiveConnectionStatus();
        boolean isSim = telemetry == null || telemetry.isSimulated()
                || (settings != null && settings.getDataSourceMode() == DataSourceMode.SIMULATION);

        if (conn == DeviceConnectionStatus.STALE) {
            UiStyleUtils.styleStatusPill(tvHeaderLivePill, "● STALE DATA", UiStyleUtils.Tone.WARNING);
        } else if (conn == DeviceConnectionStatus.OFFLINE) {
            UiStyleUtils.styleStatusPill(tvHeaderLivePill, "● OFFLINE", UiStyleUtils.Tone.CRITICAL);
        } else if (isSim) {
            UiStyleUtils.styleStatusPill(tvHeaderLivePill, "● SIMULATED", UiStyleUtils.Tone.INFO);
        } else {
            UiStyleUtils.styleStatusPill(tvHeaderLivePill, "● LIVE", UiStyleUtils.Tone.NORMAL);
        }

        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_notifications);
        int unread = snapshot.getUnreadNotificationCount();
        if (unread > 0) {
            badge.setVisible(true);
            badge.setNumber(unread);
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.status_critical_dot));
        } else {
            badge.setVisible(false);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(
                    this, VerdantNotificationManager.PERMISSION_POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{VerdantNotificationManager.PERMISSION_POST_NOTIFICATIONS},
                        REQ_NOTIFICATION_PERMISSION
                );
            }
        }
    }
}
