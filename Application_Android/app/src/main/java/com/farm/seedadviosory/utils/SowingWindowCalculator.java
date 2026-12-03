package com.farm.seedadviosory.utils;

import com.farm.seedadviosory.data.model.WeatherInfo;

/**
 * Evaluates whether the current 10-day forecast is favourable for sowing
 * the farmer's primary crop and returns a GREEN / AMBER / RED signal.
 *
 * Rules based on broad ICAR agronomic guidelines (prototype level):
 *
 *  GREEN  — temperature 20–35°C, rain < 70%, wind < 30 km/h
 *  AMBER  — one borderline condition (hot, impending heavy rain, or high wind)
 *  RED    — multiple adverse conditions or extreme readings
 *
 * The window uses today's current conditions because they are always
 * available; a 3-day ahead look would need DailyForecast list support.
 */
public class SowingWindowCalculator {

    public enum Signal { GREEN, AMBER, RED }

    public static class Result {
        public final Signal signal;
        public final String emoji;
        public final String headline;   // e.g. "Good sowing conditions"
        public final String detail;     // one-line reason
        public final int    color;      // android color resource id

        public Result(Signal signal, String emoji, String headline, String detail, int color) {
            this.signal   = signal;
            this.emoji    = emoji;
            this.headline = headline;
            this.detail   = detail;
            this.color    = color;
        }
    }

    public static Result evaluate(WeatherInfo w) {
        if (w == null) {
            return new Result(Signal.AMBER, "🌤",
                    "Weather data unavailable",
                    "Cannot assess sowing conditions right now.",
                    android.R.color.darker_gray);
        }

        double temp    = w.getTemperature();
        int    rain    = w.getRainProbability();
        double wind    = w.getWindSpeed();
        int    humidity = w.getHumidity();

        int redFlags  = 0;
        int amberFlags = 0;
        StringBuilder reason = new StringBuilder();

        // Temperature
        if (temp > 40 || temp < 12) {
            redFlags++;
            reason.append(temp > 40 ? "Extreme heat" : "Very cold").append(". ");
        } else if (temp > 36 || temp < 16) {
            amberFlags++;
            reason.append(temp > 36 ? "High temperature" : "Cool conditions").append(". ");
        }

        // Rain
        if (rain >= 80) {
            redFlags++;
            reason.append("Heavy rain likely. ");
        } else if (rain >= 60) {
            amberFlags++;
            reason.append("Rain likely — plan around it. ");
        }

        // Wind
        if (wind >= 40) {
            redFlags++;
            reason.append("Strong winds. ");
        } else if (wind >= 28) {
            amberFlags++;
            reason.append("Moderate winds. ");
        }

        // Humidity — high humidity after sowing increases damping-off risk
        if (humidity >= 92) {
            amberFlags++;
            reason.append("Very high humidity. ");
        }

        String detail = reason.length() > 0 ? reason.toString().trim() : "Current conditions look good for field work.";

        if (redFlags >= 2 || (redFlags >= 1 && amberFlags >= 1)) {
            return new Result(Signal.RED, "🔴",
                    "Not recommended to sow now",
                    detail,
                    com.farm.seedadviosory.R.color.error);
        } else if (redFlags == 1 || amberFlags >= 2) {
            return new Result(Signal.AMBER, "🟡",
                    "Sow with caution",
                    detail,
                    com.farm.seedadviosory.R.color.warning);
        } else {
            return new Result(Signal.GREEN, "🟢",
                    "Good sowing conditions",
                    "Temperature, rainfall and wind are all within acceptable range.",
                    com.farm.seedadviosory.R.color.success);
        }
    }
}
