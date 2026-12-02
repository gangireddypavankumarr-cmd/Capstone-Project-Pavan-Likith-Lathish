package com.farm.seedadviosory.config;

/**
 * Central application configuration.
 */
public final class AppConfig {

    private AppConfig() {}

    /**
     * Production mode: real backend only.
     */
    public static final boolean DEMO_MODE = false;

    /**
     * Spring Boot backend base URL.
     */
    public static final String BASE_URL =
            "https://capstone-project-pavan-likith-lathish.onrender.com/";

    /**
     * API timeout in seconds.
     */
    public static final int API_TIMEOUT = 120;

    /**
     * App version information.
     */
    public static final String APP_VERSION = "1.0.0";
    public static final String BUILD_TYPE = "Release";

    /**
     * Demo credentials - only used when DEMO_MODE = true.
     */
    public static final String DEMO_MOBILE = "9876543210";
    public static final String DEMO_PASSWORD = "demo123";
    public static final String DEMO_OTP = "123456";
}
