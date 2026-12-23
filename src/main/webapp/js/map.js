// nguồn ảnh nền bản đồ OpenStreetMap (miễn phí, không cần API key)
var TILE_URL = "https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png";
var TILE_ATTR = "&copy; OpenStreetMap";

// bản đồ 1: bấm chuột để ghim vị trí và ghi vào 2 ô ẩn latitude, longitude
// dùng cho profile.jsp (TV 4) và order_form.jsp (TV 2)
function initPickerMap(mapId, latId, lngId) {
    if (!mapId) mapId = "map";
    if (!latId) latId = "latitude";
    if (!lngId) lngId = "longitude";

    var latInput = document.getElementById(latId);
    var lngInput = document.getElementById(lngId);
    if (!document.getElementById(mapId) || !latInput || !lngInput) {
        return null;
    }

    // tọa độ mặc định: Quận 1, TP.HCM
    var startLat = 10.776;
    var startLng = 106.700;
    var hasOldLocation = false;

    if (latInput.value !== "" && lngInput.value !== "") {
        startLat = parseFloat(latInput.value);
        startLng = parseFloat(lngInput.value);
        hasOldLocation = true;
    }

    var map = L.map(mapId).setView([startLat, startLng], 14);
    L.tileLayer(TILE_URL, { attribution: TILE_ATTR }).addTo(map);

    var marker = null;
    if (hasOldLocation) {
        marker = L.marker([startLat, startLng]).addTo(map);
    }

    // Dùng chung cách đặt ghim cho thao tác bấm bản đồ và tìm địa chỉ.
    map.setPickerPosition = function(latitude, longitude) {
        var lat = latitude.toFixed(6);
        var lng = longitude.toFixed(6);

        latInput.value = lat;
        lngInput.value = lng;

        if (marker === null) {
            marker = L.marker([lat, lng]).addTo(map);
        } else {
            marker.setLatLng([lat, lng]);
        }
    };

    map.clearPickerPosition = function() {
        latInput.value = "";
        lngInput.value = "";
        if (marker !== null) {
            marker.remove();
            marker = null;
        }
    };

    map.on("click", function(event) {
        map.setPickerPosition(event.latlng.lat, event.latlng.lng);
    });

    return map;
}

// bản đồ 2: chỉ xem vị trí nhà khách (dùng cho my_orders.jsp)
function initViewMap(mapId, lat, lng, address) {
    if (!document.getElementById(mapId)) {
        return null;
    }

    var map = L.map(mapId).setView([lat, lng], 16);
    L.tileLayer(TILE_URL, { attribution: TILE_ATTR }).addTo(map);

    var marker = L.marker([lat, lng]).addTo(map);
    if (address) {
        marker.bindPopup(address).openPopup();
    }

    return map;
}
