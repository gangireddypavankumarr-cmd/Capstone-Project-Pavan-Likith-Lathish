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
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Persists a farmer's saved / bookmarked varieties.
 *
 * Each saved entry stores the full item JSON so the farmer can review
 * complete details even without an internet connection. Max 30 entries.
 */
public class VarietyShortlistManager {

    private static final String PREF_NAME  = "variety_shortlist";
    private static final String KEY_LIST   = "shortlist_json";
    private static final int    MAX_ITEMS  = 30;

    public static class ShortlistEntry {
        public String id;              // varietyId
        public String crop;
        public String varietyName;
        public String category;
        public String maturityDays;
        public String yieldRange;
        public String suitability;
        public int    confidenceStars;
        public String savedAt;         // human readable
        public String itemJson;        // full RecommendationResponse.RecommendationItem
    }

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public VarietyShortlistManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // ----------------------------------------------------------------
    // Public API
    // ----------------------------------------------------------------

    public boolean isBookmarked(String varietyId) {
        for (ShortlistEntry e : getAll()) {
            if (varietyId != null && varietyId.equals(e.id)) return true;
        }
        return false;
    }

    public boolean toggle(String crop, RecommendationResponse.RecommendationItem item,
                           int confidenceStars) {
        if (item == null) return false;
        String id = item.getVarietyId();

        List<ShortlistEntry> list = getAll();
        // Remove if already there
        Iterator<ShortlistEntry> it = list.iterator();
        while (it.hasNext()) {
            if (id != null && id.equals(it.next().id)) {
                it.remove();
                save(list);
                return false;  // was bookmarked, now removed
            }
        }

        // Add new entry at the front
        ShortlistEntry entry = new ShortlistEntry();
        entry.id              = id;
        entry.crop            = crop;
        entry.varietyName     = item.getVarietyName();
        entry.category        = item.getCategory();
        entry.maturityDays    = item.getMaturityDays();
        entry.yieldRange      = item.getYieldRange();
        entry.suitability     = item.getSuitability();
        entry.confidenceStars = confidenceStars;
        entry.savedAt         = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                                    .format(new Date());
        entry.itemJson        = gson.toJson(item);

        list.add(0, entry);
        while (list.size() > MAX_ITEMS) list.remove(list.size() - 1);
        save(list);
        return true;  // newly bookmarked
    }

    public List<ShortlistEntry> getAll() {
        String json = prefs.getString(KEY_LIST, "[]");
        try {
            Type type = new TypeToken<List<ShortlistEntry>>() {}.getType();
            List<ShortlistEntry> list = gson.fromJson(json, type);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void remove(String varietyId) {
        List<ShortlistEntry> list = getAll();
        list.removeIf(e -> varietyId != null && varietyId.equals(e.id));
        save(list);
    }

    public void clearAll() {
        prefs.edit().remove(KEY_LIST).apply();
    }

    private void save(List<ShortlistEntry> list) {
        prefs.edit().putString(KEY_LIST, gson.toJson(list)).apply();
    }
}
