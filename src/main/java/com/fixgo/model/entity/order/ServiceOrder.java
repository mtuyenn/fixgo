package com.fixgo.model.entity.order;

import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.enumeration.BookingType;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "service_orders")
public class ServiceOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "service_order_id")
    private Long serviceOrderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @OneToMany(mappedBy = "serviceOrder", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ServiceOrderDetail> serviceDetails = new ArrayList<>();

    @OneToOne(mappedBy = "serviceOrder", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private ServiceOrderProcessing processing;

    @Column(name = "booking_time", nullable = false)
    private LocalDateTime bookingTime;

    @Column(name = "appointment_time")
    private LocalDateTime appointmentTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_type", nullable = false)
    private BookingType bookingType;

    @Column(name = "description")
    private String description;

    public ServiceOrder() {
    }

    public ServiceOrder(Customer customer, BookingType bookingType,
                        LocalDateTime appointmentTime, String description) {
        this.customer = customer;
        this.bookingTime = LocalDateTime.now();
        this.appointmentTime = appointmentTime;
        setBookingType(bookingType);
        this.description = description;
    }

    public Long getServiceOrderId() {
        return serviceOrderId;
    }

    public void setServiceOrderId(Long serviceOrderId) {
        this.serviceOrderId = serviceOrderId;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public List<ServiceOrderDetail> getServiceDetails() {
        return serviceDetails;
    }

    public void addServiceDetail(ServiceOrderDetail detail) {
        if (detail == null) {
            throw new IllegalArgumentException("Chi tiet don khong duoc null");
        }
        detail.setServiceOrder(this);
    }

    public void removeServiceDetail(ServiceOrderDetail detail) {
        if (serviceDetails.contains(detail)) {
            detail.setServiceOrder(null);
        }
    }

    public ServiceOrderProcessing getProcessing() {
        return processing;
    }

    public void setProcessing(ServiceOrderProcessing processing) {
        if (processing == null) {
            throw new IllegalArgumentException("Phan xu ly khong duoc null");
        }
        if (this.processing != null && this.processing != processing) {
            throw new IllegalStateException("Don da co phan xu ly");
        }
        if (processing.getServiceOrder() != null && processing.getServiceOrder() != this) {
            throw new IllegalStateException("Phan xu ly da thuoc don khac");
        }
        this.processing = processing;
        if (processing.getServiceOrder() != this) {
            processing.setServiceOrder(this);
        }
    }

    public LocalDateTime getBookingTime() {
        return bookingTime;
    }

    public void setBookingTime(LocalDateTime bookingTime) {
        this.bookingTime = bookingTime;
    }

    public LocalDateTime getAppointmentTime() {
        return appointmentTime;
    }

    public void setAppointmentTime(LocalDateTime appointmentTime) {
        this.appointmentTime = appointmentTime;
    }

    public BookingType getBookingType() {
        return bookingType;
    }

    public void setBookingType(BookingType bookingType) {
        if (bookingType == null) {
            throw new IllegalArgumentException("Loai dat don khong duoc null");
        }
        this.bookingType = bookingType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
