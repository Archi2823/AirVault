
package com.archi.airvault;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CategoriesActivity extends AppCompatActivity {

    private EditText etCategorySearch;
    private TextView tvCategoryCount;
    private TextView tvCategoryEmpty;
    private GridLayout categoryGrid;

    private final List<CategoryItem> categoryList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_categories);

        initializeViews();
        setupSearch();
        setupClickListeners();
        loadCategories();
    }

    private void initializeViews() {

        etCategorySearch = findViewById(R.id.etCategorySearch);
        tvCategoryCount = findViewById(R.id.tvCategoryCount);
        tvCategoryEmpty = findViewById(R.id.tvCategoryEmpty);
        categoryGrid = findViewById(R.id.categoryGrid);

    }

    private void setupClickListeners() {

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

    }

    private void setupSearch() {

        etCategorySearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                displayCategories(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }

        });
    }

    private void loadCategories() {

        categoryGrid.removeAllViews();

        tvCategoryEmpty.setVisibility(View.VISIBLE);
        tvCategoryEmpty.setText("Loading categories...");

        FirebaseHelper.getFirestore()
                .collection("categories")
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    categoryList.clear();

                    for (DocumentSnapshot document : querySnapshot.getDocuments()) {

                        Boolean active = document.getBoolean("isActive");

                        if (active == null || !active) {
                            continue;
                        }

                        String name = document.getString("categoryName");

                        if (name == null || name.trim().isEmpty()) {
                            name = document.getString("name");
                        }

                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        String description = document.getString("description");
                        String iconText = document.getString("iconText");

                        categoryList.add(new CategoryItem(
                                document.getId(),
                                name,
                                description == null
                                        ? "Explore available spare parts"
                                        : description,
                                iconText == null ? "HVAC" : iconText
                        ));
                    }

                    displayCategories(etCategorySearch.getText().toString());

                })
                .addOnFailureListener(exception -> {

                    tvCategoryEmpty.setVisibility(View.VISIBLE);
                    tvCategoryEmpty.setText(
                            "Unable to load categories. Please try again."
                    );

                    Toast.makeText(
                            this,
                            FirebaseErrorHandler.getMessage(exception),
                            Toast.LENGTH_LONG
                    ).show();

                });
    }

    private void displayCategories(String searchText) {

        categoryGrid.removeAllViews();

        String query = searchText.trim().toLowerCase(Locale.ROOT);

        List<CategoryItem> filteredList = new ArrayList<>();

        for (CategoryItem item : categoryList) {

            if (item.name.toLowerCase(Locale.ROOT).contains(query)
                    || item.description.toLowerCase(Locale.ROOT).contains(query)) {

                filteredList.add(item);

            }
        }

        tvCategoryCount.setText(filteredList.size() + " categories");

        if (filteredList.isEmpty()) {

            tvCategoryEmpty.setVisibility(View.VISIBLE);

            if (categoryList.isEmpty()) {
                tvCategoryEmpty.setText("No categories available yet.");
            } else {
                tvCategoryEmpty.setText("No matching categories found.");
            }

            return;
        }

        tvCategoryEmpty.setVisibility(View.GONE);

        for (int i = 0; i < filteredList.size(); i++) {

            CategoryItem item = filteredList.get(i);

            categoryGrid.addView(createCategoryCard(item, i));

        }
    }

    private MaterialCardView createCategoryCard(CategoryItem item, int position) {

        MaterialCardView card = new MaterialCardView(this);

        GridLayout.LayoutParams params = new GridLayout.LayoutParams();

        params.width = 0;
        params.height = dp(158);
        params.columnSpec = GridLayout.spec(position % 2, 1f);
        params.rowSpec = GridLayout.spec(position / 2);
        params.setMargins(dp(5), dp(5), dp(5), dp(5));

        card.setLayoutParams(params);
        card.setRadius(dp(16));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE8EBF0);
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout content = new LinearLayout(this);

        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(15), dp(15), dp(15), dp(12));

        TextView icon = new TextView(this);

        icon.setText(item.iconText);
        icon.setTextColor(0xFFF28C28);
        icon.setTextSize(12);
        icon.setTypeface(null, android.graphics.Typeface.BOLD);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(
                createRoundedBackground(0xFFFFF1E4, 10)
        );

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(48), dp(38));

        content.addView(icon, iconParams);

        TextView name = new TextView(this);

        name.setText(item.name);
        name.setTextColor(0xFF202B38);
        name.setTextSize(15);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setMaxLines(2);
        name.setPadding(0, dp(12), 0, 0);

        content.addView(name);

        TextView description = new TextView(this);

        description.setText(item.description);
        description.setTextColor(0xFF7B8794);
        description.setTextSize(11);
        description.setMaxLines(2);
        description.setPadding(0, dp(5), 0, 0);

        content.addView(description);

        card.addView(content);

        card.setOnClickListener(v -> openProductListing(item));

        return card;
    }

    private void openProductListing(CategoryItem item) {

        Intent intent = new Intent(
                CategoriesActivity.this,
                ProductListingActivity.class
        );

        intent.putExtra("categoryId", item.id);
        intent.putExtra("categoryName", item.name);

        startActivity(intent);

    }

    private android.graphics.drawable.GradientDrawable createRoundedBackground(
            int color, int radius) {

        android.graphics.drawable.GradientDrawable drawable =
                new android.graphics.drawable.GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private int dp(int value) {

        return (int) (value * getResources().getDisplayMetrics().density);

    }

    private static class CategoryItem {

        String id;
        String name;
        String description;
        String iconText;

        CategoryItem(String id, String name, String description, String iconText) {

            this.id = id;
            this.name = name;
            this.description = description;
            this.iconText = iconText;

        }
    }
}
