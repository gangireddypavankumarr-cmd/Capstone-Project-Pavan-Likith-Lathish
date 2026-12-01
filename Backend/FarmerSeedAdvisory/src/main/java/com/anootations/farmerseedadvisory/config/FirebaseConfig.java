
package com.anootations.farmerseedadvisory.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;

@Configuration
public class FirebaseConfig {

    private static final Logger log =
            LoggerFactory.getLogger(FirebaseConfig.class);

    @Value("${firebase.service-account.path:firebase-service-account.json}")
    private String serviceAccountPath;

    @Value("${FIREBASE_SERVICE_ACCOUNT_BASE64:}")
    private String serviceAccountBase64;

    @PostConstruct
    public void initializeFirebase() {

        try {
            if (!FirebaseApp.getApps().isEmpty()) {
                log.info("Firebase already initialized — skipping.");
                return;
            }

            GoogleCredentials credentials;

            if (serviceAccountBase64 != null
                    && !serviceAccountBase64.isBlank()) {

                log.info("Loading Firebase credentials from environment.");

                byte[] decoded = Base64.getDecoder()
                        .decode(serviceAccountBase64.trim());

                try (ByteArrayInputStream inputStream =
                             new ByteArrayInputStream(decoded)) {

                    credentials = GoogleCredentials.fromStream(inputStream);
                }

            } else {

                log.info("Loading Firebase credentials from local file: {}",
                        serviceAccountPath);

                try (FileInputStream inputStream =
                             new FileInputStream(serviceAccountPath)) {

                    credentials = GoogleCredentials.fromStream(inputStream);
                }
            }

            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(credentials)
                    .build();

            FirebaseApp.initializeApp(options);

            log.info("Firebase Admin SDK initialized successfully.");

            prewarmGoogleCertificates();

        } catch (Exception e) {

            log.error("Firebase initialization failed.", e);

            throw new IllegalStateException(
                    "Unable to initialize Firebase Admin SDK", e);
        }
    }

    private void prewarmGoogleCertificates() {

        Thread thread = new Thread(() -> {

            try {

                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(8, TimeUnit.SECONDS)
                        .readTimeout(8, TimeUnit.SECONDS)
                        .build();

                Request request = new Request.Builder()
                        .url("https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com")
                        .get()
                        .build();

                try (Response response =
                             client.newCall(request).execute()) {

                    if (response.isSuccessful()) {
                        log.info(
                                "Google certificate cache pre-warmed successfully (HTTP {})",
                                response.code()
                        );
                    }
                }

            } catch (Exception e) {

                log.debug("Firebase certificate pre-warm note: {}",
                        e.getMessage());
            }

        }, "firebase-cert-prewarm");

        thread.setDaemon(true);
        thread.start();
    }

    @Bean
    public FirebaseApp firebaseApp() {
        return FirebaseApp.getInstance();
    }
}
