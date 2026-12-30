// Hiện vị trí khách và đường đi từ vị trí của thợ.
const customerMap = document.getElementById("customer_map");
if (customerMap && window.L) {
    const data = customerMap.dataset;
    initViewMap(customerMap.id, Number(data.lat), Number(data.lng), data.address,
            parseFloat(data.baseLat), parseFloat(data.baseLng), data.distance);
}
