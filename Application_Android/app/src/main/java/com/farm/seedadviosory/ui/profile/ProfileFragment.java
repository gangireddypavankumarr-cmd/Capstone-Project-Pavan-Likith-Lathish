package com.farm.seedadviosory.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.config.AppConfig;
import com.farm.seedadviosory.ui.about.HowItWorksActivity;
import com.farm.seedadviosory.ui.auth.LanguageSelectionActivity;
import com.farm.seedadviosory.ui.auth.LoginActivity;
import com.farm.seedadviosory.utils.PreferenceManager;

public class ProfileFragment extends Fragment {

    @Nullable
    private View rootView;
    private PreferenceManager prefs;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_profile, container, false);
        return rootView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = new PreferenceManager(requireContext());

        populateProfile();

        // Edit Profile
        view.findViewById(R.id.btn_edit_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        // Recommendation History
        view.findViewById(R.id.btn_history).setOnClickListener(v ->
                startActivity(new Intent(requireContext(),
                        com.farm.seedadviosory.ui.recommendation.HistoryActivity.class)));

        // Saved Varieties / Shortlist
        view.findViewById(R.id.btn_shortlist).setOnClickListener(v ->
                startActivity(new Intent(requireContext(),
                        com.farm.seedadviosory.ui.recommendation.ShortlistActivity.class)));

        // Settings
        View btnSettings = view.findViewById(R.id.btn_settings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.farm.seedadviosory.ui.settings.SettingsActivity.class)));
        }

        // Change Language — restart app stack so locale applies everywhere
        view.findViewById(R.id.btn_change_language).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), LanguageSelectionActivity.class);
            intent.putExtra("from_settings", true);
            startActivity(intent);
        });

        // About
        view.findViewById(R.id.btn_about).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), com.farm.seedadviosory.ui.about.AboutActivity.class)));

        // Logout
        Button btnLogout = view.findViewById(R.id.btn_logout);
        btnLogout.setOnClickListener(v -> {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut();
            prefs.clearAll();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh after Edit Profile changes
        if (rootView != null && prefs != null) {
            populateProfile();
        }
    }

    private void populateProfile() {
        View view = rootView;
        ((TextView) view.findViewById(R.id.tv_farmer_name)).setText(prefs.getFarmerName());
        ((TextView) view.findViewById(R.id.tv_farmer_mobile)).setText(prefs.getFarmerMobile());
        ((TextView) view.findViewById(R.id.tv_farmer_email)).setText(prefs.getFarmerEmail());
        ((TextView) view.findViewById(R.id.tv_farmer_location)).setText(
                prefs.getFarmerDistrict() + ", " + prefs.getFarmerState());
        ((TextView) view.findViewById(R.id.tv_primary_crop)).setText(prefs.getPrimaryCrop());
        ((TextView) view.findViewById(R.id.tv_app_version)).setText(
                "FarmerAware v" + AppConfig.APP_VERSION);
    }
}
