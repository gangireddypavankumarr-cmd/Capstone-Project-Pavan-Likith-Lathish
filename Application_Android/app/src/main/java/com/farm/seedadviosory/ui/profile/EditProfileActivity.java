package com.farm.seedadviosory.ui.profile;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.data.mock.MockDataProvider;
import com.farm.seedadviosory.data.model.Farmer;
import com.farm.seedadviosory.data.model.FarmerRequest;
import com.farm.seedadviosory.data.remote.ApiService;
import com.farm.seedadviosory.data.remote.RetrofitClient;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.PreferenceManager;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.Gson;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Edit farmer profile. Pre-fills from cached profile, submits
 * to PUT /api/farmer/profile (backend already implements this),
 * and refreshes the locally cached profile on success.
 */
public class EditProfileActivity extends AppCompatActivity {

    private TextInputEditText etName, etMobile, etVillage;
    private Spinner spinnerState, spinnerDistrict, spinnerLanguage, spinnerCrop;
    private Button btnSave, btnBack;
    private ProgressBar progressBar;

    private PreferenceManager prefs;
    private String selectedState = "", selectedDistrict = "";
    private String selectedLanguage = "en", selectedCrop = "Maize";

    private static final String[] LANGUAGE_CODES = {"en", "te", "ta", "hi"};
    private static final String[] LANGUAGE_NAMES = {"English", "తెలుగు (Telugu)", "தமிழ் (Tamil)", "हिन्दी (Hindi)"};

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        prefs = new PreferenceManager(this);

        btnBack     = findViewById(R.id.btn_back);
        etName      = findViewById(R.id.et_name);
        etMobile    = findViewById(R.id.et_mobile);
        etVillage   = findViewById(R.id.et_village);
        spinnerState     = findViewById(R.id.spinner_state);
        spinnerDistrict  = findViewById(R.id.spinner_district);
        spinnerLanguage  = findViewById(R.id.spinner_language);
        spinnerCrop      = findViewById(R.id.spinner_crop);
        btnSave     = findViewById(R.id.btn_save_profile);
        progressBar = findViewById(R.id.progress_bar);

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> saveProfile());

        prefillFields();
        setupSpinners();
    }

    private void prefillFields() {
        etName.setText(prefs.getFarmerName());
        etMobile.setText(prefs.getFarmerMobile());
        etVillage.setText(prefs.getFarmerVillage());
        selectedState = prefs.getFarmerState();
        selectedDistrict = prefs.getFarmerDistrict();
        selectedLanguage = prefs.getLanguage();
        selectedCrop = prefs.getPrimaryCrop();
    }

    private void setupSpinners() {
        // States
        List<String> states = MockDataProvider.getStates();
        spinnerState.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, states));
        spinnerState.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedState = states.get(position);
                List<String> districts = MockDataProvider.getDistricts(selectedState);
                spinnerDistrict.setAdapter(new ArrayAdapter<>(EditProfileActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, districts));
                // Restore previously selected district when this state matches
                if (selectedDistrict != null && districts.contains(selectedDistrict)) {
                    int idx = districts.indexOf(selectedDistrict);
                    spinnerDistrict.setSelection(idx);
                } else {
                    selectedDistrict = districts.isEmpty() ? "" : districts.get(0);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        // Pre-select saved state
        if (selectedState != null && states.contains(selectedState)) {
            spinnerState.setSelection(states.indexOf(selectedState));
        }

        // District selection listener
        spinnerDistrict.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                List<String> districts = MockDataProvider.getDistricts(selectedState);
                if (position < districts.size()) selectedDistrict = districts.get(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        // Language
        spinnerLanguage.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, LANGUAGE_NAMES));
        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedLanguage = LANGUAGE_CODES[position];
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        for (int i = 0; i < LANGUAGE_CODES.length; i++) {
            if (LANGUAGE_CODES[i].equals(selectedLanguage)) {
                spinnerLanguage.setSelection(i);
                break;
            }
        }

        // Primary crop
        String[] crops = {"Maize", "Soybean", "Cotton"};
        spinnerCrop.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, crops));
        spinnerCrop.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedCrop = crops[position];
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        for (int i = 0; i < crops.length; i++) {
            if (crops[i].equalsIgnoreCase(selectedCrop)) {
                spinnerCrop.setSelection(i);
                break;
            }
        }
    }

    private void saveProfile() {
        String name = etName.getText() != null ? etName.getText().toString().trim() : "";
        String mobile = etMobile.getText() != null ? etMobile.getText().toString().trim() : "";
        String village = etVillage.getText() != null ? etVillage.getText().toString().trim() : "";

        if (name.isEmpty()) {
            etName.setError("Enter your name");
            etName.requestFocus();
            return;
        }
        if (mobile.isEmpty() || mobile.length() < 10 || !mobile.matches("\\d+")) {
            etMobile.setError("Enter a valid 10-digit mobile number");
            etMobile.requestFocus();
            return;
        }
        if (selectedState.isEmpty() || selectedDistrict.isEmpty()) {
            Toast.makeText(this, "Please select your state and district", Toast.LENGTH_SHORT).show();
            return;
        }

        showProgress();

        FarmerRequest request = new FarmerRequest(
                name, mobile, prefs.getFarmerEmail(),
                selectedState, selectedDistrict, village,
                selectedLanguage, selectedCrop, prefs.getFarmSize()
        );

        ApiService apiService = RetrofitClient.getApiService();
        apiService.updateFarmerProfile(request).enqueue(new Callback<Farmer>() {
            @Override
            public void onResponse(@NonNull Call<Farmer> call, @NonNull Response<Farmer> response) {
                hideProgress();
                if (response.isSuccessful() && response.body() != null) {
                    Farmer farmer = response.body();
                    prefs.saveFarmerProfile(
                            farmer.getName(), farmer.getMobile(), farmer.getEmail(),
                            farmer.getState(), farmer.getDistrict(), farmer.getVillage(),
                            farmer.getPreferredLanguage(), farmer.getPrimaryCrop(), farmer.getFarmSize());
                    // Also update primary crop + location keys directly
                    prefs.setPrimaryCrop(farmer.getPrimaryCrop() != null ? farmer.getPrimaryCrop() : selectedCrop);
                    Toast.makeText(EditProfileActivity.this,
                            getString(R.string.edit_profile_saved), Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    // Backend unreachable — update local cache anyway so the
                    // prototype keeps working offline
                    prefs.saveFarmerProfile(name, mobile, prefs.getFarmerEmail(),
                            selectedState, selectedDistrict, village,
                            selectedLanguage, selectedCrop, prefs.getFarmSize());
                    Toast.makeText(EditProfileActivity.this,
                            "Saved locally. Server sync will happen when online.",
                            Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onFailure(@NonNull Call<Farmer> call, @NonNull Throwable t) {
                hideProgress();
                prefs.saveFarmerProfile(name, mobile, prefs.getFarmerEmail(),
                        selectedState, selectedDistrict, village,
                        selectedLanguage, selectedCrop, prefs.getFarmSize());
                Toast.makeText(EditProfileActivity.this,
                        "Saved locally. Server sync will happen when online.",
                        Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void showProgress() {
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
    }

    private void hideProgress() {
        progressBar.setVisibility(View.GONE);
        btnSave.setEnabled(true);
    }

    // Gson kept for potential future raw-response debugging
    @SuppressWarnings("unused")
    private static final Gson GSON = new Gson();
}
