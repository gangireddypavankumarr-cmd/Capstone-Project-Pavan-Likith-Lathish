package com.farm.seedadviosory.ui.recommendation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.RecommendationHistoryManager;

import java.util.List;
import java.util.Locale;

/**
 * Shows the farmer's saved recommendation history.
 * Tapping an entry re-opens the full results screen.
 */
public class HistoryActivity extends AppCompatActivity {

    private LinearLayout listContainer;
    private LinearLayout emptyView;
    private RecommendationHistoryManager history;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        history = new RecommendationHistoryManager(this);

        Button btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        listContainer = findViewById(R.id.layout_history_list);
        emptyView     = findViewById(R.id.layout_history_empty);

        renderHistory();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderHistory();
    }

    private void renderHistory() {
        listContainer.removeAllViews();

        List<RecommendationHistoryManager.HistoryEntry> entries = history.getEntries();

        if (entries.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            listContainer.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        listContainer.setVisibility(View.VISIBLE);

        for (RecommendationHistoryManager.HistoryEntry entry : entries) {
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_history, listContainer, false);

            String icon;
            if ("Soybean".equalsIgnoreCase(entry.crop))          icon = "🫘";
            else if ("Cotton".equalsIgnoreCase(entry.crop))     icon = "🌿";
            else                                                 icon = "🌽";

            ((TextView) card.findViewById(R.id.tv_history_icon)).setText(icon);
            ((TextView) card.findViewById(R.id.tv_history_crop))
                    .setText(String.format(Locale.getDefault(), "%s Seed Recommendation", entry.crop));
            ((TextView) card.findViewById(R.id.tv_history_meta))
                    .setText(String.format(Locale.getDefault(), "%s · %s · %d varieties · %s",
                            entry.date, entry.location, entry.varietyCount, entry.season));

            card.setOnClickListener(v -> openEntry(entry.id));
            card.findViewById(R.id.btn_history_delete).setOnClickListener(v -> {
                history.delete(entry.id);
                renderHistory();
            });

            listContainer.addView(card);
        }
    }

    private void openEntry(long id) {
        String responseJson = history.getResponseJson(id);
        if (responseJson == null) return;

        // Find the entry to recover the crop
        String crop = "maize";
        for (RecommendationHistoryManager.HistoryEntry entry : history.getEntries()) {
            if (entry.id == id) {
                crop = entry.crop.toLowerCase();
                break;
            }
        }

        Intent intent = new Intent(this, RecommendationResultsActivity.class);
        intent.putExtra("response_json", responseJson);
        intent.putExtra("crop", crop);
        startActivity(intent);
    }
}
