
package com.archi.airvault;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class InventoryOverviewActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private FirebaseFirestore db;

    private TextView tvTotalProducts;
    private TextView tvTotalStock;
    private TextView tvLowStock;
    private TextView tvOutOfStock;
    private TextView tvInventoryCount;
    private TextView tvInventoryLoading;

    private EditText etInventorySearch;
    private LinearLayout inventoryContainer;

    private final List<InventoryProduct> products = new ArrayList<>();
    private final List<CategoryItem> categories = new ArrayList<>();

    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory_overview);

        sessionManager = new SessionManager(this);
        db = FirebaseHelper.getFirestore();

        initializeViews();

        findViewById(R.id.btnInventoryBack).setOnClickListener(v ->
                finish()
        );

        findViewById(R.id.btnInventoryRefresh).setOnClickListener(v ->
                loadInventory()
        );

        etInventorySearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
                displayInventory(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        if (!sessionManager.isLoggedIn()
                || !"warehouse_staff".equalsIgnoreCase(
                sessionManager.getUserRole())) {

            Toast.makeText(this,
                    "Warehouse Staff access required.",
                    Toast.LENGTH_LONG).show();

            finish();
            return;
        }

        loadInventory();
    }

    private void initializeViews() {

        tvTotalProducts = findViewById(R.id.tvInventoryTotalProducts);
        tvTotalStock = findViewById(R.id.tvInventoryTotalStock);
        tvLowStock = findViewById(R.id.tvInventoryLowStock);
        tvOutOfStock = findViewById(R.id.tvInventoryOutOfStock);
        tvInventoryCount = findViewById(R.id.tvInventoryCount);
        tvInventoryLoading = findViewById(R.id.tvInventoryLoading);

        etInventorySearch = findViewById(R.id.etInventorySearch);
        inventoryContainer = findViewById(R.id.inventoryContainer);
    }

    private void loadInventory() {

        if (isLoading) return;

        isLoading = true;
        products.clear();
        categories.clear();

        tvInventoryLoading.setVisibility(View.VISIBLE);
        tvInventoryLoading.setText("Loading inventory...");
        inventoryContainer.removeAllViews();

        db.collection("categories")
                .get()
                .addOnSuccessListener(categorySnapshot -> {

                    if (isFinishing() || isDestroyed()) {
                        isLoading = false;
                        return;
                    }

                    for (DocumentSnapshot document :
                            categorySnapshot.getDocuments()) {

                        String name = document.getString("categoryName");

                        if (name == null || name.trim().isEmpty()) {
                            name = document.getString("name");
                        }

                        if (name != null && !name.trim().isEmpty()) {
                            categories.add(new CategoryItem(
                                    document.getId(), name.trim()));
                        }
                    }

                    loadProducts();

                })
                .addOnFailureListener(exception -> {

                    isLoading = false;

                    if (isFinishing()) return;

                    tvInventoryLoading.setText(
                            "Unable to load categories. Please refresh.");

                    Toast.makeText(this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadProducts() {

        db.collection("products")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) {
                        isLoading = false;
                        return;
                    }

                    products.clear();

                    for (DocumentSnapshot document :
                            snapshot.getDocuments()) {

                        String name = document.getString("productName");

                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        String categoryId =
                                document.getString("categoryId");

                        String description =
                                document.getString("description");

                        Number stockValue = getNumber(document, "stock");
                        Number priceValue = getNumber(document, "price");

                        long stock = stockValue == null
                                ? 0 : stockValue.longValue();

                        double price = priceValue == null
                                ? 0 : priceValue.doubleValue();

                        boolean active = !Boolean.FALSE.equals(
                                document.getBoolean("isActive"));

                        products.add(new InventoryProduct(
                                document.getId(),
                                name.trim(),
                                categoryId == null ? "" : categoryId,
                                description == null ? "" : description,
                                price,
                                stock,
                                active
                        ));
                    }

                    isLoading = false;

                    displayInventory(
                            etInventorySearch.getText().toString());

                })
                .addOnFailureListener(exception -> {

                    isLoading = false;

                    if (isFinishing()) return;

                    tvInventoryLoading.setText(
                            "Unable to load inventory. Please refresh.");

                    Toast.makeText(this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG).show();
                });
    }

    private Number getNumber(
            DocumentSnapshot document, String field) {

        Object value = document.get(field);

        return value instanceof Number
                ? (Number) value : null;
    }

    private void displayInventory(String search) {

        inventoryContainer.removeAllViews();

        int lowStockCount = 0;
        int outOfStockCount = 0;
        long totalStock = 0;

        for (InventoryProduct product : products) {

            if (product.stock <= 0) {
                outOfStockCount++;
            } else if (product.stock <= 5) {
                lowStockCount++;
            }

            if (product.active && product.stock > 0) {
                totalStock += product.stock;
            }
        }

        tvTotalProducts.setText(String.valueOf(products.size()));
        tvTotalStock.setText(String.valueOf(totalStock));
        tvLowStock.setText(String.valueOf(lowStockCount));
        tvOutOfStock.setText(String.valueOf(outOfStockCount));

        String query = search.trim().toLowerCase(Locale.ROOT);
        int visibleCount = 0;

        for (InventoryProduct product : products) {

            String category = getCategoryName(product.categoryId);

            boolean matches =
                    product.name.toLowerCase(Locale.ROOT).contains(query)
                            || product.description.toLowerCase(Locale.ROOT)
                            .contains(query)
                            || category.toLowerCase(Locale.ROOT).contains(query);

            if (!matches) continue;

            visibleCount++;
            inventoryContainer.addView(createProductCard(product));
        }

        tvInventoryCount.setText(visibleCount + " products");

        tvInventoryLoading.setVisibility(
                visibleCount == 0 ? View.VISIBLE : View.GONE);

        if (visibleCount == 0) {
            tvInventoryLoading.setText(
                    products.isEmpty()
                            ? "No products available in inventory."
                            : "No matching products found.");
        }
    }

    private View createProductCard(InventoryProduct product) {

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);
        card.setRadius(dp(14));
        card.setCardElevation(dp(1));
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE4E8ED);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(15), dp(16), dp(15));

        card.addView(content);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(product.name);
        name.setTextColor(0xFF14263D);
        name.setTextSize(16);
        name.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1);

        top.addView(name, nameParams);

        TextView status = new TextView(this);

        String stockStatus;

        if (!product.active) {
            stockStatus = "INACTIVE";
        } else if (product.stock <= 0) {
            stockStatus = "OUT OF STOCK";
        } else if (product.stock <= 5) {
            stockStatus = "LOW STOCK";
        } else {
            stockStatus = "AVAILABLE";
        }

        status.setText(stockStatus);
        status.setTextSize(10);
        status.setTypeface(null, android.graphics.Typeface.BOLD);

        int statusColor;
        int statusBackground;

        if (!product.active || product.stock <= 0) {
            statusColor = 0xFFD34C5B;
            statusBackground = 0xFFFCEBED;
        } else if (product.stock <= 5) {
            statusColor = 0xFFD97706;
            statusBackground = 0xFFFFF3DF;
        } else {
            statusColor = 0xFF26865C;
            statusBackground = 0xFFE8F5ED;
        }

        status.setTextColor(statusColor);
        status.setBackgroundColor(statusBackground);
        status.setPadding(dp(9), dp(6), dp(9), dp(6));

        top.addView(status);
        content.addView(top);

        TextView category = new TextView(this);
        category.setText("Category: "
                + getCategoryName(product.categoryId));
        category.setTextColor(0xFF7B8794);
        category.setTextSize(12);

        LinearLayout.LayoutParams categoryParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        categoryParams.topMargin = dp(7);
        content.addView(category, categoryParams);

        TextView description = new TextView(this);

        description.setText(product.description.isEmpty()
                ? "No description provided."
                : product.description);

        description.setTextColor(0xFF687585);
        description.setTextSize(12);
        description.setMaxLines(3);

        LinearLayout.LayoutParams descParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        descParams.topMargin = dp(7);
        content.addView(description, descParams);

        TextView price = new TextView(this);

        price.setText("Price: ₹"
                + String.format(Locale.ENGLISH, "%.2f", product.price));

        price.setTextColor(0xFF14263D);
        price.setTextSize(14);
        price.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams priceParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        priceParams.topMargin = dp(10);
        content.addView(price, priceParams);

        TextView stock = new TextView(this);

        stock.setText("Available Stock: " + product.stock);
        stock.setTextSize(13);
        stock.setTypeface(null, android.graphics.Typeface.BOLD);

        stock.setTextColor(product.stock <= 5
                ? 0xFFD97706 : 0xFF26865C);

        LinearLayout.LayoutParams stockParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        stockParams.topMargin = dp(5);
        content.addView(stock, stockParams);

        return card;
    }

    private String getCategoryName(String categoryId) {

        for (CategoryItem category : categories) {

            if (category.id.equals(categoryId)) {
                return category.name;
            }
        }

        return "Unassigned";
    }

    private int dp(float value) {

        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private static class CategoryItem {

        String id;
        String name;

        CategoryItem(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static class InventoryProduct {

        String id;
        String name;
        String categoryId;
        String description;
        double price;
        long stock;
        boolean active;

        InventoryProduct(
                String id,
                String name,
                String categoryId,
                String description,
                double price,
                long stock,
                boolean active) {

            this.id = id;
            this.name = name;
            this.categoryId = categoryId;
            this.description = description;
            this.price = price;
            this.stock = stock;
            this.active = active;
        }
    }
}
