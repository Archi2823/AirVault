
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CartActivity extends AppCompatActivity
        implements CartAdapter.CartActionListener {

    private TextView tvCartSubtitle;
    private TextView tvCartItemCount;
    private TextView tvCartSubtotal;
    private TextView tvCartTotal;

    private RecyclerView rvCartItems;

    private View layoutEmptyCart;
    private MaterialCardView summaryCard;

    private MaterialButton btnBack;
    private MaterialButton btnContinueShopping;
    private MaterialButton btnCheckout;

    private CartAdapter adapter;

    private final List<CartItem> cartItems = new ArrayList<>();

    private String userId;

    private boolean isUpdatingCart = false;

    private final NumberFormat currencyFormat =
            NumberFormat.getCurrencyInstance(new Locale("en", "IN"));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);

        initializeViews();

        FirebaseUser user = FirebaseHelper.getAuth().getCurrentUser();

        if (user == null) {
            redirectToLogin();
            return;
        }

        userId = user.getUid();

        setupRecyclerView();
        setupClickListeners();
        loadCart();
    }

    private void initializeViews() {

        tvCartSubtitle = findViewById(R.id.tvCartSubtitle);
        tvCartItemCount = findViewById(R.id.tvCartItemCount);
        tvCartSubtotal = findViewById(R.id.tvCartSubtotal);
        tvCartTotal = findViewById(R.id.tvCartTotal);

        rvCartItems = findViewById(R.id.rvCartItems);

        layoutEmptyCart = findViewById(R.id.layoutEmptyCart);
        summaryCard = findViewById(R.id.summaryCard);

        btnBack = findViewById(R.id.btnBack);
        btnContinueShopping = findViewById(R.id.btnContinueShopping);
        btnCheckout = findViewById(R.id.btnCheckout);

        btnCheckout.setEnabled(false);
    }

    private void setupRecyclerView() {

        rvCartItems.setLayoutManager(
                new LinearLayoutManager(this)
        );

        adapter = new CartAdapter(cartItems, this);
        rvCartItems.setAdapter(adapter);
    }

    private void setupClickListeners() {

        btnBack.setOnClickListener(v -> finish());

        btnContinueShopping.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CartActivity.this,
                    CategoriesActivity.class
            );
            startActivity(intent);
            finish();
        });

        btnCheckout.setOnClickListener(v -> openCheckout());
    }

    private void openCheckout() {

        if (cartItems.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please add products to your cart first.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (isUpdatingCart) {
            Toast.makeText(
                    this,
                    "Please wait while cart is updating.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(
                CartActivity.this,
                CheckoutActivity.class
        );

        startActivity(intent);
    }

    private void loadCart() {

        tvCartSubtitle.setText("Loading your cart...");

        rvCartItems.setVisibility(View.GONE);
        layoutEmptyCart.setVisibility(View.GONE);
        summaryCard.setVisibility(View.GONE);

        btnCheckout.setEnabled(false);

        FirebaseHelper.getFirestore()
                .collection("users")
                .document(userId)
                .collection("cart")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    cartItems.clear();

                    for (DocumentSnapshot document : querySnapshot) {

                        Object priceValue = document.get("price");
                        Object quantityValue = document.get("quantity");

                        double price = priceValue instanceof Number
                                ? ((Number) priceValue).doubleValue()
                                : 0;

                        long quantity = quantityValue instanceof Number
                                ? ((Number) quantityValue).longValue()
                                : 0;

                        CartItem item = new CartItem(
                                document.getId(),
                                document.getString("productName"),
                                document.getString("categoryId"),
                                document.getString("description"),
                                document.getString("imageUrl"),
                                price,
                                quantity
                        );

                        if (quantity > 0) {
                            cartItems.add(item);
                        }
                    }

                    adapter.notifyDataSetChanged();
                    updateCartSummary();
                })
                .addOnFailureListener(exception -> {

                    tvCartSubtitle.setText("Unable to load cart.");
                    btnCheckout.setEnabled(false);

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateCartSummary() {

        if (cartItems.isEmpty()) {

            rvCartItems.setVisibility(View.GONE);
            layoutEmptyCart.setVisibility(View.VISIBLE);
            summaryCard.setVisibility(View.GONE);

            tvCartSubtitle.setText("No products added yet");
            tvCartItemCount.setText("0 ITEMS");

            btnCheckout.setEnabled(false);

            return;
        }

        rvCartItems.setVisibility(View.VISIBLE);
        layoutEmptyCart.setVisibility(View.GONE);
        summaryCard.setVisibility(View.VISIBLE);

        long totalItems = 0;
        double subtotal = 0;

        for (CartItem item : cartItems) {

            totalItems += item.getQuantity();
            subtotal += item.getTotalPrice();
        }

        tvCartSubtitle.setText(
                totalItems + " products in your cart"
        );

        tvCartItemCount.setText(
                totalItems + (totalItems == 1 ? " ITEM" : " ITEMS")
        );

        tvCartSubtotal.setText(
                currencyFormat.format(subtotal)
        );

        tvCartTotal.setText(
                currencyFormat.format(subtotal)
        );

        btnCheckout.setEnabled(!isUpdatingCart);
    }

    @Override
    public void onIncrease(CartItem item) {

        if (isUpdatingCart) return;

        updateQuantity(item, 1);
    }

    @Override
    public void onDecrease(CartItem item) {

        if (isUpdatingCart) return;

        if (item.getQuantity() > 1) {
            updateQuantity(item, -1);
        }
    }

    private void updateQuantity(CartItem item, int change) {

        if (isUpdatingCart) return;

        isUpdatingCart = true;
        btnCheckout.setEnabled(false);

        DocumentReference productRef = FirebaseHelper.getFirestore()
                .collection("products")
                .document(item.getProductId());

        DocumentReference cartRef = FirebaseHelper.getFirestore()
                .collection("users")
                .document(userId)
                .collection("cart")
                .document(item.getProductId());

        FirebaseHelper.getFirestore()
                .runTransaction(transaction -> {

                    DocumentSnapshot productDocument =
                            transaction.get(productRef);

                    DocumentSnapshot cartDocument =
                            transaction.get(cartRef);

                    if (!productDocument.exists()
                            || !cartDocument.exists()) {
                        return -1L;
                    }

                    Boolean active =
                            productDocument.getBoolean("isActive");

                    if (active == null || !active) {
                        return -1L;
                    }

                    Object stockValue = productDocument.get("stock");
                    Object quantityValue = cartDocument.get("quantity");

                    long stock = stockValue instanceof Number
                            ? ((Number) stockValue).longValue()
                            : 0;

                    long currentQuantity =
                            quantityValue instanceof Number
                                    ? ((Number) quantityValue).longValue()
                                    : 0;

                    long newQuantity = currentQuantity + change;

                    if (newQuantity < 1 || newQuantity > stock) {
                        return -1L;
                    }

                    Object priceValue = productDocument.get("price");

                    double price = priceValue instanceof Number
                            ? ((Number) priceValue).doubleValue()
                            : 0;

                    Map<String, Object> updatedData = new HashMap<>();

                    updatedData.put("productId", item.getProductId());

                    updatedData.put(
                            "productName",
                            productDocument.getString("productName")
                    );

                    updatedData.put(
                            "categoryId",
                            productDocument.getString("categoryId")
                    );

                    updatedData.put(
                            "description",
                            productDocument.getString("description")
                    );

                    updatedData.put(
                            "imageUrl",
                            productDocument.getString("imageUrl")
                    );

                    updatedData.put("price", price);
                    updatedData.put("quantity", newQuantity);
                    updatedData.put(
                            "updatedAt",
                            FieldValue.serverTimestamp()
                    );

                    transaction.set(
                            cartRef,
                            updatedData,
                            SetOptions.merge()
                    );

                    return newQuantity;
                })
                .addOnSuccessListener(newQuantity -> {

                    isUpdatingCart = false;

                    if (newQuantity == -1L) {

                        Toast.makeText(
                                this,
                                "Product unavailable or stock limit reached.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    loadCart();
                })
                .addOnFailureListener(exception -> {

                    isUpdatingCart = false;

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    loadCart();
                });
    }

    @Override
    public void onRemove(CartItem item) {

        if (isUpdatingCart) return;

        isUpdatingCart = true;
        btnCheckout.setEnabled(false);

        FirebaseHelper.getFirestore()
                .collection("users")
                .document(userId)
                .collection("cart")
                .document(item.getProductId())
                .delete()
                .addOnSuccessListener(unused -> {

                    isUpdatingCart = false;

                    Toast.makeText(
                            this,
                            "Product removed from cart.",
                            Toast.LENGTH_SHORT
                    ).show();

                    loadCart();
                })
                .addOnFailureListener(exception -> {

                    isUpdatingCart = false;

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                    loadCart();
                });
    }

    private void redirectToLogin() {

        Intent intent = new Intent(
                CartActivity.this,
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
