package com.anootations.farmerseedadvisory.dto;

import java.util.List;

/**
 * Request DTO for the Maize RAG recommendation endpoint.
 * Sent from the Android wizard to Spring Boot.
 */
public class MaizeRecommendationRequest {

    private String state;
    private String district;
    private String village;
    private String season;
    private String soilType;
    private String soilPh;              // e.g. "6.5" — optional soil chemistry
    private String soilDrainage;        // "Quick (1-2 days)" / "Moderate" / "Slow" / "Very Slow"
    private String nitrogen;           // kg/ha — optional
    private String phosphorus;          // kg/ha — optional
    private String potassium;           // kg/ha — optional
    private List<String> diseaseHistory;  // diseases observed in this field before
    private String farmerNotes;           // free-text: past experiences, precautions
    private String irrigation;           // "Rainfed" or "Irrigated"
    private String waterAvailability;    // Alias for irrigation from Android wizard
    private int maximumMaturityDays;     // 0 = no constraint
    private List<String> climateRisks;  // e.g., ["Drought", "Fall Armyworm"]
    private String purpose;             // e.g., "Grain", "Fodder", "Silage"
    private String priority;            // e.g., "High Yield", "Disease Resistance"
    private String farmerDescription;   // Free-text from farmer
    private String language;            // ISO 639-1: "en", "te", "hi"

    // ----------------------------------------------------------------
    // Getters and Setters
    // ----------------------------------------------------------------

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getVillage() { return village; }
    public void setVillage(String village) { this.village = village; }

    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }

    public String getSoilType() { return soilType; }
    public void setSoilType(String soilType) { this.soilType = soilType; }

    public String getSoilPh() { return soilPh; }
    public void setSoilPh(String soilPh) { this.soilPh = soilPh; }

    public String getSoilDrainage() { return soilDrainage; }
    public void setSoilDrainage(String soilDrainage) { this.soilDrainage = soilDrainage; }

    public List<String> getDiseaseHistory() { return diseaseHistory; }
    public void setDiseaseHistory(List<String> diseaseHistory) { this.diseaseHistory = diseaseHistory; }

    public String getFarmerNotes() { return farmerNotes; }
    public void setFarmerNotes(String farmerNotes) { this.farmerNotes = farmerNotes; }

    public String getNitrogen() { return nitrogen; }
    public void setNitrogen(String nitrogen) { this.nitrogen = nitrogen; }

    public String getPhosphorus() { return phosphorus; }
    public void setPhosphorus(String phosphorus) { this.phosphorus = phosphorus; }

    public String getPotassium() { return potassium; }
    public void setPotassium(String potassium) { this.potassium = potassium; }

    /**
     * True when any soil chemistry value (pH / N / P / K) was supplied.
     */
    public boolean hasSoilFertilityData() {
        return isPresent(soilPh) || isPresent(nitrogen)
                || isPresent(phosphorus) || isPresent(potassium);
    }

    /**
     * Low-fertility indicator: nitrogen below 280 kg/ha (India soil
     * health card 'Low' boundary) or phosphorus below 28 kg/ha.
     */
    public boolean isLowFertilitySoil() {
        return belowThreshold(nitrogen, 280) || belowThreshold(phosphorus, 28);
    }

    /**
     * Soil pH outside the 6.0–8.5 range (acidic or strongly alkaline),
     * which reduces nutrient availability for most field crops.
     */
    public boolean isExtremeSoilPh() {
        if (!isPresent(soilPh)) return false;
        try {
            double ph = Double.parseDouble(soilPh.trim());
            return ph < 6.0 || ph > 8.5;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Human-readable summary of the supplied soil data, or null.
     */
    public String soilFertilitySummary() {
        if (!hasSoilFertilityData()) return null;
        StringBuilder sb = new StringBuilder();
        if (isPresent(soilPh))      sb.append("pH ").append(soilPh.trim());
        if (isPresent(nitrogen))    appendPart(sb, "N ", nitrogen, " kg/ha");
        if (isPresent(phosphorus))  appendPart(sb, "P ", phosphorus, " kg/ha");
        if (isPresent(potassium))   appendPart(sb, "K ", potassium, " kg/ha");
        return sb.length() > 0 ? sb.toString() : null;
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank() && !"I don't know".equalsIgnoreCase(s.trim());
    }

    private static void appendPart(StringBuilder sb, String label, String value, String unit) {
        if (sb.length() > 0) sb.append(", ");
        sb.append(label).append(value.trim()).append(unit);
    }

    private static boolean belowThreshold(String value, double threshold) {
        if (!isPresent(value)) return false;
        try {
            return Double.parseDouble(value.trim()) < threshold;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public String getIrrigation() { 
        return (irrigation != null && !irrigation.isBlank()) ? irrigation : waterAvailability; 
    }
    public void setIrrigation(String irrigation) { this.irrigation = irrigation; }

    public String getWaterAvailability() { return waterAvailability; }
    public void setWaterAvailability(String waterAvailability) { 
        this.waterAvailability = waterAvailability; 
        if (this.irrigation == null || this.irrigation.isBlank()) {
            this.irrigation = waterAvailability;
        }
    }

    public int getMaximumMaturityDays() { return maximumMaturityDays; }
    public void setMaximumMaturityDays(int maximumMaturityDays) { this.maximumMaturityDays = maximumMaturityDays; }

    public List<String> getClimateRisks() { return climateRisks; }
    public void setClimateRisks(List<String> climateRisks) { this.climateRisks = climateRisks; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getFarmerDescription() { return farmerDescription; }
    public void setFarmerDescription(String farmerDescription) { this.farmerDescription = farmerDescription; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
}
