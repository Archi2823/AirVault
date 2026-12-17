
package com.archi.airvault;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.CartViewHolder> {

    public interface CartActionListener {
        void onIncrease(CartItem item);
        void onDecrease(CartItem item);
        void onRemove(CartItem item);
    }

    private final List<CartItem> cartItems;
    private final CartActionListener listener;

    public CartAdapter(
            List<CartItem> cartItems,
            CartActionListener listener
    ) {
        this.cartItems = cartItems;
        this.listener = listener;
    }

    @NonNull
    @Override
    public CartViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_cart, parent, false);

        return new CartViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull CartViewHolder holder,
            int position
    ) {
        CartItem item = cartItems.get(position);

        NumberFormat currencyFormat =
                NumberFormat.getCurrencyInstance(new Locale("en", "IN"));

        holder.tvProductName.setText(item.getProductName());

        holder.tvProductCategory.setText(
                item.getCategoryId() == null
                        ? "HVAC SPARE PART"
                        : item.getCategoryId().replace("_", " ").toUpperCase(Locale.ROOT)
        );

        holder.tvProductPrice.setText(
                currencyFormat.format(item.getPrice())
        );

        holder.tvProductQuantity.setText(
                String.valueOf(item.getQuantity())
        );

        holder.tvProductTotal.setText(
                currencyFormat.format(item.getTotalPrice())
        );

        holder.btnDecrease.setEnabled(item.getQuantity() > 1);

        holder.btnIncrease.setOnClickListener(v ->
                listener.onIncrease(item)
        );

        holder.btnDecrease.setOnClickListener(v -> {
            if (item.getQuantity() > 1) {
                listener.onDecrease(item);
            }
        });

        holder.btnRemove.setOnClickListener(v ->
                listener.onRemove(item)
        );
    }

    @Override
    public int getItemCount() {
        return cartItems.size();
    }

    static class CartViewHolder extends RecyclerView.ViewHolder {

        TextView tvProductName;
        TextView tvProductCategory;
        TextView tvProductPrice;
        TextView tvProductQuantity;
        TextView tvProductTotal;

        MaterialButton btnIncrease;
        MaterialButton btnDecrease;
        MaterialButton btnRemove;

        public CartViewHolder(@NonNull View itemView) {
            super(itemView);

            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvProductCategory = itemView.findViewById(R.id.tvProductCategory);
            tvProductPrice = itemView.findViewById(R.id.tvProductPrice);
            tvProductQuantity = itemView.findViewById(R.id.tvProductQuantity);
            tvProductTotal = itemView.findViewById(R.id.tvProductTotal);

            btnIncrease = itemView.findViewById(R.id.btnIncrease);
            btnDecrease = itemView.findViewById(R.id.btnDecrease);
            btnRemove = itemView.findViewById(R.id.btnRemove);
        }
    }
}
