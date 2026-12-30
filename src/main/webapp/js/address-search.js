// Photon trả tọa độ theo thứ tự kinh độ, vĩ độ.
async function findBookingAddress(address, endpoint, signal) {
    async function search(text) {
        const url = new URL(endpoint, window.location.origin);
        for (const [key, value] of Object.entries({
            q: text, countrycode: "VN", lat: "10.776", lon: "106.700", limit: "5"
        })) {
            url.searchParams.set(key, value);
        }
        const response = await fetch(url, {signal});
        if (!response.ok) {
            throw new Error("Address search failed");
        }
        const data = await response.json();
        return (Array.isArray(data.features) ? data.features : []).filter((feature) => {
            const [lng, lat] = feature.geometry?.coordinates ?? [];
            return feature.geometry?.type === "Point" && Number.isFinite(lat) && Number.isFinite(lng)
                && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
        });
    }

    function normalize(text) {
        return text.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replaceAll("đ", "d");
    }

    // Tìm cùng một địa chỉ cho cả "Số 01, ..." và "1 ...".
    function normalizeHouseNumber(text) {
        return normalize(String(text)).replace(/\d+/g, (digits) => digits.replace(/^0+(?=\d)/, ""));
    }

    const houseNumber = address.match(/^(?:(?:số|so)\.?\s+)?(\d+[\p{L}\d]*(?:[/-]\d+[\p{L}\d]*)*)(?:\s*,\s*|\s+)/iu);
    const streetQuery = houseNumber ? address.slice(houseNumber[0].length) : address;
    const normalizedQuery = normalize(streetQuery);
    const expectedNumber = houseNumber ? normalizeHouseNumber(houseNumber[1]) : "";
    const features = await search(houseNumber ? expectedNumber + " " + streetQuery : address);

    function onRequestedStreet(feature) {
        const street = feature.properties?.street || feature.properties?.name || "";
        const normalizedStreet = normalize(street).replace(/^(?:duong|pho)\s+/, "");
        return normalizedStreet.length > 0 && normalizedQuery.includes(normalizedStreet);
    }

    let result = houseNumber
        ? features.find((feature) => normalizeHouseNumber(feature.properties?.housenumber || "") === expectedNumber
            && onRequestedStreet(feature))
        : features.find((feature) => ["house", "street", "other"].includes(feature.properties?.type));
    if (!result && houseNumber) {
        const matchesStreet = (feature) => (feature.properties?.type === "street"
            || feature.properties?.osm_key === "highway") && onRequestedStreet(feature);
        result = features.find(matchesStreet) || (await search(streetQuery)).find(matchesStreet);
    }
    if (!result) {
        return null;
    }

    const [longitude, latitude] = result.geometry.coordinates;
    const properties = result.properties;
    const approximate = properties.type === "street" || properties.osm_key === "highway";
    return {latitude, longitude, approximate, label: properties.name || properties.street || streetQuery};
}
