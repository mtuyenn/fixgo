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

    public record CatalogCard(Service service, String categoryLabel, String photo) {}

    public record CatalogPage(List<String> filters, List<CatalogCard> cards, Long categoryId,
                              String group, boolean additionalGroup, String query) {}

    public CatalogPage search(String categoryId, String group, String keyword) {
        Long activeId = categoryId == null ? null : Long.valueOf(categoryId);
        List<ServiceCategory> allCategories = categoryDAO.findAllWithServices();
        List<String> filters = allCategories.stream()
                .map(CatalogService::categoryLabel)
                .distinct()
                .toList();
        if (group != null && !filters.contains(group)) {
            throw new IllegalArgumentException("Nhóm dịch vụ không hợp lệ.");
        }

        List<ServiceCategory> categories = allCategories.stream()
                .filter(category -> activeId != null ? activeId.equals(category.getCategoryId())
                        : group == null || group.equals(categoryLabel(category)))
                .toList();
        if (activeId != null && categories.isEmpty()) {
            return null;
        }

        String query = keyword == null ? "" : keyword.strip();
        String activeLabel = activeId == null ? group : categoryLabel(categories.getFirst());
        return new CatalogPage(filters, cards(categories, SearchText.normalize(query)), activeId,
                activeLabel, activeLabel != null && !filters.contains(activeLabel), query);
    }

    static String categoryLabel(ServiceCategory category) {
        return switch (category.getCategoryName()) {
            case "Nước" -> "Điện nước";
            case "Đồ gia dụng" -> "Thiết bị gia dụng";
            default -> category.getCategoryName();
        };
    }

    private List<CatalogCard> cards(List<ServiceCategory> categories, String query) {
        List<List<CatalogCard>> grouped = new ArrayList<>();
        for (ServiceCategory category : categories) {
            String label = categoryLabel(category);
            List<CatalogCard> items = new ArrayList<>();
            List<Service> services = category.getServices().stream()
                    .sorted(Comparator.comparing(Service::getServiceId)).toList();
            for (Service service : services) {
                String searchText = service.getServiceName() + " " + label + " " + category.getCategoryName();
                if (SearchText.normalize(searchText).contains(query)) {
                    items.add(new CatalogCard(service, label, categoryPhoto(category, label)));
                }
            }
            if (!items.isEmpty()) {
                grouped.add(items);
            }
        }

        // Xen kẽ các nhóm theo từng hàng trên màn hình lớn.
        List<CatalogCard> result = new ArrayList<>();
        int rows = grouped.stream().mapToInt(List::size).max().orElse(0);
        for (int row = 0; row < rows; row++) {
            for (List<CatalogCard> group : grouped) {
                if (row < group.size()) {
                    result.add(group.get(row));
                }
            }
        }
        return result;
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
