package com.farm.seedadviosory.ui.calendar;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.CropCalendarProvider;
import com.farm.seedadviosory.data.model.CropCalendarStage;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.PreferenceManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Real per-crop crop calendar.
 *
 * The farmer sets a sowing date (per crop, persisted), and the
 * screen renders the documented growth-stage timeline for maize,
 * soybean or cotton, highlighting the current stage based on
 * days elapsed since sowing.
 */
public class CropCalendarActivity extends AppCompatActivity {

    private LinearLayout container;
    private TextView tvCropLabel, tvSowingDate, tvDaysElapsed;
    private Button btnPickDate, btnBack;
    private ChipGroup chipCropSwitcher;

    private String crop;
    private PreferenceManager prefs;
    private SharedPreferences sowingPrefs;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop_calendar);

        prefs = new PreferenceManager(this);
        sowingPrefs = getSharedPreferences("sowing_dates", Context.MODE_PRIVATE);

        // Crop comes from the launching screen, or falls back to profile's primary crop
        crop = getIntent().getStringExtra("crop");
        if (crop == null || crop.isBlank()) {
            crop = prefs.getPrimaryCrop();
        }
        if (crop == null || crop.isBlank()) crop = "Maize";

        btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        tvCropLabel     = findViewById(R.id.tv_calendar_crop);
        tvSowingDate    = findViewById(R.id.tv_sowing_date);
        tvDaysElapsed   = findViewById(R.id.tv_days_elapsed);
        btnPickDate     = findViewById(R.id.btn_change_sowing_date);
        container       = findViewById(R.id.layout_stages);
        chipCropSwitcher = findViewById(R.id.chip_group_calendar_crop);

        btnPickDate.setOnClickListener(v -> showDatePicker());

        // Crop switcher — chips for Maize / Soybean / Cotton.
        // Each crop keeps its own saved sowing date and timeline.
        chipCropSwitcher.setOnCheckedStateChangeListener((group, checkedIds) -> {
            for (int id : checkedIds) {
                Chip chip = group.findViewById(id);
                if (chip != null) {
                    String newCrop = chip.getText().toString();
                    if (!newCrop.equalsIgnoreCase(crop)) {
                        crop = newCrop;
                        selectCropChip();
                        renderStages();
                    }
                }
            }
        });

        selectCropChip();
        renderStages();
    }

    /** Highlights the chip that matches the current crop. */
    private void selectCropChip() {
        tvCropLabel.setText(crop + " Crop Calendar");
        if ("soybean".equalsIgnoreCase(crop)) {
            chipCropSwitcher.check(R.id.chip_calendar_soybean);
        } else if ("cotton".equalsIgnoreCase(crop)) {
            chipCropSwitcher.check(R.id.chip_calendar_cotton);
        } else {
            chipCropSwitcher.check(R.id.chip_calendar_maize);
        }
    }

    // ----------------------------------------------------------------
    // Sowing date storage (per crop)
    // ----------------------------------------------------------------

    private long getSowingDateMillis() {
        return sowingPrefs.getLong("sowing_" + crop.toLowerCase(), 0L);
    }

    private void setSowingDateMillis(long millis) {
        sowingPrefs.edit().putLong("sowing_" + crop.toLowerCase(), millis).apply();
    }

    // ----------------------------------------------------------------
    // Rendering
    // ----------------------------------------------------------------

    private void renderStages() {
        container.removeAllViews();

        long sowing = getSowingDateMillis();
        int daysSince = -1;

        if (sowing > 0) {
            String dateStr = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(sowing));
            tvSowingDate.setText(dateStr);
            long elapsed = (System.currentTimeMillis() - sowing) / (24L * 60L * 60L * 1000L);
            daysSince = (int) Math.max(0, elapsed);
            tvDaysElapsed.setText(String.format(Locale.getDefault(),
                    "%d days since sowing", daysSince));
            tvDaysElapsed.setVisibility(View.VISIBLE);
        } else {
            tvSowingDate.setText(R.string.calendar_no_date_set);
            tvDaysElapsed.setVisibility(View.GONE);
        }

        List<CropCalendarStage> stages =
                CropCalendarProvider.getStages(crop, daysSince);

        for (CropCalendarStage stage : stages) {
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_calendar_stage, container, false);

            ((TextView) card.findViewById(R.id.tv_icon)).setText(stage.getIcon());
            ((TextView) card.findViewById(R.id.tv_stage_name)).setText(stage.getStageName());
            ((TextView) card.findViewById(R.id.tv_day_number)).setText("Day " + stage.getDayNumber());
            ((TextView) card.findViewById(R.id.tv_description)).setText(stage.getDescription());

            if (stage.isCurrentStage()) {
                card.setBackgroundResource(R.drawable.bg_weather_card);
                card.findViewById(R.id.tv_current_badge).setVisibility(View.VISIBLE);
            }

            container.addView(card);
        }
    }

    // ----------------------------------------------------------------
    // Date picker
    // ----------------------------------------------------------------

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        long sowing = getSowingDateMillis();
        if (sowing > 0) {
            cal.setTimeInMillis(sowing);
        }

        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(year, month, dayOfMonth);
            setSowingDateMillis(picked.getTimeInMillis());
            renderStages();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));

        // Sowing cannot be in the future
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }
}
