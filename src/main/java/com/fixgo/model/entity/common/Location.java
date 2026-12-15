package com.fixgo.model.entity.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// vị trí có tọa độ: không có bảng riêng, được nhúng thành các cột của bảng chứa nó
@Embeddable
public class Location {
    // địa chỉ dạng chữ để hiển thị
    @Column(name = "address")
    private String address;

    // vĩ độ
    @Column(name = "latitude")
    private Double latitude;

    // kinh độ
    @Column(name = "longitude")
    private Double longitude;

    public Location() {
    }

    public Location(String address, Double latitude, Double longitude) {
        setAddress(address);
        setLatitude(latitude);
        setLongitude(longitude);
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("Dia chi khong duoc rong");
        }
        this.address = address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        if (latitude == null || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Vi do phai tu -90 den 90");
        }
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        if (longitude == null || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Kinh do phai tu -180 den 180");
        }
        this.longitude = longitude;
    }
}
