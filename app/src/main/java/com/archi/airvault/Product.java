
package com.archi.airvault;

public class Product {

    private String id;
    private String productName;
    private String categoryId;
    private String description;
    private String imageUrl;
    private double price;
    private long stock;

    public Product() {
    }

    public Product(String id, String productName, String categoryId,
                   String description, String imageUrl,
                   double price, long stock) {
        this.id = id;
        this.productName = productName;
        this.categoryId = categoryId;
        this.description = description;
        this.imageUrl = imageUrl;
        this.price = price;
        this.stock = stock;
    }

    public String getId() {
        return id;
    }

    public String getProductName() {
        return productName;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public double getPrice() {
        return price;
    }

    public long getStock() {
        return stock;
    }
}
