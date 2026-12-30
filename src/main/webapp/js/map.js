// Bản đồ dùng chung cho hồ sơ, đặt đơn và chỉ đường của thợ.
function validCoordinates(lat, lng) {
    return Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
}

function createLocationMap(mapId, point, zoom, options = {}) {
    const map = L.map(mapId, {
        maxBounds: L.latLngBounds([10.35, 106.35], [11.16, 107.05]),
        maxBoundsViscosity: 1,
        minZoom: 10,
        ...options
    }).setView(point, zoom);
    L.tileLayer("https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png", {
        attribution: "&copy; OpenStreetMap"
    }).addTo(map);
    return map;
}

// Hồ sơ và đặt đơn dùng chung một bản đồ chọn vị trí và cùng một nguồn tìm địa chỉ.
function initPickerMap(mapId = "map", latId = "latitude", lngId = "longitude", addressId = "address") {
    const lat = document.getElementById(latId);
    const lng = document.getElementById(lngId);
    const address = document.getElementById(addressId);
    if (!window.L || !document.getElementById(mapId) || !lat || !lng || !address) return null;

    const status = document.getElementById("pin-map-status");
    const hint = status?.textContent.trim();
    const saved = lat.value && lng.value;
    const point = saved ? [Number(lat.value), Number(lng.value)] : [10.776, 106.700];
    const map = createLocationMap(mapId, point, 14);
    let marker, timer;
    let searching = "";

    function setPin(y, x) {
        lat.value = y.toFixed(6);
        lng.value = x.toFixed(6);
        if (marker) marker.setLatLng([y, x]);
        else marker = L.marker([y, x]).addTo(map);
    }

    if (saved) setPin(point[0], point[1]);
    map.on("click", event => {
        if (!map.options.maxBounds.contains(event.latlng)) return;
        clearTimeout(timer);
        searching = "";
        setPin(event.latlng.lat, event.latlng.lng);
        if (status) status.textContent = "Đã đặt ghim. Bạn có thể bấm vị trí khác để đổi ghim.";
    });

    async function findAddress() {
        const text = address.value.trim();
        if (!text || searching) return;
        searching = text;
        if (status) status.textContent = "Đang tìm địa chỉ…";
        const place = await geocodeInHcmc(text);

        // Khách đã sửa địa chỉ hoặc ghim tay trong lúc chờ kết quả.
        if (searching !== text) return;
        searching = "";
        if (status && status.closest("[hidden]")) {
            status.textContent = hint;
            return;
        }
        if (!place || !map.options.maxBounds.contains([place.location.y, place.location.x])) {
            if (status) status.textContent = "Không tìm thấy địa chỉ. Bạn có thể nhập rõ hơn hoặc đặt ghim trên bản đồ.";
            return;
        }
        const {x, y} = place.location;
        setPin(y, x);
        map.setView([y, x], status ? 18 : 16);
        if (status) status.textContent = "Đã đặt ghim tại " + (place.address || text) + ". Hãy kiểm tra trước khi xác nhận.";
    }

    // Hồ sơ tự tìm khi ngừng gõ. Ở bước đặt đơn, khách bấm Enter để tìm.
    address.oninput = () => {
        searching = "";
        if (status) {
            lat.value = lng.value = "";
            marker?.remove();
            marker = null;
            status.textContent = hint;
        } else {
            clearTimeout(timer);
            if (address.value.trim().length >= 5) timer = setTimeout(findAddress, 600);
        }
    };
    if (status) {
        address.onkeydown = event => {
            if (event.key !== "Enter" || event.isComposing || event.repeat) return;
            event.preventDefault();
            if (address.value.trim()) findAddress();
            else status.textContent = "Nhập địa chỉ cần tìm.";
        };
    }
    return map;
}

async function geocodeInHcmc(text) {
    const query = /hồ chí minh|hcm/i.test(text) ? text : text + ", TP. Hồ Chí Minh";
    const url = "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/findAddressCandidates"
            + "?f=json&countryCode=VNM&maxLocations=1&searchExtent=106.35,10.35,107.05,11.16"
            + "&SingleLine=" + encodeURIComponent(query);
    try {
        const response = await fetch(url, {signal: AbortSignal.timeout(8000)});
        const data = await response.json();
        const place = data.candidates?.[0];
        return validCoordinates(place?.location?.y, place?.location?.x) ? place : null;
    } catch {
        return null; // Vẫn có thể bấm lên bản đồ để ghim tay.
    }
}

// bản đồ 2: hiển thị vị trí nhà khách và đường nối từ cơ sở của thợ (dùng cho my_orders.jsp)
function initViewMap(mapId, lat, lng, address, baseLat, baseLng, distanceText) {
    if (!document.getElementById(mapId)) {
        return null;
    }

    const map = createLocationMap(mapId, [lat, lng], 15, { zoomControl: false });

    // đặt nút phóng to/thu nhỏ ở góc dưới bên phải để không vướng thẻ nổi bên trái
    L.control.zoom({ position: "bottomright" }).addTo(map);

    const customerMarker = L.marker([lat, lng]).addTo(map);
    if (address) {
        const label = document.createElement("span");
        label.textContent = address;
        customerMarker.bindPopup(label);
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

        const routeLine = L.polyline([[baseLat, baseLng], [lat, lng]], {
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

        const leftPad = window.innerWidth >= 960 ? 520 : 60;
        map.fitBounds([[baseLat, baseLng], [lat, lng]], {
            paddingTopLeft: [leftPad, 90],
            paddingBottomRight: [90, 90],
            maxZoom: 15
        });
    }

    return map;
}
