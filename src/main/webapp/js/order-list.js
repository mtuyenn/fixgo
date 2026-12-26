const orderFilters = document.querySelector("#order-list-filters");
const orderPeriod = document.querySelector("#order-period");
const orderDates = document.querySelector("#order-date-range");

orderPeriod.addEventListener("change", () => {
    const custom = orderPeriod.value === "custom";
    orderDates.hidden = !custom;
    orderDates.disabled = !custom;
    if (custom) {
        orderDates.querySelector("input").focus();
    } else {
        orderFilters.requestSubmit();
    }
});

document.querySelector("#order-filter-error")?.showModal();
