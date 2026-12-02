package com.farm.seedadviosory.data;

import com.farm.seedadviosory.data.model.DiseaseInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Searchable crop disease knowledge base covering the three
 * supported crops. Data is drawn from ICAR / CICR / IIMR pest and
 * disease management guides (prototype-level content).
 *
 * The search matches against crop, disease name, and symptoms text.
 */
public class DiseaseKnowledgeProvider {

    private static final List<DiseaseInfo> DISEASES = List.of(
            // ---------------- MAIZE ----------------
            new DiseaseInfo("Maize", "Turcicum Leaf Blight",
                    "Long grey-green water-soaked lesions on leaves that turn brown; lesions up to 15 cm; spreading from lower leaves upward",
                    "Fungus Exserohilum turcicum, spreads in cool humid weather",
                    "Grow tolerant varieties; spray mancozeb at first symptom; remove crop residues"),
            new DiseaseInfo("Maize", "Maydis Leaf Blight",
                    "Small oval brown spots with yellow halos; parallel lesions along veins; severe in warm wet weather",
                    "Fungus Bipolaris maydis, survives on seed and residue",
                    "Treat seed with thiram or carbendazim; rotate crops; avoid dense planting"),
            new DiseaseInfo("Maize", "Common Rust",
                    "Small brown pustules on both leaf surfaces; leaves turn yellow and dry from the tip",
                    "Fungus Puccinia sorghi, cool temperatures (16-23 C)",
                    "Plant early; use resistant hybrids; spray mancozeb if rust appears before flowering"),
            new DiseaseInfo("Maize", "Fall Armyworm",
                    "Ragged whorl feeding with sawdust-like frass; window-pane leaf damage; young larvae skeletonize leaves",
                    "Insect Spodoptera frugiperda, migratory moth",
                    "Scout whorls weekly; apply emamectin or spinosad; use pheromone traps; encourage natural enemies"),
            new DiseaseInfo("Maize", "Stem Borer",
                    "Dead heart symptom — central whorl dries and pulls out easily; stem tunnels with frass",
                    "Insect Chilo partellus larvae boring the stem",
                    "Remove and destroy dead hearts; release Trichogramma; spray neem seed kernel extract early"),
            new DiseaseInfo("Maize", "Downy Mildew",
                    "Chlorotic streaks on leaves; white downy growth on underside; plants stunted with malformed tassels",
                    "Fungus-like oomycete Peronosclerospora, soil and seed borne",
                    "Use certified treated seed; remove infected plants; avoid ratooning"),
            new DiseaseInfo("Maize", "Charcoal Rot",
                    "Sudden wilting after flowering; shredded grey stalk with tiny black sclerotia; lodging in dry hot weather",
                    "Fungus Macrophomina phaseolina in soil",
                    "Avoid moisture stress; balanced potassium; rotate with non-host crops"),
            new DiseaseInfo("Maize", "Fusarium Stalk Rot",
                    "Pink to reddish discoloration inside split stalks; premature drying; empty lower ears",
                    "Fungus Fusarium spp., enters via wounds",
                    "Avoid stem injury; control borers; harvest early if rot appears"),

            // ---------------- SOYBEAN ----------------
            new DiseaseInfo("Soybean", "Soybean Rust",
                    "Tan to reddish-brown pustules on underside of leaves; leaves yellow, then drop early",
                    "Fungus Phakopsora pachyrhizi, wind-dispersed spores",
                    "Spray hexaconazole or propiconazole at first sign; monitor after flowering"),
            new DiseaseInfo("Soybean", "Bacterial Pustule",
                    "Small yellow spots with raised brown centres on leaves; no water-soaked halo",
                    "Bacterium Xanthomonas axonopodis, spreads by rain splash",
                    "Use certified seed; avoid working in wet fields; rotate 2 years"),
            new DiseaseInfo("Soybean", "Frog Eye Leaf Spot",
                    "Circular grey spots with narrow reddish-brown border, like a frog eye",
                    "Fungus Cercospora sojina, seed and residue borne",
                    "Plant resistant varieties; fungicide spray at pod stage; plough residues"),
            new DiseaseInfo("Soybean", "Anthracnose",
                    "Dark setae-covered lesions on stems and pods; rolling of upper leaves in wet weather",
                    "Fungus Colletotrichum truncatum",
                    "Treat seed; avoid late sowing; spray carbendazim at flowering if wet"),
            new DiseaseInfo("Soybean", "Girdle Beetle",
                    "Stem girdled in a ring near the top; plant part above the ring dries; larvae inside stem",
                    "Insect Obereopsis brevis",
                    "Cut and remove affected tops; spray neem; avoid dense canopy"),
            new DiseaseInfo("Soybean", "Semilooper",
                    "Crescent-shaped feeding holes; defoliation of top leaves at night",
                    "Insect Plusia orichalcea caterpillars",
                    "Hand-pick larvae; spray chlorantraniliprole if defoliation exceeds 20%"),
            new DiseaseInfo("Soybean", "Yellow Mosaic Virus",
                    "Bright yellow-green mosaic pattern on leaves; pods small and deformed",
                    "Mungbean yellow mosaic virus, spread by whitefly",
                    "Control whitefly with sticky traps and insecticide; remove infected plants"),

            // ---------------- COTTON ----------------
            new DiseaseInfo("Cotton", "Bacterial Blight",
                    "Angular water-soaked leaf spots turning brown; black arm on stems; boll lesions",
                    "Bacterium Xanthomonas citri, seed borne",
                    "Acid-delint seed; avoid overhead irrigation; rotate crops"),
            new DiseaseInfo("Cotton", "Alternaria Leaf Spot",
                    "Brown circular spots with concentric rings; premature defoliation in humid weather",
                    "Fungus Alternaria macrospora",
                    "Spray mancozeb at symptom onset; avoid excess nitrogen"),
            new DiseaseInfo("Cotton", "Fusarium Wilt",
                    "Yellowing and browning of leaves from bottom; brown streaks inside split stem; plant wilts on one side",
                    "Fungus Fusarium oxysporum, soil borne",
                    "Grow resistant varieties; use Trichoderma-treated soil; long rotation"),
            new DiseaseInfo("Cotton", "Verticillium Wilt",
                    "V-shaped yellowing at leaf edges; symptoms appear after first irrigation; stunted plants",
                    "Fungus Verticillium dahliae in soil",
                    "Avoid cool-season irrigation stress; solarize soil; remove infected plants"),
            new DiseaseInfo("Cotton", "Pink Bollworm",
                    "Rosetted flowers; larvae inside green bolls eating seeds; intercarpal damage at boll maturity",
                    "Insect Pectinophora gossypiella",
                    "Use pheromone traps; release Trichogrammatoidea; destroy stalks after last picking; timely terminations"),
            new DiseaseInfo("Cotton", "American Bollworm",
                    "Bored holes in squares and bolls; faecal pellets at entry; bud and flower loss",
                    "Insect Helicoverpa armigera",
                    "Scout twice weekly; Bt hybrids help; spray emamectin at ETL; avoid broad-sprays that kill parasitoids"),
            new DiseaseInfo("Cotton", "Jassids (Leafhopper)",
                    "Yellowing then drying of leaf margins (hopper burn); downward curling; sticky honeydew",
                    "Insect Amrasca biguttula on succulent growth",
                    "Sow early; avoid excess nitrogen; spray imidacloprid at early infestation"),
            new DiseaseInfo("Cotton", "Leaf Curl Virus",
                    "Upward curling and thickened veins; enations under leaves; stunted plants",
                    "Cotton leaf curl virus, spread by whitefly",
                    "Control whitefly vector; remove infected plants; grow tolerant varieties")
    );

    /**
     * Search the knowledge base. Query matches crop, name, or symptoms.
     * Crop filter can be "All" or a specific crop name.
     */
    public static List<DiseaseInfo> search(String query, String cropFilter) {
        List<DiseaseInfo> results = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        for (DiseaseInfo d : DISEASES) {
            boolean cropOk = cropFilter == null || cropFilter.equalsIgnoreCase("All")
                    || d.crop.equalsIgnoreCase(cropFilter);

            boolean textOk = q.isEmpty()
                    || d.name.toLowerCase(Locale.ROOT).contains(q)
                    || d.crop.toLowerCase(Locale.ROOT).contains(q)
                    || d.symptoms.toLowerCase(Locale.ROOT).contains(q)
                    || d.cause.toLowerCase(Locale.ROOT).contains(q);

            if (cropOk && textOk) results.add(d);
        }
        return results;
    }

    public static int size() {
        return DISEASES.size();
    }
}
