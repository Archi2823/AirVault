package com.archi.airvault;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class StaffProfileActivity extends AppCompatActivity {

    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private TextView tvProfilePhone;
    private TextView tvProfileUid;
    private TextView tvProfileRole;
    private TextView tvProfileStatus;
    private TextView tvProfileLoading;

    private MaterialButton btnProfileBack;

    private FirebaseAuth auth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_profile);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        initializeViews();
        loadStaffProfile();
    }

    private void initializeViews() {

        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfilePhone = findViewById(R.id.tvProfilePhone);
        tvProfileUid = findViewById(R.id.tvProfileUid);
        tvProfileRole = findViewById(R.id.tvProfileRole);
        tvProfileStatus = findViewById(R.id.tvProfileStatus);
        tvProfileLoading = findViewById(R.id.tvProfileLoading);

        btnProfileBack = findViewById(R.id.btnProfileBack);

        btnProfileBack.setOnClickListener(v -> finish());
    }

    private void loadStaffProfile() {

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this,
                    "Please login again.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        tvProfileLoading.setVisibility(View.VISIBLE);

        firestore.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) return;

                    if (!document.exists()) {
                        tvProfileLoading.setText(
                                "Staff profile not found.");
                        return;
                    }

                    String role = document.getString("role");
                    Boolean active = document.getBoolean("isActive");

                    if (!"warehouse_staff".equalsIgnoreCase(role)
                            || !Boolean.TRUE.equals(active)) {

                        Toast.makeText(this,
                                "Staff account is inactive or unauthorized.",
                                Toast.LENGTH_LONG).show();

                        auth.signOut();
                        finish();
                        return;
                    }

                    String name = document.getString("fullName");
                    String email = document.getString("email");
                    String phone = document.getString("phone");

                    tvProfileName.setText(
                            name != null ? name : "Warehouse Staff");

                    tvProfileEmail.setText(
                            email != null ? email : user.getEmail());

                    tvProfilePhone.setText(
                            phone != null && !phone.isEmpty()
                                    ? phone : "Not provided");

                    tvProfileUid.setText(user.getUid());

                    tvProfileRole.setText("WAREHOUSE STAFF");

                    tvProfileStatus.setText("ACTIVE");
                    tvProfileStatus.setTextColor(0xFF26865C);

                    tvProfileLoading.setVisibility(View.GONE);
                })
                .addOnFailureListener(exception -> {

                    tvProfileLoading.setText(
                            "Unable to load profile.");

                    Toast.makeText(this,
                            "Profile loading failed: "
                                    + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}