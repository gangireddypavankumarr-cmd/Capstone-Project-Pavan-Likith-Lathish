
package com.anootations.farmerseedadvisory.security;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import org.springframework.stereotype.Service;

@Service
public class FirebaseTokenVerifierService {

    private final FirebaseApp firebaseApp;

    public FirebaseTokenVerifierService(FirebaseApp firebaseApp) {
        this.firebaseApp = firebaseApp;
    }

    public String verifyToken(String token) throws SecurityException {

        if (token == null || token.isBlank()) {
            throw new SecurityException("Firebase token is empty");
        }

        try {
            FirebaseAuth firebaseAuth =
                    FirebaseAuth.getInstance(firebaseApp);

            FirebaseToken decodedToken =
                    firebaseAuth.verifyIdToken(token, true);

            String uid = decodedToken.getUid();

            if (uid == null || uid.isBlank()) {
                throw new SecurityException(
                        "Firebase token does not contain a valid UID"
                );
            }

            return uid;

        } catch (SecurityException e) {
            throw e;

        } catch (Exception e) {
            throw new SecurityException(
                    "Firebase token verification failed",
                    e
            );
        }
    }
}
