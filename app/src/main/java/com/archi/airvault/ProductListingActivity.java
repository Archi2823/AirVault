
package com.archi.airvault;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProductListingActivity extends AppCompatActivity {

    private static final String TAG = "ProductListing";

    private TextView tvCategoryTitle;
    private TextView tvProductSubtitle;
    private TextView tvProductCount;
    private TextView tvProductEmpty;

    private EditText etProductSearch;
    private RecyclerView rvProducts;

    private final List<Product> productList = new ArrayList<>();
    private final List<Product> filteredProducts = new ArrayList<>();

    private ProductAdapter adapter;

    private String categoryId;
    private String categoryName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_listing);

        categoryId = getIntent().getStringExtra("categoryId");
        categoryName = getIntent().getStringExtra("categoryName");

        initializeViews();
        setupRecyclerView();
        setupSearch();

        tvCategoryTitle.setText(
                categoryName == null ? "Products" : categoryName
        );

        tvProductSubtitle.setText(
                "Explore available " +
                        (categoryName == null
                                ? "products"
                                : categoryName.toLowerCase(Locale.ROOT))
        );

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadProducts();
    }

    private void initializeViews() {

        tvCategoryTitle = findViewById(R.id.tvCategoryTitle);
        tvProductSubtitle = findViewById(R.id.tvProductSubtitle);
        tvProductCount = findViewById(R.id.tvProductCount);
        tvProductEmpty = findViewById(R.id.tvProductEmpty);

        etProductSearch = findViewById(R.id.etProductSearch);
        rvProducts = findViewById(R.id.rvProducts);
    }

    private void setupRecyclerView() {

        rvProducts.setLayoutManager(new LinearLayoutManager(this));

        adapter = new ProductAdapter(this, filteredProducts);

        rvProducts.setAdapter(adapter);
    }
    private void setupSearch() {

        etProductSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
                filterProducts(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void loadProducts() {

        tvProductEmpty.setVisibility(View.VISIBLE);
        tvProductEmpty.setText("Loading products...");

        if (categoryId == null || categoryId.trim().isEmpty()) {

            tvProductEmpty.setText("Invalid category.");
            return;
        }

        Log.d(TAG, "Loading products for category: " + categoryId);

        FirebaseHelper.getFirestore()
                .collection("products")
                .whereEqualTo("categoryId", categoryId)
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    productList.clear();

                    Log.d(TAG, "Products found: " +
                            querySnapshot.size());

                    for (DocumentSnapshot document :
                            querySnapshot.getDocuments()) {

                        String name =
                                document.getString("productName");

                        String description =
                                document.getString("description");

                        String imageUrl =
                                document.getString("imageUrl");

                        String productCategoryId =
                                document.getString("categoryId");

                        Number priceValue =
                                getNumberValue(document, "price");

                        Number stockValue =
                                getNumberValue(document, "stock");

                        double price = priceValue == null
                                ? 0
                                : priceValue.doubleValue();

                        long stock = stockValue == null
                                ? 0
                                : stockValue.longValue();

                        if (name == null ||
                                productCategoryId == null) {
                            continue;
                        }

                        Product product = new Product(
                                document.getId(),
                                name,
                                productCategoryId,
                                description == null ? "" : description,
                                imageUrl == null ? "" : imageUrl,
                                price,
                                stock
                        );

                        productList.add(product);
                    }

                    filterProducts(
                            etProductSearch.getText().toString()
                    );

                })
                .addOnFailureListener(exception -> {

                    Log.e(TAG, "Product loading failed",
                            exception);

                    tvProductEmpty.setVisibility(View.VISIBLE);

                    tvProductEmpty.setText(
                            "Unable to load products. Please try again."
                    );

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                });
    }

    private Number getNumberValue(
            DocumentSnapshot document,
            String fieldName
    ) {

        Object value = document.get(fieldName);

        if (value instanceof Number) {
            return (Number) value;
        }

        return null;
    }

    private void filterProducts(String searchText) {

        filteredProducts.clear();

        String query = searchText.trim()
                .toLowerCase(Locale.ROOT);

        for (Product product : productList) {

            if (product.getProductName()
                    .toLowerCase(Locale.ROOT).contains(query)

                    || product.getDescription()
                    .toLowerCase(Locale.ROOT).contains(query)) {

                filteredProducts.add(product);
            }
        }

        adapter.notifyDataSetChanged();

        tvProductCount.setText(
                filteredProducts.size() + " products"
        );

        if (filteredProducts.isEmpty()) {

            tvProductEmpty.setVisibility(View.VISIBLE);

            tvProductEmpty.setText(
                    productList.isEmpty()
                            ? "No products available in this category."
                            : "No matching products found."
            );

        } else {

            tvProductEmpty.setVisibility(View.GONE);
        }
    }
}
