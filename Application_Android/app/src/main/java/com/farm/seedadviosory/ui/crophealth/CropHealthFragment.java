package com.farm.seedadviosory.ui.crophealth;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.DiseaseKnowledgeProvider;
import com.farm.seedadviosory.data.model.DiseaseInfo;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;
import java.util.Locale;

/**
 * Crop Health tab — searchable disease knowledge base.
 *
 * Farmers type visible symptoms (e.g. "yellow spots on leaves"),
 * optionally filter by crop, and get matching diseases with
 * symptoms, cause and management. Fully offline, no AI needed.
 */
public class CropHealthFragment extends Fragment {

    private EditText etSearch;
    private ChipGroup chipCropFilter;
    private LinearLayout container;
    private TextView tvEmpty;
    private String currentFilter = "All";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_crop_health, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etSearch        = view.findViewById(R.id.et_symptom_search);
        chipCropFilter  = view.findViewById(R.id.chip_group_crop_filter);
        container       = view.findViewById(R.id.layout_diseases);
        tvEmpty         = view.findViewById(R.id.tv_disease_empty);

        // Live search as the farmer types
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                renderResults();
            }
        });

        // Crop filter chips
        chipCropFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            for (int id : checkedIds) {
                Chip chip = group.findViewById(id);
                if (chip != null) {
                    currentFilter = chip.getText().toString();
                }
            }
            renderResults();
        });

        renderResults();
    }

    private void renderResults() {
        if (container == null) return;
        container.removeAllViews();

        String query = etSearch.getText() != null ? etSearch.getText().toString() : "";
        List<DiseaseInfo> results = DiseaseKnowledgeProvider.search(query, currentFilter);

        if (results.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            container.setVisibility(View.GONE);
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        container.setVisibility(View.VISIBLE);

        for (DiseaseInfo disease : results) {
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_disease_card, container, false);

            ((TextView) card.findViewById(R.id.tv_disease_name)).setText(disease.name);
            ((TextView) card.findViewById(R.id.tv_disease_crop))
                    .setText(String.format(Locale.getDefault(), "%s · %d results in view",
                            disease.crop, results.size()));
            ((TextView) card.findViewById(R.id.tv_symptoms)).setText(disease.symptoms);
            ((TextView) card.findViewById(R.id.tv_cause)).setText(disease.cause);
            ((TextView) card.findViewById(R.id.tv_management)).setText(disease.management);
            ((TextView) card.findViewById(R.id.tv_source))
                    .setText("ICAR / CICR / IIMR disease management guides");

            container.addView(card);
        }
    }
}
