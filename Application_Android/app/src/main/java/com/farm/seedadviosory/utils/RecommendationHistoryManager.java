package com.farm.seedadviosory.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.farm.seedadviosory.data.model.RecommendationResponse;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Stores the farmer's recommendation history locally.
 *
 * Each entry keeps the full response JSON so the complete results
 * screen (including evidence and AI advisory) can be re-opened later.
 * A maximum of MAX_ENTRIES entries is kept — oldest are dropped first.
 */
public class RecommendationHistoryManager {

    private static final String PREF_NAME = "recommendation_history";
    private static final String KEY_ENTRIES = "entries_json";
    private static final int MAX_ENTRIES = 20;

    public static class HistoryEntry {
        public long id;              // timestamp millis at save time
        public String crop;
        public String date;          // human readable
        public String location;      // district, state
        public String season;
        public int varietyCount;
        public String responseJson; // full RecommendationResponse
    }

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public RecommendationHistoryManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Save a completed recommendation. Returns true on success.
     */
    public boolean save(String crop, String responseJson) {
        if (responseJson == null || responseJson.isBlank()) return false;

        try {
            RecommendationResponse response = gson.fromJson(responseJson, RecommendationResponse.class);
            HistoryEntry entry = new HistoryEntry();
            entry.id = System.currentTimeMillis();
            entry.crop = crop != null ? crop.substring(0, 1).toUpperCase() + crop.substring(1).toLowerCase() : "Unknown";
            entry.date = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(entry.id));

            String location = "—";
            if (response != null && response.getRequest() != null) {
                String district = response.getRequest().getDistrict();
                String state = response.getRequest().getState();
                if (district != null && !district.isBlank() && state != null && !state.isBlank()) {
                    location = district + ", " + state;
                } else if (state != null && !state.isBlank()) {
                    location = state;
                }
                entry.season = response.getRequest().getSeason() != null
                        ? response.getRequest().getSeason() : "—";
            } else {
                entry.season = "—";
            }
            entry.location = location;
            entry.varietyCount = (response != null && response.getRecommendations() != null)
                    ? response.getRecommendations().size() : 0;
            entry.responseJson = responseJson;

            List<HistoryEntry> entries = getEntries();
            entries.add(0, entry);
            while (entries.size() > MAX_ENTRIES) {
                entries.remove(entries.size() - 1);
            }

            prefs.edit().putString(KEY_ENTRIES, gson.toJson(entries)).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Get all saved history entries, newest first.
     */
    public List<HistoryEntry> getEntries() {
        String json = prefs.getString(KEY_ENTRIES, "[]");
        try {
            Type type = new TypeToken<List<HistoryEntry>>() {}.getType();
            List<HistoryEntry> entries = gson.fromJson(json, type);
            return entries != null ? entries : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * Get a single entry's response JSON by id.
     */
    public String getResponseJson(long id) {
        for (HistoryEntry entry : getEntries()) {
            if (entry.id == id) return entry.responseJson;
        }
        return null;
    }

    /**
     * Delete a single entry by id.
     */
    public void delete(long id) {
        List<HistoryEntry> entries = getEntries();
        List<HistoryEntry> kept = new ArrayList<>();
        for (HistoryEntry entry : entries) {
            if (entry.id != id) kept.add(entry);
        }
        prefs.edit().putString(KEY_ENTRIES, gson.toJson(kept)).apply();
    }

    /**
     * Clear all history.
     */
    public void clearAll() {
        prefs.edit().remove(KEY_ENTRIES).apply();
    }
}
