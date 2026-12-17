
package com.archi.airvault;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OrderRequestsActivity extends AppCompatActivity {

    private static final String ADMIN_UID = "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseFirestore db;

    private TextInputEditText etRequestSearch;
    private MaterialButtonToggleGroup filterGroup;
    private LinearLayout requestContainer;
    private LinearLayout layoutRequestEmpty;
    private ProgressBar progressRequests;
    private TextView tvRequestCount;

    private final List<DocumentSnapshot> allRequests = new ArrayList<>();

    private String selectedFilter = "all";
    private boolean isAdminVerified = false;

    private final int navy = 0xFF14263D;
    private final int orange = 0xFFF28C28;
    private final int textColor = 0xFF202B38;
    private final int mutedColor = 0xFF7B8794;
    private final int borderColor = 0xFFE6EAF0;
    private final int backgroundColor = 0xFFF5F6F8;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_requests);

        db = FirebaseFirestore.getInstance();

        initializeViews();
        setupListeners();
        verifyAdmin();
    }

    private void initializeViews() {
        etRequestSearch = findViewById(R.id.etRequestSearch);
        filterGroup = findViewById(R.id.filterGroup);
        requestContainer = findViewById(R.id.requestContainer);
        layoutRequestEmpty = findViewById(R.id.layoutRequestEmpty);
        progressRequests = findViewById(R.id.progressRequests);
        tvRequestCount = findViewById(R.id.tvRequestCount);

        MaterialButton btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());

        filterGroup.check(R.id.btnFilterAll);
        updateFilterButtonStyles();
    }

    private void setupListeners() {

        filterGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }

            if (checkedId == R.id.btnFilterPending) {
                selectedFilter = "pending";
            } else if (checkedId == R.id.btnFilterAccepted) {
                selectedFilter = "accepted";
            } else if (checkedId == R.id.btnFilterRejected) {
                selectedFilter = "rejected";
            } else {
                selectedFilter = "all";
            }

            updateFilterButtonStyles();
            applyFilters();
        });

        etRequestSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void updateFilterButtonStyles() {
        int[] ids = {
                R.id.btnFilterAll,
                R.id.btnFilterPending,
                R.id.btnFilterAccepted,
                R.id.btnFilterRejected
        };

        for (int id : ids) {
            MaterialButton button = findViewById(id);
            if (button == null) continue;

            boolean checked = filterGroup.getCheckedButtonId() == id;

            button.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            checked ? navy : 0xFFFFFFFF
                    )
            );

            button.setTextColor(checked ? 0xFFFFFFFF : 0xFF526171);
        }
    }

    private void verifyAdmin() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            rejectAdmin();
            return;
        }

        String currentUid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        if (!ADMIN_UID.equals(currentUid)) {
            rejectAdmin();
            return;
        }

        db.collection("users")
                .document(currentUid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) return;

                    boolean active = document.exists()
                            && document.getBoolean("isActive") != null
                            && Boolean.TRUE.equals(document.getBoolean("isActive"));

                    String role = document.getString("role");

                    if (!active || role == null || !"admin".equalsIgnoreCase(role)) {
                        rejectAdmin();
                        return;
                    }

                    isAdminVerified = true;
                    loadRequests();
                })
                .addOnFailureListener(exception -> {
                    if (isFinishing() || isDestroyed()) return;

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                });
    }

    private void rejectAdmin() {
        Toast.makeText(this, "Admin access required.", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void loadRequests() {

        if (!isAdminVerified) return;

        showLoading(true);

        db.collection("orderRequests")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) return;

                    allRequests.clear();
                    allRequests.addAll(snapshot.getDocuments());

                    Collections.sort(allRequests, (first, second) -> {
                        Date firstDate = getDate(first);
                        Date secondDate = getDate(second);

                        return secondDate.compareTo(firstDate);
                    });

                    showLoading(false);
                    applyFilters();
                })
                .addOnFailureListener(exception -> {

                    if (isFinishing() || isDestroyed()) return;

                    showLoading(false);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    updateEmptyState(true);
                });
    }

    private void applyFilters() {

        if (requestContainer == null) return;

        requestContainer.removeAllViews();

        String search = etRequestSearch.getText() == null
                ? ""
                : etRequestSearch.getText().toString().trim().toLowerCase(Locale.ROOT);

        List<DocumentSnapshot> filteredRequests = new ArrayList<>();

        for (DocumentSnapshot document : allRequests) {

            String status = normalizeStatus(document.getString("status"));

            boolean matchesFilter = selectedFilter.equals("all")
                    || selectedFilter.equals(status);

            String customerName = safe(document.getString("customerName"));
            String requestId = document.getId();

            boolean matchesSearch = search.isEmpty()
                    || customerName.toLowerCase(Locale.ROOT).contains(search)
                    || requestId.toLowerCase(Locale.ROOT).contains(search);

            if (matchesFilter && matchesSearch) {
                filteredRequests.add(document);
            }
        }

        tvRequestCount.setText(filteredRequests.size() + " requests");

        for (DocumentSnapshot document : filteredRequests) {
            requestContainer.addView(createRequestCard(document));
        }

        updateEmptyState(filteredRequests.isEmpty());
    }

    @NonNull
    private View createRequestCard(DocumentSnapshot document) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.setBackground(createRoundedBackground(0xFFFFFFFF, borderColor, 14));

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );

        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);
        card.setElevation(dp(2));

        String requestId = document.getId();
        String customerName = safe(document.getString("customerName"));
        String phone = safe(document.getString("phone"));
        String status = normalizeStatus(document.getString("status"));

        String city = safe(document.getString("city"));
        String pincode = safe(document.getString("pincode"));

        List<?> items = document.get("items") instanceof List
                ? (List<?>) document.get("items")
                : new ArrayList<>();

        String date = formatDate(getDate(document));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView title = new TextView(this);
        title.setText(customerName.isEmpty() ? "Customer" : customerName);
        title.setTextColor(textColor);
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        );

        topRow.addView(title, titleParams);

        TextView statusView = new TextView(this);
        statusView.setText(getStatusLabel(status));
        statusView.setTextColor(getStatusTextColor(status));
        statusView.setTextSize(10);
        statusView.setTypeface(null, Typeface.BOLD);
        statusView.setPadding(dp(10), dp(6), dp(10), dp(6));
        statusView.setBackground(createRoundedBackground(
                getStatusBackground(status),
                0x00000000,
                20
        ));

        topRow.addView(statusView);
        card.addView(topRow);

        TextView idView = new TextView(this);
        idView.setText("REQUEST  #" + shortId(requestId));
        idView.setTextColor(mutedColor);
        idView.setTextSize(10);
        idView.setLetterSpacing(0.06f);
        idView.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams idParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        idParams.topMargin = dp(7);
        card.addView(idView, idParams);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFEFF1F4);

        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
        );
        dividerParams.topMargin = dp(13);
        dividerParams.bottomMargin = dp(12);
        card.addView(divider, dividerParams);

        TextView phoneView = createInfoText("Phone: " + (phone.isEmpty() ? "Not provided" : phone));
        card.addView(phoneView);

        String location = city;
        if (!pincode.isEmpty()) {
            location = location.isEmpty() ? pincode : location + " - " + pincode;
        }

        TextView locationView = createInfoText(
                "Location: " + (location.isEmpty() ? "Not provided" : location)
        );

        LinearLayout.LayoutParams locationParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        locationParams.topMargin = dp(6);
        card.addView(locationView, locationParams);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView itemCount = new TextView(this);
        itemCount.setText(items.size() + (items.size() == 1 ? " item" : " items"));
        itemCount.setTextColor(navy);
        itemCount.setTextSize(12);
        itemCount.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
        );
        bottomRow.addView(itemCount, itemParams);

        TextView dateView = new TextView(this);
        dateView.setText(date);
        dateView.setTextColor(mutedColor);
        dateView.setTextSize(11);
        bottomRow.addView(dateView);

        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bottomParams.topMargin = dp(15);
        card.addView(bottomRow, bottomParams);

        MaterialButton viewButton = new MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
        );

        viewButton.setText("View Request");
        viewButton.setTextSize(12);
        viewButton.setAllCaps(false);
        viewButton.setTextColor(navy);
        viewButton.setStrokeColor(
                android.content.res.ColorStateList.valueOf(0xFFD5DDE6)
        );
        viewButton.setStrokeWidth(dp(1));
        viewButton.setCornerRadius(dp(9));
        viewButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFFFFFFFF)
        );

        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
        );
        buttonParams.topMargin = dp(13);
        card.addView(viewButton, buttonParams);

        View.OnClickListener openDetails = v -> openRequestDetails(document);

        card.setOnClickListener(openDetails);
        viewButton.setOnClickListener(openDetails);

        return card;
    }

    private void openRequestDetails(DocumentSnapshot document) {
        Intent intent = new Intent(
                OrderRequestsActivity.this,
                AdminOrderRequestDetailsActivity.class
        );

        intent.putExtra("documentId", document.getId());
        startActivity(intent);
    }
    private TextView createInfoText(String value) {
        TextView textView = new TextView(this);
        textView.setText(value);
        textView.setTextColor(mutedColor);
        textView.setTextSize(12);
        return textView;
    }

    private String normalizeStatus(String status) {

        if (status == null) return "pending";

        String value = status.trim().toLowerCase(Locale.ROOT);

        if (value.equals("accepted") || value.equals("confirmed")
                || value.equals("processing") || value.equals("completed")) {
            return "accepted";
        }

        if (value.equals("rejected") || value.equals("cancelled")) {
            return "rejected";
        }

        return "pending";
    }

    private String getStatusLabel(String status) {
        switch (status) {
            case "accepted":
                return "ACCEPTED";
            case "rejected":
                return "REJECTED";
            default:
                return "PENDING";
        }
    }

    private int getStatusTextColor(String status) {
        switch (status) {
            case "accepted":
                return 0xFF23764D;
            case "rejected":
                return 0xFFB63E48;
            default:
                return 0xFFB66A16;
        }
    }

    private int getStatusBackground(String status) {
        switch (status) {
            case "accepted":
                return 0xFFE5F4EC;
            case "rejected":
                return 0xFFFCEAEC;
            default:
                return 0xFFFFF1DE;
        }
    }

    private Date getDate(DocumentSnapshot document) {

        Timestamp timestamp = document.getTimestamp("createdAt");

        if (timestamp != null) {
            return timestamp.toDate();
        }

        return new Date(0);
    }

    private String formatDate(Date date) {
        if (date == null || date.getTime() == 0) {
            return "Date unavailable";
        }

        return new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
        ).format(date);
    }

    private String shortId(String id) {
        if (id == null) return "";
        return id.length() > 8 ? id.substring(0, 8).toUpperCase(Locale.ROOT) : id.toUpperCase(Locale.ROOT);
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private GradientDrawable createRoundedBackground(int color, int strokeColor, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        if (strokeColor != 0x00000000) {
            drawable.setStroke(dp(1), strokeColor);
        }

        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showLoading(boolean show) {
        progressRequests.setVisibility(show ? View.VISIBLE : View.GONE);

        if (show) {
            requestContainer.removeAllViews();
            layoutRequestEmpty.setVisibility(View.GONE);
        }
    }

    private void updateEmptyState(boolean empty) {
        layoutRequestEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isAdminVerified) {
            loadRequests();
        }
    }
}
