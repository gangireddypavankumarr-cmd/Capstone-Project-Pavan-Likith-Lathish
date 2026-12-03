package com.farm.seedadviosory.ui.recommendation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.model.RecommendationResponse;
import com.farm.seedadviosory.data.remote.RetrofitClient;
import com.farm.seedadviosory.ui.recommendation.adapter.RecommendationAdapter;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.RecommendationHistoryManager;
import com.farm.seedadviosory.utils.RecommendationPdfGenerator;
import com.google.gson.Gson;

import java.io.File;

/**
 * Displays recommendation results from the wizard.
 * Also: saves the result to history, supports PDF sharing
 * and variety comparison.
 */
public class RecommendationResultsActivity extends AppCompatActivity {

    private String responseJson;
    private RecommendationResponse response;
    private String cropFinal;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recommendation_results);

        responseJson = getIntent().getStringExtra("response_json");
        response = new Gson().fromJson(responseJson, RecommendationResponse.class);

        // Read crop from the dedicated intent extra (most reliable source).
        // Fall back to the response request object only if the extra is missing.
        String crop = getIntent().getStringExtra("crop");
        if (crop == null || crop.isEmpty()) {
            crop = (response != null && response.getRequest() != null)
                    ? response.getRequest().getCrop() : "maize";
        }
        cropFinal = crop;

        Button btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());

        // Set dynamic title based on crop
        TextView tvTitle = findViewById(R.id.tv_results_title);
        if (tvTitle != null) {
            int titleResId = R.string.results_title_maize; // default
            if (cropFinal != null) {
                if (cropFinal.equalsIgnoreCase("soybean")) {
                    titleResId = R.string.results_title_soybean;
                } else if (cropFinal.equalsIgnoreCase("cotton")) {
                    titleResId = R.string.results_title_cotton;
                }
            }
            tvTitle.setText(titleResId);
        }

        // AI Agronomic Advisory & Explanation
        androidx.cardview.widget.CardView cardAiSummary = findViewById(R.id.card_ai_summary);
        TextView tvAiSummary = findViewById(R.id.tv_ai_summary);
        TextView tvModelBadge = findViewById(R.id.tv_model_badge);

        if (response != null && response.getSummary() != null && !response.getSummary().isBlank()) {
            cardAiSummary.setVisibility(View.VISIBLE);
            tvAiSummary.setText(response.getSummary());
            if (response.getModelUsed() != null && !response.getModelUsed().isBlank()) {
                tvModelBadge.setText(response.getModelUsed());
            } else if (response.isLlmAvailable()) {
                tvModelBadge.setText("LLM Reasoner");
            } else {
                tvModelBadge.setText("ICAR RAG Rules");
            }
        } else {
            cardAiSummary.setVisibility(View.GONE);
        }

        if (response != null && response.getRecommendations() != null
                && !response.getRecommendations().isEmpty()) {
            // Show results
            RecyclerView recyclerView = findViewById(R.id.recycler_results);
            recyclerView.setLayoutManager(new LinearLayoutManager(this));
            boolean llmUsed = response.isLlmAvailable()
                    || (response.getSummary() != null && !response.getSummary().isBlank());
            recyclerView.setAdapter(new RecommendationAdapter(this,
                    response.getRecommendations(), llmUsed, cropFinal));

            TextView tvCount = findViewById(R.id.tv_results_count);
            tvCount.setText(getString(R.string.results_count,
                    response.getRecommendations().size()));

            // Save this recommendation to history
            new RecommendationHistoryManager(this).save(cropFinal, responseJson);

            // Wire Share PDF
            Button btnShare = findViewById(R.id.btn_share_pdf);
            btnShare.setOnClickListener(v -> shareAsPdf());

            // Wire Compare
            Button btnCompare = findViewById(R.id.btn_compare_varieties);
            btnCompare.setOnClickListener(v -> {
                Intent intent = new Intent(this, CompareActivity.class);
                intent.putExtra("response_json", responseJson);
                startActivity(intent);
            });
        } else {
            // Show empty state
            LinearLayout emptyView = findViewById(R.id.layout_empty);
            emptyView.setVisibility(View.VISIBLE);
            findViewById(R.id.recycler_results).setVisibility(View.GONE);
        }

        // Disclaimers
        TextView tvDisclaimer = findViewById(R.id.tv_disclaimer);
        tvDisclaimer.setText(getString(R.string.disclaimer_evidence) + "\n" +
                getString(R.string.disclaimer_expert));
    }

    // ----------------------------------------------------------------
    // Share as PDF — with optional translation
    // ----------------------------------------------------------------

    private void shareAsPdf() {
        String langCode = new com.farm.seedadviosory.utils.PreferenceManager(this).getLanguage();
        String summary = (response != null) ? response.getSummary() : null;

        // For English or when no summary, go straight to PDF
        if ("en".equals(langCode) || summary == null || summary.isBlank()) {
            buildAndSharePdf(null);
            return;
        }

        // Show "translating..." toast while we wait
        android.widget.Toast.makeText(this, "Translating advisory…", Toast.LENGTH_SHORT).show();

        java.util.Map<String, String> body = new java.util.HashMap<>();
        body.put("text", summary);
        body.put("language", langCode);

        com.farm.seedadviosory.data.remote.RetrofitClient.getApiService()
                .translateText(body)
                .enqueue(new retrofit2.Callback<java.util.Map<String, Object>>() {
                    @Override
                    public void onResponse(
                            @androidx.annotation.NonNull retrofit2.Call<java.util.Map<String, Object>> call,
                            @androidx.annotation.NonNull retrofit2.Response<java.util.Map<String, Object>> resp) {
                        String translated = null;
                        if (resp.isSuccessful() && resp.body() != null) {
                            Object t = resp.body().get("translated");
                            if (t instanceof String) translated = (String) t;
                        }
                        buildAndSharePdf(translated);
                    }

                    @Override
                    public void onFailure(
                            @androidx.annotation.NonNull retrofit2.Call<java.util.Map<String, Object>> call,
                            @androidx.annotation.NonNull Throwable t) {
                        buildAndSharePdf(null); // fall back to English
                    }
                });
    }

    private void buildAndSharePdf(String translatedSummary) {
        File pdf = new RecommendationPdfGenerator()
                .generate(this, cropFinal, response, translatedSummary);
        if (pdf == null) {
            Toast.makeText(this, R.string.share_pdf_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", pdf);

            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/pdf");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "FarmerAware Seed Recommendation");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share Recommendation"));
        } catch (Exception e) {
            Toast.makeText(this, R.string.share_pdf_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
