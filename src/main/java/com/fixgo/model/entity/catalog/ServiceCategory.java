package com.fixgo.model.entity.catalog;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "service_categories")
public class ServiceCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "category_name", nullable = false)
    private String categoryName;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "image_name")
    private String imageName;

    @OneToMany(mappedBy = "serviceCategory", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.LAZY)
    private List<Service> services = new ArrayList<>();

    public ServiceCategory() {
    }

    public ServiceCategory(String categoryName, String description) {
        this.categoryName = categoryName;
        this.description = description;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImageName() {
        return imageName;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public List<Service> getServices() {
        return services;
    }

    public BigDecimal getStartingPrice() {
        BigDecimal startingPrice = null;

        for (Service service : services) {
            BigDecimal price = service.getUnitPrice();
            if (startingPrice == null || price.compareTo(startingPrice) < 0) {
                startingPrice = price;
            }
        }

        return startingPrice;
    }

    public void setServices(List<Service> services) {
        this.services = services;
    }

}
