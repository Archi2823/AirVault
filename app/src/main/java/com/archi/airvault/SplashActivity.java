
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseAuth auth;
    private FirestoreService firestoreService;
    private SessionManager sessionManager;

    private TextView tvSplashStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        auth = FirebaseAuth.getInstance();
        firestoreService = new FirestoreService();
        sessionManager = new SessionManager(this);

        tvSplashStatus = findViewById(R.id.tvSplashStatus);

        restoreSession();
    }

    private void restoreSession() {

        if (auth.getCurrentUser() == null) {
            openLogin();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        tvSplashStatus.setText("Verifying your account...");

        firestoreService.getDocument("users", uid)
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        rejectSession(
                                "User profile not found."
                        );
                        return;
                    }

                    Boolean isActive = document.getBoolean("isActive");

                    if (!Boolean.TRUE.equals(isActive)) {
                        rejectSession(
                                "Your account is inactive."
                        );
                        return;
                    }

                    String role = document.getString("role");
                    String name = document.getString("fullName");

                    String email = auth.getCurrentUser() != null
                            && auth.getCurrentUser().getEmail() != null
                            ? auth.getCurrentUser().getEmail()
                            .trim().toLowerCase()
                            : "";

                    if (ADMIN_UID.equals(uid)) {

                        if (!"admin".equalsIgnoreCase(role)) {
                            rejectSession(
                                    "Admin profile is not configured correctly."
                            );
                            return;
                        }

                        sessionManager.saveUserSession(
                                name != null ? name : "Administrator",
                                email,
                                "admin"
                        );

                        openDashboard(
                                AdminDashboardActivity.class
                        );

                    } else if ("customer".equalsIgnoreCase(role)) {

                        sessionManager.saveUserSession(
                                name != null ? name : "Customer",
                                email,
                                "customer"
                        );

                        openDashboard(
                                CustomerDashboardActivity.class
                        );

                    } else if ("warehouse_staff".equalsIgnoreCase(role)) {

                        sessionManager.saveUserSession(
                                name != null ? name : "Warehouse Staff",
                                email,
                                "warehouse_staff"
                        );

                        openDashboard(
                                WarehouseStaffDashboardActivity.class
                        );

                    } else {

                        rejectSession(
                                "Your account is not authorized."
                        );
                    }
                })
                .addOnFailureListener(exception -> {

                    auth.signOut();
                    sessionManager.clearSession();

                    Toast.makeText(
                            SplashActivity.this,
                            "Unable to verify account. Please sign in again.",
                            Toast.LENGTH_LONG
                    ).show();

                    openLogin();
                });
    }

    private void rejectSession(String message) {

        auth.signOut();
        sessionManager.clearSession();

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        openLogin();
    }

    private void openLogin() {

        openDashboard(MainActivity.class);
    }

    private void openDashboard(Class<?> activityClass) {

        Intent intent = new Intent(
                this,
                activityClass
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
