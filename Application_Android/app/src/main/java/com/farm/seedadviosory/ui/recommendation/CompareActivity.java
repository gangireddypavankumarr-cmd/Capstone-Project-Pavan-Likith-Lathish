package com.farm.seedadviosory.ui.recommendation;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.model.RecommendationResponse;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/**
 * Side-by-side variety comparison.
 *
 * The farmer selects up to 3 recommended varieties with checkboxes,
 * then presses Compare to see an attribute table built
 * programmatically (maturity, yield, season, water, tolerance...).
 */
public class CompareActivity extends AppCompatActivity {

    private LinearLayout selectionList;
    private Button btnCompare, btnBack;
    private TableLayout table;
    private HorizontalScrollView tableScroll;
    private TextView tvHint;

    private RecommendationResponse response;
    private final List<CheckBox> checkBoxes = new ArrayList<>();

    private static final String[] ATTRS = {
            "Category", "Season", "Maturity", "Yield",
            "Irrigation", "Drought Tolerance",
            "Recommended Regions", "Suitability", "Special Traits"
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_compare);

        String responseJson = getIntent().getStringExtra("response_json");
        response = new Gson().fromJson(responseJson, RecommendationResponse.class);

        btnBack     = findViewById(R.id.btn_back);
        selectionList = findViewById(R.id.layout_compare_selection);
        btnCompare  = findViewById(R.id.btn_compare);
        table       = findViewById(R.id.table_compare);
        tableScroll = findViewById(R.id.scroll_compare_table);
        tvHint      = findViewById(R.id.tv_compare_hint);

        btnBack.setOnClickListener(v -> finish());

        if (response == null || response.getRecommendations() == null
                || response.getRecommendations().isEmpty()) {
            tvHint.setText(R.string.error_no_recommendations);
            btnCompare.setEnabled(false);
            return;
        }

        buildSelectionList();
        updateCompareButton();

        btnCompare.setOnClickListener(v -> buildComparisonTable());
    }

    // ----------------------------------------------------------------
    // Selection list
    // ----------------------------------------------------------------

    private void buildSelectionList() {
        selectionList.removeAllViews();
        checkBoxes.clear();

        for (RecommendationResponse.RecommendationItem item : response.getRecommendations()) {
            CheckBox cb = new CheckBox(this);
            cb.setText(item.getVarietyName() != null ? item.getVarietyName() : "Unnamed");
            cb.setTextSize(16f);
            cb.setPadding(8, 12, 8, 12);
            cb.setOnCheckedChangeListener((button, checked) -> updateCompareButton());
            selectionList.addView(cb);
            checkBoxes.add(cb);
        }
    }

    private List<RecommendationResponse.RecommendationItem> getSelected() {
        List<RecommendationResponse.RecommendationItem> selected = new ArrayList<>();
        for (int i = 0; i < checkBoxes.size() && i < response.getRecommendations().size(); i++) {
            if (checkBoxes.get(i).isChecked()) {
                selected.add(response.getRecommendations().get(i));
            }
        }
        return selected;
    }

    private void updateCompareButton() {
        int count = getSelected().size();
        btnCompare.setText(getString(R.string.compare_selected_btn, count));
        if (count > 3) {
            Toast.makeText(this, R.string.compare_limit, Toast.LENGTH_SHORT).show();
        }
    }

    // ----------------------------------------------------------------
    // Comparison table
    // ----------------------------------------------------------------

    private void buildComparisonTable() {
        List<RecommendationResponse.RecommendationItem> selected = getSelected();

        if (selected.isEmpty()) {
            Toast.makeText(this, "Select at least 1 variety", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selected.size() > 3) {
            Toast.makeText(this, R.string.compare_limit, Toast.LENGTH_SHORT).show();
            return;
        }

        table.removeAllViews();

        // Header row
        TableRow header = new TableRow(this);
        header.addView(makeCell("Attribute", true));
        for (RecommendationResponse.RecommendationItem item : selected) {
            header.addView(makeCell(item.getVarietyName() != null ? item.getVarietyName() : "—", true));
        }
        table.addView(header);

        // Attribute rows
        for (String attr : ATTRS) {
            TableRow row = new TableRow(this);
            row.addView(makeCell(attr, true));
            for (RecommendationResponse.RecommendationItem item : selected) {
                row.addView(makeCell(valueFor(item, attr), false));
            }
            table.addView(row);
        }

        tableScroll.setVisibility(View.VISIBLE);
        tvHint.setVisibility(View.GONE);
    }

    private String valueFor(RecommendationResponse.RecommendationItem item, String attr) {
        switch (attr) {
            case "Category":             return nz(item.getCategory());
            case "Season":              return nz(item.getSeason());
            case "Maturity":            return nz(item.getMaturityDays());
            case "Yield":                return nz(item.getYieldRange());
            case "Irrigation":           return nz(item.getIrrigationCondition());
            case "Drought Tolerance":    return nz(item.getDroughtTolerance());
            case "Recommended Regions":  return nz(item.getRecommendedRegions());
            case "Suitability":         return nz(item.getSuitability());
            case "Special Traits":       return nz(item.getSpecialTraits());
            default: return "—";
        }
    }

    private TextView makeCell(String text, boolean isHeader) {
        TextView tv = new TextView(this);
        tv.setText(text != null ? text : "—");
        tv.setTextSize(isHeader ? 13f : 12f);
        tv.setTypeface(isHeader
                ? android.graphics.Typeface.DEFAULT_BOLD
                : android.graphics.Typeface.DEFAULT);
        tv.setTextColor(isHeader ? getColor(R.color.primary_dark) : getColor(R.color.text_primary));
        tv.setPadding(20, 14, 20, 14);
        tv.setBackgroundResource(R.color.surface);
        tv.setGravity(Gravity.START);
        tv.setMaxWidth(300);
        return tv;
    }

    private String nz(String s) {
        return (s == null || s.isBlank()) ? "—" : s;
    }
}
