package com.fixgo.model.dto;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.common.Location;

import java.util.List;

public class BookingFormDTO {
    private final Service selectedService;
    private final List<Location> savedAddresses;
    private final List<Service> groupServices;
    private final String categoryName;

    public BookingFormDTO(Service selectedService, List<Location> savedAddresses,
                          List<Service> groupServices, String categoryName) {
        this.selectedService = selectedService;
        this.savedAddresses = savedAddresses;
        this.groupServices = groupServices;
        this.categoryName = categoryName;
    }

    public Service getSelectedService() {
        return selectedService;
    }

    public List<Location> getSavedAddresses() {
        return savedAddresses;
    }

    public List<Service> getGroupServices() {
        return groupServices;
    }

    public String getCategoryName() {
        return categoryName;
    }
}
