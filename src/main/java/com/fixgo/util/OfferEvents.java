package com.fixgo.util;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class OfferEvents {
    private static final Map<Long, List<Runnable>> listeners = new ConcurrentHashMap<>();

    private OfferEvents() {
    }

    public static void subscribe(Long technicianId, Runnable listener) {
        // Cập nhật danh sách của từng thợ trong một thao tác để giữ đủ các tab đang kết nối.
        listeners.compute(technicianId, (key, current) -> {
            List<Runnable> subscriptions = current;
            if (subscriptions == null) {
                subscriptions = new CopyOnWriteArrayList<>();
            }
            subscriptions.add(listener);
            return subscriptions;
        });
    }

    public static void unsubscribe(Long technicianId, Runnable listener) {
        listeners.computeIfPresent(technicianId, (key, subscriptions) -> {
            subscriptions.remove(listener);
            if (subscriptions.isEmpty()) {
                // computeIfPresent xóa mục này khi hàm trả về null.
                return null;
            }
            return subscriptions;
        });
    }

    public static void offersChanged(Long technicianId) {
        if (technicianId == null) {
            return;
        }

        List<Runnable> subscriptions = listeners.getOrDefault(technicianId, List.of());
        for (Runnable listener : subscriptions) {
            listener.run();
        }
    }
}
