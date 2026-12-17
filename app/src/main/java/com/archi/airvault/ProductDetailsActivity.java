
package com.archi.airvault;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;

import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ProductDetailsActivity extends AppCompatActivity {

    private TextView tvProductCategory;
    private TextView tvProductName;
    private TextView tvProductDescription;
    private TextView tvProductPrice;
    private TextView tvProductStock;
    private TextView tvQuantity;
    private TextView tvImagePlaceholder;

    private MaterialButton btnDecrease;
    private MaterialButton btnIncrease;
    private MaterialButton btnAddToCart;

    private String productId;
    private String productName;
    private String categoryId;
    private String description;
    private String imageUrl;

    private double productPrice = 0;
    private int quantity = 1;
    private long availableStock = 0;

    private boolean isAddingToCart = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_details);

        productId = getIntent().getStringExtra("productId");

        initializeViews();
        setupClickListeners();
        loadProductDetails();
    }

    private void initializeViews() {

        tvProductCategory = findViewById(R.id.tvProductCategory);
        tvProductName = findViewById(R.id.tvProductName);
        tvProductDescription = findViewById(R.id.tvProductDescription);
        tvProductPrice = findViewById(R.id.tvProductPrice);
        tvProductStock = findViewById(R.id.tvProductStock);
        tvQuantity = findViewById(R.id.tvQuantity);
        tvImagePlaceholder = findViewById(R.id.tvImagePlaceholder);

        btnDecrease = findViewById(R.id.btnDecrease);
        btnIncrease = findViewById(R.id.btnIncrease);
        btnAddToCart = findViewById(R.id.btnAddToCart);
    }

    private void setupClickListeners() {

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnDecrease.setOnClickListener(v -> {
            if (quantity > 1) {
                quantity--;
                updateQuantity();
            }
        });

        btnIncrease.setOnClickListener(v -> {
            if (quantity < availableStock) {
                quantity++;
                updateQuantity();
            } else {
                Toast.makeText(
                        this,
                        "Maximum available stock reached.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        btnAddToCart.setOnClickListener(v -> addToCart());
    }

    private void loadProductDetails() {

        if (productId == null || productId.trim().isEmpty()) {
            showError("Invalid product.");
            return;
        }

        setLoading(true);

        FirebaseHelper.getFirestore()
                .collection("products")
                .document(productId)
                .get()
                .addOnSuccessListener(document -> {

                    setLoading(false);

                    if (!document.exists()) {
                        showError("Product not found.");
                        return;
                    }

                    Boolean active = document.getBoolean("isActive");

                    if (active == null || !active) {
                        showError("This product is currently unavailable.");
                        return;
                    }

                    displayProduct(document);
                })
                .addOnFailureListener(exception -> {

                    setLoading(false);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    showError("Unable to load product details.");
                });
    }

    private void displayProduct(DocumentSnapshot document) {

        productName = document.getString("productName");
        categoryId = document.getString("categoryId");
        description = document.getString("description");
        imageUrl = document.getString("imageUrl");

        Object priceValue = document.get("price");
        Object stockValue = document.get("stock");

        productPrice = priceValue instanceof Number
                ? ((Number) priceValue).doubleValue()
                : 0;

        availableStock = stockValue instanceof Number
                ? ((Number) stockValue).longValue()
                : 0;

        tvProductName.setText(
                productName == null ? "Product" : productName
        );

        tvProductCategory.setText(
                categoryId == null
                        ? "HVAC SPARE PART"
                        : categoryId.replace("_", " ").toUpperCase(Locale.ROOT)
        );

        tvProductDescription.setText(
                description == null || description.trim().isEmpty()
                        ? "No product description available."
                        : description
        );

        tvProductPrice.setText(
                NumberFormat.getCurrencyInstance(
                        new Locale("en", "IN")
                ).format(productPrice)
        );

        if (availableStock > 0) {

            tvProductStock.setText(
                    availableStock + " units available"
            );

            tvProductStock.setTextColor(0xFF26865C);

            btnAddToCart.setEnabled(true);
            btnIncrease.setEnabled(true);

        } else {

            tvProductStock.setText("Out of stock");
            tvProductStock.setTextColor(0xFFD34C5B);

            btnAddToCart.setEnabled(false);
            btnIncrease.setEnabled(false);
        }

        tvImagePlaceholder.setText(
                imageUrl == null || imageUrl.trim().isEmpty()
                        || imageUrl.equalsIgnoreCase("Empty")
                        ? "PRODUCT IMAGE"
                        : "IMAGE AVAILABLE"
        );

        quantity = 1;
        updateQuantity();
    }

    private void addToCart() {

        if (isAddingToCart) {
            return;
        }

        FirebaseUser user = FirebaseHelper.getAuth().getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Please login to continue.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (availableStock <= 0 || quantity <= 0) {
            Toast.makeText(
                    this,
                    "This product is out of stock.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        isAddingToCart = true;
        btnAddToCart.setEnabled(false);
        btnAddToCart.setText("Adding to Cart...");

        DocumentReference cartRef = FirebaseHelper.getFirestore()
                .collection("users")
                .document(user.getUid())
                .collection("cart")
                .document(productId);

        FirebaseHelper.getFirestore()
                .runTransaction(transaction -> {

                    DocumentSnapshot cartDocument =
                            transaction.get(cartRef);

                    long existingQuantity = 0;

                    if (cartDocument.exists()) {

                        Object oldQuantity =
                                cartDocument.get("quantity");

                        if (oldQuantity instanceof Number) {
                            existingQuantity =
                                    ((Number) oldQuantity).longValue();
                        }
                    }

                    long totalQuantity = existingQuantity + quantity;

                    if (totalQuantity > availableStock) {
                        return false;
                    }

                    Map<String, Object> cartData = new HashMap<>();

                    cartData.put("productId", productId);
                    cartData.put("productName", productName);
                    cartData.put("categoryId", categoryId);
                    cartData.put("description", description);
                    cartData.put("imageUrl", imageUrl);
                    cartData.put("price", productPrice);
                    cartData.put("quantity", totalQuantity);
                    cartData.put("addedAt",
                            cartDocument.exists()
                                    ? cartDocument.get("addedAt")
                                    : FieldValue.serverTimestamp());
                    cartData.put("updatedAt", FieldValue.serverTimestamp());

                    transaction.set(cartRef, cartData);

                    return true;
                })
                .addOnSuccessListener(success -> {

                    isAddingToCart = false;
                    btnAddToCart.setEnabled(availableStock > 0);
                    btnAddToCart.setText("ADD TO CART");

                    if (success) {

                        Toast.makeText(
                                this,
                                "Product added to cart successfully!",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {

                        Toast.makeText(
                                this,
                                "Requested quantity exceeds available stock.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .addOnFailureListener(exception -> {

                    isAddingToCart = false;
                    btnAddToCart.setEnabled(availableStock > 0);
                    btnAddToCart.setText("ADD TO CART");

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateQuantity() {

        tvQuantity.setText(String.valueOf(quantity));

        btnDecrease.setEnabled(quantity > 1);

        btnIncrease.setEnabled(
                availableStock > 0 && quantity < availableStock
        );
    }

    private void setLoading(boolean loading) {

        if (loading) {
            tvProductName.setText("Loading product...");
            btnAddToCart.setEnabled(false);
        }
    }

    private void showError(String message) {

        tvProductName.setText(message);

        tvProductDescription.setText(
                "Please go back and select another product."
        );

        tvProductPrice.setText("--");
        tvProductStock.setText("Unavailable");

        btnAddToCart.setEnabled(false);
        btnIncrease.setEnabled(false);
    }
}
