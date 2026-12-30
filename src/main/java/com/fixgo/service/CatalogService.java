package com.fixgo.service;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.util.SearchText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CatalogService {
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    public record CatalogCard(Service service, String categoryLabel, String photo, int row, int groupIndex) {}

    public record CatalogPage(List<String> filters, List<CatalogCard> cards, Long categoryId,
                              String group, String query) {}

    public CatalogPage search(String categoryId, String group, String keyword) {
        Long activeId = categoryId == null ? null : Long.valueOf(categoryId);
        String query = keyword == null ? "" : keyword.strip();
        String search = SearchText.normalize(query);
        List<String> filters = new ArrayList<>();
        List<CatalogCard> cards = new ArrayList<>();
        List<String> visibleGroups = new ArrayList<>();
        String activeLabel = null;

        for (ServiceCategory category : categoryDAO.findAllWithServices()) {
            String label = categoryLabel(category);
            if (!filters.contains(label)) filters.add(label);
            if (activeId != null) {
                if (!activeId.equals(category.getCategoryId())) continue;
                activeLabel = label;
            } else if (group != null && !group.equals(label)) {
                continue;
            }

            category.getServices().sort(Comparator.comparing(Service::getServiceId));
            int row = 0;
            for (Service service : category.getServices()) {
                String text = service.getServiceName() + " " + label + " " + category.getCategoryName();
                if (SearchText.normalize(text).contains(search)) {
                    // Chỉ đánh số những nhóm có kết quả tìm kiếm.
                    if (!visibleGroups.contains(label)) visibleGroups.add(label);
                    cards.add(new CatalogCard(service, label, categoryPhoto(category, label),
                            row++, visibleGroups.indexOf(label)));
                }
            }
        }

        if (group != null && !filters.contains(group)) {
            throw new IllegalArgumentException("Nhóm dịch vụ không hợp lệ.");
        }
        if (activeId != null && activeLabel == null) return null;

        // Máy tính hiện dịch vụ đầu tiên của mỗi nhóm, sau đó đến dịch vụ thứ hai...
        cards.sort(Comparator.comparingInt(CatalogCard::row));
        return new CatalogPage(filters, cards, activeId, activeId == null ? group : activeLabel, query);
    }

    public static String categoryLabel(ServiceCategory category) {
        return switch (category.getCategoryName()) {
            case "Nước" -> "Điện nước";
            case "Đồ gia dụng" -> "Thiết bị gia dụng";
            default -> category.getCategoryName();
        };
    }

    private String categoryPhoto(ServiceCategory category, String label) {
        return switch (label) {
            case "Điện lạnh" -> "catalog-dien-lanh.jpg";
            case "Điện nước" -> "catalog-dien-nuoc.jpg";
            case "Thiết bị gia dụng" -> "catalog-gia-dung.jpg";
            default -> category.getImageName();
        };
    }
}
