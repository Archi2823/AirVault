
package com.archi.airvault;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ManageProductsActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseFirestore db;

    private TextView tvTotalProducts;
    private TextView tvLowStock;
    private TextView tvProductCount;
    private TextView tvProductEmpty;

    private EditText etProductSearch;
    private LinearLayout productContainer;

    private final List<ProductEntry> products = new ArrayList<>();
    private final List<CategoryEntry> categories = new ArrayList<>();
    private final List<Runnable> categoryLoadCallbacks = new ArrayList<>();

    private boolean isAdminVerified = false;
    private boolean isLoading = false;
    private boolean categoriesLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_products);

        db = FirebaseHelper.getFirestore();

        initializeViews();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnAddProduct).setOnClickListener(v ->
                openAddProductDialog()
        );

        setupSearch();
        verifyAdmin();
    }

    private void initializeViews() {
        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvLowStock = findViewById(R.id.tvLowStock);
        tvProductCount = findViewById(R.id.tvProductCount);
        tvProductEmpty = findViewById(R.id.tvProductEmpty);

        etProductSearch = findViewById(R.id.etProductSearch);
        productContainer = findViewById(R.id.productContainer);
    }

    private void verifyAdmin() {

        if (com.google.firebase.auth.FirebaseAuth.getInstance()
                .getCurrentUser() == null) {
            rejectAdmin();
            return;
        }

        String uid = com.google.firebase.auth.FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        if (!ADMIN_UID.equals(uid)) {
            rejectAdmin();
            return;
        }

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) return;

                    boolean valid = document.exists()
                            && "admin".equalsIgnoreCase(
                            document.getString("role"))
                            && Boolean.TRUE.equals(
                            document.getBoolean("isActive"));

                    if (!valid) {
                        rejectAdmin();
                        return;
                    }

                    isAdminVerified = true;
                    loadCategories();
                })
                .addOnFailureListener(exception -> {
                    if (!isFinishing()) {
                        showError(exception);
                        rejectAdmin();
                    }
                });
    }

    private void rejectAdmin() {
        isAdminVerified = false;

        Toast.makeText(this,
                "Admin access denied.",
                Toast.LENGTH_LONG).show();

        finish();
    }

    // Initial category loading
    private void loadCategories() {
        loadCategories(null);
    }

    // Fetch categories from Firestore.
    // If another request is already running, callbacks wait for it.
    private void loadCategories(Runnable callback) {

        if (!isAdminVerified || isFinishing() || isDestroyed()) {
            return;
        }

        if (callback != null) {
            categoryLoadCallbacks.add(callback);
        }

        if (categoriesLoading) {
            return;
        }

        categoriesLoading = true;

        db.collection("categories")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) {
                        categoriesLoading = false;
                        categoryLoadCallbacks.clear();
                        return;
                    }

                    categories.clear();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        Boolean activeValue =
                                document.getBoolean("isActive");

                        // Only explicitly active categories are selectable.
                        if (!Boolean.TRUE.equals(activeValue)) {
                            continue;
                        }

                        String name = document.getString("categoryName");

                        if (name == null || name.trim().isEmpty()) {
                            name = document.getString("name");
                        }

                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        categories.add(new CategoryEntry(
                                document.getId(),
                                name.trim()
                        ));
                    }

                    categoriesLoading = false;

                    loadProducts();

                    List<Runnable> callbacks =
                            new ArrayList<>(categoryLoadCallbacks);

                    categoryLoadCallbacks.clear();

                    for (Runnable action : callbacks) {
                        action.run();
                    }

                })
                .addOnFailureListener(exception -> {

                    categoriesLoading = false;

                    List<Runnable> callbacks =
                            new ArrayList<>(categoryLoadCallbacks);

                    categoryLoadCallbacks.clear();

                    showError(exception);

                    for (Runnable action : callbacks) {
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(this,
                                    "Unable to load categories. Please try again.",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    private void openAddProductDialog() {

        if (!isAdminVerified) {
            return;
        }

        Toast.makeText(this,
                "Loading active categories...",
                Toast.LENGTH_SHORT).show();

        // Fetch again when Add Product is clicked,
        // so newly created categories are also available.
        loadCategories(() -> {

            if (isFinishing() || isDestroyed()) return;

            if (categories.isEmpty()) {
                Toast.makeText(this,
                        "No active categories found. Check Manage Categories.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            showProductDialog(null);
        });
    }

    private void loadProducts() {

        if (!isAdminVerified || isLoading) return;

        isLoading = true;

        tvProductEmpty.setVisibility(View.VISIBLE);
        tvProductEmpty.setText("Loading inventory...");

        db.collection("products")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) {
                        isLoading = false;
                        return;
                    }

                    products.clear();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        String name = document.getString("productName");

                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        String categoryId = document.getString("categoryId");
                        String description = document.getString("description");
                        String imageUrl = document.getString("imageUrl");

                        Number priceValue = getNumber(document, "price");
                        Number stockValue = getNumber(document, "stock");

                        double price = priceValue == null
                                ? 0 : priceValue.doubleValue();

                        long stock = stockValue == null
                                ? 0 : stockValue.longValue();

                        boolean active = !Boolean.FALSE.equals(
                                document.getBoolean("isActive"));

                        products.add(new ProductEntry(
                                document.getId(),
                                name,
                                categoryId == null ? "" : categoryId,
                                description == null ? "" : description,
                                imageUrl == null ? "" : imageUrl,
                                price,
                                stock,
                                active
                        ));
                    }

                    isLoading = false;

                    displayProducts(etProductSearch.getText().toString());

                })
                .addOnFailureListener(exception -> {

                    isLoading = false;

                    if (isFinishing()) return;

                    showError(exception);
                    tvProductEmpty.setVisibility(View.VISIBLE);
                    tvProductEmpty.setText("Unable to load inventory.");
                });
    }

    private Number getNumber(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        return value instanceof Number ? (Number) value : null;
    }

    private void setupSearch() {

        etProductSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(CharSequence s, int start,
                                          int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start,
                                      int before, int count) {
                displayProducts(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void displayProducts(String search) {

        productContainer.removeAllViews();

        String query = search.trim().toLowerCase(Locale.ROOT);

        int lowStockCount = 0;
        int visibleCount = 0;

        for (ProductEntry product : products) {

            if (product.stock <= 5) {
                lowStockCount++;
            }

            if (!product.name.toLowerCase(Locale.ROOT).contains(query)
                    && !product.description.toLowerCase(Locale.ROOT)
                    .contains(query)) {
                continue;
            }

            visibleCount++;
            productContainer.addView(createProductCard(product));
        }

        tvTotalProducts.setText(String.valueOf(products.size()));
        tvLowStock.setText(String.valueOf(lowStockCount));
        tvProductCount.setText(visibleCount + " products");

        tvProductEmpty.setVisibility(
                visibleCount == 0 ? View.VISIBLE : View.GONE);

        if (visibleCount == 0) {
            tvProductEmpty.setText(
                    products.isEmpty()
                            ? "No products added yet."
                            : "No matching products found."
            );
        }
    }

    private View createProductCard(ProductEntry product) {

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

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
                        1
                );

        top.addView(name, nameParams);

        TextView status = new TextView(this);
        status.setText(product.active ? "ACTIVE" : "INACTIVE");
        status.setTextSize(10);
        status.setTypeface(null, android.graphics.Typeface.BOLD);
        status.setTextColor(product.active ? 0xFF26865C : 0xFFD34C5B);
        status.setBackgroundColor(product.active
                ? 0xFFE8F5ED : 0xFFFCEBED);
        status.setPadding(dp(9), dp(6), dp(9), dp(6));

        top.addView(status);
        content.addView(top);

        TextView category = new TextView(this);
        category.setText("Category: " + getCategoryName(product.categoryId));
        category.setTextColor(0xFF7B8794);
        category.setTextSize(12);

        LinearLayout.LayoutParams categoryParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        categoryParams.topMargin = dp(7);
        content.addView(category, categoryParams);

        TextView description = new TextView(this);
        description.setText(product.description.isEmpty()
                ? "No description provided."
                : product.description);
        description.setTextColor(0xFF687585);
        description.setTextSize(12);
        description.setMaxLines(2);

        LinearLayout.LayoutParams descParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        descParams.topMargin = dp(7);
        content.addView(description, descParams);

        LinearLayout details = new LinearLayout(this);
        details.setGravity(Gravity.CENTER_VERTICAL);
        details.setOrientation(LinearLayout.HORIZONTAL);

        TextView price = new TextView(this);
        price.setText(NumberFormat.getCurrencyInstance(
                new Locale("en", "IN")).format(product.price));
        price.setTextColor(0xFF14263D);
        price.setTextSize(17);
        price.setTypeface(null, android.graphics.Typeface.BOLD);

        details.addView(price, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1
        ));

        TextView stock = new TextView(this);
        stock.setText("Stock: " + product.stock);
        stock.setTextSize(12);
        stock.setTextColor(product.stock <= 5
                ? 0xFFD97706 : 0xFF26865C);

        details.addView(stock);

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        detailsParams.topMargin = dp(12);
        content.addView(details, detailsParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);

        MaterialButton edit = createButton("Edit", 0xFF14263D);

        MaterialButton toggle = createButton(
                product.active ? "Deactivate" : "Activate",
                product.active ? 0xFFB7791F : 0xFF26865C
        );

        MaterialButton delete = createButton("Delete", 0xFFD34C5B);

        actions.addView(edit);
        actions.addView(toggle);
        actions.addView(delete);

        LinearLayout.LayoutParams actionsParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        actionsParams.topMargin = dp(12);
        content.addView(actions, actionsParams);

        edit.setOnClickListener(v -> {
            if (isAdminVerified) {
                loadCategories(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        if (categories.isEmpty()) {
                            Toast.makeText(this,
                                    "No active categories found.",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            showProductDialog(product);
                        }
                    }
                });
            }
        });

        toggle.setOnClickListener(v -> toggleProduct(product));

        delete.setOnClickListener(v -> confirmDelete(product));

        return card;
    }

    private MaterialButton createButton(String text, int color) {

        MaterialButton button = new MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
        );

        button.setText(text);
        button.setTextColor(color);
        button.setTextSize(10);
        button.setAllCaps(false);
        button.setMinHeight(dp(36));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setStrokeColor(
                android.content.res.ColorStateList.valueOf(color));
        button.setStrokeWidth(dp(1));
        button.setCornerRadius(dp(8));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(38)
                );

        params.leftMargin = dp(5);
        button.setLayoutParams(params);

        return button;
    }

    private String getCategoryName(String categoryId) {

        for (CategoryEntry category : categories) {
            if (category.id.equals(categoryId)) {
                return category.name;
            }
        }

        return "Unassigned";
    }

    private void showProductDialog(ProductEntry existing) {

        if (!isAdminVerified) return;

        if (categories.isEmpty()) {
            Toast.makeText(this,
                    "No active categories found.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), dp(5));

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(form);

        EditText etName = createInput("Product name");
        EditText etDescription = createInput("Product description");
        EditText etImage = createInput("Image URL (HTTPS)");
        EditText etPrice = createInput("Selling price");
        EditText etStock = createInput("Available stock");

        etPrice.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER
                        | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        etStock.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER
        );

        Spinner spinner = new Spinner(this);

        List<String> categoryNames = new ArrayList<>();

        for (CategoryEntry category : categories) {
            categoryNames.add(category.name);
        }

        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categoryNames
        );

        categoryAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(categoryAdapter);

        if (existing != null) {

            etName.setText(existing.name);
            etDescription.setText(existing.description);
            etImage.setText(existing.imageUrl);
            etPrice.setText(String.valueOf(existing.price));
            etStock.setText(String.valueOf(existing.stock));

            for (int i = 0; i < categories.size(); i++) {
                if (categories.get(i).id.equals(existing.categoryId)) {
                    spinner.setSelection(i);
                    break;
                }
            }
        }

        addField(form, "Product name", etName);
        addField(form, "Description", etDescription);
        addField(form, "Image URL", etImage);
        addField(form, "Category", spinner);
        addField(form, "Price (₹)", etPrice);
        addField(form, "Stock quantity", etStock);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null
                        ? "Add New Product"
                        : "Edit Product")
                .setView(scrollView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(existing == null
                        ? "Add Product" : "Save Changes", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String name = etName.getText().toString().trim();

                        String description = etDescription.getText()
                                .toString().trim();

                        String imageUrl = etImage.getText()
                                .toString().trim();

                        String priceText = etPrice.getText()
                                .toString().trim();

                        String stockText = etStock.getText()
                                .toString().trim();

                        if (name.length() < 2) {
                            etName.setError("Enter a valid product name");
                            return;
                        }

                        if (priceText.isEmpty() || stockText.isEmpty()) {
                            Toast.makeText(this,
                                    "Enter price and stock.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        double price;
                        long stock;

                        try {
                            price = Double.parseDouble(priceText);
                            stock = Long.parseLong(stockText);
                        } catch (NumberFormatException exception) {
                            Toast.makeText(this,
                                    "Enter valid price and stock.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        if (!Double.isFinite(price)
                                || price <= 0 || stock < 0) {
                            Toast.makeText(this,
                                    "Price must be positive and stock cannot be negative.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }

                        if (!imageUrl.isEmpty()
                                && !android.util.Patterns.WEB_URL
                                .matcher(imageUrl).matches()) {
                            etImage.setError("Enter a valid image URL");
                            return;
                        }

                        if (!imageUrl.isEmpty()
                                && !imageUrl.startsWith("https://")) {
                            etImage.setError("Use an HTTPS image URL");
                            return;
                        }

                        int selectedPosition =
                                spinner.getSelectedItemPosition();

                        if (selectedPosition < 0
                                || selectedPosition >= categories.size()) {
                            Toast.makeText(this,
                                    "Please select a valid category.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        CategoryEntry selectedCategory =
                                categories.get(selectedPosition);

                        saveProduct(
                                existing,
                                name,
                                selectedCategory.id,
                                description,
                                imageUrl,
                                price,
                                stock,
                                dialog
                        );
                    });
        });

        dialog.show();
    }

    private EditText createInput(String hint) {

        EditText editText = new EditText(this);
        editText.setHint(hint);
        editText.setTextSize(14);
        editText.setSingleLine(false);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));

        return editText;
    }

    private void addField(LinearLayout parent, String label, View field) {

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(0xFF202B38);
        title.setTextSize(12);
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        titleParams.topMargin = dp(12);
        parent.addView(title, titleParams);

        parent.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
    }

    private void saveProduct(
            ProductEntry existing,
            String name,
            String categoryId,
            String description,
            String imageUrl,
            double price,
            long stock,
            AlertDialog dialog
    ) {

        if (!isAdminVerified) return;

        Map<String, Object> data = new HashMap<>();

        data.put("productName", name);
        data.put("categoryId", categoryId);
        data.put("description", description);
        data.put("imageUrl", imageUrl);
        data.put("price", price);
        data.put("stock", stock);
        data.put("isActive", existing == null || existing.active);
        data.put("updatedAt", FieldValue.serverTimestamp());

        if (existing == null) {
            data.put("createdAt", FieldValue.serverTimestamp());
        }

        com.google.android.gms.tasks.Task<?> task;

        if (existing == null) {
            task = db.collection("products").add(data);
        } else {
            task = db.collection("products")
                    .document(existing.id)
                    .update(data);
        }

        task.addOnSuccessListener(result -> {

            if (isFinishing() || isDestroyed()) return;

            dialog.dismiss();

            Toast.makeText(this,
                    existing == null
                            ? "Product added successfully."
                            : "Product updated successfully.",
                    Toast.LENGTH_SHORT).show();

            loadProducts();

        }).addOnFailureListener(this::showError);
    }

    private void toggleProduct(ProductEntry product) {

        if (!isAdminVerified) return;

        boolean newStatus = !product.active;

        db.collection("products")
                .document(product.id)
                .update(
                        "isActive", newStatus,
                        "updatedAt", FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {

                    if (isFinishing() || isDestroyed()) return;

                    Toast.makeText(this,
                            newStatus
                                    ? "Product activated."
                                    : "Product deactivated.",
                            Toast.LENGTH_SHORT).show();

                    loadProducts();
                })
                .addOnFailureListener(this::showError);
    }

    private void confirmDelete(ProductEntry product) {

        if (!isAdminVerified) return;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Product?")
                .setMessage("Are you sure you want to delete \""
                        + product.name
                        + "\"? This action cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {

                    db.collection("products")
                            .document(product.id)
                            .delete()
                            .addOnSuccessListener(unused -> {

                                if (isFinishing() || isDestroyed()) return;

                                Toast.makeText(this,
                                        "Product deleted.",
                                        Toast.LENGTH_SHORT).show();

                                loadProducts();
                            })
                            .addOnFailureListener(this::showError);
                })
                .show();
    }

    private void showError(Exception exception) {

        if (isFinishing() || isDestroyed()) return;

        Toast.makeText(this,
                FirebaseErrorHandler.getMessage(exception),
                Toast.LENGTH_LONG).show();
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private static class CategoryEntry {

        String id;
        String name;

        CategoryEntry(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static class ProductEntry {

        String id;
        String name;
        String categoryId;
        String description;
        String imageUrl;
        double price;
        long stock;
        boolean active;

        ProductEntry(
                String id,
                String name,
                String categoryId,
                String description,
                String imageUrl,
                double price,
                long stock,
                boolean active
        ) {
            this.id = id;
            this.name = name;
            this.categoryId = categoryId;
            this.description = description;
            this.imageUrl = imageUrl;
            this.price = price;
            this.stock = stock;
            this.active = active;
        }
    }
}
