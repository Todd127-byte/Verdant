package com.verdant.app.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.verdant.app.R;

/**
 * Educational screen documenting Verdant monitoring rules, independence principles,
 * stale data semantics, and current IoT simulation boundaries.
 */
public class InformationActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_information);

        findViewById(R.id.btnInfoBack).setOnClickListener(v -> finish());
    }
}
