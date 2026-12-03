package com.farm.seedadviosory.ui.recommendation.wizard;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.ui.recommendation.RecommendationViewModel;
import com.farm.seedadviosory.ui.recommendation.RecommendationWizardActivity;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;
import java.util.Locale;

/**
 * Step 8 — Review every answer, then write field notes before submitting.
 *
 * Shows a compact summary of all wizard inputs plus a 500-character
 * free-text box for the farmer's previous crop experiences, precautions,
 * and observations. Notes are passed to the LLM as extra context.
 */
public class WizardReviewFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wizard_review, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecommendationViewModel vm =
                ((RecommendationWizardActivity) requireActivity()).getWizardViewModel();

        // ---- Summary rows ----
        LinearLayout list = view.findViewById(R.id.layout_review_items);
        list.removeAllViews();

        addRow(list, "Crop",     nz(vm.getCrop()));
        addRow(list, "Location", buildLocation(vm));
        addRow(list, "Season",   nz(vm.getSeason()));
        addRow(list, "Soil",     buildSoil(vm));
        addRow(list, "Drainage", nz(vm.getSoilDrainage()));
        addRow(list, "Water",    nz(vm.getWaterAvailability()));
        addRow(list, "Climate risks", buildList(vm.getClimateRisks()));
        addRow(list, "Disease history", buildList(vm.getDiseaseHistory()));
        addRow(list, "Max maturity", vm.getMaximumMaturityDays() + " days");
        addRow(list, "Purpose",  nz(vm.getPurpose()));
        addRow(list, "Priority", nz(vm.getPriority()));

        if (vm.getFarmerDescription() != null && !vm.getFarmerDescription().isBlank()) {
            addRow(list, "Problem notes", vm.getFarmerDescription());
        }

        // Update hint
        TextView tvHint = view.findViewById(R.id.tv_review_hint);
        if (tvHint != null) {
            tvHint.setText("Check your answers. Press Back to change anything, or fill in your field notes below and press Find Suitable Seeds.");
        }

        // ---- Farmer Notes field ----
        TextInputEditText etNotes = view.findViewById(R.id.et_farmer_notes);
        TextView tvCount          = view.findViewById(R.id.tv_notes_char_count);
        TextView tvSketchSummary  = view.findViewById(R.id.tv_sketch_summary);

        // Field sketch button
        view.findViewById(R.id.btn_open_field_sketch).setOnClickListener(v -> {
            startActivity(new android.content.Intent(requireContext(),
                    com.farm.seedadviosory.ui.fieldsketch.FieldSketchActivity.class));
        });

        // Restore saved notes
        if (vm.getFarmerNotes() != null && !vm.getFarmerNotes().isBlank()) {
            etNotes.setText(vm.getFarmerNotes());
        }

        etNotes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                int len = s.toString().trim().length();
                tvCount.setText(String.format(Locale.getDefault(), "%d / 500 characters", len));
                vm.setFarmerNotes(s.toString().trim());
            }
        });

        // Show sketch summary if present
        updateSketchSummary(tvSketchSummary);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh sketch summary when returning from FieldSketchActivity
        TextView tvSketchSummary = getView() != null ? getView().findViewById(R.id.tv_sketch_summary) : null;
        if (tvSketchSummary != null) updateSketchSummary(tvSketchSummary);
    }

    private void updateSketchSummary(TextView tvSketchSummary) {
        if (tvSketchSummary == null) return;
        String gridState = com.farm.seedadviosory.ui.fieldsketch.FieldSketchActivity
                .getSavedGridState(requireContext());
        String desc = com.farm.seedadviosory.ui.fieldsketch.FieldSketchActivity
                .toDescription(gridState);
        if (desc != null && !desc.isBlank()) {
            tvSketchSummary.setText("✓ " + desc);
            tvSketchSummary.setVisibility(View.VISIBLE);
        } else {
            tvSketchSummary.setVisibility(View.GONE);
        }
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private String buildLocation(RecommendationViewModel vm) {
        String loc = nz(vm.getDistrict()) + ", " + nz(vm.getState());
        if (vm.getVillage() != null && !vm.getVillage().isBlank()) {
            loc += " (" + vm.getVillage() + ")";
        }
        return loc;
    }

    private String buildSoil(RecommendationViewModel vm) {
        StringBuilder sb = new StringBuilder(nz(vm.getSoilType()));
        boolean any = false;
        if (notBlank(vm.getSoilPh()))       { sb.append(" · pH ").append(vm.getSoilPh()); any = true; }
        if (notBlank(vm.getNitrogen()))    { sb.append(any ? ", " : " · ").append("N ").append(vm.getNitrogen()); any = true; }
        if (notBlank(vm.getPhosphorus())) { sb.append(any ? ", " : " · ").append("P ").append(vm.getPhosphorus()); any = true; }
        if (notBlank(vm.getPotassium()))  { sb.append(any ? ", " : " · ").append("K ").append(vm.getPotassium()); }
        return sb.toString();
    }

    private String buildList(List<String> list) {
        if (list == null || list.isEmpty()) return "None";
        return String.join(", ", list);
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank() && !"I don't know".equalsIgnoreCase(s.trim());
    }

    private String nz(String s) {
        return (s == null || s.isBlank()) ? "—" : s;
    }

    private void addRow(LinearLayout parent, String label, String value) {
        View row = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_review_row, parent, false);
        ((TextView) row.findViewById(R.id.tv_review_label)).setText(label);
        ((TextView) row.findViewById(R.id.tv_review_value)).setText(value);
        parent.addView(row);
    }
}
