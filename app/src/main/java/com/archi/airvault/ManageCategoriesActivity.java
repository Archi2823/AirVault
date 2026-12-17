
package com.archi.airvault;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManageCategoriesActivity extends AppCompatActivity {

    private static final String ADMIN_UID =
            "v0kAwrc0MbcW4MCi9MHJOj2BJKg1";

    private FirebaseFirestore firestore;
    private FirebaseAuth firebaseAuth;

    private TextView tvCategoryCount;
    private TextView tvCategoryEmpty;
    private LinearLayout categoryContainer;
    private MaterialButton btnAddCategory;

    private final List<CategoryItem> categoryList = new ArrayList<>();

    private boolean isAdminVerified = false;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_categories);

        firestore = FirebaseFirestore.getInstance();
        firebaseAuth = FirebaseAuth.getInstance();

        initializeViews();
        verifyAdminAccess();
    }

    private void initializeViews() {

        tvCategoryCount = findViewById(R.id.tvCategoryCount);
        tvCategoryEmpty = findViewById(R.id.tvCategoryEmpty);
        categoryContainer = findViewById(R.id.categoryContainer);
        btnAddCategory = findViewById(R.id.btnAddCategory);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        btnAddCategory.setOnClickListener(v -> {

            if (!isAdminVerified) {
                showMessage("Admin verification required.");
                return;
            }

            showCategoryDialog(null);
        });
    }

    private void verifyAdminAccess() {

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            rejectAccess();
            return;
        }

        String uid = user.getUid();

        if (!ADMIN_UID.equals(uid)) {
            rejectAccess();
            return;
        }

        firestore.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (!document.exists()) {
                        rejectAccess();
                        return;
                    }

                    String role = document.getString("role");
                    Boolean isActive = document.getBoolean("isActive");

                    if (!"admin".equalsIgnoreCase(role)
                            || !Boolean.TRUE.equals(isActive)) {

                        rejectAccess();
                        return;
                    }

                    isAdminVerified = true;

                    loadCategories();
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                                this,
                                FirebaseErrorHandler.getMessage(exception),
                                Toast.LENGTH_LONG
                        ).show();

                        rejectAccess();
                    }
                });
    }

    private void rejectAccess() {

        isAdminVerified = false;

        if (isFinishing() || isDestroyed()) {
            return;
        }

        Toast.makeText(
                this,
                "Admin access required.",
                Toast.LENGTH_LONG
        ).show();

        finish();
    }

    private void loadCategories() {

        if (!isAdminVerified || isLoading
                || isFinishing() || isDestroyed()) {
            return;
        }

        isLoading = true;

        categoryContainer.removeAllViews();

        tvCategoryEmpty.setVisibility(View.VISIBLE);
        tvCategoryEmpty.setText("Loading categories...");

        firestore.collection("categories")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) {
                        isLoading = false;
                        return;
                    }

                    categoryList.clear();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        String name = document.getString("categoryName");

                        if (name == null || name.trim().isEmpty()) {
                            name = document.getString("name");
                        }

                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        String description =
                                document.getString("description");

                        String iconText =
                                document.getString("iconText");

                        Boolean active =
                                document.getBoolean("isActive");

                        categoryList.add(new CategoryItem(
                                document.getId(),
                                name,
                                description == null ? "" : description,
                                iconText == null || iconText.trim().isEmpty()
                                        ? "HVAC" : iconText,
                                active == null || active
                        ));
                    }

                    isLoading = false;
                    displayCategories();
                })
                .addOnFailureListener(exception -> {

                    isLoading = false;

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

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

    private void displayCategories() {

        categoryContainer.removeAllViews();

        tvCategoryCount.setText(
                categoryList.size() + " categories"
        );

        if (categoryList.isEmpty()) {

            tvCategoryEmpty.setVisibility(View.VISIBLE);
            tvCategoryEmpty.setText(
                    "No categories available. Add your first category."
            );

            return;
        }

        tvCategoryEmpty.setVisibility(View.GONE);

        for (CategoryItem item : categoryList) {
            categoryContainer.addView(createCategoryCard(item));
        }
    }

    private MaterialCardView createCategoryCard(CategoryItem item) {

        MaterialCardView card = new MaterialCardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, dp(6), 0, dp(8));

        card.setLayoutParams(cardParams);
        card.setRadius(dp(15));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE8EBF0);
        card.setCardBackgroundColor(0xFFFFFFFF);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(15), dp(16), dp(15));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView icon = new TextView(this);
        icon.setText(item.iconText);
        icon.setTextColor(0xFFF28C28);
        icon.setTextSize(11);
        icon.setTypeface(null, Typeface.BOLD);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(roundedBackground(0xFFFFF1E2, 10));

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(48), dp(42));

        topRow.addView(icon, iconParams);

        LinearLayout titleArea = new LinearLayout(this);
        titleArea.setOrientation(LinearLayout.VERTICAL);
        titleArea.setPadding(dp(12), 0, 0, 0);

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        TextView name = new TextView(this);
        name.setText(item.name);
        name.setTextColor(0xFF202B38);
        name.setTextSize(16);
        name.setTypeface(null, Typeface.BOLD);
        name.setMaxLines(2);

        TextView status = new TextView(this);
        status.setText(item.isActive ? "ACTIVE" : "INACTIVE");
        status.setTextColor(
                item.isActive ? 0xFF26865C : 0xFFD34C5B
        );
        status.setTextSize(10);
        status.setTypeface(null, Typeface.BOLD);
        status.setPadding(0, dp(5), 0, 0);

        titleArea.addView(name);
        titleArea.addView(status);

        topRow.addView(titleArea, titleParams);
        content.addView(topRow);

        if (!item.description.isEmpty()) {

            TextView description = new TextView(this);
            description.setText(item.description);
            description.setTextColor(0xFF7B8794);
            description.setTextSize(12);
            description.setPadding(0, dp(12), 0, 0);

            content.addView(description);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams actionsParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        actionsParams.topMargin = dp(14);

        MaterialButton btnToggle = createOutlinedButton(
                item.isActive ? "Deactivate" : "Activate"
        );

        MaterialButton btnEdit = createOutlinedButton("Edit");

        MaterialButton btnDelete = createOutlinedButton("Delete");
        btnDelete.setTextColor(0xFFD34C5B);

        actions.addView(btnToggle, createButtonParams());
        actions.addView(btnEdit, createButtonParams());
        actions.addView(btnDelete, createButtonParams());

        content.addView(actions, actionsParams);

        card.addView(content);

        btnToggle.setOnClickListener(v ->
                updateCategoryStatus(item));

        btnEdit.setOnClickListener(v ->
                showCategoryDialog(item));

        btnDelete.setOnClickListener(v ->
                confirmDelete(item));

        return card;
    }

    private MaterialButton createOutlinedButton(String text) {

        MaterialButton button = new MaterialButton(
                this,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
        );

        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(11);
        button.setMinHeight(dp(38));
        button.setInsetTop(0);
        button.setInsetBottom(0);

        return button;
    }

    private LinearLayout.LayoutParams createButtonParams() {

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(38)
                );

        params.setMargins(dp(4), 0, 0, 0);

        return params;
    }

    private void showCategoryDialog(CategoryItem item) {

        if (!isAdminVerified) {
            showMessage("Admin verification required.");
            return;
        }

        boolean isEditing = item != null;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), dp(4));

        EditText etName = createInput(
                "Category name",
                isEditing ? item.name : ""
        );

        EditText etDescription = createInput(
                "Description",
                isEditing ? item.description : ""
        );

        EditText etIcon = createInput(
                "Short label (e.g. HVAC)",
                isEditing ? item.iconText : "HVAC"
        );

        form.addView(etName);
        form.addView(etDescription);
        form.addView(etIcon);

        CheckBox cbActive = new CheckBox(this);
        cbActive.setText("Category is active");
        cbActive.setTextColor(0xFF202B38);
        cbActive.setTextSize(13);
        cbActive.setChecked(!isEditing || item.isActive);

        LinearLayout.LayoutParams checkParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        checkParams.topMargin = dp(8);
        form.addView(cbActive, checkParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEditing ? "Edit Category" : "Add Category")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        isEditing ? "Save Changes" : "Add Category",
                        null
                )
                .create();

        dialog.setOnShowListener(unused -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String name = etName.getText().toString().trim();

                        String description = etDescription.getText()
                                .toString().trim();

                        String iconText = etIcon.getText()
                                .toString().trim();

                        if (name.isEmpty()) {
                            etName.setError("Enter category name");
                            etName.requestFocus();
                            return;
                        }

                        if (iconText.isEmpty()) {
                            etIcon.setError("Enter a short label");
                            etIcon.requestFocus();
                            return;
                        }

                        saveCategory(
                                item,
                                name,
                                description,
                                iconText,
                                cbActive.isChecked(),
                                dialog
                        );
                    });
        });

        dialog.show();
    }

    private EditText createInput(String hint, String value) {

        EditText editText = new EditText(this);

        editText.setSingleLine(false);
        editText.setTextSize(14);
        editText.setTextColor(0xFF202B38);
        editText.setHint(hint);
        editText.setText(value);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));
        editText.setBackground(roundedBackground(0xFFF5F6F8, 9));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(10);
        editText.setLayoutParams(params);

        return editText;
    }

    private void saveCategory(
            CategoryItem item,
            String name,
            String description,
            String iconText,
            boolean isActive,
            AlertDialog dialog) {

        if (!isAdminVerified) {
            showMessage("Admin verification required.");
            return;
        }

        boolean isEditing = item != null;

        Map<String, Object> data = new HashMap<>();

        data.put("categoryName", name);
        data.put("description", description);
        data.put("iconText", iconText);
        data.put("isActive", isActive);
        data.put("updatedAt", FieldValue.serverTimestamp());

        if (!isEditing) {
            data.put("createdAt", FieldValue.serverTimestamp());
        }

        btnAddCategory.setEnabled(false);

        if (isEditing) {

            firestore.collection("categories")
                    .document(item.id)
                    .update(data)
                    .addOnSuccessListener(unused -> {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        btnAddCategory.setEnabled(true);
                        dialog.dismiss();

                        showMessage("Category updated successfully.");

                        loadCategories();
                    })
                    .addOnFailureListener(exception ->
                            handleSaveFailure(exception));

        } else {

            firestore.collection("categories")
                    .add(data)
                    .addOnSuccessListener(reference -> {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        btnAddCategory.setEnabled(true);
                        dialog.dismiss();

                        showMessage("Category added successfully.");

                        loadCategories();
                    })
                    .addOnFailureListener(exception ->
                            handleSaveFailure(exception));
        }
    }

    private void handleSaveFailure(Exception exception) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        btnAddCategory.setEnabled(true);

        Toast.makeText(
                this,
                FirebaseErrorHandler.getMessage(exception),
                Toast.LENGTH_LONG
        ).show();
    }

    private void updateCategoryStatus(CategoryItem item) {

        if (!isAdminVerified) {
            showMessage("Admin verification required.");
            return;
        }

        boolean newStatus = !item.isActive;

        firestore.collection("categories")
                .document(item.id)
                .update(
                        "isActive", newStatus,
                        "updatedAt", FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    showMessage(
                            newStatus
                                    ? "Category activated."
                                    : "Category deactivated."
                    );

                    loadCategories();
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                                this,
                                FirebaseErrorHandler.getMessage(exception),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void confirmDelete(CategoryItem item) {

        if (!isAdminVerified) {
            showMessage("Admin verification required.");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete Category")
                .setMessage(
                        "Are you sure you want to delete \""
                                + item.name + "\"?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        deleteCategory(item))
                .show();
    }

    private void deleteCategory(CategoryItem item) {

        if (!isAdminVerified) {
            showMessage("Admin verification required.");
            return;
        }

        firestore.collection("categories")
                .document(item.id)
                .delete()
                .addOnSuccessListener(unused -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    showMessage("Category deleted successfully.");

                    loadCategories();
                })
                .addOnFailureListener(exception -> {

                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(
                                this,
                                FirebaseErrorHandler.getMessage(exception),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private GradientDrawable roundedBackground(
            int color,
            int radius) {

        GradientDrawable drawable = new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private int dp(int value) {

        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isAdminVerified && categoryContainer != null) {
            loadCategories();
        }
    }

    @Override
    protected void onDestroy() {
        isAdminVerified = false;
        super.onDestroy();
    }

    private static class CategoryItem {

        String id;
        String name;
        String description;
        String iconText;
        boolean isActive;

        CategoryItem(
                String id,
                String name,
                String description,
                String iconText,
                boolean isActive) {

            this.id = id;
            this.name = name;
            this.description = description;
            this.iconText = iconText;
            this.isActive = isActive;
        }
    }
}
