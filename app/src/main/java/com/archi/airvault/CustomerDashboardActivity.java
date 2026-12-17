
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class CustomerDashboardActivity extends AppCompatActivity {

    private TextView tvWelcome;
    private TextView tvCustomerEmail;
    private TextView tvViewCategories;

    private MaterialButton btnProfile;
    private BottomNavigationView bottomNavigation;

    private FirebaseAuth auth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_dashboard);

        auth = FirebaseHelper.getAuth();
        firestore = FirebaseHelper.getFirestore();

        initializeViews();
        setupClickListeners();
        setupBottomNavigation();
        loadCustomerProfile();
    }

    private void initializeViews() {

        tvWelcome = findViewById(R.id.tvWelcome);
        tvCustomerEmail = findViewById(R.id.tvCustomerEmail);
        tvViewCategories = findViewById(R.id.tvViewCategories);

        btnProfile = findViewById(R.id.btnProfile);
        bottomNavigation = findViewById(R.id.bottomNavigation);
    }

    private void setupClickListeners() {

        tvViewCategories.setOnClickListener(v -> openCategories());

        btnProfile.setOnClickListener(v ->
                showComingSoon("My Profile")
        );
    }

    private void loadCustomerProfile() {

        if (auth.getCurrentUser() == null) {
            redirectToLogin();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        firestore.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {

                        Toast.makeText(
                                this,
                                "Customer profile not found.",
                                Toast.LENGTH_SHORT
                        ).show();

                        auth.signOut();
                        redirectToLogin();
                        return;
                    }

                    String name = document.getString("fullName");
                    String email = document.getString("email");

                    if (name == null || name.trim().isEmpty()) {
                        name = "Customer";
                    }

                    tvWelcome.setText("Welcome, " + name);

                    if (email != null && !email.trim().isEmpty()) {
                        tvCustomerEmail.setText(email);
                    }

                    btnProfile.setText(
                            name.substring(0, 1).toUpperCase()
                    );
                })
                .addOnFailureListener(exception -> {

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                });
    }

    private void setupBottomNavigation() {

        bottomNavigation.setSelectedItemId(R.id.nav_home);

        bottomNavigation.setOnItemSelectedListener(item -> {

            int itemId = item.getItemId();

            if (itemId == R.id.nav_home) {
                return true;
            }

            if (itemId == R.id.nav_categories) {
                openCategories();
                return false;
            }

            if (itemId == R.id.nav_cart) {
                openCart();
                return false;
            }

            if (itemId == R.id.nav_orders) {
                openMyOrders();
                return false;
            }

            if (itemId == R.id.nav_profile) {
                showComingSoon("Profile");
                return false;
            }

            return false;
        });
    }

    private void openCategories() {

        Intent intent = new Intent(
                CustomerDashboardActivity.this,
                CategoriesActivity.class
        );

        startActivity(intent);
    }

    private void openCart() {

        Intent intent = new Intent(
                CustomerDashboardActivity.this,
                CartActivity.class
        );

        startActivity(intent);
    }

    private void openMyOrders() {

        Intent intent = new Intent(
                CustomerDashboardActivity.this,
                MyOrdersActivity.class
        );

        startActivity(intent);
    }

    private void showComingSoon(String section) {

        Toast.makeText(
                this,
                section + " will be available soon.",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void redirectToLogin() {

        Intent intent = new Intent(
                CustomerDashboardActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
