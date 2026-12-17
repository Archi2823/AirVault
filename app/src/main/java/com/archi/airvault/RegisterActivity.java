
package com.archi.airvault;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText etFullName;
    private TextInputEditText etEmail;
    private TextInputEditText etPhone;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;

    private MaterialButton btnRegister;

    private AuthService authService;
    private FirestoreService firestoreService;
    private ConnectivityService connectivityService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        authService = new AuthService();
        firestoreService = new FirestoreService();
        connectivityService = new ConnectivityService(this);

        etFullName = findViewById(R.id.etFullName);
        etEmail = findViewById(R.id.etEmail);
        etPhone = findViewById(R.id.etPhone);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        btnRegister = findViewById(R.id.btnRegister);

        btnRegister.setOnClickListener(v -> registerUser());
    }

    private void registerUser() {

        String fullName = getText(etFullName);
        String email = getText(etEmail).toLowerCase(Locale.ROOT);
        String phone = getText(etPhone);

        String password = getRawText(etPassword);
        String confirmPassword = getRawText(etConfirmPassword);

        if (TextUtils.isEmpty(fullName) || fullName.length() < 3) {
            etFullName.setError("Enter your full name");
            etFullName.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email");
            etEmail.requestFocus();
            return;
        }

        if (phone.length() < 10 || phone.length() > 15
                || !TextUtils.isDigitsOnly(phone)) {
            etPhone.setError("Enter a valid phone number");
            etPhone.requestFocus();
            return;
        }

        if (password.length() < 8) {
            etPassword.setError(
                    "Password must contain at least 8 characters"
            );
            etPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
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

        setLoading(true);

        authService.register(email, password)
                .addOnSuccessListener(result -> {
                    if (result.getUser() == null) {
                        setLoading(false);
                        Toast.makeText(
                                this,
                                "Unable to create account.",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    saveUserProfile(
                            result.getUser().getUid(),
                            fullName,
                            email,
                            phone
                    );
                })
                .addOnFailureListener(exception -> {
                    setLoading(false);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void saveUserProfile(
            String uid,
            String fullName,
            String email,
            String phone
    ) {

        Map<String, Object> user = new HashMap<>();

        user.put("uid", uid);
        user.put("fullName", fullName);
        user.put("email", email);
        user.put("phone", phone);

        user.put("role", "customer");
        user.put("isActive", true);
        user.put("createdAt", Timestamp.now());

        firestoreService.setDocument("users", uid, user)
                .addOnSuccessListener(unused -> {

                    authService.logout();

                    Toast.makeText(
                            this,
                            "Account created successfully. Please sign in.",
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                })
                .addOnFailureListener(exception -> {

                    setLoading(false);

                    Toast.makeText(
                            this,
                            "Account created, but profile save failed: "
                                    + FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private String getText(TextInputEditText editText) {
        return editText.getText() != null
                ? editText.getText().toString().trim() : "";
    }

    private String getRawText(TextInputEditText editText) {
        return editText.getText() != null
                ? editText.getText().toString() : "";
    }

    private void setLoading(boolean loading) {
        btnRegister.setEnabled(!loading);
        btnRegister.setText(
                loading ? "Creating Account..." : "Create Account"
        );
    }
}
