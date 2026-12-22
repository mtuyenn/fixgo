package com.fixgo.service;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.util.SearchText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CatalogService {
    private static final List<String> FILTER_GROUPS = List.of("Điện nước", "Điện lạnh", "Thiết bị gia dụng");
    private static final List<String> CARD_GROUP_ORDER = List.of("Điện lạnh", "Điện nước", "Thiết bị gia dụng");
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    public record CatalogCard(Service service, String categoryLabel, String photo) {}

    public record CatalogPage(List<String> filters, List<CatalogCard> cards, Long categoryId,
                              String group, boolean additionalGroup, String query) {}

    public CatalogPage search(String categoryId, String group, String keyword) {
        Long activeId = categoryId == null ? null : Long.valueOf(categoryId);
        if (group != null && !FILTER_GROUPS.contains(group)) {
            throw new IllegalArgumentException("Nhóm dịch vụ không hợp lệ.");
        }

        List<ServiceCategory> categories = categoryDAO.findAllWithServices().stream()
                .filter(category -> activeId != null ? activeId.equals(category.getCategoryId())
                        : group == null || group.equals(categoryLabel(category)))
                .toList();
        if (activeId != null && categories.isEmpty()) {
            return null;
        }

        String query = keyword == null ? "" : keyword.strip();
        String activeLabel = activeId == null ? group : categoryLabel(categories.getFirst());
        return new CatalogPage(FILTER_GROUPS, cards(categories, SearchText.normalize(query)), activeId,
                activeLabel, activeLabel != null && !FILTER_GROUPS.contains(activeLabel), query);
    }

    static String categoryLabel(ServiceCategory category) {
        return switch (category.getCategoryName()) {
            case "Nước" -> "Điện nước";
            case "Đồ gia dụng" -> "Thiết bị gia dụng";
            default -> category.getCategoryName();
        };
    }

    private List<CatalogCard> cards(List<ServiceCategory> categories, String query) {
        List<List<CatalogCard>> primaryGroups = new ArrayList<>();
        List<CatalogCard> otherCards = new ArrayList<>();
        for (int i = 0; i < CARD_GROUP_ORDER.size(); i++) {
            primaryGroups.add(new ArrayList<>());
        }
        for (ServiceCategory category : categories) {
            String label = categoryLabel(category);
            int group = CARD_GROUP_ORDER.indexOf(label);
            List<CatalogCard> destination = group < 0 ? otherCards : primaryGroups.get(group);
            List<Service> services = category.getServices().stream()
                    .sorted(Comparator.comparing(Service::getServiceId)).toList();
            for (Service service : services) {
                String searchText = service.getServiceName() + " " + label + " " + category.getCategoryName();
                if (SearchText.normalize(searchText).contains(query)) {
                    destination.add(new CatalogCard(service, label, categoryPhoto(category, label)));
                }
            }
        }

        // Xen kẽ ba nhóm chính theo từng hàng trên màn hình lớn.
        List<CatalogCard> result = new ArrayList<>();
        int rows = primaryGroups.stream().mapToInt(List::size).max().orElse(0);
        for (int row = 0; row < rows; row++) {
            for (List<CatalogCard> group : primaryGroups) {
                if (row < group.size()) {
                    result.add(group.get(row));
                }
            }
        }
        result.addAll(otherCards);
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
