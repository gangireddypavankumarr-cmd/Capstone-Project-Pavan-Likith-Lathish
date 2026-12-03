package com.farm.seedadviosory.ui.recommendation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.model.RecommendationResponse;
import com.farm.seedadviosory.utils.ConfidenceScoreCalculator;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.VarietyShortlistManager;
import com.google.gson.Gson;

import java.util.List;

public class ShortlistActivity extends AppCompatActivity {

    private LinearLayout listContainer, emptyView;
    private VarietyShortlistManager shortlist;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shortlist);

        shortlist = new VarietyShortlistManager(this);

        Button btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        listContainer = findViewById(R.id.layout_shortlist);
        emptyView     = findViewById(R.id.layout_shortlist_empty);

        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        listContainer.removeAllViews();
        List<VarietyShortlistManager.ShortlistEntry> entries = shortlist.getAll();

        if (entries.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            listContainer.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        listContainer.setVisibility(View.VISIBLE);

        for (VarietyShortlistManager.ShortlistEntry entry : entries) {
            View card = LayoutInflater.from(this)
                    .inflate(R.layout.item_shortlist_card, listContainer, false);

            String icon = "Cotton".equalsIgnoreCase(entry.crop) ? "🌿"
                    : "Soybean".equalsIgnoreCase(entry.crop) ? "🫘" : "🌽";

            ((TextView) card.findViewById(R.id.tv_shortlist_icon)).setText(icon);
            ((TextView) card.findViewById(R.id.tv_shortlist_name))
                    .setText(nz(entry.varietyName));
            ((TextView) card.findViewById(R.id.tv_shortlist_meta))
                    .setText(nz(entry.crop) + " · " + nz(entry.category)
                            + " · Saved " + nz(entry.savedAt));
            ((TextView) card.findViewById(R.id.tv_shortlist_maturity))
                    .setText("Maturity: " + nz(entry.maturityDays));
            ((TextView) card.findViewById(R.id.tv_shortlist_yield))
                    .setText("Yield: " + nz(entry.yieldRange));
            ((TextView) card.findViewById(R.id.tv_shortlist_confidence))
                    .setText(ConfidenceScoreCalculator.starsString(entry.confidenceStars)
                            + "  " + (entry.confidenceStars == 3 ? "High" :
                            entry.confidenceStars == 2 ? "Moderate" : "Low") + " confidence");
            ((TextView) card.findViewById(R.id.tv_shortlist_suitability))
                    .setText(nz(entry.suitability));

            // View full details
            card.setOnClickListener(v -> {
                if (entry.itemJson == null) return;
                RecommendationResponse.RecommendationItem item =
                        new Gson().fromJson(entry.itemJson,
                                RecommendationResponse.RecommendationItem.class);
                Intent intent = new Intent(this, VarietyDetailActivity.class);
                intent.putExtra("item_json", entry.itemJson);
                startActivity(intent);
            });

            // Remove bookmark
            ImageButton btnRemove = card.findViewById(R.id.btn_shortlist_remove);
            btnRemove.setOnClickListener(v -> {
                shortlist.remove(entry.id);
                render();
            });

            listContainer.addView(card);
        }
    }

    private String nz(String s) {
        return s != null && !s.isBlank() ? s : "—";
    }
}
