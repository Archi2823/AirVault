package com.archi.airvault;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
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

public class ManageOrdersActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    private TextView btnBack;
    private TextView tvTotalOrders;
    private TextView tvOrderCount;
    private LinearLayout orderContainer;
    private LinearLayout layoutOrderEmpty;
    private ProgressBar progressOrders;
    private com.google.android.material.textfield.TextInputEditText etOrderSearch;
    private com.google.android.material.button.MaterialButtonToggleGroup filterGroup;

    private final List<DocumentSnapshot> allOrders = new ArrayList<>();

    private String currentFilter = "all";
    private String searchText = "";
    private boolean isAdminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_orders);

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        initializeViews();
        verifyAdminAccess();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        tvTotalOrders = findViewById(R.id.tvTotalOrders);
        tvOrderCount = findViewById(R.id.tvOrderCount);
        orderContainer = findViewById(R.id.orderContainer);
        layoutOrderEmpty = findViewById(R.id.layoutOrderEmpty);
        progressOrders = findViewById(R.id.progressOrders);
        etOrderSearch = findViewById(R.id.etOrderSearch);
        filterGroup = findViewById(R.id.filterGroup);

        btnBack.setOnClickListener(v -> finish());

        filterGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btnFilterProcessing) {
                currentFilter = "processing";
            } else if (checkedId == R.id.btnFilterCompleted) {
                currentFilter = "completed";
            } else if (checkedId == R.id.btnFilterCancelled) {
                currentFilter = "cancelled";
            } else {
                currentFilter = "all";
            }

            renderOrders();
        });

        etOrderSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchText = s.toString().trim().toLowerCase(Locale.ROOT);
                renderOrders();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void verifyAdminAccess() {
        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null || !ADMIN_UID.equals(user.getUid())) {
            rejectAdminAccess();
            return;
        }

        firestore.collection("users")
                .document(ADMIN_UID)
                .get()
                .addOnSuccessListener(document -> {
                    if (isFinishing() || isDestroyed()) return;

                    Boolean active = document.getBoolean("isActive");
                    String role = document.getString("role");

                    if (!document.exists()
                            || !Boolean.TRUE.equals(active)
                            || !"admin".equalsIgnoreCase(role)) {
                        rejectAdminAccess();
                        return;
                    }

                    isAdminVerified = true;
                    loadOrders();
                })
                .addOnFailureListener(exception -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                                this,
                                FirebaseErrorHandler.getMessage(exception),
                                Toast.LENGTH_LONG
                        ).show();
                        finish();
                    }
                });
    }

    private void loadOrders() {
        if (!isAdminVerified) return;

        progressOrders.setVisibility(View.VISIBLE);
        layoutOrderEmpty.setVisibility(View.GONE);
        orderContainer.removeAllViews();

        firestore.collection("orders")
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (isFinishing() || isDestroyed()) return;

                    allOrders.clear();
                    allOrders.addAll(snapshot.getDocuments());

                    Collections.sort(allOrders, (first, second) ->
                            Long.compare(getOrderTimestamp(second), getOrderTimestamp(first)));

                    progressOrders.setVisibility(View.GONE);
                    tvTotalOrders.setText(String.valueOf(allOrders.size()));
                    renderOrders();
                })
                .addOnFailureListener(exception -> {
                    if (isFinishing() || isDestroyed()) return;

                    progressOrders.setVisibility(View.GONE);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    layoutOrderEmpty.setVisibility(View.VISIBLE);
                });
    }

    private long getOrderTimestamp(DocumentSnapshot document) {
        Object value = document.get("createdAt");

        if (value instanceof com.google.firebase.Timestamp) {
            return ((com.google.firebase.Timestamp) value).toDate().getTime();
        }

        if (value instanceof Date) {
            return ((Date) value).getTime();
        }

        return 0;
    }

    private void renderOrders() {
        orderContainer.removeAllViews();

        List<DocumentSnapshot> filtered = new ArrayList<>();

        for (DocumentSnapshot document : allOrders) {
            String status = normalizeStatus(document.getString("status"));
            String customerName = getStringValue(document, "customerName");
            String orderId = document.getId();

            if (!currentFilter.equals("all")
                    && !status.equals(currentFilter)) {
                continue;
            }

            if (!searchText.isEmpty()
                    && !customerName.toLowerCase(Locale.ROOT).contains(searchText)
                    && !orderId.toLowerCase(Locale.ROOT).contains(searchText)) {
                continue;
            }

            filtered.add(document);
        }

        tvOrderCount.setText("ORDERS  •  " + filtered.size());

        layoutOrderEmpty.setVisibility(
                filtered.isEmpty() ? View.VISIBLE : View.GONE
        );

        for (DocumentSnapshot document : filtered) {
            orderContainer.addView(createOrderCard(document));
        }
    }

    private MaterialCardView createOrderCard(DocumentSnapshot document) {
        String orderId = document.getId();
        String customerName = getStringValue(document, "customerName");
        String phone = getStringValue(document, "phone");
        String status = normalizeStatus(document.getString("status"));
        String city = getStringValue(document, "city");
        String amount = getOrderAmount(document);
        String date = getOrderDate(document);

        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);
        card.setRadius(dp(15));
        card.setCardBackgroundColor(Color.WHITE);
        card.setCardElevation(dp(1));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvOrderId = new TextView(this);
        tvOrderId.setText("ORDER #" + shortId(orderId));
        tvOrderId.setTextColor(Color.rgb(20, 38, 61));
        tvOrderId.setTextSize(14);
        tvOrderId.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams idParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1
        );
        topRow.addView(tvOrderId, idParams);

        TextView tvStatus = new TextView(this);
        tvStatus.setText(statusLabel(status));
        tvStatus.setTextColor(statusTextColor(status));
        tvStatus.setTextSize(11);
        tvStatus.setTypeface(null, Typeface.BOLD);
        tvStatus.setPadding(dp(10), dp(6), dp(10), dp(6));
        tvStatus.setBackground(createRoundedBackground(
                statusBackgroundColor(status), 20
        ));
        topRow.addView(tvStatus);

        content.addView(topRow);

        TextView tvCustomer = createText(
                customerName.isEmpty() ? "Customer" : customerName,
                16, Color.rgb(32, 43, 56), true
        );
        LinearLayout.LayoutParams customerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        customerParams.topMargin = dp(12);
        content.addView(tvCustomer, customerParams);

        TextView tvInfo = createText(
                (phone.isEmpty() ? "Phone not provided" : phone)
                        + (city.isEmpty() ? "" : "  •  " + city),
                12, Color.rgb(123, 135, 148), false
        );
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        infoParams.topMargin = dp(4);
        content.addView(tvInfo, infoParams);

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(235, 238, 242));
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
        );
        dividerParams.topMargin = dp(14);
        dividerParams.bottomMargin = dp(12);
        content.addView(divider, dividerParams);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvDate = createText(date, 11, Color.rgb(123, 135, 148), false);
        bottomRow.addView(tvDate, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1
        ));

        TextView tvAmount = createText(
                amount, 16, Color.rgb(20, 38, 61), true
        );
        bottomRow.addView(tvAmount);

        content.addView(bottomRow);

        TextView tvAction = createText(
                "View order details  →",
                12, Color.rgb(242, 140, 40), true
        );
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        actionParams.topMargin = dp(12);
        content.addView(tvAction, actionParams);

        card.addView(content);

        card.setOnClickListener(v -> showOrderDetails(document));

        return card;
    }

    private void showOrderDetails(DocumentSnapshot document) {
        String orderId = document.getId();
        String customerName = getStringValue(document, "customerName");
        String phone = getStringValue(document, "phone");
        String address = getStringValue(document, "deliveryAddress");
        String city = getStringValue(document, "city");
        String pincode = getStringValue(document, "pincode");
        String status = normalizeStatus(document.getString("status"));
        String amount = getOrderAmount(document);

        StringBuilder details = new StringBuilder();

        details.append("Order ID: ").append(orderId).append("\n\n");
        details.append("Customer: ").append(customerName).append("\n");
        details.append("Phone: ").append(phone).append("\n\n");
        details.append("Delivery Address:\n").append(address);

        if (!city.isEmpty()) {
            details.append("\n").append(city);
        }

        if (!pincode.isEmpty()) {
            details.append(" - ").append(pincode);
        }

        details.append("\n\nStatus: ").append(statusLabel(status));
        details.append("\nAmount: ").append(amount);
        details.append("\n\nItems:\n").append(getItemSummary(document));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Order Details")
                .setMessage(details.toString())
                .setNegativeButton("Close", null)
                .setNeutralButton("Update Status", (d, which) ->
                        showStatusDialog(document))
                .create();

        dialog.show();
    }

    private void showStatusDialog(DocumentSnapshot document) {
        String[] statuses = {
                "Processing",
                "Completed",
                "Cancelled"
        };

        new AlertDialog.Builder(this)
                .setTitle("Update Order Status")
                .setItems(statuses, (dialog, which) -> {
                    String newStatus = statuses[which].toLowerCase(Locale.ROOT);

                    new AlertDialog.Builder(this)
                            .setTitle("Confirm Status")
                            .setMessage("Set this order to "
                                    + statuses[which] + "?")
                            .setNegativeButton("Back", null)
                            .setPositiveButton("Update", (d, w) ->
                                    updateOrderStatus(document, newStatus))
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateOrderStatus(
            DocumentSnapshot document,
            String newStatus) {

        if (!isAdminVerified) return;

        firestore.collection("orders")
                .document(document.getId())
                .update(
                        "status", newStatus,
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {
                    Toast.makeText(
                            this,
                            "Order status updated.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadOrders();
                })
                .addOnFailureListener(exception ->
                        Toast.makeText(
                                this,
                                FirebaseErrorHandler.getMessage(exception),
                                Toast.LENGTH_LONG
                        ).show());
    }

    private String getItemSummary(DocumentSnapshot document) {
        Object itemsObject = document.get("items");

        if (!(itemsObject instanceof List)) {
            return "Item details unavailable";
        }

        List<?> items = (List<?>) itemsObject;

        if (items.isEmpty()) {
            return "No items";
        }

        StringBuilder summary = new StringBuilder();

        for (Object object : items) {
            if (!(object instanceof Map)) continue;

            Map<?, ?> item = (Map<?, ?>) object;

            String name = String.valueOf(item.get("productName"));
            if ("null".equals(name) || name.isEmpty()) {
                name = String.valueOf(item.get("name"));
            }
            if ("null".equals(name) || name.isEmpty()) {
                name = String.valueOf(item.get("productId"));
            }

            Object quantityObject = item.get("quantity");
            String quantity = quantityObject == null
                    ? "1" : String.valueOf(quantityObject);

            summary.append("• ")
                    .append(name)
                    .append("  × ")
                    .append(quantity)
                    .append("\n");
        }

        return summary.toString().trim();
    }

    private String getOrderAmount(DocumentSnapshot document) {
        Object total = document.get("totalAmount");

        if (total == null) total = document.get("verifiedTotal");
        if (total == null) total = document.get("total");
        if (total == null) total = document.get("amount");

        if (total instanceof Number) {
            return "₹" + String.format(
                    Locale.getDefault(),
                    "%.2f",
                    ((Number) total).doubleValue()
            );
        }

        return total == null ? "Amount pending" : "₹" + total;
    }

    private String getOrderDate(DocumentSnapshot document) {
        long timestamp = getOrderTimestamp(document);

        if (timestamp <= 0) {
            return "Date unavailable";
        }

        return new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
        ).format(new Date(timestamp));
    }

    private String getStringValue(DocumentSnapshot document, String field) {
        String value = document.getString(field);
        return value == null ? "" : value;
    }

    private String normalizeStatus(String status) {
        if (status == null) return "pending";

        status = status.trim().toLowerCase(Locale.ROOT);

        if (status.equals("completed") || status.equals("delivered")) {
            return "completed";
        }

        if (status.equals("cancelled") || status.equals("canceled")
                || status.equals("rejected")) {
            return "cancelled";
        }

        if (status.equals("processing") || status.equals("confirmed")
                || status.equals("accepted") || status.equals("shipped")) {
            return "processing";
        }

        return "pending";
    }

    private String statusLabel(String status) {
        switch (status) {
            case "processing":
                return "PROCESSING";
            case "completed":
                return "COMPLETED";
            case "cancelled":
                return "CANCELLED";
            default:
                return "PENDING";
        }
    }

    private int statusBackgroundColor(String status) {
        switch (status) {
            case "processing":
                return Color.rgb(234, 241, 251);
            case "completed":
                return Color.rgb(232, 245, 238);
            case "cancelled":
                return Color.rgb(252, 235, 237);
            default:
                return Color.rgb(255, 241, 226);
        }
    }

    private int statusTextColor(String status) {
        switch (status) {
            case "processing":
                return Color.rgb(57, 118, 197);
            case "completed":
                return Color.rgb(38, 134, 92);
            case "cancelled":
                return Color.rgb(211, 76, 91);
            default:
                return Color.rgb(242, 140, 40);
        }
    }

    private TextView createText(
            String text,
            int size,
            int color,
            boolean bold) {

        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }

    private GradientDrawable createRoundedBackground(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private String shortId(String id) {
        if (id.length() <= 10) return id;
        return id.substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void rejectAdminAccess() {
        isAdminVerified = false;

        FirebaseAuth.getInstance().signOut();

        Toast.makeText(
                this,
                "Admin authorization required.",
                Toast.LENGTH_LONG
        ).show();

        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isAdminVerified) {
            loadOrders();
        }
    }
}
