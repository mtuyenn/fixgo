package com.fixgo.model.dto;

public class BookingRequestDTO {
    private final String[] serviceIds;
    private final String[] quantities;
    private final String[] prices;
    private final String locationSource;
    private final String address;
    private final String latitude;
    private final String longitude;
    private final String bookingType;
    private final String date;
    private final String time;

    public BookingRequestDTO(String[] serviceIds, String[] quantities, String[] prices,
                             String locationSource, String address, String latitude,
                             String longitude, String bookingType, String date, String time) {
        this.serviceIds = serviceIds;
        this.quantities = quantities;
        this.prices = prices;
        this.locationSource = locationSource;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.bookingType = bookingType;
        this.date = date;
        this.time = time;
    }

    public String[] getServiceIds() {
        return serviceIds;
    }

    public String[] getQuantities() {
        return quantities;
    }

    public String[] getPrices() {
        return prices;
    }

    public String getLocationSource() {
        return locationSource;
    }

    public String getAddress() {
        return address;
    }

    public String getLatitude() {
        return latitude;
    }

    public String getLongitude() {
        return longitude;
    }

    public String getBookingType() {
        return bookingType;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }
}
