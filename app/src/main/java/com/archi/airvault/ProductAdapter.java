
package com.archi.airvault;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    private final List<Product> products;
    private final Context context;

    public ProductAdapter(Context context, List<Product> products) {
        this.context = context;
        this.products = products;
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_product, parent, false);

        return new ProductViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {

        Product product = products.get(position);

        holder.tvProductName.setText(product.getProductName());
        holder.tvProductDescription.setText(product.getDescription());

        holder.tvProductPrice.setText(
                NumberFormat.getCurrencyInstance(new Locale("en", "IN"))
                        .format(product.getPrice())
        );

        holder.tvProductStock.setText(product.getStock() + " units");

        holder.tvStockStatus.setText(
                product.getStock() > 0 ? "In Stock" : "Out of Stock"
        );

        holder.tvStockStatus.setTextColor(
                product.getStock() > 0 ? 0xFF26865C : 0xFFD34C5B
        );

        holder.tvProductCategory.setText(
                product.getCategoryId().replace("_", " ")
                        .toUpperCase(Locale.ROOT)
        );

        holder.itemView.setOnClickListener(v -> {

            Intent intent = new Intent(context, ProductDetailsActivity.class);
            intent.putExtra("productId", product.getId());

            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    static class ProductViewHolder extends RecyclerView.ViewHolder {

        TextView tvProductName;
        TextView tvProductDescription;
        TextView tvProductPrice;
        TextView tvProductStock;
        TextView tvProductCategory;
        TextView tvStockStatus;

        ProductViewHolder(@NonNull View itemView) {
            super(itemView);

            tvProductName = itemView.findViewById(R.id.tvProductName);
            tvProductDescription = itemView.findViewById(R.id.tvProductDescription);
            tvProductPrice = itemView.findViewById(R.id.tvProductPrice);
            tvProductStock = itemView.findViewById(R.id.tvProductStock);
            tvProductCategory = itemView.findViewById(R.id.tvProductCategory);
            tvStockStatus = itemView.findViewById(R.id.tvStockStatus);
        }
    }
}
