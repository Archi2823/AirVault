package com.archi.airvault;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.button.MaterialButton;

import java.util.HashMap;
import java.util.Map;

public class ManageStaffActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseAuth adminAuth;
    private FirebaseAuth staffAuth;
    private FirebaseFirestore firestore;

    private EditText etStaffName;
    private EditText etStaffEmail;
    private EditText etStaffPhone;
    private EditText etStaffPassword;
    private EditText etStaffConfirmPassword;

    private Button btnCreateStaff;
    private Button btnBack;
    private Button btnRefreshStaff;

    private TextView tvStaffCount;
    private TextView tvStaffLoading;
    private LinearLayout layoutStaffList;

    private boolean isAdminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_staff);

        adminAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        initializeViews();
        verifyAdmin();
    }

    private void initializeViews() {

        etStaffName = findViewById(R.id.etStaffName);
        etStaffEmail = findViewById(R.id.etStaffEmail);
        etStaffPhone = findViewById(R.id.etStaffPhone);
        etStaffPassword = findViewById(R.id.etStaffPassword);
        etStaffConfirmPassword =
                findViewById(R.id.etStaffConfirmPassword);

        btnCreateStaff = findViewById(R.id.btnCreateStaff);
        btnBack = findViewById(R.id.btnBack);
        btnRefreshStaff = findViewById(R.id.btnRefreshStaff);

        tvStaffCount = findViewById(R.id.tvStaffCount);
        tvStaffLoading = findViewById(R.id.tvStaffLoading);
        layoutStaffList = findViewById(R.id.layoutStaffList);

        btnBack.setOnClickListener(v -> finish());

        btnCreateStaff.setOnClickListener(v -> createStaffAccount());

        btnRefreshStaff.setOnClickListener(v -> loadStaffList());
    }

    private void verifyAdmin() {

        FirebaseUser user = adminAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            Toast.makeText(this,
                    "Admin authorization required.",
                    Toast.LENGTH_LONG).show();

            finish();
            return;
        }

        firestore.collection("users")
                .document(ADMIN_UID)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) return;

                    if (!document.exists()
                            || !Boolean.TRUE.equals(
                            document.getBoolean("isActive"))
                            || !"admin".equalsIgnoreCase(
                            document.getString("role"))) {

                        Toast.makeText(this,
                                "Admin account is not authorized.",
                                Toast.LENGTH_LONG).show();

                        finish();
                        return;
                    }

                    isAdminVerified = true;
                    loadStaffList();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this,
                            "Unable to verify admin: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();

                    finish();
                });
    }

    // ---------------- CREATE STAFF ----------------

    private void createStaffAccount() {

        if (!isAdminVerified) {
            Toast.makeText(this,
                    "Admin verification pending.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String name = etStaffName.getText().toString().trim();
        String email = etStaffEmail.getText().toString().trim();
        String phone = etStaffPhone.getText().toString().trim();
        String password = etStaffPassword.getText().toString();
        String confirmPassword =
                etStaffConfirmPassword.getText().toString();

        if (TextUtils.isEmpty(name)
                || TextUtils.isEmpty(email)
                || TextUtils.isEmpty(phone)
                || TextUtils.isEmpty(password)
                || TextUtils.isEmpty(confirmPassword)) {

            Toast.makeText(this,
                    "Please fill all fields.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (name.length() < 3) {
            etStaffName.setError(
                    "Name must be at least 3 characters");
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etStaffEmail.setError("Enter a valid email");
            return;
        }

        if (!phone.matches("[0-9]{10,15}")) {
            etStaffPhone.setError("Enter a valid phone number");
            return;
        }

        if (password.length() < 8) {
            etStaffPassword.setError(
                    "Password must be at least 8 characters");
            return;
        }

        if (!password.equals(confirmPassword)) {
            etStaffConfirmPassword.setError(
                    "Passwords do not match");
            return;
        }

        btnCreateStaff.setEnabled(false);
        btnCreateStaff.setText("Creating Account...");

        createUsingSecondaryAuth(name, email, phone, password);
    }

    private void createUsingSecondaryAuth(
            String name,
            String email,
            String phone,
            String password) {

        FirebaseApp secondaryApp;

        try {
            secondaryApp = FirebaseApp.getInstance("StaffCreationApp");

        } catch (IllegalStateException exception) {

            secondaryApp = FirebaseApp.initializeApp(
                    this,
                    FirebaseApp.getInstance().getOptions(),
                    "StaffCreationApp");
        }

        staffAuth = FirebaseAuth.getInstance(secondaryApp);

        staffAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {

                    FirebaseUser staffUser = authResult.getUser();

                    if (staffUser == null) {
                        resetButton();

                        Toast.makeText(this,
                                "Unable to create staff account.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    saveStaffProfile(
                            staffUser.getUid(),
                            name,
                            email,
                            phone);
                })
                .addOnFailureListener(exception -> {

                    resetButton();

                    if (exception instanceof
                            FirebaseAuthUserCollisionException) {

                        etStaffEmail.setError(
                                "This email is already registered");

                    } else {

                        Toast.makeText(this,
                                "Account creation failed: "
                                        + exception.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveStaffProfile(
            String uid,
            String name,
            String email,
            String phone) {

        Map<String, Object> staffData = new HashMap<>();

        staffData.put("uid", uid);
        staffData.put("fullName", name);
        staffData.put("email", email);
        staffData.put("phone", phone);
        staffData.put("role", "warehouse_staff");
        staffData.put("isActive", true);
        staffData.put("createdAt", FieldValue.serverTimestamp());

        firestore.collection("users")
                .document(uid)
                .set(staffData)
                .addOnSuccessListener(unused -> {

                    if (staffAuth != null) {
                        staffAuth.signOut();
                    }

                    resetButton();
                    clearForm();
                    loadStaffList();

                    Toast.makeText(this,
                            "Warehouse Staff account created successfully.",
                            Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(exception -> {

                    FirebaseUser newUser = staffAuth.getCurrentUser();

                    if (newUser != null) {
                        newUser.delete();
                        staffAuth.signOut();
                    }

                    resetButton();

                    Toast.makeText(this,
                            "Profile save failed: "
                                    + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    // ---------------- STAFF DIRECTORY ----------------

    private void loadStaffList() {

        if (!isAdminVerified) return;

        tvStaffLoading.setVisibility(View.VISIBLE);
        tvStaffLoading.setText("Loading staff...");
        layoutStaffList.removeAllViews();

        firestore.collection("users")
                .whereEqualTo("role", "warehouse_staff")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    if (isFinishing() || isDestroyed()) return;

                    layoutStaffList.removeAllViews();

                    int totalStaff = querySnapshot.size();
                    int activeCount = 0;

                    tvStaffCount.setText("Total Staff: " + totalStaff);

                    if (totalStaff == 0) {
                        tvStaffLoading.setText(
                                "No warehouse staff accounts found.");
                        return;
                    }

                    tvStaffLoading.setVisibility(View.GONE);

                    for (QueryDocumentSnapshot document
                            : querySnapshot) {

                        String uid = document.getId();

                        String name = document.getString("fullName");
                        String email = document.getString("email");
                        String phone = document.getString("phone");

                        Boolean activeValue =
                                document.getBoolean("isActive");

                        boolean isActive =
                                Boolean.TRUE.equals(activeValue);

                        if (isActive) {
                            activeCount++;
                        }

                        addStaffCard(
                                uid,
                                name,
                                email,
                                phone,
                                isActive);
                    }

                    tvStaffCount.setText(
                            "Total Staff: " + totalStaff
                                    + "  |  Active: " + activeCount
                                    + "  |  Inactive: "
                                    + (totalStaff - activeCount));
                })
                .addOnFailureListener(exception -> {

                    tvStaffLoading.setVisibility(View.VISIBLE);
                    tvStaffLoading.setText(
                            "Unable to load staff list.");

                    Toast.makeText(this,
                            "Staff loading failed: "
                                    + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void addStaffCard(
            String uid,
            String name,
            String email,
            String phone,
            boolean isActive) {

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.setMargins(0, 0, 0, dp(14));

        card.setLayoutParams(cardParams);
        card.setRadius(dp(14));
        card.setCardElevation(dp(1));
        card.setCardBackgroundColor(0xFFF9FAFC);
        card.setStrokeColor(0xFFE5E9EF);
        card.setStrokeWidth(dp(1));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        card.addView(content);

        TextView tvName = new TextView(this);
        tvName.setText(
                TextUtils.isEmpty(name) ? "Warehouse Staff" : name);
        tvName.setTextColor(0xFF14263D);
        tvName.setTextSize(17);
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);

        content.addView(tvName);

        TextView tvEmail = new TextView(this);
        tvEmail.setText(
                TextUtils.isEmpty(email) ? "Email not available" : email);
        tvEmail.setTextColor(0xFF7B8794);
        tvEmail.setTextSize(13);
        tvEmail.setPadding(0, dp(8), 0, 0);

        content.addView(tvEmail);

        TextView tvPhone = new TextView(this);
        tvPhone.setText(
                TextUtils.isEmpty(phone) ? "Phone not available" : phone);
        tvPhone.setTextColor(0xFF7B8794);
        tvPhone.setTextSize(13);
        tvPhone.setPadding(0, dp(5), 0, 0);

        content.addView(tvPhone);

        TextView tvStatus = new TextView(this);
        tvStatus.setText(
                isActive ? "● ACTIVE" : "● INACTIVE");
        tvStatus.setTextColor(
                isActive ? 0xFF26865C : 0xFFD34C5B);
        tvStatus.setTextSize(12);
        tvStatus.setTypeface(null, android.graphics.Typeface.BOLD);
        tvStatus.setPadding(0, dp(12), 0, 0);

        content.addView(tvStatus);

        MaterialButton btnStatus = new MaterialButton(this);

        btnStatus.setText(
                isActive ? "Deactivate Staff" : "Activate Staff");
        btnStatus.setAllCaps(false);

        btnStatus.setTextColor(
                isActive ? 0xFFFFFFFF : 0xFF14263D);

        btnStatus.setCornerRadius(dp(10));

        btnStatus.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        isActive ? 0xFFD34C5B : 0xFFF28C28));
        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(48));

        buttonParams.setMargins(0, dp(14), 0, 0);
        btnStatus.setLayoutParams(buttonParams);

        btnStatus.setOnClickListener(v ->
                changeStaffStatus(uid, isActive));

        content.addView(btnStatus);

        layoutStaffList.addView(card);
    }

    // ---------------- ACTIVATE / DEACTIVATE ----------------

    private void changeStaffStatus(
            String uid,
            boolean currentlyActive) {

        if (!isAdminVerified) {
            Toast.makeText(this,
                    "Admin authorization required.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        boolean newStatus = !currentlyActive;

        firestore.collection("users")
                .document(uid)
                .update("isActive", newStatus)
                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            newStatus
                                    ? "Staff activated successfully."
                                    : "Staff deactivated successfully.",
                            Toast.LENGTH_SHORT).show();

                    loadStaffList();
                })
                .addOnFailureListener(exception -> {

                    Toast.makeText(this,
                            "Status update failed: "
                                    + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private void clearForm() {
        etStaffName.setText("");
        etStaffEmail.setText("");
        etStaffPhone.setText("");
        etStaffPassword.setText("");
        etStaffConfirmPassword.setText("");
    }

    private void resetButton() {
        btnCreateStaff.setEnabled(true);
        btnCreateStaff.setText("Create Staff Account");
    }
}