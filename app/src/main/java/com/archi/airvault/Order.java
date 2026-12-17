
package com.archi.airvault;

import com.google.firebase.Timestamp;

public class Order {

    private String id;
    private String orderNumber;
    private String customerName;
    private String status;
    private String documentType;
    private Timestamp createdAt;
    private double totalAmount;
    private long itemCount;

    public Order() {
    }

    public Order(
            String id,
            String orderNumber,
            String customerName,
            String status,
            String documentType,
            Timestamp createdAt,
            double totalAmount,
            long itemCount
    ) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.customerName = customerName;
        this.status = status;
        this.documentType = documentType;
        this.createdAt = createdAt;
        this.totalAmount = totalAmount;
        this.itemCount = itemCount;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDocumentType() {
        return documentType;
    }

    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public long getItemCount() {
        return itemCount;
    }

    public void setItemCount(long itemCount) {
        this.itemCount = itemCount;
    }

    public boolean isOrderRequest() {
        return "request".equals(documentType);
    }
}
