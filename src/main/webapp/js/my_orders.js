var $ = function(id) {
    return document.getElementById(id);
};

// hiển thị bản đồ vị trí nhà khách và cơ sở thợ trên trang my_orders.jsp
window.onload = function() {
    var mapBox = $("customer_map");
    if (!mapBox) {
        return;
    }

    var lat = parseFloat(mapBox.getAttribute("data-lat"));
    var lng = parseFloat(mapBox.getAttribute("data-lng"));
    var address = mapBox.getAttribute("data-address");
    var baseLat = parseFloat(mapBox.getAttribute("data-base-lat"));
    var baseLng = parseFloat(mapBox.getAttribute("data-base-lng"));
    var distance = mapBox.getAttribute("data-distance");

    if (!isNaN(lat) && !isNaN(lng)) {
        initViewMap("customer_map", lat, lng, address, baseLat, baseLng, distance);
    }
};
