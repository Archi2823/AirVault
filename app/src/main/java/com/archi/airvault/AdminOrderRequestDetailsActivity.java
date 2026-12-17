
package com.archi.airvault;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminOrderRequestDetailsActivity extends AppCompatActivity {

    private static final String ADMIN_UID = "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseFirestore db;
    private String requestId;
    private DocumentReference requestRef;

    private TextView tvRequestNumber;
    private TextView tvRequestDate;
    private TextView tvRequestStatus;
    private TextView tvStatusDescription;
    private TextView tvCustomerName;
    private TextView tvCustomerPhone;
    private TextView tvDeliveryAddress;
    private TextView tvProductSummary;
    private TextView tvVerifiedTotal;
    private TextView tvPriceNote;
    private TextView tvAdminMessage;

    private LinearLayout layoutRequestedItems;
    private MaterialButton btnAcceptRequest;
    private MaterialButton btnRejectRequest;
    private FrameLayout progressDetails;
    private View scrollDetails;
    private View actionPanel;

    private boolean adminVerified = false;
    private boolean requestLoaded = false;
    private boolean processing = false;

    private String currentStatus = "pending_verification";
    private String customerName = "";
    private String customerPhone = "";
    private String deliveryAddress = "";
    private String city = "";
    private String pincode = "";

    private final List<RequestItem> requestItems = new ArrayList<>();
    private final Map<String, ProductInfo> productInfoMap = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_order_request_details);

        db = FirebaseHelper.getFirestore();

        requestId = getIntent().getStringExtra("documentId");

        initializeViews();
        setupListeners();

        if (requestId == null || requestId.trim().isEmpty()) {
            showFatalError("Invalid order request.");
            return;
        }

        requestRef = db.collection("orderRequests").document(requestId);
        verifyAdmin();
    }

    private void initializeViews() {
        tvRequestNumber = findViewById(R.id.tvRequestNumber);
        tvRequestDate = findViewById(R.id.tvRequestDate);
        tvRequestStatus = findViewById(R.id.tvRequestStatus);
        tvStatusDescription = findViewById(R.id.tvStatusDescription);
        tvCustomerName = findViewById(R.id.tvCustomerName);
        tvCustomerPhone = findViewById(R.id.tvCustomerPhone);
        tvDeliveryAddress = findViewById(R.id.tvDeliveryAddress);
        tvProductSummary = findViewById(R.id.tvProductSummary);
        tvVerifiedTotal = findViewById(R.id.tvVerifiedTotal);
        tvPriceNote = findViewById(R.id.tvPriceNote);
        tvAdminMessage = findViewById(R.id.tvAdminMessage);

        layoutRequestedItems = findViewById(R.id.layoutRequestedItems);
        btnAcceptRequest = findViewById(R.id.btnAcceptRequest);
        btnRejectRequest = findViewById(R.id.btnRejectRequest);
        progressDetails = findViewById(R.id.progressDetails);
        scrollDetails = findViewById(R.id.scrollDetails);
        actionPanel = findViewById(R.id.actionPanel);

        tvRequestNumber.setText("Request #" + shortId(requestId));
    }

    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnAcceptRequest.setOnClickListener(v -> acceptRequest());
        btnRejectRequest.setOnClickListener(v -> showRejectDialog());
    }

    private void verifyAdmin() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            rejectAdminAccess();
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        if (!ADMIN_UID.equals(uid)) {
            rejectAdminAccess();
            return;
        }

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()
                            || !Boolean.TRUE.equals(document.getBoolean("isActive"))
                            || !"admin".equalsIgnoreCase(document.getString("role"))) {
                        rejectAdminAccess();
                        return;
                    }

                    adminVerified = true;
                    loadRequest();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(e),
                            Toast.LENGTH_LONG
                    ).show();
                    finish();
                });
    }

    private void rejectAdminAccess() {
        Toast.makeText(this, "Admin access required.", Toast.LENGTH_LONG).show();

        FirebaseAuth.getInstance().signOut();

        SessionManager sessionManager = new SessionManager(this);
        sessionManager.clearSession();

        finish();
    }

    private void loadRequest() {
        if (!adminVerified) return;

        setLoading(true);

        requestRef.get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        setLoading(false);
                        showFatalError("This order request no longer exists.");
                        return;
                    }

                    currentStatus = safeString(
                            document.getString("status"),
                            "pending_verification"
                    );

                    customerName = safeString(
                            document.getString("customerName"),
                            "Customer"
                    );

                    customerPhone = safeString(document.getString("phone"), "");

                    String address = safeString(
                            document.getString("deliveryAddress"),
                            ""
                    );

                    city = safeString(document.getString("city"), "");
                    pincode = safeString(document.getString("pincode"), "");

                    deliveryAddress = address;

                    if (!city.isEmpty()) {
                        deliveryAddress += (deliveryAddress.isEmpty() ? "" : ", ") + city;
                    }

                    if (!pincode.isEmpty()) {
                        deliveryAddress += (deliveryAddress.isEmpty() ? "" : " - ") + pincode;
                    }

                    tvCustomerName.setText(customerName);
                    tvCustomerPhone.setText(
                            customerPhone.isEmpty() ? "Phone number not provided" : customerPhone
                    );
                    tvDeliveryAddress.setText(
                            deliveryAddress.isEmpty() ? "Delivery address not provided" : deliveryAddress
                    );

                    Object createdAt = document.get("createdAt");
                    tvRequestDate.setText(formatDate(createdAt));

                    requestItems.clear();
                    productInfoMap.clear();

                    Object rawItems = document.get("items");

                    if (!(rawItems instanceof List)) {
                        setLoading(false);
                        showFatalError("No products were found in this request.");
                        return;
                    }

                    Map<String, Integer> aggregatedItems = new LinkedHashMap<>();

                    for (Object itemObject : (List<?>) rawItems) {
                        if (!(itemObject instanceof Map)) continue;

                        Map<?, ?> itemMap = (Map<?, ?>) itemObject;

                        Object productIdObject = itemMap.get("productId");
                        Object quantityObject = itemMap.get("quantity");

                        if (productIdObject == null || quantityObject == null) continue;

                        String productId = String.valueOf(productIdObject);
                        int quantity = toInt(quantityObject);

                        if (productId.trim().isEmpty() || quantity <= 0) continue;

                        Integer existingQuantity = aggregatedItems.get(productId);
                        aggregatedItems.put(
                                productId,
                                (existingQuantity == null ? 0 : existingQuantity) + quantity
                        );
                    }

                    if (aggregatedItems.isEmpty()) {
                        setLoading(false);
                        showFatalError("This request does not contain valid products.");
                        return;
                    }

                    for (Map.Entry<String, Integer> entry : aggregatedItems.entrySet()) {
                        requestItems.add(new RequestItem(entry.getKey(), entry.getValue()));
                    }

                    loadProductInformation(0);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    showFatalError(FirebaseErrorHandler.getMessage(e));
                });
    }

    private void loadProductInformation(int index) {
        if (index >= requestItems.size()) {
            setLoading(false);
            requestLoaded = true;
            renderRequest();
            return;
        }

        RequestItem item = requestItems.get(index);

        db.collection("products")
                .document(item.productId)
                .get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        String name = safeString(
                                document.getString("productName"),
                                "Unnamed product"
                        );

                        double price = toDouble(document.get("price"));
                        int stock = toInt(document.get("stock"));

                        Boolean activeValue = document.getBoolean("isActive");
                        boolean active = activeValue == null || activeValue;

                        productInfoMap.put(
                                item.productId,
                                new ProductInfo(name, price, stock, active, document.exists())
                        );
                    } else {
                        productInfoMap.put(
                                item.productId,
                                new ProductInfo("Product unavailable", 0, 0, false, false)
                        );
                    }

                    loadProductInformation(index + 1);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    showFatalError("Unable to load product information: "
                            + FirebaseErrorHandler.getMessage(e));
                });
    }

    private void renderRequest() {
        layoutRequestedItems.removeAllViews();

        double total = 0;
        int totalQuantity = 0;
        boolean allProductsAvailable = true;

        for (RequestItem item : requestItems) {
            ProductInfo product = productInfoMap.get(item.productId);

            if (product == null || !product.exists || !product.active || product.stock < item.quantity) {
                allProductsAvailable = false;
            }

            double price = product == null ? 0 : product.price;
            double lineTotal = price * item.quantity;

            total += lineTotal;
            totalQuantity += item.quantity;

            addProductRow(item, product, lineTotal);
        }

        tvProductSummary.setText(
                requestItems.size() + " product(s)  •  " + totalQuantity + " item(s)"
        );

        tvVerifiedTotal.setText(formatCurrency(total));

        if (!allProductsAvailable) {
            tvPriceNote.setText(
                    "One or more products are unavailable, inactive or have insufficient stock. " +
                            "This request cannot be accepted until the issue is resolved."
            );
            tvPriceNote.setTextColor(0xFFC43D45);
        } else {
            tvPriceNote.setText(
                    "Prices and stock shown are the latest values from the product catalogue."
            );
            tvPriceNote.setTextColor(0xFF7B8794);
        }

        updateStatusUI();

        if (!isPendingStatus(currentStatus)) {
            btnAcceptRequest.setVisibility(View.GONE);
            btnRejectRequest.setVisibility(View.GONE);
            showAdminMessage("This request has already been processed. No further action is available.");
        } else {
            btnAcceptRequest.setVisibility(View.VISIBLE);
            btnRejectRequest.setVisibility(View.VISIBLE);

            btnAcceptRequest.setEnabled(allProductsAvailable);
            btnAcceptRequest.setAlpha(allProductsAvailable ? 1f : 0.5f);

            if (!allProductsAvailable) {
                showAdminMessage("Resolve product availability or stock issues before accepting this request.");
            } else {
                hideAdminMessage();
            }
        }
    }

    private void addProductRow(RequestItem item, ProductInfo product, double lineTotal) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));

        TextView name = new TextView(this);
        name.setText(product == null ? "Product unavailable" : product.name);
        name.setTextColor(0xFF202B38);
        name.setTextSize(15);
        name.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView quantity = new TextView(this);
        quantity.setText("Requested quantity: " + item.quantity);
        quantity.setTextColor(0xFF596675);
        quantity.setTextSize(12);
        quantity.setPadding(0, dp(5), 0, 0);

        TextView stock = new TextView(this);
        if (product == null || !product.exists) {
            stock.setText("Product not found in catalogue");
            stock.setTextColor(0xFFC43D45);
        } else if (!product.active) {
            stock.setText("Product is inactive");
            stock.setTextColor(0xFFC43D45);
        } else if (product.stock < item.quantity) {
            stock.setText("Insufficient stock • Available: " + product.stock);
            stock.setTextColor(0xFFC43D45);
        } else {
            stock.setText("Available stock: " + product.stock);
            stock.setTextColor(0xFF26865C);
        }

        stock.setTextSize(12);
        stock.setPadding(0, dp(4), 0, 0);

        TextView price = new TextView(this);
        double unitPrice = product == null ? 0 : product.price;
        price.setText(
                formatCurrency(unitPrice) + " × " + item.quantity
                        + "  =  " + formatCurrency(lineTotal)
        );
        price.setTextColor(0xFF14263D);
        price.setTextSize(13);
        price.setTypeface(null, android.graphics.Typeface.BOLD);
        price.setPadding(0, dp(7), 0, 0);

        row.addView(name);
        row.addView(quantity);
        row.addView(stock);
        row.addView(price);

        layoutRequestedItems.addView(row);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFEDF0F3);
        layoutRequestedItems.addView(
                divider,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(1)
                )
        );
    }

    private void updateStatusUI() {
        String display;
        String description;
        int background;
        int textColor;

        if ("accepted".equalsIgnoreCase(currentStatus)
                || "confirmed".equalsIgnoreCase(currentStatus)
                || "processing".equalsIgnoreCase(currentStatus)
                || "completed".equalsIgnoreCase(currentStatus)) {

            display = "ACCEPTED";
            description = "This request has been accepted and converted into an order.";
            background = 0xFFE7F5EC;
            textColor = 0xFF26865C;

        } else if ("rejected".equalsIgnoreCase(currentStatus)
                || "cancelled".equalsIgnoreCase(currentStatus)) {

            display = "REJECTED";
            description = "This order request has been rejected.";
            background = 0xFFFCEBEC;
            textColor = 0xFFC43D45;

        } else {
            display = "PENDING VERIFICATION";
            description = "Verify product availability and current prices before accepting this request.";
            background = 0xFFFFF3E5;
            textColor = 0xFFB96712;
        }

        tvRequestStatus.setText(display);
        tvRequestStatus.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(background)
        );
        tvRequestStatus.setTextColor(textColor);
        tvStatusDescription.setText(description);
    }

    private void acceptRequest() {
        if (!adminVerified || !requestLoaded || processing) return;

        if (!isPendingStatus(currentStatus)) {
            Toast.makeText(this, "This request is already processed.", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Accept Order Request?")
                .setMessage(
                        "The current product prices will be used to create the order. " +
                                "Available stock will be deducted immediately."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Accept & Create Order", (dialog, which) -> performAcceptTransaction())
                .show();
    }

    private void performAcceptTransaction() {
        if (processing) return;

        processing = true;
        setProcessing(true);

        DocumentReference orderRef = db.collection("orders").document();
        String orderNumber = "AV-" + System.currentTimeMillis();

        db.runTransaction(transaction -> {

            DocumentSnapshot requestSnapshot = transaction.get(requestRef);

            if (!requestSnapshot.exists()) {
                throw new IllegalStateException("Order request no longer exists.");
            }

            String status = requestSnapshot.getString("status");

            if (!isPendingStatus(status)) {
                throw new IllegalStateException("This request has already been processed.");
            }

            Object rawItems = requestSnapshot.get("items");

            if (!(rawItems instanceof List)) {
                throw new IllegalStateException("Request has no valid products.");
            }

            Map<String, Integer> quantities = new LinkedHashMap<>();

            for (Object itemObject : (List<?>) rawItems) {
                if (!(itemObject instanceof Map)) continue;

                Map<?, ?> itemMap = (Map<?, ?>) itemObject;

                Object productIdObject = itemMap.get("productId");
                Object quantityObject = itemMap.get("quantity");

                if (productIdObject == null || quantityObject == null) continue;

                String productId = String.valueOf(productIdObject);
                int quantity = toInt(quantityObject);

                if (productId.trim().isEmpty() || quantity <= 0) {
                    throw new IllegalStateException("Invalid product quantity in request.");
                }

                Integer oldQuantity = quantities.get(productId);
                quantities.put(
                        productId,
                        (oldQuantity == null ? 0 : oldQuantity) + quantity
                );
            }

            if (quantities.isEmpty()) {
                throw new IllegalStateException("Request has no valid products.");
            }

            Map<String, DocumentSnapshot> productSnapshots = new LinkedHashMap<>();

            for (String productId : quantities.keySet()) {
                DocumentReference productRef = db.collection("products").document(productId);
                DocumentSnapshot productSnapshot = transaction.get(productRef);

                if (!productSnapshot.exists()) {
                    throw new IllegalStateException("A requested product no longer exists.");
                }

                productSnapshots.put(productId, productSnapshot);
            }

            List<Map<String, Object>> finalItems = new ArrayList<>();
            double totalAmount = 0;
            int itemCount = 0;

            for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
                String productId = entry.getKey();
                int quantity = entry.getValue();

                DocumentSnapshot productSnapshot = productSnapshots.get(productId);

                Boolean activeValue = productSnapshot.getBoolean("isActive");
                boolean active = activeValue == null || activeValue;

                if (!active) {
                    throw new IllegalStateException(
                            "A requested product is inactive. Refresh the catalogue and check the request."
                    );
                }

                int availableStock = toInt(productSnapshot.get("stock"));

                if (availableStock < quantity) {
                    String productName = safeString(
                            productSnapshot.getString("productName"),
                            "A requested product"
                    );

                    throw new IllegalStateException(
                            "Insufficient stock for " + productName
                                    + ". Available: " + availableStock
                                    + ", requested: " + quantity
                    );
                }

                double price = toDouble(productSnapshot.get("price"));

                if (price < 0) {
                    throw new IllegalStateException("A product has an invalid price.");
                }

                String productName = safeString(
                        productSnapshot.getString("productName"),
                        "Unnamed product"
                );

                double lineTotal = price * quantity;
                totalAmount += lineTotal;
                itemCount += quantity;

                Map<String, Object> orderItem = new HashMap<>();
                orderItem.put("productId", productId);
                orderItem.put("productName", productName);
                orderItem.put("quantity", quantity);
                orderItem.put("price", price);
                orderItem.put("lineTotal", lineTotal);

                finalItems.add(orderItem);
            }

            String requestUserId = requestSnapshot.getString("userId");

            if (requestUserId == null || requestUserId.trim().isEmpty()) {
                throw new IllegalStateException("Customer information is missing from this request.");
            }

            String name = safeString(
                    requestSnapshot.getString("customerName"),
                    "Customer"
            );

            String phone = safeString(requestSnapshot.getString("phone"), "");
            String address = safeString(requestSnapshot.getString("deliveryAddress"), "");
            String requestCity = safeString(requestSnapshot.getString("city"), "");
            String requestPincode = safeString(requestSnapshot.getString("pincode"), "");

            Map<String, Object> orderData = new HashMap<>();
            orderData.put("orderNumber", orderNumber);
            orderData.put("userId", requestUserId);
            orderData.put("customerName", name);
            orderData.put("phone", phone);
            orderData.put("deliveryAddress", address);
            orderData.put("city", requestCity);
            orderData.put("pincode", requestPincode);
            orderData.put("items", finalItems);
            orderData.put("itemCount", itemCount);
            orderData.put("totalAmount", totalAmount);
            orderData.put("status", "confirmed");
            orderData.put("sourceRequestId", requestId);
            orderData.put("createdAt", FieldValue.serverTimestamp());
            orderData.put("updatedAt", FieldValue.serverTimestamp());

            for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
                DocumentReference productRef = db.collection("products")
                        .document(entry.getKey());

                DocumentSnapshot productSnapshot = productSnapshots.get(entry.getKey());
                int currentStock = toInt(productSnapshot.get("stock"));
                int updatedStock = currentStock - entry.getValue();

                Map<String, Object> productUpdate = new HashMap<>();
                productUpdate.put("stock", updatedStock);
                productUpdate.put("updatedAt", FieldValue.serverTimestamp());

                transaction.update(productRef, productUpdate);
            }

            transaction.set(orderRef, orderData);

            Map<String, Object> requestUpdate = new HashMap<>();
            requestUpdate.put("status", "accepted");
            requestUpdate.put("orderId", orderRef.getId());
            requestUpdate.put("orderNumber", orderNumber);
            requestUpdate.put("verifiedAt", FieldValue.serverTimestamp());
            requestUpdate.put("updatedAt", FieldValue.serverTimestamp());
            requestUpdate.put("verifiedTotal", totalAmount);

            transaction.update(requestRef, requestUpdate);

            return orderRef.getId();

        }).addOnSuccessListener(orderId -> {
            processing = false;
            setProcessing(false);

            currentStatus = "accepted";
            updateStatusUI();

            btnAcceptRequest.setVisibility(View.GONE);
            btnRejectRequest.setVisibility(View.GONE);

            showAdminMessage("Order created successfully. Order number: " + orderNumber);

            Toast.makeText(
                    this,
                    "Request accepted and order created.",
                    Toast.LENGTH_LONG
            ).show();

        }).addOnFailureListener(e -> {
            processing = false;
            setProcessing(false);

            String message = e.getMessage();

            if (message == null || message.trim().isEmpty()) {
                message = FirebaseErrorHandler.getMessage(e);
            }

            new AlertDialog.Builder(this)
                    .setTitle("Could Not Accept Request")
                    .setMessage(message)
                    .setPositiveButton("OK", (dialog, which) -> loadRequest())
                    .show();
        });
    }

    private void showRejectDialog() {
        if (!adminVerified || !requestLoaded || processing) return;

        if (!isPendingStatus(currentStatus)) {
            Toast.makeText(this, "This request is already processed.", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText reasonInput = new EditText(this);
        reasonInput.setHint("Enter rejection reason (optional)");
        reasonInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        reasonInput.setMinLines(2);
        reasonInput.setGravity(Gravity.TOP | Gravity.START);
        reasonInput.setPadding(dp(12), dp(10), dp(12), dp(10));

        new AlertDialog.Builder(this)
                .setTitle("Reject Order Request")
                .setMessage("Are you sure you want to reject this request?")
                .setView(reasonInput)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reject Request", (dialog, which) -> {
                    String reason = reasonInput.getText().toString().trim();
                    performRejectTransaction(reason);
                })
                .show();
    }

    private void performRejectTransaction(String reason) {
        if (processing) return;

        processing = true;
        setProcessing(true);

        db.runTransaction(transaction -> {
            DocumentSnapshot requestSnapshot = transaction.get(requestRef);

            if (!requestSnapshot.exists()) {
                throw new IllegalStateException("Order request no longer exists.");
            }

            String status = requestSnapshot.getString("status");

            if (!isPendingStatus(status)) {
                throw new IllegalStateException("This request has already been processed.");
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "rejected");
            updates.put("rejectionReason", reason);
            updates.put("rejectedAt", FieldValue.serverTimestamp());
            updates.put("updatedAt", FieldValue.serverTimestamp());

            transaction.update(requestRef, updates);

            return true;

        }).addOnSuccessListener(result -> {
            processing = false;
            setProcessing(false);

            currentStatus = "rejected";
            updateStatusUI();

            btnAcceptRequest.setVisibility(View.GONE);
            btnRejectRequest.setVisibility(View.GONE);

            showAdminMessage(
                    reason.isEmpty()
                            ? "This request has been rejected."
                            : "Rejection reason: " + reason
            );

            Toast.makeText(this, "Request rejected.", Toast.LENGTH_SHORT).show();

        }).addOnFailureListener(e -> {
            processing = false;
            setProcessing(false);

            new AlertDialog.Builder(this)
                    .setTitle("Could Not Reject Request")
                    .setMessage(FirebaseErrorHandler.getMessage(e))
                    .setPositiveButton("OK", (dialog, which) -> loadRequest())
                    .show();
        });
    }

    private boolean isPendingStatus(String status) {
        if (status == null) return true;

        return "pending_verification".equalsIgnoreCase(status)
                || "pending".equalsIgnoreCase(status);
    }

    private void setLoading(boolean loading) {
        progressDetails.setVisibility(loading ? View.VISIBLE : View.GONE);
        scrollDetails.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
        actionPanel.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
    }

    private void setProcessing(boolean value) {
        btnAcceptRequest.setEnabled(!value);
        btnRejectRequest.setEnabled(!value);
        progressDetails.setVisibility(value ? View.VISIBLE : View.GONE);

        if (value) {
            btnAcceptRequest.setText("Please wait...");
        } else {
            btnAcceptRequest.setText("Accept Request & Create Order");
        }
    }

    private void showAdminMessage(String message) {
        tvAdminMessage.setText(message);
        tvAdminMessage.setVisibility(View.VISIBLE);
    }

    private void hideAdminMessage() {
        tvAdminMessage.setVisibility(View.GONE);
    }

    private void showFatalError(String message) {
        tvRequestStatus.setText("UNAVAILABLE");
        tvStatusDescription.setText(message);
        tvRequestStatus.setTextColor(0xFFC43D45);
        tvRequestStatus.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFFFCEBEC)
        );

        btnAcceptRequest.setVisibility(View.GONE);
        btnRejectRequest.setVisibility(View.GONE);

        showAdminMessage(message);
        setLoading(false);
    }

    private String formatDate(Object value) {
        Date date = null;

        if (value instanceof Timestamp) {
            date = ((Timestamp) value).toDate();
        } else if (value instanceof Date) {
            date = (Date) value;
        }

        if (date == null) return "Date not available";

        return new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
        ).format(date);
    }

    private String formatCurrency(double amount) {
        return "₹" + String.format(Locale.getDefault(), "%,.2f", amount);
    }

    private String shortId(String id) {
        if (id == null) return "";
        return id.length() > 8 ? id.substring(0, 8).toUpperCase(Locale.ROOT) : id.toUpperCase(Locale.ROOT);
    }

    private String safeString(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private int toInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }

        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private double toDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (Exception ignored) {
            return 0;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static class RequestItem {
        String productId;
        int quantity;

        RequestItem(String productId, int quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }
    }

    private static class ProductInfo {
        String name;
        double price;
        int stock;
        boolean active;
        boolean exists;

        ProductInfo(String name, double price, int stock, boolean active, boolean exists) {
            this.name = name;
            this.price = price;
            this.stock = stock;
            this.active = active;
            this.exists = exists;
        }
    }
}
