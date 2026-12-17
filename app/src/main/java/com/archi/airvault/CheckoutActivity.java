
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CheckoutActivity extends AppCompatActivity {

    private TextInputEditText etFullName, etPhone, etAddress, etCity, etPincode;

    private TextView tvCheckoutItemCount;
    private TextView tvCheckoutSubtotal;
    private TextView tvDeliveryCharges;
    private TextView tvCheckoutTotal;

    private MaterialButton btnPlaceOrder;

    private FirebaseFirestore firestore;
    private String userId;

    private final List<CheckoutItem> checkoutItems = new ArrayList<>();

    private double subtotal = 0;
    private long totalQuantity = 0;

    private boolean isLoading = false;

    private final NumberFormat currencyFormat =
            NumberFormat.getCurrencyInstance(new Locale("en", "IN"));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        if (FirebaseHelper.getAuth().getCurrentUser() == null) {
            redirectToLogin();
            return;
        }

        userId = FirebaseHelper.getAuth().getCurrentUser().getUid();
        firestore = FirebaseHelper.getFirestore();

        initializeViews();
        setupClickListeners();

        loadCustomerDetails();
        loadCheckoutItems();
    }

    private void initializeViews() {

        etFullName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        etAddress = findViewById(R.id.etAddress);
        etCity = findViewById(R.id.etCity);
        etPincode = findViewById(R.id.etPincode);

        tvCheckoutItemCount = findViewById(R.id.tvCheckoutItemCount);
        tvCheckoutSubtotal = findViewById(R.id.tvCheckoutSubtotal);
        tvDeliveryCharges = findViewById(R.id.tvDeliveryCharges);
        tvCheckoutTotal = findViewById(R.id.tvCheckoutTotal);

        btnPlaceOrder = findViewById(R.id.btnPlaceOrder);
    }

    private void setupClickListeners() {

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnPlaceOrder.setOnClickListener(v -> validateAndSubmitRequest());
    }

    private void loadCustomerDetails() {

        firestore.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        Toast.makeText(this,
                                "Customer profile not found.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    String fullName = document.getString("fullName");
                    String phone = document.getString("phone");

                    etFullName.setText(fullName == null ? "" : fullName);
                    etPhone.setText(phone == null ? "" : phone);
                })
                .addOnFailureListener(this::showError);
    }

    private void loadCheckoutItems() {

        btnPlaceOrder.setEnabled(false);
        btnPlaceOrder.setText("Loading Cart...");

        subtotal = 0;
        totalQuantity = 0;
        checkoutItems.clear();

        firestore.collection("users")
                .document(userId)
                .collection("cart")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (snapshot.isEmpty()) {
                        Toast.makeText(this,
                                "Your cart is empty.",
                                Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    List<DocumentSnapshot> documents =
                            snapshot.getDocuments();

                    loadProductDetails(documents, 0);
                })
                .addOnFailureListener(exception -> {
                    btnPlaceOrder.setEnabled(false);
                    btnPlaceOrder.setText("Unable to Load Cart");
                    showError(exception);
                });
    }

    private void loadProductDetails(
            List<DocumentSnapshot> cartDocuments,
            int index
    ) {

        if (index >= cartDocuments.size()) {
            updateSummary();
            btnPlaceOrder.setEnabled(true);
            btnPlaceOrder.setText("Place Order  →");
            return;
        }

        DocumentSnapshot cartDocument = cartDocuments.get(index);

        String storedProductId = cartDocument.getString("productId");

        final String productId;

        if (storedProductId == null || storedProductId.trim().isEmpty()) {
            productId = cartDocument.getId();
        } else {
            productId = storedProductId;
        }

        Object quantityValue = cartDocument.get("quantity");

        if (!(quantityValue instanceof Number)
                || ((Number) quantityValue).longValue() <= 0) {
            showLoadError("Invalid cart quantity.");
            return;
        }

        final long quantity = ((Number) quantityValue).longValue();

        firestore.collection("products")
                .document(productId)
                .get()
                .addOnSuccessListener(product -> {

                    if (!product.exists()
                            || !Boolean.TRUE.equals(product.getBoolean("isActive"))) {
                        showLoadError("A product in your cart is unavailable.");
                        return;
                    }

                    Object priceValue = product.get("price");
                    Object stockValue = product.get("stock");

                    if (!(priceValue instanceof Number)
                            || !(stockValue instanceof Number)) {
                        showLoadError("Invalid product information.");
                        return;
                    }

                    double price = ((Number) priceValue).doubleValue();
                    long stock = ((Number) stockValue).longValue();

                    if (price < 0 || stock < quantity) {
                        showLoadError("Insufficient stock for "
                                + product.getString("productName"));
                        return;
                    }

                    String productName = product.getString("productName");

                    if (productName == null || productName.trim().isEmpty()) {
                        productName = "Product";
                    }

                    CheckoutItem item = new CheckoutItem(
                            productId,
                            productName,
                            quantity,
                            price
                    );

                    checkoutItems.add(item);

                    subtotal += price * quantity;
                    totalQuantity += quantity;

                    loadProductDetails(cartDocuments, index + 1);
                })
                .addOnFailureListener(this::showError);
    }

    private void updateSummary() {

        tvCheckoutItemCount.setText(totalQuantity + " items");

        tvCheckoutSubtotal.setText(
                currencyFormat.format(subtotal)
        );

        tvDeliveryCharges.setText("To be confirmed");

        tvCheckoutTotal.setText(
                currencyFormat.format(subtotal)
        );
    }

    private void validateAndSubmitRequest() {

        if (isLoading) return;

        String name = getText(etFullName);
        String phone = getText(etPhone);
        String address = getText(etAddress);
        String city = getText(etCity);
        String pincode = getText(etPincode);

        if (TextUtils.isEmpty(name)) {
            etFullName.setError("Enter your full name");
            return;
        }

        if (!phone.matches("[0-9]{10,15}")) {
            etPhone.setError("Enter a valid phone number");
            return;
        }

        if (address.length() < 10) {
            etAddress.setError("Enter a complete delivery address");
            return;
        }

        if (TextUtils.isEmpty(city)) {
            etCity.setError("Enter your city");
            return;
        }

        if (!pincode.matches("[0-9]{6}")) {
            etPincode.setError("Enter a valid PIN code");
            return;
        }

        if (checkoutItems.isEmpty()) {
            Toast.makeText(this,
                    "No products available for checkout.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        submitOrderRequest(name, phone, address, city, pincode);
    }

    private void submitOrderRequest(
            String name,
            String phone,
            String address,
            String city,
            String pincode
    ) {

        isLoading = true;
        btnPlaceOrder.setEnabled(false);
        btnPlaceOrder.setText("Submitting Request...");

        List<Map<String, Object>> requestItems = new ArrayList<>();

        for (CheckoutItem item : checkoutItems) {

            Map<String, Object> data = new HashMap<>();

            data.put("productId", item.productId);
            data.put("quantity", item.quantity);

            requestItems.add(data);
        }

        Map<String, Object> requestData = new HashMap<>();

        requestData.put("userId", userId);
        requestData.put("customerName", name);
        requestData.put("phone", phone);
        requestData.put("deliveryAddress", address);
        requestData.put("city", city);
        requestData.put("pincode", pincode);
        requestData.put("items", requestItems);
        requestData.put("status", "pending_verification");
        requestData.put("createdAt", FieldValue.serverTimestamp());

        firestore.collection("orderRequests")
                .add(requestData)
                .addOnSuccessListener(documentReference -> {

                    isLoading = false;

                    Toast.makeText(this,
                            "Order request submitted successfully!",
                            Toast.LENGTH_LONG).show();

                    Intent intent = new Intent(
                            CheckoutActivity.this,
                            CustomerDashboardActivity.class
                    );

                    intent.setFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                    );

                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(exception -> {

                    isLoading = false;

                    btnPlaceOrder.setEnabled(true);
                    btnPlaceOrder.setText("Place Order  →");

                    showError(exception);
                });
    }

    private String getText(TextInputEditText editText) {

        return editText.getText() == null
                ? ""
                : editText.getText().toString().trim();
    }

    private void showLoadError(String message) {

        btnPlaceOrder.setEnabled(false);
        btnPlaceOrder.setText("Unavailable");

        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void showError(Exception exception) {

        Toast.makeText(
                this,
                FirebaseErrorHandler.getMessage(exception),
                Toast.LENGTH_LONG
        ).show();
    }

    private void redirectToLogin() {

        Intent intent = new Intent(this, MainActivity.class);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private static class CheckoutItem {

        String productId;
        String productName;
        long quantity;
        double price;

        CheckoutItem(
                String productId,
                String productName,
                long quantity,
                double price
        ) {
            this.productId = productId;
            this.productName = productName;
            this.quantity = quantity;
            this.price = price;
        }
    }
}
