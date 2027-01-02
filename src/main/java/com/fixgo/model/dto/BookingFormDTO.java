package com.fixgo.model.dto;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.common.Location;

import java.util.List;

public record BookingFormDTO(
        Service selectedService,
        List<Location> savedAddresses,
        List<Service> groupServices,
        String categoryName
) {}
