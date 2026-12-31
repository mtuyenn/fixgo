package com.fixgo.util;

import com.fixgo.model.entity.common.Location;
import com.fixgo.service.DispatchService;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

// Vị trí chỉ thuộc phiên đã bật sẵn sàng. Phiên cũ hết hạn không được xóa GPS mới.
public record ReadyLocation(Long technicianId, Location location) implements HttpSessionBindingListener {
    public static final String KEY = "offersGps";

    public static void save(HttpSession session, Long id, Location location) {
        if (location == null) {
            session.removeAttribute(KEY);
            return;
        }
        try {
            session.setAttribute(KEY, new ReadyLocation(id, location));
        } catch (IllegalStateException e) {
            DispatchService.clearCurrentLocation(id, location);
        }
    }

    public boolean belongsTo(Long id) {
        return technicianId.equals(id) && DispatchService.getCurrentLocation(id) == location;
    }

    @Override
    public void valueUnbound(HttpSessionBindingEvent event) {
        DispatchService.clearCurrentLocation(technicianId, location);
    }
}
