const byId = id => document.getElementById(id);
const orderForm = byId("place-order-form");

if (orderForm) {
    const fields = orderForm.elements;
    const rows = document.querySelectorAll("#booking-services [data-service-id]");
    const reviewTotal = byId("review-total");

    function showError(title, message, field) {
        const dialog = byId("booking-error");
        if (dialog.open) return;
        byId("booking-error-title").textContent = title;
        byId("booking-error-message").textContent = message;
        dialog.onclose = () => field?.focus();
        dialog.showModal();
    }

    function showQuantityError(input) {
        showError("Số lượng chưa hợp lệ", "Mỗi dịch vụ đã chọn cần ít nhất 1 thiết bị. Hãy nhập số nguyên dương.", input);
    }

    // 1. Chọn dịch vụ và tính tiền công.
    function quantity(row) {
        return row.querySelector("input[type=number]");
    }

    function updateTotal() {
        let sum = 0;
        let valid = true;
        for (const row of rows) {
            if (row.hidden) continue;

            const input = quantity(row);
            const amount = input.valueAsNumber;
            row.querySelector('[data-step="-1"]').disabled = !input.validity.valid || amount <= 1;
            row.querySelector('[data-step="1"]').disabled = input.validity.valid && amount >= Number(input.max);
            if (!input.validity.valid) {
                valid = false;
                continue;
            }
            sum += Number(row.querySelector("[name=reviewedPrice]").value) * amount;
        }
        reviewTotal.value = valid ? sum.toLocaleString("vi-VN", {maximumFractionDigits: 2}) + " đ" : "—";
    }

    const toggle = byId("toggle-extra-service");
    const picker = byId("extra-service");
    const add = byId("add-service");

    function setService(row, selected) {
        row.hidden = !selected;
        for (const field of row.querySelectorAll("input")) field.disabled = !selected;
        const option = picker.querySelector('[value="' + row.dataset.serviceId + '"]');
        option.disabled = option.hidden = selected;
        toggle.hidden = !picker.querySelector('option:enabled:not([value=""])');
        quantity(row).value = 1;
        updateTotal();
    }

    for (const row of rows) {
        const input = quantity(row);
        input.oninput = updateTotal;
        input.onchange = () => {
            if (input.validity.valid) input.value = input.valueAsNumber;
            else showQuantityError(input);
        };
        for (const button of row.querySelectorAll("[data-step]")) {
            button.onclick = () => {
                if (!input.validity.valid) input.value = 1;
                else input.stepUp(Number(button.dataset.step));
                updateTotal();
            };
        }
        const remove = row.querySelector("[data-remove-service]");
        if (remove) remove.onclick = () => setService(row, false);
    }

    if (toggle) {
        const panel = byId("extra-service-panel");
        toggle.hidden = false;
        toggle.onclick = () => {
            panel.hidden = !panel.hidden;
            if (!panel.hidden) picker.focus();
        };
        picker.onchange = () => add.disabled = !picker.value;
        add.onclick = () => {
            const row = document.querySelector('[data-service-id="' + picker.value + '"]');
            setService(row, true);
            picker.value = "";
            add.disabled = true;
            panel.hidden = true;
        };
    }
    updateTotal();

    // 2. Địa điểm sửa chữa (đặt ghim mới hoặc dùng địa chỉ đã lưu).
    const saved = byId("saved-address");
    const address = byId("pinned-address");
    const lat = byId("booking-latitude");
    const lng = byId("booking-longitude");
    const modePin = byId("mode-pin");
    const modeSaved = byId("mode-saved");
    let source = "pin";
    let pinMap, savedMap;

    function readLocation(mode) {
        const pin = mode === "pin";
        const option = saved?.selectedOptions[0];
        const text = pin ? address.value : option?.textContent || "";
        const latitude = pin ? lat.value : option?.dataset.latitude;
        const longitude = pin ? lng.value : option?.dataset.longitude;
        if (!text.trim() || !latitude || !longitude) return null;
        if (!validCoordinates(Number(latitude), Number(longitude))) return null;
        return {address: text.trim(), latitude: Number(latitude), longitude: Number(longitude)};
    }

    function syncLocation() {
        const point = readLocation(source);
        fields.locationSource.value = source;
        fields.address.value = point ? point.address : "";
        fields.latitude.value = point ? point.latitude : "";
        fields.longitude.value = point ? point.longitude : "";
    }

    function showMap() {
        const pin = source === "pin";
        const status = byId(pin ? "pin-map-status" : "saved-map-status");
        if (!window.L) {
            if (status) {
                status.hidden = false;
                status.textContent = "Không tải được bản đồ. Thử tải lại trang.";
            }
            return;
        }
        if (pin) {
            if (!pinMap) pinMap = initPickerMap("booking-map", lat.id, lng.id, address.id);
            pinMap?.invalidateSize();
        } else {
            const point = readLocation("saved");
            if (savedMap) savedMap.remove();
            if (status) {
                status.hidden = !!point;
                status.textContent = point ? "" : "Địa chỉ đã lưu chưa có tọa độ.";
            }
            savedMap = point ? initViewMap("saved-location-map", point.latitude, point.longitude) : null;
        }
    }

    function setLocationMode(nextSource) {
        source = nextSource;
        const pin = source === "pin";
        byId("pinned-location-panel").hidden = !pin;
        if (saved) {
            byId("saved-location-panel").hidden = pin;
            modePin.classList.toggle("blue", pin);
            modePin.classList.toggle("light", !pin);
            modeSaved.classList.toggle("blue", !pin);
            modeSaved.classList.toggle("light", pin);
        }
        showMap();
        syncLocation();
    }

    if (modePin && modeSaved) {
        modePin.onclick = () => setLocationMode("pin");
        modeSaved.onclick = () => setLocationMode("saved");
        saved.onchange = () => {
            showMap();
            syncLocation();
        };
    }
    address.addEventListener("input", syncLocation);
    byId("booking-map").addEventListener("click", () => setTimeout(syncLocation, 0));
    setLocationMode("pin");

    // 3. Thời gian phục vụ.
    const date = byId("appointment-date");
    const time = byId("appointment-time");
    const type = fields.bookingType;

    function nowInVietnam() {
        return new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 16);
    }

    function updateTimeChoice() {
        const instant = type.value === "INSTANT_BOOKING";
        byId("scheduled-appointment").hidden = instant;
        date.disabled = time.disabled = instant;
        date.min = nowInVietnam().slice(0, 10);
    }

    for (const radio of type) radio.onchange = updateTimeChoice;
    updateTimeChoice();

    // 4. Gửi đơn lên OrderServlet (backend kiểm tra và trả lỗi nếu có).
    const submit = byId("place-order");
    orderForm.onsubmit = async event => {
        event.preventDefault();
        if (submit.disabled) return;

        syncLocation();
        submit.disabled = true;
        submit.textContent = "Đang đặt đơn…";
        let message;
        try {
            const body = new URLSearchParams(new FormData(orderForm));
            const response = await fetch(orderForm.getAttribute("action"), {method: "POST", body});
            const url = response.headers.get("Location");
            if (response.status === 201 && url) {
                window.location.assign(url);
                return;
            }
            message = response.headers.get("Content-Type")?.startsWith("text/plain")
                ? await response.text() : "Chưa thể đặt đơn. Vui lòng thử lại.";
        } catch {
            message = "Không kết nối được máy chủ. Vui lòng thử lại.";
        }
        submit.disabled = false;
        submit.textContent = "Đặt đơn";
        showError("Chưa thể đặt đơn", message);
    };
}
