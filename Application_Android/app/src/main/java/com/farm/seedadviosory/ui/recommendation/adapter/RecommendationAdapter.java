package com.farm.seedadviosory.ui.recommendation.adapter;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.model.RecommendationResponse;
import com.farm.seedadviosory.ui.recommendation.VarietyDetailActivity;
import com.farm.seedadviosory.utils.ConfidenceScoreCalculator;
import com.farm.seedadviosory.utils.VarietyShortlistManager;
import com.google.gson.Gson;

import java.util.List;

public class RecommendationAdapter extends RecyclerView.Adapter<RecommendationAdapter.ViewHolder> {

    private final Context context;
    private final List<RecommendationResponse.RecommendationItem> items;
    private final boolean llmUsed;
    private final String crop;
    private final VarietyShortlistManager shortlistManager;

    public RecommendationAdapter(Context context,
                                  List<RecommendationResponse.RecommendationItem> items) {
        this(context, items, false, "Maize");
    }

    public RecommendationAdapter(Context context,
                                  List<RecommendationResponse.RecommendationItem> items,
                                  boolean llmUsed, String crop) {
        this.context   = context;
        this.items     = items;
        this.llmUsed   = llmUsed;
        this.crop      = crop != null ? crop : "Maize";
        this.shortlistManager = new VarietyShortlistManager(context);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_recommendation, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RecommendationResponse.RecommendationItem item = items.get(position);

        holder.tvVarietyName.setText(item.getVariety().getVarietyName());
        holder.tvCategory.setText(item.getVariety().getCategory() + " • " +
                (item.getVariety().getType() != null ? item.getVariety().getType() : ""));

        // --- Suitability badge ---
        boolean isHigh = "HIGH".equals(item.getSuitability());
        holder.tvSuitability.setText(isHigh
                ? "✓ " + context.getString(R.string.suitability_high)
                : context.getString(R.string.suitability_moderate));
        holder.tvSuitability.setBackgroundResource(isHigh
                ? R.drawable.bg_suitability_high : R.drawable.bg_suitability_moderate);
        holder.tvSuitability.setTextColor(context.getColor(isHigh
                ? R.color.suitability_high : R.color.suitability_moderate));

        // --- Confidence score ---
        ConfidenceScoreCalculator.Result conf = ConfidenceScoreCalculator.compute(item, llmUsed);
        holder.tvConfidenceStars.setText(ConfidenceScoreCalculator.starsString(conf.stars));
        holder.tvConfidenceLabel.setText(conf.label);
        holder.tvConfidenceSource.setText(conf.source);
        holder.tvConfidenceExplanation.setText(conf.explanation);

        // Tap stars to toggle explanation
        holder.tvConfidenceStars.setOnClickListener(v -> {
            boolean showing = holder.tvConfidenceExplanation.getVisibility() == View.VISIBLE;
            holder.tvConfidenceExplanation.setVisibility(showing ? View.GONE : View.VISIBLE);
        });

        // --- Bookmark button ---
        boolean bookmarked = shortlistManager.isBookmarked(item.getVarietyId());
        holder.btnBookmark.setImageResource(bookmarked
                ? android.R.drawable.btn_star_big_on
                : android.R.drawable.btn_star_big_off);

        holder.btnBookmark.setOnClickListener(v -> {
            boolean nowBookmarked = shortlistManager.toggle(crop, item, conf.stars);
            holder.btnBookmark.setImageResource(nowBookmarked
                    ? android.R.drawable.btn_star_big_on
                    : android.R.drawable.btn_star_big_off);
            Toast.makeText(context,
                    nowBookmarked ? "Saved to shortlist" : "Removed from shortlist",
                    Toast.LENGTH_SHORT).show();
        });

        // --- LLM reason ---
        if (item.getReason() != null && !item.getReason().isBlank()) {
            holder.layoutReason.setVisibility(View.VISIBLE);
            holder.tvItemReason.setText(item.getReason());
        } else {
            holder.layoutReason.setVisibility(View.GONE);
        }

        // --- Match reasons (top 3) + advantages (top 2) ---
        holder.layoutReasons.removeAllViews();
        if (item.getMatchReasons() != null && !item.getMatchReasons().isEmpty()) {
            int shown = 0;
            for (String reason : item.getMatchReasons()) {
                if (shown >= 3) break;
                TextView tv = new TextView(context);
                tv.setText(reason);
                tv.setTextSize(13);
                tv.setTextColor(context.getColor(R.color.text_secondary));
                tv.setPadding(0, 4, 0, 4);
                holder.layoutReasons.addView(tv);
                shown++;
            }
            int remaining = item.getMatchReasons().size() - shown;
            if (remaining > 0) {
                TextView more = new TextView(context);
                more.setText("+ " + remaining + " more reasons in details");
                more.setTextSize(12);
                more.setTextColor(context.getColor(R.color.accent));
                more.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                more.setPadding(0, 4, 0, 4);
                holder.layoutReasons.addView(more);
            }
        }
        if (item.getAdvantages() != null && !item.getAdvantages().isEmpty()) {
            int shown = 0;
            for (String adv : item.getAdvantages()) {
                if (shown >= 2) break;
                TextView tv = new TextView(context);
                tv.setText("✓ " + adv);
                tv.setTextSize(13);
                tv.setTextColor(context.getColor(R.color.success_dark));
                tv.setPadding(0, 2, 0, 2);
                holder.layoutReasons.addView(tv);
                shown++;
            }
        }

        // --- Key info ---
        com.farm.seedadviosory.data.model.MaizeVariety variety = item.getVariety();
        holder.tvYield.setText(variety != null && variety.getYieldValue() != null
                ? variety.getYieldValue()
                : (item.getYieldRange() != null ? item.getYieldRange() : "—"));
        holder.tvMaturity.setText(variety != null && variety.getMaturityDaysMin() != null
                ? variety.getMaturityDaysMin() + "-" + variety.getMaturityDaysMax() + " days"
                : (item.getMaturityDays() != null ? item.getMaturityDays() : "—"));
        holder.tvDeveloper.setText(variety != null && variety.getDeveloperOrCompany() != null
                ? variety.getDeveloperOrCompany()
                : (item.getSourceOrganization() != null ? item.getSourceOrganization() : "ICAR"));

        // --- Details ---
        holder.btnDetails.setOnClickListener(v -> {
            item.getVariety();
            item.getEvidence();
            Intent intent = new Intent(context, VarietyDetailActivity.class);
            intent.putExtra("item_json", new Gson().toJson(item));
            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvVarietyName, tvCategory, tvSuitability;
        TextView tvConfidenceStars, tvConfidenceLabel, tvConfidenceSource, tvConfidenceExplanation;
        TextView tvYield, tvMaturity, tvDeveloper, tvItemReason;
        LinearLayout layoutReasons, layoutReason;
        Button   btnDetails;
        ImageButton btnBookmark;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvVarietyName          = itemView.findViewById(R.id.tv_variety_name);
            tvCategory             = itemView.findViewById(R.id.tv_category);
            tvSuitability          = itemView.findViewById(R.id.tv_suitability);
            tvConfidenceStars      = itemView.findViewById(R.id.tv_confidence_stars);
            tvConfidenceLabel      = itemView.findViewById(R.id.tv_confidence_label);
            tvConfidenceSource     = itemView.findViewById(R.id.tv_confidence_source);
            tvConfidenceExplanation = itemView.findViewById(R.id.tv_confidence_explanation);
            layoutReason           = itemView.findViewById(R.id.layout_reason);
            tvItemReason           = itemView.findViewById(R.id.tv_item_reason);
            tvYield                = itemView.findViewById(R.id.tv_yield);
            tvMaturity             = itemView.findViewById(R.id.tv_maturity);
            tvDeveloper            = itemView.findViewById(R.id.tv_developer);
            layoutReasons          = itemView.findViewById(R.id.layout_reasons);
            btnDetails             = itemView.findViewById(R.id.btn_details);
            btnBookmark            = itemView.findViewById(R.id.btn_bookmark);
        }
    }
}
