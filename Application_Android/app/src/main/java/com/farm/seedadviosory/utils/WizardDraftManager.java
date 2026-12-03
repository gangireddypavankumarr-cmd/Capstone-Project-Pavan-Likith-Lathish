package com.farm.seedadviosory.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.List;

/**
 * Persists an in-progress recommendation wizard as a draft.
 *
 * The wizard saves its state on every step change; when the farmer
 * reopens the wizard (app closed, back navigation, crash), the
 * previously entered answers are restored. The draft is cleared
 * when a recommendation is successfully submitted.
 */
public class WizardDraftManager {

    private static final String PREF_NAME = "wizard_draft";
    private static final String KEY_DRAFT = "draft_json";

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public WizardDraftManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static class Draft {
        public String crop, state, district, village, season;
        public String soilType, soilPh, soilDrainage, nitrogen, phosphorus, potassium;
        public String waterAvailability, farmerDescription, farmerNotes;
        public List<String> climateRisks;
        public List<String> diseaseHistory;
        public int maximumMaturityDays;
        public String purpose, priority;
        public long savedAt;
    }

    /** Save the current wizard state as the draft. */
    public void save(Draft draft) {
        if (draft == null) return;
        draft.savedAt = System.currentTimeMillis();
        prefs.edit().putString(KEY_DRAFT, gson.toJson(draft)).apply();
    }

    /** Return the saved draft, or null if none exists. */
    public Draft load() {
        String json = prefs.getString(KEY_DRAFT, null);
        if (json == null) return null;
        try {
            Draft draft = gson.fromJson(json, Draft.class);
            return (draft != null && draft.crop != null) ? draft : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** True when a non-empty draft exists. */
    public boolean exists() {
        return load() != null;
    }

    /** Remove the draft (called after successful submit). */
    public void clear() {
        prefs.edit().remove(KEY_DRAFT).apply();
    }

    /** Convenience: build a Draft from the wizard ViewModel fields. */
    public static Draft fromState(String crop, String state, String district, String village,
                                   String season, String soilType, String soilPh,
                                   String soilDrainage, String nitrogen, String phosphorus,
                                   String potassium, String waterAvailability,
                                   List<String> climateRisks, List<String> diseaseHistory,
                                   String farmerDescription, String farmerNotes,
                                   int maximumMaturityDays,
                                   String purpose, String priority) {
        Draft d = new Draft();
        d.crop = crop;
        d.state = state;
        d.district = district;
        d.village = village;
        d.season = season;
        d.soilType = soilType;
        d.soilPh = soilPh;
        d.soilDrainage = soilDrainage;
        d.nitrogen = nitrogen;
        d.phosphorus = phosphorus;
        d.potassium = potassium;
        d.waterAvailability = waterAvailability;
        d.climateRisks = climateRisks;
        d.diseaseHistory = diseaseHistory;
        d.farmerDescription = farmerDescription;
        d.farmerNotes = farmerNotes;
        d.maximumMaturityDays = maximumMaturityDays;
        d.purpose = purpose;
        d.priority = priority;
        return d;
    }

    // Kept for potential future list serialization needs
    @SuppressWarnings("unused")
    private static List<String> fromJsonArray(JsonArray array) {
        Type type = new TypeToken<List<String>>() {}.getType();
        return new Gson().fromJson(array, type);
    }

    @SuppressWarnings("unused")
    private static JsonArray toJsonArray(List<String> list) {
        JsonArray array = new JsonArray();
        if (list != null) for (String s : list) array.add(s);
        return array;
    }
}
