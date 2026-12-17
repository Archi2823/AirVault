
package com.archi.airvault;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OrderDetailsActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private TextView tvOrderNumber;
    private TextView tvOrderDate;
    private TextView tvOrderStatus;
    private TextView tvStatusDescription;
    private TextView tvOrderProgress;
    private TextView tvCustomerName;
    private TextView tvCustomerPhone;
    private TextView tvDeliveryAddress;
    private TextView tvItemCount;
    private TextView tvOrderTotal;
    private TextView tvPaymentNote;

    private LinearLayout layoutOrderItems;

    private String documentId;
    private String documentType;
    private String userId;

    private final List<Map<String, Object>> orderItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_details);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        userId = auth.getCurrentUser().getUid();

        documentId = getIntent().getStringExtra("documentId");
        documentType = getIntent().getStringExtra("documentType");

        if (documentId == null || documentId.trim().isEmpty()) {
            finish();
            return;
        }

        if (documentType == null) {
            documentType = "request";
        }

        initializeViews();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadOrderDetails();
    }

    private void initializeViews() {
        tvOrderNumber = findViewById(R.id.tvOrderNumber);
        tvOrderDate = findViewById(R.id.tvOrderDate);
        tvOrderStatus = findViewById(R.id.tvOrderStatus);
        tvStatusDescription = findViewById(R.id.tvStatusDescription);
        tvOrderProgress = findViewById(R.id.tvOrderProgress);

        layoutOrderItems = findViewById(R.id.layoutOrderItems);

        tvCustomerName = findViewById(R.id.tvCustomerName);
        tvCustomerPhone = findViewById(R.id.tvCustomerPhone);
        tvDeliveryAddress = findViewById(R.id.tvDeliveryAddress);

        tvItemCount = findViewById(R.id.tvItemCount);
        tvOrderTotal = findViewById(R.id.tvOrderTotal);
        tvPaymentNote = findViewById(R.id.tvPaymentNote);
    }

    private void loadOrderDetails() {
        String collection = "order".equalsIgnoreCase(documentType)
                ? "orders"
                : "orderRequests";

        db.collection(collection)
                .document(documentId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        showError("Order details could not be found.");
                        return;
                    }

                    String ownerId = snapshot.getString("userId");

                    if (ownerId == null || !ownerId.equals(userId)) {
                        showError("You do not have permission to view this order.");
                        return;
                    }

                    displayOrderInformation(snapshot);
                })
                .addOnFailureListener(e ->
                        showError("Unable to load order details. Please try again."));
    }

    private void displayOrderInformation(DocumentSnapshot snapshot) {
        String orderNumber = getStringValue(snapshot, "orderNumber");
        if (orderNumber.isEmpty()) {
            orderNumber = documentId;
        }

        tvOrderNumber.setText("Order #" + orderNumber);

        Timestamp createdAt = snapshot.getTimestamp("createdAt");
        tvOrderDate.setText(formatDate(createdAt));

        String status = getStringValue(snapshot, "status");
        if (status.isEmpty()) {
            status = "Unknown";
        }

        tvOrderStatus.setText(formatStatus(status));
        tvStatusDescription.setText(getStatusDescription(status));
        tvOrderProgress.setText(getProgressDescription(status));

        String customerName = getStringValue(snapshot, "customerName");
        String phone = getStringValue(snapshot, "phone");

        tvCustomerName.setText(
                customerName.isEmpty() ? "Not available" : customerName
        );

        tvCustomerPhone.setText(
                phone.isEmpty() ? "Not available" : phone
        );

        displayAddress(snapshot);

        Object itemsObject = snapshot.get("items");

        if (itemsObject instanceof List) {
            List<?> rawItems = (List<?>) itemsObject;

            for (Object object : rawItems) {
                if (object instanceof Map) {
                    Map<?, ?> rawMap = (Map<?, ?>) object;
                    Map<String, Object> item = new HashMap<>();

                    for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                        if (entry.getKey() != null) {
                            item.put(
                                    String.valueOf(entry.getKey()),
                                    entry.getValue()
                            );
                        }
                    }

                    orderItems.add(item);
                }
            }
        }

        long itemCount = getLongValue(snapshot, "itemCount");

        if (itemCount <= 0) {
            for (Map<String, Object> item : orderItems) {
                itemCount += getNumber(item.get("quantity"), 1);
            }
        }

        tvItemCount.setText(itemCount + " item(s)");

        double total = getDoubleValue(snapshot, "totalAmount");

        if (total <= 0) {
            total = getDoubleValue(snapshot, "grandTotal");
        }

        if (total <= 0) {
            total = getDoubleValue(snapshot, "total");
        }

        if (total > 0) {
            tvOrderTotal.setText(formatCurrency(total));
            tvPaymentNote.setText("Amount recorded for this order.");
        } else {
            tvOrderTotal.setText("Not available");
            tvPaymentNote.setText(
                    "Final amount will be available after order verification."
            );
        }

        loadProductDetails(0);
    }

    private void displayAddress(DocumentSnapshot snapshot) {
        String address = getStringValue(snapshot, "deliveryAddress");
        String city = getStringValue(snapshot, "city");
        String pincode = getStringValue(snapshot, "pincode");

        StringBuilder fullAddress = new StringBuilder();

        if (!address.isEmpty()) {
            fullAddress.append(address);
        }

        if (!city.isEmpty()) {
            if (fullAddress.length() > 0) {
                fullAddress.append(", ");
            }
            fullAddress.append(city);
        }

        if (!pincode.isEmpty()) {
            if (fullAddress.length() > 0) {
                fullAddress.append(" - ");
            }
            fullAddress.append(pincode);
        }

        tvDeliveryAddress.setText(
                fullAddress.length() == 0
                        ? "Delivery address not available"
                        : fullAddress.toString()
        );
    }

    private void loadProductDetails(int index) {
        if (index >= orderItems.size()) {
            return;
        }

        Map<String, Object> item = orderItems.get(index);

        String productId = getMapString(item, "productId");

        if (productId.isEmpty()) {
            addItemCard(
                    getMapString(item, "productName"),
                    getNumber(item.get("quantity"), 1),
                    getItemPrice(item)
            );
            loadProductDetails(index + 1);
            return;
        }

        db.collection("products")
                .document(productId)
                .get()
                .addOnSuccessListener(productSnapshot -> {
                    String productName = getMapString(item, "productName");

                    if (productName.isEmpty() && productSnapshot.exists()) {
                        productName = getStringValue(
                                productSnapshot, "productName"
                        );
                    }

                    if (productName.isEmpty()) {
                        productName = "Product";
                    }

                    long quantity = getNumber(item.get("quantity"), 1);

                    addItemCard(
                            productName,
                            quantity,
                            getItemPrice(item)
                    );

                    loadProductDetails(index + 1);
                })
                .addOnFailureListener(e -> {
                    String productName = getMapString(item, "productName");

                    if (productName.isEmpty()) {
                        productName = "Product";
                    }

                    addItemCard(
                            productName,
                            getNumber(item.get("quantity"), 1),
                            getItemPrice(item)
                    );

                    loadProductDetails(index + 1);
                });
    }

    private void addItemCard(String productName, long quantity, double price) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackgroundResource(R.drawable.bg_order_summary);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);

        TextView nameView = new TextView(this);
        nameView.setText(
                productName.isEmpty() ? "Product" : productName
        );
        nameView.setTextSize(15);
        nameView.setTextColor(
                ContextCompat.getColor(this, android.R.color.black)
        );
        nameView.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView quantityView = new TextView(this);
        quantityView.setText("Quantity: " + quantity);
        quantityView.setTextSize(13);
        quantityView.setTextColor(0xFF7B8794);

        card.addView(nameView);
        card.addView(quantityView);

        if (price > 0) {
            TextView priceView = new TextView(this);
            priceView.setText("Price: " + formatCurrency(price));
            priceView.setTextSize(13);
            priceView.setTextColor(0xFF202B38);

            LinearLayout.LayoutParams priceParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            priceParams.topMargin = dp(5);
            card.addView(priceView, priceParams);
        }

        layoutOrderItems.addView(card);
    }

    private String getStatusDescription(String status) {
        String normalized = status.toLowerCase(Locale.ROOT);

        if (normalized.contains("pending")) {
            return "Your order request is waiting for verification.";
        }

        if (normalized.contains("confirm")) {
            return "Your order has been confirmed.";
        }

        if (normalized.contains("process")) {
            return "Your order is being processed.";
        }

        if (normalized.contains("ship")) {
            return "Your order has been shipped.";
        }

        if (normalized.contains("deliver")) {
            return "Your order has been delivered.";
        }

        if (normalized.contains("reject") ||
                normalized.contains("cancel")) {
            return "This order request was not completed.";
        }

        return "Current order status is shown above.";
    }

    private String getProgressDescription(String status) {
        String normalized = status.toLowerCase(Locale.ROOT);

        if (normalized.contains("pending")) {
            return "1. Request submitted\n2. Verification pending";
        }

        if (normalized.contains("confirm")) {
            return "1. Request submitted\n2. Order confirmed";
        }

        if (normalized.contains("process")) {
            return "1. Request submitted\n2. Order confirmed\n3. Processing";
        }

        if (normalized.contains("ship")) {
            return "1. Request submitted\n2. Order confirmed\n3. Processing\n4. Shipped";
        }

        if (normalized.contains("deliver")) {
            return "1. Request submitted\n2. Order confirmed\n3. Processing\n4. Shipped\n5. Delivered";
        }

        if (normalized.contains("reject") ||
                normalized.contains("cancel")) {
            return "Order request closed.";
        }

        return "Tracking updates will appear here when available.";
    }

    private String formatStatus(String status) {
        String formatted = status.replace("_", " ").trim();

        if (formatted.isEmpty()) {
            return "Unknown";
        }

        String[] words = formatted.split("\\s+");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (result.length() > 0) {
                result.append(" ");
            }

            result.append(
                    word.substring(0, 1).toUpperCase(Locale.ROOT)
            );

            if (word.length() > 1) {
                result.append(word.substring(1).toLowerCase(Locale.ROOT));
            }
        }

        return result.toString();
    }

    private String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "Date not available";
        }

        Date date = timestamp.toDate();

        return new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
        ).format(date);
    }

    private String formatCurrency(double amount) {
        return String.format(
                Locale.getDefault(),
                "₹%,.2f",
                amount
        );
    }

    private String getStringValue(DocumentSnapshot snapshot, String field) {
        String value = snapshot.getString(field);
        return value == null ? "" : value.trim();
    }

    private String getMapString(Map<String, Object> map, String field) {
        Object value = map.get(field);
        return value == null ? "" : String.valueOf(value);
    }

    private long getLongValue(DocumentSnapshot snapshot, String field) {
        Object value = snapshot.get(field);

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return 0;
    }

    private double getDoubleValue(DocumentSnapshot snapshot, String field) {
        Object value = snapshot.get(field);

        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        return 0;
    }

    private long getNumber(Object value, long defaultValue) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return defaultValue;
    }

    private double getItemPrice(Map<String, Object> item) {
        Object price = item.get("price");

        if (!(price instanceof Number)) {
            price = item.get("unitPrice");
        }

        if (price instanceof Number) {
            return ((Number) price).doubleValue();
        }

        return 0;
    }

    private void showError(String message) {
        tvOrderStatus.setText("Unable to load");
        tvStatusDescription.setText(message);
        tvOrderProgress.setText("Please go back and try again.");
        layoutOrderItems.removeAllViews();
        tvDeliveryAddress.setText("Not available");
        tvOrderTotal.setText("Not available");
        tvPaymentNote.setText("");
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }
}
