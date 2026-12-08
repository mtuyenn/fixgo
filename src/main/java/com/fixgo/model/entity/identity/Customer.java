package com.fixgo.model.entity.identity;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customers")
@PrimaryKeyJoinColumn(name = "user_id")
public class Customer extends User {
    @ElementCollection
    @CollectionTable(name = "customer_addresses", joinColumns = @JoinColumn(name = "customer_id"))
    @Column(name = "address")
    private List<String> addresses = new ArrayList<>();

    public Customer() {
    }


    public Customer(String nationalId, String fullName, String phoneNumber) {
        super(nationalId, fullName, phoneNumber);
    }

    public Customer(String nationalId, String fullName, String phoneNumber, List<String> addresses) {
        this(nationalId, fullName, phoneNumber);
        setAddresses(addresses);
    }

    public List<String> getAddresses() {
        return addresses;
    }

    public void setAddresses(List<String> addresses) {
        this.addresses = addresses == null ? new ArrayList<>() : new ArrayList<>(addresses);
    }
}
