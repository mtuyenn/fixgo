// nguồn ảnh nền bản đồ OpenStreetMap (miễn phí, không cần API key)
var TILE_URL = "https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png";
var TILE_ATTR = "&copy; OpenStreetMap";

// phạm vi giới hạn khu vực TP.HCM (Tây-Nam -> Đông-Bắc)
var HCMC_SW = [10.35, 106.35];
var HCMC_NE = [11.16, 107.05];

// Mọi trang dùng cùng bản đồ nền OpenStreetMap và giới hạn TP.HCM.
function createLocationMap(mapId, point, zoom, options = {}) {
    const map = L.map(mapId, {
        maxBounds: L.latLngBounds(HCMC_SW, HCMC_NE),
        maxBoundsViscosity: 1.0,
        minZoom: 10,
        ...options
    }).setView(point, zoom);
    const tiles = L.tileLayer(TILE_URL, {attribution: TILE_ATTR}).addTo(map);
    return {map, tiles};
}

// bản đồ 1: nhập địa chỉ tự động ghim hoặc bấm chuột ghim vị trí vào 2 ô ẩn latitude, longitude
// dùng cho profile.jsp và order_form.jsp
function initPickerMap(mapId, latId, lngId, addressId) {
    if (!mapId) mapId = "map";
    if (!latId) latId = "latitude";
    if (!lngId) lngId = "longitude";
    if (!addressId) addressId = "address";

    var latInput = document.getElementById(latId);
    var lngInput = document.getElementById(lngId);
    var addressInput = document.getElementById(addressId);
    if (!document.getElementById(mapId) || !latInput || !lngInput) {
        return null;
    }

    var hcmcBounds = L.latLngBounds(HCMC_SW, HCMC_NE);

    // tọa độ mặc định: Quận 1, TP.HCM
    var startLat = 10.776;
    var startLng = 106.700;
    var hasOldLocation = false;

    if (latInput.value !== "" && lngInput.value !== "") {
        startLat = parseFloat(latInput.value);
        startLng = parseFloat(lngInput.value);
        hasOldLocation = true;
    }

    var {map} = createLocationMap(mapId, [startLat, startLng], 14);

    var marker = null;

    // hàm dùng chung để cắm ghim và ghi tọa độ vào 2 ô input ẩn
    function setPin(lat, lng) {
        var fixedLat = Number(lat).toFixed(6);
        var fixedLng = Number(lng).toFixed(6);

        latInput.value = fixedLat;
        lngInput.value = fixedLng;

        if (marker === null) {
            marker = L.marker([fixedLat, fixedLng]).addTo(map);
        } else {
            marker.setLatLng([fixedLat, fixedLng]);
        }
    }

    map.setPickerPosition = setPin;
    map.clearPickerPosition = function() {
        latInput.value = "";
        lngInput.value = "";
        if (marker !== null) {
            marker.remove();
            marker = null;
        }
    };

    if (hasOldLocation) {
        setPin(startLat, startLng);
    }

    // cách 1: bấm chuột trực tiếp lên bản đồ để ghim
    map.on("click", function(event) {
        if (hcmcBounds.contains(event.latlng)) {
            setPin(event.latlng.lat, event.latlng.lng);
        }
    });

    // cách 2: gõ địa chỉ vào ô nhập -> dừng gõ 0.6 giây thì tự tìm và ghim lên bản đồ
    if (addressInput) {
        var typingTimer = null;
        addressInput.addEventListener("input", function() {
            clearTimeout(typingTimer);
            var text = addressInput.value.trim();
            if (text.length < 5) {
                return;
            }
            typingTimer = setTimeout(function() {
                geocodeInHcmc(text, hcmcBounds, map, setPin);
            }, 600);
        });
    }

    return map;
}

// tìm tọa độ từ địa chỉ chữ trong phạm vi TP.HCM
function geocodeInHcmc(addressText, hcmcBounds, map, setPin) {
    var query = addressText;
    var lower = query.toLowerCase();
    if (lower.indexOf("hồ chí minh") < 0 && lower.indexOf("hcm") < 0) {
        query = query + ", TP. Hồ Chí Minh";
    }

    var url = "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/findAddressCandidates"
            + "?f=json&countryCode=VNM&maxLocations=1"
            + "&searchExtent=106.35,10.35,107.05,11.16"
            + "&SingleLine=" + encodeURIComponent(query);

    fetch(url)
        .then(function(response) {
            return response.json();
        })
        .then(function(data) {
            if (!data.candidates || data.candidates.length === 0) {
                return;
            }
            var loc = data.candidates[0].location;
            var point = L.latLng(loc.y, loc.x);
            if (hcmcBounds.contains(point)) {
                setPin(loc.y, loc.x);
                map.setView(point, 16);
            }
        })
        .catch(function() {
            // nếu mất mạng tìm tự động thì người dùng vẫn bấm ghim tay trên bản đồ bình thường
        });
}

// bản đồ 2: hiển thị vị trí nhà khách và đường nối từ cơ sở của thợ (dùng cho my_orders.jsp)
function initViewMap(mapId, lat, lng, address, baseLat, baseLng, distanceText) {
    if (!document.getElementById(mapId)) {
        return null;
    }

    var {map} = createLocationMap(mapId, [lat, lng], 15, { zoomControl: false });

    // đặt nút phóng to/thu nhỏ ở góc dưới bên phải để không vướng thẻ nổi bên trái
    L.control.zoom({ position: "bottomright" }).addTo(map);

    var customerMarker = L.marker([lat, lng]).addTo(map);
    if (address) {
        customerMarker.bindPopup(address);
    }

    // nếu thợ đã ghim vị trí cơ sở thì vẽ thêm chấm tròn xanh và đường nối như thiết kế Figma
    if (!isNaN(baseLat) && !isNaN(baseLng)) {
        L.circleMarker([baseLat, baseLng], {
            radius: 11,
            color: "#FFFFFF",
            weight: 4,
            fillColor: "#1557D6",
            fillOpacity: 1
        }).addTo(map).bindPopup("Cơ sở của bạn");

        var routeLine = L.polyline([[baseLat, baseLng], [lat, lng]], {
            color: "#1557D6",
            weight: 4
        }).addTo(map);

        if (distanceText) {
            routeLine.bindTooltip(distanceText, {
                permanent: true,
                direction: "right",
                className: "distance_tag"
            });
        }

        var leftPad = window.innerWidth >= 960 ? 520 : 60;
        map.fitBounds([[baseLat, baseLng], [lat, lng]], {
            paddingTopLeft: [leftPad, 90],
            paddingBottomRight: [90, 90],
            maxZoom: 15
        });
    }

    return map;
}
