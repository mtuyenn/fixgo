package com.fixgo.model.entity.identity;

import com.fixgo.model.entity.common.Location;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customers")
@PrimaryKeyJoinColumn(name = "user_id")
public class Customer extends User {
    @ElementCollection
    @CollectionTable(name = "customer_addresses", joinColumns = @JoinColumn(name = "customer_id"))
    private List<Location> addresses = new ArrayList<>();

    public Customer() {
    }


    public Customer(String nationalId, String fullName, String phoneNumber) {
        super(nationalId, fullName, phoneNumber);
    }

    public Customer(String nationalId, String fullName, String phoneNumber, List<Location> addresses) {
        this(nationalId, fullName, phoneNumber);
        setAddresses(addresses);
    }

    public List<Location> getAddresses() {
        return addresses;
    }

    public void setAddresses(List<Location> addresses) {
        this.addresses = addresses == null ? new ArrayList<>() : new ArrayList<>(addresses);
    }

    public Location findAddress(Location input) {
        for (Location saved : addresses) {
            if (saved.getAddress().strip().equals(input.getAddress())
                    && input.getLatitude().equals(saved.getLatitude())
                    && input.getLongitude().equals(saved.getLongitude())) {
                return saved;
            }
        }
        return null;
    }
}
