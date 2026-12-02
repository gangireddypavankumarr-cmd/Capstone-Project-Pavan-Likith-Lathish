package com.anootations.farmerseedadvisory.controller;

import com.anootations.farmerseedadvisory.dto.NotificationDto;
import com.anootations.farmerseedadvisory.dto.WeatherResponse;
import com.anootations.farmerseedadvisory.service.WeatherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Weather-driven advisory notifications.
 *
 * GET /api/notifications?state=X&district=Y
 *
 * Generates real, location-specific advisories from the live 10-day
 * forecast (WeatherAPI.com via WeatherService). No mock data.
 *
 * Rules currently implemented:
 *   - Heavy rain within 3 days  → delay spraying/fertilizer, check drainage
 *   - Dry spell 7+ days         → irrigation planning advisory
 *   - Max temp >= 38 C          → heat stress advisory
 *   - Strong wind >= 35 km/h    → lodging / staking advisory
 *   - Humid + warm              → fungal disease pressure advisory
 *   - Seasonal crop reminder    → month-based sowing/harvest hint
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final WeatherService weatherService;

    public NotificationController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationDto>> getNotifications(
            @RequestParam String state,
            @RequestParam(required = false) String district,
            Authentication authentication
    ) {
        List<NotificationDto> notifications = new ArrayList<>();
        String now = LocalDateTime.now().format(TS);

        WeatherResponse weather;
        try {
            weather = weatherService.getWeather(state, district);
        } catch (Exception e) {
            log.warn("Weather fetch failed for notifications: {}", e.getMessage());
            weather = null;
        }

        if (weather == null) {
            notifications.add(new NotificationDto(
                    "sys-1",
                    "Weather service unavailable",
                    "We could not fetch live weather for your area right now. Please check back later.",
                    "system", "ℹ️", now));
            return ResponseEntity.ok(notifications);
        }

        List<WeatherResponse.DailyForecast> forecast = weather.getDailyForecast();
        String location = (district != null && !district.isBlank() ? district + ", " : "") + state;

        if (forecast != null && !forecast.isEmpty()) {
            generateFromForecast(forecast, location, now, notifications);
        } else {
            // Even without the 10-day list, current conditions can drive advisories
            generateFromCurrent(weather, location, now, notifications);
        }

        // Always add the seasonal crop reminder
        notifications.add(seasonalReminder(now));

        log.info("Generated {} weather-driven notifications for {}", notifications.size(), location);
        return ResponseEntity.ok(notifications);
    }

    // ----------------------------------------------------------------
    // Forecast-based rules (next 7 days)
    // ----------------------------------------------------------------

    private void generateFromForecast(List<WeatherResponse.DailyForecast> forecast,
                                      String location, String now,
                                      List<NotificationDto> out) {

        int rainDay = -1;           // first day index with rainChance >= 60
        int rainChance = 0;
        double hottest = 0;
        String hottestDay = "";
        double strongestWind = 0;
        String windDay = "";
        boolean humidWarm = false;
        int dryDays = 0;

        int window = Math.min(7, forecast.size());
        for (int i = 0; i < window; i++) {
            WeatherResponse.DailyForecast d = forecast.get(i);
            if (rainDay < 0 && d.getRainChance() >= 60) {
                rainDay = i;
                rainChance = d.getRainChance();
            }
            if (d.getMaxTemp() > hottest) {
                hottest = d.getMaxTemp();
                hottestDay = d.getDayOfWeek() != null ? d.getDayOfWeek() : d.getDate();
            }
            if (d.getMaxWind() > strongestWind) {
                strongestWind = d.getMaxWind();
                windDay = d.getDayOfWeek() != null ? d.getDayOfWeek() : d.getDate();
            }
            if (d.getHumidity() >= 80 && d.getMaxTemp() >= 25) {
                humidWarm = true;
            }
            if (d.getRainChance() < 20) {
                dryDays++;
            }
        }

        // 1. Heavy rain alert
        if (rainDay >= 0) {
            String when = rainDay == 0 ? "today" : (rainDay == 1 ? "tomorrow" : "in " + rainDay + " days");
            out.add(new NotificationDto(
                    "rain-" + rainDay,
                    "Heavy rain expected " + when,
                    "Rain probability is " + rainChance + "% for " + location + ". "
                            + "Delay fertilizer top-dressing and pesticide spraying. "
                            + "Check field drainage to avoid waterlogging in low patches.",
                    "weather", "🌧️", now));
        }

        // 2. Heat stress
        if (hottest >= 38) {
            out.add(new NotificationDto(
                    "heat-" + (int) hottest,
                    "High temperature warning (" + (int) hottest + "°C)",
                    hottestDay + " is forecast to reach " + (int) hottest + "°C in " + location + ". "
                            + "Irrigate early morning or late evening, mulch young plants, "
                            + "and avoid mid-day field operations.",
                    "weather", "🌡️", now));
        }

        // 3. Wind / lodging
        if (strongestWind >= 35) {
            out.add(new NotificationDto(
                    "wind-" + (int) strongestWind,
                    "Strong winds expected",
                    "Wind gusts up to " + (int) strongestWind + " km/h on " + windDay
                            + ". Tall crops like maize and cotton face lodging risk — "
                            + "consider staking or earthing-up in vulnerable fields.",
                    "weather", "💨", now));
        }

        // 4. Disease pressure
        if (humidWarm) {
            out.add(new NotificationDto(
                    "disease-pressure",
                    "Fungal disease pressure likely",
                    "Warm and humid conditions are forecast for " + location + ". "
                            + "Monitor leaves for early blight, rust and leaf spot. "
                            + "Improve air circulation and scout fields every 2-3 days.",
                    "disease", "🍂", now));
        }

        // 5. Dry spell / irrigation
        if (dryDays >= 5 && rainDay < 0) {
            out.add(new NotificationDto(
                    "dry-" + dryDays,
                    "Dry spell — plan irrigation",
                    "No significant rain expected for the next " + dryDays + " days in " + location + ". "
                            + "Schedule irrigation for critical growth stages and conserve water where possible.",
                    "crop", "💧", now));
        }
    }

    // ----------------------------------------------------------------
    // Current-conditions fallback rules
    // ----------------------------------------------------------------

    private void generateFromCurrent(WeatherResponse w, String location, String now,
                                     List<NotificationDto> out) {
        if (w.getRainProbability() >= 60) {
            out.add(new NotificationDto(
                    "rain-now",
                    "Rain likely in your area",
                    "Current rain probability is " + w.getRainProbability()
                            + "% for " + location + ". Plan indoor farm activities today.",
                    "weather", "🌧️", now));
        }
        if (w.getTemperature() >= 38) {
            out.add(new NotificationDto(
                    "heat-now",
                    "Very hot right now (" + (int) w.getTemperature() + "°C)",
                    "Avoid field work between 12:00 and 16:00. Ensure crops and livestock have water access.",
                    "weather", "🌡️", now));
        }
        if (w.getHumidity() >= 85) {
            out.add(new NotificationDto(
                    "humid-now",
                    "High humidity — disease watch",
                    "Humidity is at " + w.getHumidity() + "%. Inspect crops for fungal symptoms after this weather passes.",
                    "disease", "🍂", now));
        }
    }

    // ----------------------------------------------------------------
    // Seasonal reminder (month-based, India)
    // ----------------------------------------------------------------

    private NotificationDto seasonalReminder(String now) {
        int month = LocalDate.now().getMonthValue();
        switch (month) {
            case 6: case 7:
                return new NotificationDto("season-kharif-sow",
                        "Kharif sowing window",
                        "Monsoon season is active. Complete sowing of maize, soybean and cotton "
                                + "with the first adequate rains. Use certified seed of recommended varieties.",
                        "crop", "🌱", now);
            case 8: case 9:
                return new NotificationDto("season-kharif-mid",
                        "Kharif crop care",
                        "Mid-season stage: monitor for pests and weeds, and plan top-dressing "
                                + "after a stable rain-free window.",
                        "crop", "🌿", now);
            case 10:
                return new NotificationDto("season-harvest",
                        "Harvest preparation",
                        "Kharif crops are reaching maturity. Dry grain properly before storage "
                                + "and prepare fields for the Rabi season.",
                        "crop", "🚜", now);
            case 11: case 12:
                return new NotificationDto("season-rabi-sow",
                        "Rabi sowing window",
                        "Winter season is starting. If you grow a Rabi crop, complete sowing soon "
                                + "and check irrigation availability.",
                        "crop", "❄️", now);
            default:
                return new NotificationDto("season-heat",
                        "Summer crop care",
                        "Temperatures are rising. Irrigate efficiently, use mulching, and consider "
                                + "short-duration varieties for late sowings.",
                        "crop", "☀️", now);
        }
    }
}
