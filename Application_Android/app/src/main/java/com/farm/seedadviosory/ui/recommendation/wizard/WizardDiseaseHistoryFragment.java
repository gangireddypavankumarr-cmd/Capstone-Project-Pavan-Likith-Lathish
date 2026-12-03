package com.farm.seedadviosory.ui.recommendation.wizard;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.DiseaseKnowledgeProvider;
import com.farm.seedadviosory.data.model.DiseaseInfo;
import com.farm.seedadviosory.ui.recommendation.RecommendationViewModel;
import com.farm.seedadviosory.ui.recommendation.RecommendationWizardActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;
import java.util.Locale;

/**
 * Wizard Step 6 — Disease History.
 *
 * Shows all diseases/pests documented for the selected crop as
 * checkboxes.  Farmer selects which ones have occurred on their
 * field in the past 3 years.
 *
 * A live symptom search box lets them type symptoms ("yellow spots",
 * "drooping") and see matching diseases from the full knowledge base,
 * regardless of crop, so they can find unknown diseases too.
 *
 * "None" clears all selections.
 * "Other" lets them note a disease not in the list.
 */
public class WizardDiseaseHistoryFragment extends Fragment {

    private LinearLayout listContainer;
    private TextInputEditText etSearch;
    private CheckBox cbNone;
    private RecommendationViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wizard_disease_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        vm = ((RecommendationWizardActivity) requireActivity()).getWizardViewModel();

        etSearch      = view.findViewById(R.id.et_disease_search);
        listContainer = view.findViewById(R.id.layout_disease_checkboxes);
        cbNone        = view.findViewById(R.id.cb_disease_none);

        // Live search — rebuilds the list on every keystroke
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { rebuildList(s.toString().trim()); }
        });

        // "None / Unknown" clears all selections
        cbNone.setOnCheckedChangeListener((btn, checked) -> {
            if (checked) {
                vm.getDiseaseHistory().clear();
                rebuildList(currentQuery());
            }
        });

        rebuildList("");
    }

    // ----------------------------------------------------------------
    // List building
    // ----------------------------------------------------------------

    private void rebuildList(String query) {
        if (listContainer == null) return;
        listContainer.removeAllViews();

        // When query is empty, show only diseases for the selected crop.
        // When searching, show matches from the full knowledge base.
        String cropFilter = query.isEmpty() ? vm.getCrop() : "All";
        List<DiseaseInfo> diseases = DiseaseKnowledgeProvider.search(query, cropFilter);

        if (diseases.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("No matching diseases found. Try different keywords.");
            empty.setTextColor(requireContext().getColor(R.color.text_hint));
            empty.setPadding(0, 24, 0, 24);
            listContainer.addView(empty);
            return;
        }

        for (DiseaseInfo d : diseases) {
            View row = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_disease_history_row, listContainer, false);

            CheckBox cb = row.findViewById(R.id.cb_disease);
            cb.setText(d.name);

            // Show crop tag only when searching across all crops
            TextView tvCrop = row.findViewById(R.id.tv_disease_crop_tag);
            if (!query.isEmpty() && !d.crop.equalsIgnoreCase(vm.getCrop())) {
                tvCrop.setVisibility(View.VISIBLE);
                tvCrop.setText(d.crop);
            } else {
                tvCrop.setVisibility(View.GONE);
            }

            // Symptoms preview
            TextView tvSymptoms = row.findViewById(R.id.tv_disease_symptoms_preview);
            String preview = d.symptoms.length() > 90
                    ? d.symptoms.substring(0, 90) + "…"
                    : d.symptoms;
            tvSymptoms.setText(preview);

            // Restore checked state from ViewModel
            cb.setChecked(vm.getDiseaseHistory().contains(d.name));

            cb.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) {
                    if (!vm.getDiseaseHistory().contains(d.name)) {
                        vm.getDiseaseHistory().add(d.name);
                    }
                    cbNone.setOnCheckedChangeListener(null);
                    cbNone.setChecked(false);
                    cbNone.setOnCheckedChangeListener(noneListener());
                } else {
                    vm.getDiseaseHistory().remove(d.name);
                }
            });

            listContainer.addView(row);
        }
    }

    private String currentQuery() {
        if (etSearch == null || etSearch.getText() == null) return "";
        return etSearch.getText().toString().trim();
    }

    private CompoundButton.OnCheckedChangeListener noneListener() {
        return (btn, checked) -> {
            if (checked) {
                vm.getDiseaseHistory().clear();
                rebuildList(currentQuery());
            }
        };
    }
}
