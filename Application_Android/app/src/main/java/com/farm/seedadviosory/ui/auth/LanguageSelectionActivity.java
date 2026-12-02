package com.farm.seedadviosory.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.RadioGroup;

import androidx.appcompat.app.AppCompatActivity;

import com.farm.seedadviosory.R;
import com.farm.seedadviosory.ui.main.MainActivity;
import com.farm.seedadviosory.utils.LocaleHelper;
import com.farm.seedadviosory.utils.PreferenceManager;

/**
 * Language selection screen — shown on first launch or invoked from Settings.
 */
public class LanguageSelectionActivity extends AppCompatActivity {

    private RadioGroup radioGroup;
    private boolean fromSettings = false;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_language_selection);

        fromSettings = getIntent().getBooleanExtra("from_settings", false);

        radioGroup = findViewById(R.id.radio_group_language);
        Button btnContinue = findViewById(R.id.btn_continue);

        // Pre-select the currently saved language
        PreferenceManager prefs = new PreferenceManager(this);
        String current = prefs.getLanguage();
        switch (current) {
            case "te": radioGroup.check(R.id.radio_telugu); break;
            case "ta": radioGroup.check(R.id.radio_tamil);  break;
            case "hi": radioGroup.check(R.id.radio_hindi);  break;
            default:   radioGroup.check(R.id.radio_english); break;
        }

        btnContinue.setOnClickListener(v -> {
            String selectedLanguage = getSelectedLanguage();
            LocaleHelper.setLocale(this, selectedLanguage);
            prefs.setLanguageSelected(true);

            if (fromSettings) {
                // Restart the entire app so every activity picks up the new locale
                Intent intent = new Intent(this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            } else {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
            finish();
        });
    }

    private String getSelectedLanguage() {
        int checkedId = radioGroup.getCheckedRadioButtonId();
        if (checkedId == R.id.radio_telugu) return "te";
        if (checkedId == R.id.radio_tamil)  return "ta";
        if (checkedId == R.id.radio_hindi)  return "hi";
        return "en";
    }
}
