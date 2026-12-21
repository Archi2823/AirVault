package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class AdminDashboardActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;
    private SessionManager sessionManager;

    private TextView tvAdminName;
    private TextView tvTotalProducts;
    private TextView tvTotalCustomers;
    private TextView tvPendingRequests;
    private TextView tvTotalOrders;

    private MaterialButton btnAdminLogout;

    private MaterialCardView cardManageProducts;
    private MaterialCardView cardManageCategories;
    private MaterialCardView cardOrderRequests;
    private MaterialCardView cardManageOrders;
    private MaterialCardView cardManageCustomers;
    private MaterialCardView cardAdminSettings;
    private MaterialCardView cardManageStaff;

    private boolean isAdminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        sessionManager = new SessionManager(this);

        initializeViews();
        setManagementCardsEnabled(false);
        verifyAdminAccess();
    }

    private void initializeViews() {

        tvAdminName = findViewById(R.id.tvAdminName);

        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvTotalCustomers = findViewById(R.id.tvTotalCustomers);
        tvPendingRequests = findViewById(R.id.tvPendingRequests);
        tvTotalOrders = findViewById(R.id.tvTotalOrders);

        btnAdminLogout = findViewById(R.id.btnAdminLogout);

        cardManageProducts = findViewById(R.id.cardManageProducts);
        cardManageCategories = findViewById(R.id.cardManageCategories);
        cardOrderRequests = findViewById(R.id.cardOrderRequests);
        cardManageOrders = findViewById(R.id.cardManageOrders);
        cardManageCustomers = findViewById(R.id.cardManageCustomers);
        cardAdminSettings = findViewById(R.id.cardAdminSettings);
        cardManageStaff = findViewById(R.id.cardManageStaff);

        btnAdminLogout.setOnClickListener(v -> logoutAdmin());

        cardManageProducts.setOnClickListener(v -> {
            if (isAdminVerified) {
                openProductManagement();
            }
        });

        cardManageCategories.setOnClickListener(v -> {
            if (isAdminVerified) {
                openCategoryManagement();
            }
        });

        cardOrderRequests.setOnClickListener(v -> {
            if (isAdminVerified) {
                openOrderRequests();
            }
        });

        cardManageOrders.setOnClickListener(v -> {
            if (isAdminVerified) {
                openOrderManagement();
            }
        });
        cardManageCustomers.setOnClickListener(v ->
                showComingSoon("Customer Management"));

        cardAdminSettings.setOnClickListener(v ->
                showComingSoon("Admin Settings"));

        cardManageStaff.setOnClickListener(v -> {
            if (isAdminVerified) {
                Intent intent = new Intent(
                        AdminDashboardActivity.this,
                        ManageStaffActivity.class
                );
                startActivity(intent);
            } else {
                Toast.makeText(
                        AdminDashboardActivity.this,
                        "Admin verification pending.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }
    private void openOrderManagement() {
        if (!isAdminVerified) {
            return;
        }

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            rejectAdminAccess();
            return;
        }

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                ManageOrdersActivity.class
        );

        startActivity(intent);
    }
    private void verifyAdminAccess() {

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            rejectAdminAccess();
            return;
        }

        String uid = user.getUid();

        if (!ADMIN_UID.equals(uid)) {
            rejectAdminAccess();
            return;
        }

        firestore.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (!document.exists()) {
                        rejectAdminAccess();
                        return;
                    }

                    Boolean isActive = document.getBoolean("isActive");
                    String role = document.getString("role");

                    if (!Boolean.TRUE.equals(isActive)
                            || !"admin".equalsIgnoreCase(role)) {

                        rejectAdminAccess();
                        return;
                    }

                    String name = document.getString("fullName");

                    if (name == null || name.trim().isEmpty()) {
                        name = "Administrator";
                    }

                    tvAdminName.setText("Welcome, " + name);

                    sessionManager.saveUserSession(
                            name,
                            user.getEmail() != null ? user.getEmail() : "",
                            "admin"
                    );

                    isAdminVerified = true;

                    setManagementCardsEnabled(true);
                    loadDashboardStatistics();
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {

                        Toast.makeText(
                                AdminDashboardActivity.this,
                                "Unable to verify admin account.",
                                Toast.LENGTH_LONG
                        ).show();

                        rejectAdminAccess();
                    }
                });
    }

    private void setManagementCardsEnabled(boolean enabled) {

        cardManageProducts.setEnabled(enabled);
        cardManageCategories.setEnabled(enabled);
        cardOrderRequests.setEnabled(enabled);
        cardManageOrders.setEnabled(enabled);
        cardManageCustomers.setEnabled(enabled);
        cardAdminSettings.setEnabled(enabled);
        cardManageStaff.setEnabled(enabled);

        float alpha = enabled ? 1.0f : 0.5f;

        cardManageProducts.setAlpha(alpha);
        cardManageCategories.setAlpha(alpha);
        cardOrderRequests.setAlpha(alpha);
        cardManageOrders.setAlpha(alpha);
        cardManageCustomers.setAlpha(alpha);
        cardAdminSettings.setAlpha(alpha);
        cardManageStaff.setAlpha(alpha);
    }

    private void loadDashboardStatistics() {

        if (!isAdminVerified) {
            return;
        }

        loadCollectionCount("products", tvTotalProducts);
        loadCustomerCount();
        loadPendingRequestCount();
        loadCollectionCount("orders", tvTotalOrders);
    }

    private void loadCollectionCount(
            String collectionName,
            TextView targetView) {

        firestore.collection(collectionName)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (!isFinishing() && !isDestroyed()) {
                        targetView.setText(
                                String.valueOf(snapshot.size())
                        );
                    }
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        targetView.setText("—");
                    }
                });
    }

    private void loadCustomerCount() {

        firestore.collection("users")
                .whereEqualTo("role", "customer")
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (!isFinishing() && !isDestroyed()) {
                        tvTotalCustomers.setText(
                                String.valueOf(snapshot.size())
                        );
                    }
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        tvTotalCustomers.setText("—");
                    }
                });
    }

    private void loadPendingRequestCount() {

        firestore.collection("orderRequests")
                .whereEqualTo("status", "pending_verification")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (!isFinishing() && !isDestroyed()) {
                        tvPendingRequests.setText(
                                String.valueOf(snapshot.size())
                        );
                    }
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        tvPendingRequests.setText("—");
                    }
                });
    }

    private void openProductManagement() {

        if (!isAdminVerified) {
            return;
        }

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            rejectAdminAccess();
            return;
        }

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                ManageProductsActivity.class
        );

        startActivity(intent);
    }

    private void openCategoryManagement() {

        if (!isAdminVerified) {
            return;
        }

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            rejectAdminAccess();
            return;
        }

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                ManageCategoriesActivity.class
        );

        startActivity(intent);
    }

    private void openOrderRequests() {

        if (!isAdminVerified) {
            return;
        }

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            rejectAdminAccess();
            return;
        }

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                OrderRequestsActivity.class
        );

        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isAdminVerified) {
            loadDashboardStatistics();
        }
    }

    private void logoutAdmin() {

        isAdminVerified = false;

        sessionManager.clearSession();
        firebaseAuth.signOut();

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void rejectAdminAccess() {

        isAdminVerified = false;

        Toast.makeText(
                this,
                "Admin authorization required. Please login again.",
                Toast.LENGTH_LONG
        ).show();

        sessionManager.clearSession();
        firebaseAuth.signOut();

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void showComingSoon(String feature) {

        if (!isAdminVerified) {
            return;
        }

        Toast.makeText(
                this,
                feature + " will be available in the next step.",
                Toast.LENGTH_SHORT
        ).show();
    }
}
