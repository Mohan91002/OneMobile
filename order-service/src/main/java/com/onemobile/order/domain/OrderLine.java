package com.onemobile.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * A device line within an {@link Order}. Part of the Order aggregate — never modified directly
 * from outside the aggregate root.
 */
@Entity
@Table(name = "order_line")
public class OrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String sku;

    @Column(nullable = false)
    private String brand;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    protected OrderLine() { }   // JPA

    public OrderLine(String sku, String brand, int quantity, BigDecimal unitPrice) {
        this.sku = sku;
        this.brand = brand;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public Long getId()          { return id; }
    public String getSku()       { return sku; }
    public String getBrand()     { return brand; }
    public int getQuantity()     { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
}
