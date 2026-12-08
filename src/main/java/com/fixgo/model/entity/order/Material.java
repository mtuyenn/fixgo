package com.fixgo.model.entity.order;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "materials")
public class Material {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "material_id")
    private Long materialId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quotation_id", nullable = false)
    private Quotation quotation;

    @Column(name = "material_name", nullable = false)
    private String materialName;

    @Column(name = "unit")
    private String unit;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    public Material() {
    }

    public Material(Quotation quotation, String materialName, String unit,
                    BigDecimal unitPrice, int quantity) {
        this.materialName = materialName;
        this.unit = unit;
        setUnitPrice(unitPrice);
        setQuantity(quantity);
        if (quotation == null) {
            throw new IllegalArgumentException("Bao gia khong duoc null");
        }
        setQuotation(quotation);
    }

    public Long getMaterialId() {
        return materialId;
    }

    public void setMaterialId(Long materialId) {
        this.materialId = materialId;
    }

    public Quotation getQuotation() {
        return quotation;
    }

    public void setQuotation(Quotation quotation) {
        if (this.quotation == quotation) {
            return;
        }
        if (this.quotation != null && quotation != null) {
            throw new IllegalStateException("Vat tu da thuoc bao gia khac");
        }
        if (this.quotation != null) {
            this.quotation.getMaterials().remove(this);
        }
        this.quotation = quotation;
        if (quotation != null && !quotation.getMaterials().contains(this)) {
            quotation.getMaterials().add(this);
        }
    }

    public String getMaterialName() {
        return materialName;
    }

    public void setMaterialName(String materialName) {
        this.materialName = materialName;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.signum() <= 0) {
            throw new IllegalArgumentException("Don gia vat tu phai lon hon 0");
        }
        this.unitPrice = unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("So luong phai lon hon 0");
        }
        this.quantity = quantity;
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setUnitPrice(unitPrice);
        setQuantity(quantity);
    }
}
