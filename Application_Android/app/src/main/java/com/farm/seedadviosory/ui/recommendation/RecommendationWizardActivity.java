package com.farm.seedadviosory.ui.recommendation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.ui.recommendation.wizard.*;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.PreferenceManager;
import com.farm.seedadviosory.utils.WizardDraftManager;

/**
 * Multi-step recommendation wizard using ViewPager2.
 * 6 steps: Location → Season → Soil → Water → Climate → Requirements
 */
public class RecommendationWizardActivity extends AppCompatActivity {

    private static final int TOTAL_STEPS = 8;

    private ViewPager2 viewPager;
    private ProgressBar progressBar;
    private TextView tvStepInfo, tvStepTitle;
    private Button btnBack, btnNext;
    private RecommendationViewModel viewModel;

    private final String[] stepTitles = new String[TOTAL_STEPS];

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recommendation_wizard);

        viewModel = new ViewModelProvider(this).get(RecommendationViewModel.class);

        // Initialize step titles from resources
        stepTitles[0] = getString(R.string.wizard_location_title);
        stepTitles[1] = getString(R.string.wizard_season_title);
        stepTitles[2] = getString(R.string.wizard_soil_title);
        stepTitles[3] = getString(R.string.wizard_water_title);
        stepTitles[4] = getString(R.string.wizard_climate_title);
        stepTitles[5] = getString(R.string.wizard_disease_history_title);
        stepTitles[6] = getString(R.string.wizard_requirements_title);
        stepTitles[7] = getString(R.string.wizard_review_title);

        // Set default location from profile
        PreferenceManager prefs = new PreferenceManager(this);
        viewModel.setState(prefs.getFarmerState());
        viewModel.setDistrict(prefs.getFarmerDistrict());

        String crop = getIntent().getStringExtra("crop");
        if (crop != null && !crop.isBlank()) {
            viewModel.setCrop(crop);
        }

        // Restore a saved draft (answers survive app close / back navigation)
        WizardDraftManager draftManager = new WizardDraftManager(this);
        WizardDraftManager.Draft draft = draftManager.load();
        if (draft != null) {
            if (crop == null || crop.isBlank()) {
                viewModel.setCrop(draft.crop);           // draft's crop when none specified
            }
            if (draft.state != null)            viewModel.setState(draft.state);
            if (draft.district != null)         viewModel.setDistrict(draft.district);
            if (draft.village != null)          viewModel.setVillage(draft.village);
            if (draft.season != null)           viewModel.setSeason(draft.season);
            if (draft.soilType != null)         viewModel.setSoilType(draft.soilType);
            if (draft.soilPh != null)          viewModel.setSoilPh(draft.soilPh);
            if (draft.soilDrainage != null)    viewModel.setSoilDrainage(draft.soilDrainage);
            if (draft.nitrogen != null)        viewModel.setNitrogen(draft.nitrogen);
            if (draft.phosphorus != null)      viewModel.setPhosphorus(draft.phosphorus);
            if (draft.potassium != null)       viewModel.setPotassium(draft.potassium);
            if (draft.waterAvailability != null) viewModel.setWaterAvailability(draft.waterAvailability);
            if (draft.climateRisks != null)   viewModel.setClimateRisks(draft.climateRisks);
            if (draft.diseaseHistory != null) viewModel.setDiseaseHistory(draft.diseaseHistory);
            if (draft.farmerDescription != null) viewModel.setFarmerDescription(draft.farmerDescription);
            if (draft.farmerNotes != null)     viewModel.setFarmerNotes(draft.farmerNotes);
            if (draft.maximumMaturityDays > 0) viewModel.setMaximumMaturityDays(draft.maximumMaturityDays);
            if (draft.purpose != null)         viewModel.setPurpose(draft.purpose);
            if (draft.priority != null)        viewModel.setPriority(draft.priority);
        }

        viewPager = findViewById(R.id.view_pager);
        progressBar = findViewById(R.id.progress_bar);
        tvStepInfo  = findViewById(R.id.tv_step_info);
        tvStepTitle = findViewById(R.id.tv_step_title);
        btnBack     = findViewById(R.id.btn_back);
        btnNext     = findViewById(R.id.btn_next);

        // Show crop name in header
        TextView tvCropLabel = findViewById(R.id.tv_crop_label);
        if (tvCropLabel != null && crop != null) {
            String display = crop.substring(0, 1).toUpperCase() + crop.substring(1).toLowerCase();
            tvCropLabel.setText(display + " Seed Recommendation");
        }

        // Setup ViewPager
        viewPager.setAdapter(new WizardPagerAdapter(this));
        viewPager.setUserInputEnabled(false); // Disable swipe

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                saveDraft();
                updateStepUI(position);
            }
        });

        btnBack.setOnClickListener(v -> {
            if (viewPager.getCurrentItem() > 0) {
                viewPager.setCurrentItem(viewPager.getCurrentItem() - 1);
            } else {
                finish();
            }
        });

        btnNext.setOnClickListener(v -> {
            int current = viewPager.getCurrentItem();
            if (current < TOTAL_STEPS - 1) {
                viewPager.setCurrentItem(current + 1);
            } else {
                // Final step - submit
                submitRecommendation();
            }
        });

        updateStepUI(0);
    }

    private void updateStepUI(int position) {
        tvStepInfo.setText(getString(R.string.step_format, position + 1, TOTAL_STEPS));
        tvStepTitle.setText(stepTitles[position]);
        progressBar.setMax(TOTAL_STEPS);
        progressBar.setProgress(position + 1);

        btnBack.setText(position == 0 ? "✕" : getString(R.string.btn_back));

        if (position == TOTAL_STEPS - 1) {
            btnNext.setText(getString(R.string.btn_find_seeds));
        } else {
            btnNext.setText(getString(R.string.btn_next));
        }
    }

    private void submitRecommendation() {
        // Draft is no longer needed once the farmer submits
        new WizardDraftManager(this).clear();

        // Merge field sketch description into farmerNotes
        String notes = viewModel.getFarmerNotes();
        String sketchDesc = com.farm.seedadviosory.ui.fieldsketch.FieldSketchActivity
                .toDescription(com.farm.seedadviosory.ui.fieldsketch.FieldSketchActivity
                        .getSavedGridState(this));
        if (sketchDesc != null && !sketchDesc.isBlank()) {
            notes = (notes != null && !notes.isBlank())
                    ? notes + "\n\n" + sketchDesc
                    : sketchDesc;
        }

        PreferenceManager prefs = new PreferenceManager(this);
        Intent intent = new Intent(this, RecommendationLoadingActivity.class);

        // Pass wizard data via intent extras
        intent.putExtra("crop", viewModel.getCrop());
        intent.putExtra("state", viewModel.getState());
        intent.putExtra("district", viewModel.getDistrict());
        intent.putExtra("village", viewModel.getVillage());
        intent.putExtra("season", viewModel.getSeason());
        intent.putExtra("soilType", viewModel.getSoilType());
        intent.putExtra("soilPh", viewModel.getSoilPh());
        intent.putExtra("soilDrainage", viewModel.getSoilDrainage());
        intent.putExtra("nitrogen", viewModel.getNitrogen());
        intent.putExtra("phosphorus", viewModel.getPhosphorus());
        intent.putExtra("potassium", viewModel.getPotassium());
        intent.putStringArrayListExtra("diseaseHistory",
                new java.util.ArrayList<>(viewModel.getDiseaseHistory()));
        intent.putExtra("farmerNotes", notes);  // ← merged notes with sketch
        intent.putExtra("waterAvailability", viewModel.getWaterAvailability());
        intent.putExtra("maximumMaturityDays", viewModel.getMaximumMaturityDays());
        intent.putExtra("purpose", viewModel.getPurpose());
        intent.putExtra("priority", viewModel.getPriority());
        intent.putExtra("farmerDescription", viewModel.getFarmerDescription());
        intent.putStringArrayListExtra("climateRisks",
                new java.util.ArrayList<>(viewModel.getClimateRisks()));
        intent.putExtra("language", prefs.getLanguage());

        startActivity(intent);
    }

    public RecommendationViewModel getWizardViewModel() {
        return viewModel;
    }

    // ----------------------------------------------------------------
    // Draft persistence
    // ----------------------------------------------------------------

    /** Snapshot the wizard state into the draft store. */
    private void saveDraft() {
        new WizardDraftManager(this).save(WizardDraftManager.fromState(
                viewModel.getCrop(),
                viewModel.getState(),
                viewModel.getDistrict(),
                viewModel.getVillage(),
                viewModel.getSeason(),
                viewModel.getSoilType(),
                viewModel.getSoilPh(),
                viewModel.getSoilDrainage(),
                viewModel.getNitrogen(),
                viewModel.getPhosphorus(),
                viewModel.getPotassium(),
                viewModel.getWaterAvailability(),
                viewModel.getClimateRisks(),
                viewModel.getDiseaseHistory(),
                viewModel.getFarmerDescription(),
                viewModel.getFarmerNotes(),
                viewModel.getMaximumMaturityDays(),
                viewModel.getPurpose(),
                viewModel.getPriority()
        ));
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Catch the back-press / app-close case
        saveDraft();
    }

    /**
     * Adapter for wizard step fragments.
     */
    private static class WizardPagerAdapter extends FragmentStateAdapter {

        public WizardPagerAdapter(AppCompatActivity activity) {
            super(activity);
        }

        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 0: return new WizardLocationFragment();
                case 1: return new WizardSeasonFragment();
                case 2: return new WizardSoilFragment();
                case 3: return new WizardWaterFragment();
                case 4: return new WizardClimateFragment();
                case 5: return new WizardDiseaseHistoryFragment();
                case 6: return new WizardRequirementsFragment();
                case 7: return new WizardReviewFragment();
                default: return new WizardLocationFragment();
            }
        }

        @Override
        public int getItemCount() {
            return TOTAL_STEPS;
        }
    }
}
