package com.fixgo.model.entity.order;

import com.fixgo.model.enumeration.QuotationStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quotations")
public class Quotation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "quotation_id")
    private Long quotationId;

    @Column(name = "inspection_description", length = 1000)
    private String inspectionDescription;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private QuotationStatus status = QuotationStatus.PENDING_APPROVAL;

    @OneToMany(mappedBy = "quotation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Material> materials = new ArrayList<>();

    public Quotation() {
    }

    public Quotation(String inspectionDescription, LocalDateTime createdAt) {
        this.inspectionDescription = inspectionDescription;
        setCreatedAt(createdAt);
    }

    public Long getQuotationId() {
        return quotationId;
    }

    public void setQuotationId(Long quotationId) {
        this.quotationId = quotationId;
    }

    public String getInspectionDescription() {
        return inspectionDescription;
    }

    public void setInspectionDescription(String inspectionDescription) {
        this.inspectionDescription = inspectionDescription;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        if (createdAt == null) {
            throw new IllegalArgumentException("Thoi diem tao bao gia khong duoc null");
        }
        this.createdAt = createdAt;
    }

    public QuotationStatus getStatus() {
        return status;
    }

    public void setStatus(QuotationStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Trang thai bao gia khong duoc null");
        }
        this.status = status;
    }

    public List<Material> getMaterials() {
        return materials;
    }

    // tính tổng tiền vật tư
    public BigDecimal calculateTotalMaterialCost() {
        BigDecimal total = BigDecimal.ZERO;
        if (materials != null) {
            for (Material m : materials) {
                BigDecimal price = m.getUnitPrice().multiply(BigDecimal.valueOf(m.getQuantity()));
                total = total.add(price);
            }
        }
        return total;
    }

    // thêm vật tư vào báo giá cho khách
    public void addMaterial(Material material) {
        if (material == null) {
            throw new IllegalArgumentException("Vật tư thêm vào không được null");
        }

        material.setQuotation(this);
    }

    // xóa vật tư khỏi báo giá
    public void removeMaterial(Material material) {
        if (materials.contains(material)) {
            material.setQuotation(null);
        }
    }

}
