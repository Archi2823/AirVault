
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private AuthService authService;
    private FirestoreService firestoreService;
    private SessionManager sessionManager;
    private ConnectivityService connectivityService;

    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private MaterialButton btnLogin;
    private TextView tvForgotPassword;
    private TextView tvRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        authService = new AuthService();
        firestoreService = new FirestoreService();
        sessionManager = new SessionManager(this);
        connectivityService = new ConnectivityService(this);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvRegister = findViewById(R.id.tvRegister);

        btnLogin.setOnClickListener(v -> loginUser());

        tvForgotPassword.setOnClickListener(v -> resetPassword());

        tvRegister.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    RegisterActivity.class
            );
            startActivity(intent);
        });
    }

    private void loginUser() {

        String email = etEmail.getText() != null
                ? etEmail.getText().toString().trim()
                .toLowerCase(Locale.ROOT) : "";

        String password = etPassword.getText() != null
                ? etPassword.getText().toString() : "";

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Enter your email");
            etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email");
            etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Enter your password");
            etPassword.requestFocus();
            return;
        }

        if (!connectivityService.isNetworkAvailable()) {
            Toast.makeText(
                    this,
                    "Please check your internet connection.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        setLoading(true, "Signing In...");

        authService.login(email, password)
                .addOnSuccessListener(result -> checkUserRole())
                .addOnFailureListener(exception -> {

                    setLoading(false, "Sign In");

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void checkUserRole() {

        String uid = authService.getCurrentUserId();

        if (uid == null) {
            rejectLogin("Unable to identify your account.");
            return;
        }

        String authenticatedEmail =
                authService.getCurrentUser() != null
                        && authService.getCurrentUser().getEmail() != null
                        ? authService.getCurrentUser().getEmail()
                        .trim().toLowerCase(Locale.ROOT)
                        : "";

        boolean isAdmin = ADMIN_UID.equals(uid);

        firestoreService.getDocument("users", uid)
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        rejectLogin("User profile not found.");
                        return;
                    }

                    Boolean isActive = document.getBoolean("isActive");

                    if (!Boolean.TRUE.equals(isActive)) {
                        rejectLogin("Your account is inactive.");
                        return;
                    }

                    String name = document.getString("fullName");
                    String role = document.getString("role");

                    if (isAdmin) {

                        if (!"admin".equalsIgnoreCase(role)) {
                            rejectLogin(
                                    "Admin profile is not configured correctly."
                            );
                            return;
                        }

                        sessionManager.saveUserSession(
                                name != null ? name : "Administrator",
                                authenticatedEmail,
                                "admin"
                        );

                        openAdminDashboard();

                    } else if ("customer".equalsIgnoreCase(role)) {

                        sessionManager.saveUserSession(
                                name != null ? name : "Customer",
                                authenticatedEmail,
                                "customer"
                        );

                        openCustomerDashboard();

                    } else if ("warehouse_staff".equalsIgnoreCase(role)) {

                        sessionManager.saveUserSession(
                                name != null ? name : "Warehouse Staff",
                                authenticatedEmail,
                                "warehouse_staff"
                        );

                        openWarehouseStaffDashboard();

                    } else {

                        rejectLogin("Your account is not authorized.");
                    }
                })
                .addOnFailureListener(exception ->
                        rejectLogin(
                                FirebaseErrorHandler.getMessage(exception)
                        )
                );
    }

    private void rejectLogin(String message) {

        sessionManager.clearSession();

        setLoading(false, "Sign In");

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void openAdminDashboard() {

        openDashboard(AdminDashboardActivity.class);
    }

    private void openCustomerDashboard() {

        openDashboard(CustomerDashboardActivity.class);
    }

    private void openWarehouseStaffDashboard() {

        openDashboard(WarehouseStaffDashboardActivity.class);
    }

    private void openDashboard(Class<?> activityClass) {

        Intent intent = new Intent(
                MainActivity.this,
                activityClass
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void resetPassword() {

        String email = etEmail.getText() != null
                ? etEmail.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Enter your email");
            etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email");
            etEmail.requestFocus();
            return;
        }

        if (!connectivityService.isNetworkAvailable()) {
            Toast.makeText(
                    this,
                    "Please check your internet connection.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        tvForgotPassword.setEnabled(false);

        authService.sendPasswordReset(email)
                .addOnSuccessListener(unused -> {

                    tvForgotPassword.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Password reset email sent.",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(exception -> {

                    tvForgotPassword.setEnabled(true);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void setLoading(boolean loading, String buttonText) {

        btnLogin.setEnabled(!loading);
        btnLogin.setText(buttonText);
    }
}
