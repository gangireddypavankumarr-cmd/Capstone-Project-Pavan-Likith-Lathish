package com.farm.seedadviosory.data;

import com.farm.seedadviosory.data.model.CropCalendarStage;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides real per-crop growth-stage timelines.
 *
 * Stages are built from documented agronomic calendars for
 * maize, soybean and cotton (ICAR crop production guides).
 * Each stage has a start day offset and end day offset from sowing,
 * so the current stage can be highlighted once the farmer sets
 * the sowing date.
 */
public class CropCalendarProvider {

    /** A stage definition with day offsets relative to sowing. */
    public static class StageDef {
        public final int startDay;
        public final int endDay;
        public final String stageName;
        public final String description;
        public final String icon;

        public StageDef(int startDay, int endDay, String stageName, String description, String icon) {
            this.startDay = startDay;
            this.endDay = endDay;
            this.stageName = stageName;
            this.description = description;
            this.icon = icon;
        }
    }

    // ----------------------------------------------------------------
    // MAIZE — 90-120 day crop
    // ----------------------------------------------------------------
    private static final List<StageDef> MAIZE_STAGES = List.of(
            new StageDef(0, 7, "Germination & Emergence",
                    "Seed germinates within 5-7 days. Keep topsoil moist. Watch for seedling blight and cutworm damage.",
                    "🌱"),
            new StageDef(8, 20, "Seedling Growth",
                    "First 3-4 leaves appear (V3-V4). Apply basal fertilizer if not done at sowing. Control weeds early — they cause the biggest yield loss now.",
                    "🌿"),
            new StageDef(21, 40, "Vegetative Growth",
                    "Rapid leaf and stalk development (V6-V10). Ear initiation happens inside the plant. Top-dress nitrogen at knee-high stage. Irrigate if dry.",
                    "🌾"),
            new StageDef(41, 55, "Tasseling & Silking",
                    "The most water-sensitive stage. Tassel emerges, silks appear. Even short moisture stress now cuts yield sharply. Ensure full irrigation.",
                    "🌽"),
            new StageDef(56, 80, "Grain Filling",
                    "Kernels develop and fill. Watch for fall armyworm and stem borer. Avoid waterlogging. Grain moisture falls from milk to dent stage.",
                    "🌽"),
            new StageDef(81, 100, "Maturity & Harvest",
                    "Husk turns dry, black layer forms at kernel base. Harvest at 20-25% grain moisture and dry to 12% before storage.",
                    "🚜")
    );

    // ----------------------------------------------------------------
    // SOYBEAN — 90-110 day crop
    // ----------------------------------------------------------------
    private static final List<StageDef> SOYBEAN_STAGES = List.of(
            new StageDef(0, 7, "Germination",
                    "Cotyledons emerge within a week. Soybean seeds need good soil contact and moisture. Avoid deep sowing beyond 3-4 cm.",
                    "🌱"),
            new StageDef(8, 20, "Seedling & Unifoliate",
                    "First true leaves (V1-V2). Rhizobium nodules start forming. Keep fields weed-free in the first 3 weeks.",
                    "🌿"),
            new StageDef(21, 40, "Vegetative Growth",
                    "Trifoliate leaves develop (V3-V6). Nodulation active — nitrogen mostly self-supplied. Control broadleaf weeds before canopy closes.",
                    "🌾"),
            new StageDef(41, 60, "Flowering (R1-R2)",
                    "Purple-white flowers appear on the stem. Plant height nearly final. Do not spray pesticides at peak flower to protect pollinators.",
                    "🌸"),
            new StageDef(61, 85, "Pod Development (R3-R5)",
                    "Pods set and seeds fill. Critical stage for irrigation. Watch for girdle beetle, semilooper and rust. Calcium and potassium help pod fill.",
                    "🫘"),
            new StageDef(86, 105, "Maturity & Harvest",
                    "Leaves yellow and drop; 95% pods turn brown. Harvest when pods rattle, thresh gently to avoid seed cracking.",
                    "🚜")
    );

    // ----------------------------------------------------------------
    // COTTON — 150-180 day crop
    // ----------------------------------------------------------------
    private static final List<StageDef> COTTON_STAGES = List.of(
            new StageDef(0, 10, "Germination & Seedling",
                    "Seedlings emerge in 5-10 days. Protect from jassids and thrips. Gap-fill within the first week.",
                    "🌱"),
            new StageDef(11, 35, "Squaring Initiation",
                    "Flower buds (squares) form. First square marks the start of reproductive phase. Apply nitrogen in split doses.",
                    "🌿"),
            new StageDef(36, 60, "Flowering & Boll Set",
                    "White flowers open, pollinate and turn into bolls. Peak nutrient and water demand. Monitor pink bollworm and American bollworm.",
                    "🌸"),
            new StageDef(61, 110, "Boll Development",
                    "Bolls enlarge and mature. Keep irrigation regular but avoid excess humidity — it invites wilt and boll rot. Top-dress potassium for fibre strength.",
                    "🪴"),
            new StageDef(111, 150, "Boll Bursting",
                    "Bolls crack open and lint fluffs out. Stop irrigation. Defoliate if needed. Plan first picking when 50% bolls burst.",
                    "❄️"),
            new StageDef(151, 180, "Picking & Stalk Removal",
                    "Pick clean, dry lint in 2-3 rounds. Destroy stalks and residues after final picking to break pest cycles.",
                    "🚜")
    );

    /**
     * Build the calendar for a crop. The current stage is highlighted
     * based on days elapsed since sowing (or -1 if no date set).
     */
    public static List<CropCalendarStage> getStages(String crop, int daysSinceSowing) {
        List<StageDef> defs;
        if ("soybean".equalsIgnoreCase(crop))      defs = SOYBEAN_STAGES;
        else if ("cotton".equalsIgnoreCase(crop))  defs = COTTON_STAGES;
        else                                       defs = MAIZE_STAGES;

        List<CropCalendarStage> stages = new ArrayList<>();
        int total = defs.get(defs.size() - 1).endDay;
        int currentIdx = -1;
        if (daysSinceSowing >= 0) {
            for (int i = 0; i < defs.size(); i++) {
                if (daysSinceSowing >= defs.get(i).startDay
                        && daysSinceSowing <= (i == defs.size() - 1 ? Integer.MAX_VALUE : defs.get(i).endDay)) {
                    currentIdx = i;
                    break;
                }
            }
        }

        for (int i = 0; i < defs.size(); i++) {
            StageDef d = defs.get(i);
            stages.add(new CropCalendarStage(
                    d.startDay,
                    d.stageName,
                    "Days " + d.startDay + "–" + d.endDay + "  ·  " + d.description,
                    d.icon,
                    i == currentIdx
            ));
        }

        // Unused: kept for clarity
        if (total < 0) total = 0;
        return stages;
    }

    /**
     * Total duration of the crop calendar in days (last stage's end day).
     */
    public static int getTotalDays(String crop) {
        if ("soybean".equalsIgnoreCase(crop))     return 105;
        if ("cotton".equalsIgnoreCase(crop))     return 180;
        return 100;
    }
}
