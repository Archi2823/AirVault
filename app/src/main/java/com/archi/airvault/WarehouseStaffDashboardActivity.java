
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;

public class WarehouseStaffDashboardActivity extends AppCompatActivity {

    private SessionManager sessionManager;

    private TextView tvStaffName;
    private TextView tvStaffEmail;
    private TextView tvStaffRole;

    private MaterialButton btnInventory;
    private MaterialButton btnWarehouseTasks;
    private MaterialButton btnStaffProfile;
    private MaterialButton btnStaffLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_warehouse_staff_dashboard);

        sessionManager = new SessionManager(this);

        tvStaffName = findViewById(R.id.tvStaffName);
        tvStaffEmail = findViewById(R.id.tvStaffEmail);
        tvStaffRole = findViewById(R.id.tvStaffRole);

        btnInventory = findViewById(R.id.btnInventory);
        btnWarehouseTasks = findViewById(R.id.btnWarehouseTasks);
        btnStaffProfile = findViewById(R.id.btnStaffProfile);
        btnStaffLogout = findViewById(R.id.btnStaffLogout);

        if (!sessionManager.isLoggedIn()
                || !"warehouse_staff".equalsIgnoreCase(
                sessionManager.getUserRole())) {

            logoutUser();
            return;
        }

        loadProfile();

        btnInventory.setOnClickListener(v -> {
            Intent intent = new Intent(
                    WarehouseStaffDashboardActivity.this,
                    InventoryOverviewActivity.class
            );
            startActivity(intent);
        });

        btnWarehouseTasks.setOnClickListener(v ->
                Toast.makeText(
                        this,
                        "Warehouse task module will be implemented next.",
                        Toast.LENGTH_SHORT
                ).show()
        );

        btnStaffProfile.setOnClickListener(v ->
                showStaffProfile()
        );

        btnStaffLogout.setOnClickListener(v ->
                logoutUser()
        );


    }

    private void loadProfile() {

        String name = sessionManager.getUserName();
        String email = sessionManager.getUserEmail();

        tvStaffName.setText(
                name != null && !name.isEmpty()
                        ? name : "Warehouse Staff"
        );

        tvStaffEmail.setText(
                email != null && !email.isEmpty()
                        ? email : "Staff Account"
        );

        tvStaffRole.setText("WAREHOUSE STAFF");
    }

    private void showStaffProfile() {
        Intent intent = new Intent(
                WarehouseStaffDashboardActivity.this,
                StaffProfileActivity.class
        );
        startActivity(intent);
    }
    private void logoutUser() {

        sessionManager.clearSession();

        Intent intent = new Intent(
                WarehouseStaffDashboardActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
