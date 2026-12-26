const catalogGrid = document.querySelector(".catalog__grid");

if (catalogGrid) {
    const desktopOrder = Array.from(catalogGrid.children);
    const byCategory = new Map();
    for (const card of desktopOrder) {
        const category = card.dataset.category;
        if (!byCategory.has(category)) {
            byCategory.set(category, []);
        }
        byCategory.get(category).push(card);
    }

    const mobileOrder = Array.from(byCategory.values()).flat();
    const mobileLayout = window.matchMedia("(max-width: 700px)");

    // Điện thoại xếp dịch vụ theo từng nhóm, màn hình lớn xếp theo hàng.
    function arrangeCatalog() {
        const order = mobileLayout.matches ? mobileOrder : desktopOrder;
        catalogGrid.append(...order);
    }

    mobileLayout.addEventListener("change", arrangeCatalog);
    if (mobileLayout.matches) {
        arrangeCatalog();
    }
}
