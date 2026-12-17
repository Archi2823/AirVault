
package com.archi.airvault;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MyOrdersActivity extends AppCompatActivity {

    private TextView tvPageTitle, tvPageSubtitle;
    private TextView tvOrderCount, tvOrderStatusSummary;
    private TextView tvEmptyTitle, tvEmptyMessage;

    private RecyclerView rvOrders;
    private LinearLayout layoutEmptyOrders;
    private ProgressBar progressOrders;
    private Button btnBack, btnShopNow;

    private FirebaseAuth auth;
    private FirebaseFirestore firestore;

    private final List<Order> orderList = new ArrayList<>();
    private OrdersAdapter adapter;

    private int completedQueries = 0;
    private boolean queryFailed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_orders);

        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        initializeViews();
        setupRecyclerView();
        setupListeners();

        loadOrders();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        tvPageTitle = findViewById(R.id.tvPageTitle);
        tvPageSubtitle = findViewById(R.id.tvPageSubtitle);

        tvOrderCount = findViewById(R.id.tvOrderCount);
        tvOrderStatusSummary = findViewById(R.id.tvOrderStatusSummary);

        rvOrders = findViewById(R.id.rvOrders);
        layoutEmptyOrders = findViewById(R.id.layoutEmptyOrders);
        progressOrders = findViewById(R.id.progressOrders);

        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        btnShopNow = findViewById(R.id.btnShopNow);

        tvPageTitle.setText("My Orders");
        tvPageSubtitle.setText("TRACK YOUR PURCHASES");
    }

    private void setupRecyclerView() {
        rvOrders.setLayoutManager(new LinearLayoutManager(this));
        rvOrders.setNestedScrollingEnabled(false);

        adapter = new OrdersAdapter();
        rvOrders.setAdapter(adapter);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnShopNow.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MyOrdersActivity.this,
                    CategoriesActivity.class
            );
            startActivity(intent);
        });
    }

    private void loadOrders() {
        if (auth.getCurrentUser() == null) {
            redirectToLogin();
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        progressOrders.setVisibility(View.VISIBLE);
        rvOrders.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.GONE);

        btnShopNow.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MyOrdersActivity.this,
                    CategoriesActivity.class
            );
            startActivity(intent);
        });

        orderList.clear();
        completedQueries = 0;
        queryFailed = false;

        adapter.notifyDataSetChanged();

        firestore.collection("orderRequests")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    addOrderRequests(snapshot);
                    onQueryCompleted();
                })
                .addOnFailureListener(e -> {
                    queryFailed = true;
                    onQueryCompleted();
                });

        firestore.collection("orders")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    addConfirmedOrders(snapshot);
                    onQueryCompleted();
                })
                .addOnFailureListener(e -> {
                    queryFailed = true;
                    onQueryCompleted();
                });
    }

    private void addOrderRequests(QuerySnapshot snapshot) {
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Order order = new Order();

            order.setId(document.getId());
            order.setDocumentType("request");

            String orderNumber = document.getString("orderNumber");

            if (orderNumber == null || orderNumber.trim().isEmpty()) {
                orderNumber = "REQ-" + document.getId();
            }

            order.setOrderNumber(orderNumber);
            order.setCustomerName(document.getString("customerName"));

            String status = document.getString("status");

            order.setStatus(
                    status == null ? "pending_verification" : status
            );

            order.setCreatedAt(document.getTimestamp("createdAt"));

            Object total = document.get("totalAmount");

            if (total instanceof Number) {
                order.setTotalAmount(((Number) total).doubleValue());
            }

            Object itemsObject = document.get("items");
            long itemCount = 0;

            if (itemsObject instanceof List<?>) {
                List<?> items = (List<?>) itemsObject;

                for (Object item : items) {
                    if (item instanceof Map<?, ?>) {
                        Object quantity =
                                ((Map<?, ?>) item).get("quantity");

                        if (quantity instanceof Number) {
                            itemCount += ((Number) quantity).longValue();
                        } else {
                            itemCount++;
                        }
                    }
                }
            }

            order.setItemCount(itemCount);
            orderList.add(order);
        }
    }

    private void addConfirmedOrders(QuerySnapshot snapshot) {
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Order order = new Order();

            order.setId(document.getId());
            order.setDocumentType("order");

            String orderNumber = document.getString("orderNumber");

            if (orderNumber == null || orderNumber.trim().isEmpty()) {
                orderNumber = "ORD-" + document.getId();
            }

            order.setOrderNumber(orderNumber);
            order.setCustomerName(document.getString("customerName"));

            String status = document.getString("status");

            order.setStatus(status == null ? "processing" : status);

            order.setCreatedAt(document.getTimestamp("createdAt"));

            Object total = document.get("totalAmount");

            if (total instanceof Number) {
                order.setTotalAmount(((Number) total).doubleValue());
            }

            long itemCount = 0;
            Object itemsObject = document.get("items");

            if (itemsObject instanceof List<?>) {
                List<?> items = (List<?>) itemsObject;

                for (Object item : items) {
                    if (item instanceof Map<?, ?>) {
                        Object quantity =
                                ((Map<?, ?>) item).get("quantity");

                        if (quantity instanceof Number) {
                            itemCount += ((Number) quantity).longValue();
                        } else {
                            itemCount++;
                        }
                    }
                }
            }

            order.setItemCount(itemCount);
            orderList.add(order);
        }
    }

    private void onQueryCompleted() {
        completedQueries++;

        if (completedQueries < 2) {
            return;
        }

        progressOrders.setVisibility(View.GONE);

        Collections.sort(orderList, (first, second) -> {
            Timestamp firstDate = first.getCreatedAt();
            Timestamp secondDate = second.getCreatedAt();

            if (firstDate == null && secondDate == null) return 0;
            if (firstDate == null) return 1;
            if (secondDate == null) return -1;

            return secondDate.compareTo(firstDate);
        });

        updateSummary();

        if (orderList.isEmpty()) {
            showEmptyState();

            if (queryFailed) {
                tvEmptyTitle.setText("Unable to load orders");

                tvEmptyMessage.setText(
                        "Please check your internet connection and try again."
                );

                btnShopNow.setText("Try Again");
                btnShopNow.setOnClickListener(v -> loadOrders());
            }

        } else {
            layoutEmptyOrders.setVisibility(View.GONE);
            rvOrders.setVisibility(View.VISIBLE);

            adapter.notifyDataSetChanged();

            if (queryFailed) {
                Toast.makeText(
                        this,
                        "Some order information could not be loaded.",
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }

    private void updateSummary() {
        int total = orderList.size();
        int pending = 0;
        int completed = 0;

        for (Order order : orderList) {
            String status = order.getStatus();

            if (status == null) continue;

            String normalized = status.toLowerCase(Locale.ROOT);

            if (normalized.contains("pending")
                    || normalized.contains("verification")) {
                pending++;
            }

            if (normalized.equals("delivered")
                    || normalized.equals("completed")) {
                completed++;
            }
        }

        tvOrderCount.setText(String.valueOf(total));

        tvOrderStatusSummary.setText(
                pending + " Pending  •  " + completed + " Completed"
        );
    }

    private void showEmptyState() {
        rvOrders.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.VISIBLE);

        tvEmptyTitle.setText("No Orders Yet");

        tvEmptyMessage.setText(
                "Your purchases will appear here once you place your first order."
        );

        btnShopNow.setText("Explore Products");
        btnShopNow.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MyOrdersActivity.this,
                    CategoriesActivity.class
            );
            startActivity(intent);
        });
    }

    private void redirectToLogin() {
        Intent intent = new Intent(
                MyOrdersActivity.this,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "Date unavailable";
        }

        Date date = timestamp.toDate();

        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd MMM yyyy, hh:mm a",
                Locale.getDefault()
        );

        return formatter.format(date);
    }

    private String formatStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return "Processing";
        }

        String formatted = status.replace("_", " ").trim();

        String[] words = formatted.split("\\s+");
        StringBuilder result = new StringBuilder();

        for (String word : words) {
            if (word.isEmpty()) continue;

            result.append(
                    word.substring(0, 1).toUpperCase(Locale.ROOT)
            );

            result.append(
                    word.substring(1).toLowerCase(Locale.ROOT)
            );

            result.append(" ");
        }

        return result.toString().trim();
    }

    private int getStatusColor(String status) {
        if (status == null) {
            return Color.rgb(242, 140, 40);
        }

        String value = status.toLowerCase(Locale.ROOT);

        if (value.equals("delivered") || value.equals("completed")) {
            return Color.rgb(38, 134, 92);
        }

        if (value.equals("cancelled") || value.equals("rejected")) {
            return Color.rgb(211, 76, 91);
        }

        if (value.contains("shipped") || value.contains("dispatched")) {
            return Color.rgb(57, 118, 197);
        }

        return Color.rgb(242, 140, 40);
    }

    private class OrdersAdapter
            extends RecyclerView.Adapter<OrdersAdapter.OrderViewHolder> {

        @NonNull
        @Override
        public OrderViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent,
                int viewType
        ) {
            LinearLayout card = new LinearLayout(MyOrdersActivity.this);

            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(16), dp(16), dp(16));

            GradientDrawable background = new GradientDrawable();
            background.setColor(Color.WHITE);
            background.setCornerRadius(dp(16));
            background.setStroke(
                    dp(1),
                    Color.rgb(230, 234, 239)
            );

            card.setBackground(background);

            RecyclerView.LayoutParams params =
                    new RecyclerView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            params.setMargins(0, 0, 0, dp(14));
            card.setLayoutParams(params);

            TextView tvNumber =
                    createTextView(14, true, Color.rgb(20, 38, 61));

            TextView tvDate =
                    createTextView(12, false, Color.rgb(123, 135, 148));

            TextView tvStatus =
                    createTextView(12, true, Color.WHITE);

            TextView tvItems =
                    createTextView(13, false, Color.rgb(80, 90, 102));

            TextView tvAmount =
                    createTextView(17, true, Color.rgb(20, 38, 61));

            TextView tvType =
                    createTextView(11, true, Color.rgb(123, 135, 148));

            LinearLayout topRow =
                    new LinearLayout(MyOrdersActivity.this);

            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout numberColumn =
                    new LinearLayout(MyOrdersActivity.this);

            numberColumn.setOrientation(LinearLayout.VERTICAL);

            numberColumn.setLayoutParams(
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1
                    )
            );

            numberColumn.addView(tvNumber);
            numberColumn.addView(tvDate);

            topRow.addView(numberColumn);

            tvStatus.setPadding(
                    dp(10),
                    dp(6),
                    dp(10),
                    dp(6)
            );

            GradientDrawable statusBackground =
                    new GradientDrawable();

            statusBackground.setColor(Color.rgb(242, 140, 40));
            statusBackground.setCornerRadius(dp(20));

            tvStatus.setBackground(statusBackground);

            topRow.addView(tvStatus);
            card.addView(topRow);

            addSpace(card, 14);

            View divider = new View(MyOrdersActivity.this);

            divider.setBackgroundColor(Color.rgb(234, 236, 239));

            card.addView(
                    divider,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(1)
                    )
            );

            addSpace(card, 12);

            card.addView(tvType);

            addSpace(card, 5);

            card.addView(tvItems);

            addSpace(card, 12);

            card.addView(tvAmount);

            return new OrderViewHolder(
                    card,
                    tvNumber,
                    tvDate,
                    tvStatus,
                    tvItems,
                    tvAmount,
                    tvType
            );
        }

        @Override
        public void onBindViewHolder(
                @NonNull OrderViewHolder holder,
                int position
        ) {
            Order order = orderList.get(position);

            holder.tvNumber.setText(order.getOrderNumber());

            holder.tvDate.setText(
                    formatDate(order.getCreatedAt())
            );

            holder.tvStatus.setText(
                    formatStatus(order.getStatus())
            );

            GradientDrawable statusBackground =
                    new GradientDrawable();

            statusBackground.setColor(
                    getStatusColor(order.getStatus())
            );

            statusBackground.setCornerRadius(dp(20));

            holder.tvStatus.setBackground(statusBackground);

            holder.tvType.setText(
                    order.isOrderRequest()
                            ? "ORDER REQUEST"
                            : "CONFIRMED ORDER"
            );

            holder.tvItems.setText(
                    order.getItemCount() + " item(s)"
            );

            if (order.getTotalAmount() > 0) {
                holder.tvAmount.setText(
                        String.format(
                                Locale.getDefault(),
                                "₹%,.2f",
                                order.getTotalAmount()
                        )
                );
            } else {
                holder.tvAmount.setText("Amount to be confirmed");
            }

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(
                        MyOrdersActivity.this,
                        OrderDetailsActivity.class
                );

                intent.putExtra("documentId", order.getId());
                intent.putExtra("documentType", order.getDocumentType());

                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return orderList.size();
        }

        class OrderViewHolder extends RecyclerView.ViewHolder {

            TextView tvNumber, tvDate, tvStatus;
            TextView tvItems, tvAmount, tvType;

            OrderViewHolder(
                    @NonNull View itemView,
                    TextView tvNumber,
                    TextView tvDate,
                    TextView tvStatus,
                    TextView tvItems,
                    TextView tvAmount,
                    TextView tvType
            ) {
                super(itemView);

                this.tvNumber = tvNumber;
                this.tvDate = tvDate;
                this.tvStatus = tvStatus;
                this.tvItems = tvItems;
                this.tvAmount = tvAmount;
                this.tvType = tvType;
            }
        }
    }

    private TextView createTextView(
            int size,
            boolean bold,
            int color
    ) {
        TextView textView = new TextView(this);

        textView.setTextSize(size);
        textView.setTextColor(color);

        if (bold) {
            textView.setTypeface(null, Typeface.BOLD);
        }

        return textView;
    }

    private void addSpace(LinearLayout parent, int heightDp) {
        View space = new View(this);

        parent.addView(
                space,
                new LinearLayout.LayoutParams(
                        1,
                        dp(heightDp)
                )
        );
    }

    private int dp(float value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }
}
