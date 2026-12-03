package com.farm.seedadviosory.ui.fieldsketch;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.utils.LocaleHelper;

/**
 * Full-screen field sketch editor.
 *
 * The farmer draws a simple 4×4 map of their field, marking each cell
 * with one of five conditions (good soil / waterlogged / disease /
 * sandy-dry / empty). The sketch is saved in SharedPreferences and
 * appended to the farmerNotes when present.
 *
 * Color legend (shown at the top):
 *   🌱 Good soil   💧 Waterlogged   ⚠️ Disease area   ☀️ Sandy / dry   (blank) Empty
 */
public class FieldSketchActivity extends AppCompatActivity {

    private static final String PREF_SKETCH = "field_sketch";
    private static final String KEY_GRID    = "grid_state";

    private FieldSketchView sketchView;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_field_sketch);

        sketchView = findViewById(R.id.field_sketch_view);

        // Restore saved sketch
        SharedPreferences prefs = getSharedPreferences(PREF_SKETCH, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_GRID, null);
        if (saved != null) sketchView.loadState(saved);

        // Auto-save on every tap
        sketchView.setListener(state ->
                prefs.edit().putString(KEY_GRID, state).apply());

        Button btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        Button btnClear = findViewById(R.id.btn_clear_sketch);
        btnClear.setOnClickListener(v -> {
            sketchView.loadState("0000000000000000");
            prefs.edit().remove(KEY_GRID).apply();
            Toast.makeText(this, "Sketch cleared", Toast.LENGTH_SHORT).show();
        });
    }

    // ----------------------------------------------------------------
    // Static helpers used by the Review / Notes step
    // ----------------------------------------------------------------

    /** Retrieve the current saved grid state (may be null). */
    public static String getSavedGridState(Context context) {
        return context.getSharedPreferences(PREF_SKETCH, Context.MODE_PRIVATE)
                .getString(KEY_GRID, null);
    }

    /**
     * Converts a grid string into a human-readable field description
     * that can be appended to farmerNotes / sent to the LLM.
     *
     * Example: "Field sketch: NW corner waterlogged (cells 1,2); SE corner had disease (cells 13,14)."
     */
    public static String toDescription(String gridState) {
        if (gridState == null || gridState.isBlank()) return null;

        int good = 0, water = 0, disease = 0, sandy = 0;
        for (char c : gridState.toCharArray()) {
            switch (c) {
                case '1': good++;    break;
                case '2': water++;   break;
                case '3': disease++; break;
                case '4': sandy++;   break;
            }
        }

        if (good == 0 && water == 0 && disease == 0 && sandy == 0) return null;

        StringBuilder sb = new StringBuilder("Field sketch (4×4 grid):");
        if (water   > 0) sb.append(" ").append(water).append("/16 cells waterlogged;");
        if (disease > 0) sb.append(" ").append(disease).append("/16 cells had past disease;");
        if (sandy   > 0) sb.append(" ").append(sandy).append("/16 cells sandy/dry;");
        if (good    > 0) sb.append(" ").append(good).append("/16 cells confirmed good soil;");
        return sb.toString().trim().replaceAll(";$", ".");
    }
}
