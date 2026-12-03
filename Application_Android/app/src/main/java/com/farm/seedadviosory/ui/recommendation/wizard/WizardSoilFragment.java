package com.farm.seedadviosory.ui.recommendation.wizard;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.ui.recommendation.RecommendationViewModel;
import com.farm.seedadviosory.ui.recommendation.RecommendationWizardActivity;
import com.google.android.material.textfield.TextInputEditText;

public class WizardSoilFragment extends Fragment {

    private LinearLayout selectedCard;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wizard_soil, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecommendationViewModel vm = ((RecommendationWizardActivity) requireActivity()).getWizardViewModel();

        int[] ids = {R.id.card_red, R.id.card_black, R.id.card_alluvial,
                R.id.card_sandy, R.id.card_loamy, R.id.card_other};
        String[] soils = {"Red Soil", "Black Soil", "Alluvial Soil",
                "Sandy Soil", "Loamy Soil", "Other"};

        for (int i = 0; i < ids.length; i++) {
            LinearLayout card = view.findViewById(ids[i]);
            final String soil = soils[i];
            card.setOnClickListener(v -> selectSoil(card, soil, vm));
            if (soil.equals(vm.getSoilType())) selectSoil(card, soil, vm);
        }

        // ---- Optional soil chemistry (from the farmer's soil health card) ----
        TextInputEditText etPh  = view.findViewById(R.id.et_soil_ph);
        TextInputEditText etN   = view.findViewById(R.id.et_nitrogen);
        TextInputEditText etP   = view.findViewById(R.id.et_phosphorus);
        TextInputEditText etK   = view.findViewById(R.id.et_potassium);

        // Restore any draft values
        if (vm.getSoilPh() != null)      etPh.setText(vm.getSoilPh());
        if (vm.getNitrogen() != null)   etN.setText(vm.getNitrogen());
        if (vm.getPhosphorus() != null) etP.setText(vm.getPhosphorus());
        if (vm.getPotassium() != null)  etK.setText(vm.getPotassium());

        watch(etPh, v -> vm.setSoilPh(v));
        watch(etN,  v -> vm.setNitrogen(v));
        watch(etP,  v -> vm.setPhosphorus(v));
        watch(etK,  v -> vm.setPotassium(v));

        // "I don't know" clears the optional fields
        Button btnDontKnow = view.findViewById(R.id.btn_soil_dont_know);
        btnDontKnow.setOnClickListener(v -> {
            etPh.setText("");
            etN.setText("");
            etP.setText("");
            etK.setText("");
            vm.setSoilPh("");
            vm.setNitrogen("");
            vm.setPhosphorus("");
            vm.setPotassium("");
        });

        // ---- Soil Drainage ----
        // 4 cards mapping to drain speed labels (the string is what goes to the backend)
        int[] drainIds = {R.id.card_drainage_quick, R.id.card_drainage_moderate,
                          R.id.card_drainage_slow,  R.id.card_drainage_very_slow};
        String[] drainValues = {"Quick (1-2 days)", "Moderate (3-4 days)",
                                "Slow (5-7 days)",  "Very Slow (8+ days)"};

        for (int i = 0; i < drainIds.length; i++) {
            LinearLayout card = view.findViewById(drainIds[i]);
            final String val = drainValues[i];
            card.setOnClickListener(v -> selectDrainage(drainIds, drainValues, view, val, vm));
        }
        // Restore saved choice
        if (vm.getSoilDrainage() != null && !vm.getSoilDrainage().isBlank()) {
            selectDrainage(drainIds, drainValues, view, vm.getSoilDrainage(), vm);
        }
    }

    private LinearLayout selectedDrainCard;

    private void selectDrainage(int[] ids, String[] vals, View root,
                                 String selected, RecommendationViewModel vm) {
        for (int i = 0; i < ids.length; i++) {
            LinearLayout card = root.findViewById(ids[i]);
            card.setSelected(vals[i].equals(selected));
        }
        selectedDrainCard = root.findViewWithTag(selected); // tag unused but harmless
        vm.setSoilDrainage(selected);
    }

    private void selectSoil(LinearLayout card, String soil, RecommendationViewModel vm) {
        if (selectedCard != null) selectedCard.setSelected(false);
        card.setSelected(true);
        selectedCard = card;
        vm.setSoilType(soil);
    }

    /** Text watcher that pushes the field value into the ViewModel on every change. */
    private void watch(TextInputEditText input, java.util.function.Consumer<String> setter) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                setter.accept(s.toString().trim());
            }
        });
    }
}
