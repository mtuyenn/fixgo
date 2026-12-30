const byId = id => document.getElementById(id);
const orderForm = byId("place-order-form");

if (orderForm) {
    const fields = orderForm.elements;
    const rows = document.querySelectorAll("#booking-services [data-service-id]");
    const total = byId("labor-total");
    const steps = ["service", "location", "time", "review"];

    function showStep(name) {
        const current = steps.indexOf(name);
        steps.forEach((step, index) => {
            const panel = byId("booking-" + step + "-panel");
            const label = byId("booking-" + step + "-step");
            panel.hidden = index !== current;
            label.classList.toggle("is-complete", index < current);
            if (index === current) {
                label.setAttribute("aria-current", "step");
                panel.querySelector("h1").focus();
            } else {
                label.removeAttribute("aria-current");
            }
        });
        document.querySelector(".booking-steps ol").style.setProperty("--booking-progress", current * 100 / 3 + "%");
    }

    // 1. Chọn dịch vụ. Dòng ẩn bị vô hiệu hóa nên không được gửi lên Servlet.
    function quantity(row) {
        return row.querySelector("input[type=number]");
    }

    function updateTotal() {
        let cents = 0n;
        let valid = true;
        for (const row of rows) {
            const review = byId("review-" + row.dataset.serviceId);
            review.hidden = row.hidden;
            if (row.hidden) continue;
            const input = quantity(row);
            const amount = input.valueAsNumber;
            row.querySelector('[data-step="-1"]').disabled = !input.validity.valid || amount <= 1;
            row.querySelector('[data-step="1"]').disabled = input.validity.valid && amount >= Number(input.max);
            if (!input.validity.valid) {
                input.setAttribute("aria-invalid", "true");
                valid = false;
                continue;
            }
            input.removeAttribute("aria-invalid");
            review.querySelector("[data-review-quantity]").textContent = amount;
            // Tính theo 1/100 đồng để không làm tròn sai đơn giá có phần lẻ.
            const [whole, fraction = ""] = row.querySelector("[name=reviewedPrice]").value.split(".");
            cents += BigInt(whole + fraction.padEnd(2, "0")) * BigInt(amount);
        }
        const fraction = cents % 100n;
        const suffix = fraction ? "," + String(fraction).padStart(2, "0") : "";
        total.value = valid ? (cents / 100n).toLocaleString("vi-VN") + suffix + " đ" : "—";
    }

    // Bốn bước dùng chung một hộp báo lỗi.
    function showError(title, message, field) {
        const dialog = byId("booking-error");
        if (dialog.open) return;
        document.querySelector(".order-form:not([hidden])").append(dialog);
        byId("booking-error-title").textContent = title;
        byId("booking-error-message").textContent = message;
        dialog.onclose = () => field?.focus();
        dialog.showModal();
    }

    function showQuantityError(input) {
        showError("Số lượng chưa hợp lệ", "Mỗi dịch vụ đã chọn cần ít nhất 1 thiết bị. Hãy nhập số nguyên dương.", input);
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
        if (remove) remove.onclick = () => {
            setService(row, false);
            toggle.focus();
        };
    }
    if (toggle) {
        const panel = byId("extra-service-panel");
        toggle.hidden = false;
        toggle.onclick = () => {
            panel.hidden = !panel.hidden;
            toggle.setAttribute("aria-expanded", String(!panel.hidden));
            if (!panel.hidden) picker.focus();
        };
        picker.onchange = () => add.disabled = !picker.value;
        add.onclick = () => {
            const row = document.querySelector('[data-service-id="' + picker.value + '"]');
            setService(row, true);
            picker.value = "";
            add.disabled = true;
            panel.hidden = true;
            toggle.setAttribute("aria-expanded", "false");
            quantity(row).focus();
        };
    }
    updateTotal();

    // 2. Chọn địa điểm đã lưu hoặc đặt ghim.
    const saved = byId("saved-address");
    const address = byId("pinned-address");
    const lat = byId("booking-latitude");
    const lng = byId("booking-longitude");
    const desktop = window.matchMedia("(min-width: 701px)");
    let picking = !saved;
    let pinMap, savedMap;

    function readLocation(source) {
        const pin = source === "pin";
        const option = saved?.selectedOptions[0];
        const text = pin ? address.value : option.textContent;
        const latitude = pin ? lat.value : option.dataset.latitude;
        const longitude = pin ? lng.value : option.dataset.longitude;
        if (!text.trim() || !latitude || !longitude) return null;
        if (!validCoordinates(Number(latitude), Number(longitude))) return null;
        return {address: text.trim(), latitude: Number(latitude), longitude: Number(longitude)};
    }

    function showMap() {
        if (byId("booking-location-panel").hidden || (!picking && !desktop.matches)) return;
        const status = byId(picking ? "pin-map-status" : "saved-map-status");
        if (!window.L) {
            status.hidden = false;
            status.textContent = picking ? "Không tải được bản đồ. Thử tải lại trang."
                : "Không tải được bản đồ. Bạn vẫn có thể dùng địa chỉ đã lưu.";
            return;
        }
        if (picking) {
            if (!pinMap) pinMap = initPickerMap("booking-map", lat.id, lng.id, address.id);
            pinMap.invalidateSize();
        } else {
            const point = readLocation("saved");
            if (savedMap) savedMap.remove();
            status.hidden = !!point;
            status.textContent = point ? "" : "Địa chỉ đã lưu chưa có tọa độ.";
            savedMap = point ? initViewMap("saved-location-map", point.latitude, point.longitude) : null;
        }
    }

    function openLocation() {
        showStep("location");
        if (saved) {
            byId("saved-location-panel").hidden = picking;
            byId("saved-address-note").textContent = "Địa chỉ đã lưu · " + saved.selectedOptions[0].textContent.trim();
        }
        byId("pinned-location-panel").hidden = !picking;
        byId("booking-location-title").textContent = picking ? "Chọn điểm ghim mới" : "Địa điểm sửa chữa";
        byId("booking-location-help").textContent = picking ? "Chọn địa chỉ sẽ dùng cho đơn này."
            : "Dùng địa chỉ đã lưu hoặc chọn một điểm khác trên bản đồ.";
        showMap();
    }

    const go = byId("continue-location");
    go.disabled = false;
    go.onclick = () => {
        const invalid = document.querySelector("#booking-services input:invalid");
        if (invalid) showQuantityError(invalid);
        else openLocation();
    };
    byId("back-to-service").onclick = () => {
        showStep("service");
        go.focus();
    };
    byId("back-to-location").onclick = openLocation;
    if (saved) {
        saved.onchange = showMap;
        byId("choose-new-pin").onclick = () => {
            picking = true;
            openLocation();
        };
        desktop.onchange = showMap;
    }

    for (const button of document.querySelectorAll("[data-use-location]")) {
        button.onclick = () => {
            const source = button.dataset.useLocation;
            const point = readLocation(source);
            if (!point) {
                showError("Địa điểm chưa hợp lệ", source === "saved"
                    ? "Địa chỉ đã lưu này thiếu vị trí. Hãy chọn điểm ghim mới."
                    : "Nhập địa chỉ và đặt ghim trên bản đồ trước khi dùng địa chỉ này.");
                return;
            }
            fields.address.value = point.address;
            fields.locationSource.value = source;
            fields.latitude.value = point.latitude;
            fields.longitude.value = point.longitude;
            byId("booking-chosen-address").value = point.address;
            byId("booking-location-choice").hidden = false;
            picking = source === "pin";
            showStep("time");
        };
    }

    // 3. Giờ Việt Nam là UTC+7, cùng múi giờ với Servlet.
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

    function appointmentError(field, message) {
        showError("Lịch hẹn chưa hợp lệ", message, field);
    }

    byId("review-booking").onclick = () => {
        const now = nowInVietnam();
        const scheduled = type.value === "SCHEDULED_BOOKING";
        date.min = now.slice(0, 10);
        if (scheduled) {
            if (!date.value || date.validity.rangeOverflow) {
                return appointmentError(date, "Chọn ngày hẹn hợp lệ.");
            }
            if (!time.validity.valid) return appointmentError(time, "Chọn giờ hẹn từ 08:00 đến 18:00.");
            if (date.value + "T" + time.value <= now) {
                return appointmentError(date.value < date.min ? date : time, "Ngày và giờ hẹn phải sau thời điểm hiện tại.");
            }
        }

        byId("review-address").textContent = fields.address.value;
        const day = scheduled ? date.value : date.min;
        byId("review-date").textContent = day.split("-").reverse().join("/");
        byId("review-time").textContent = scheduled ? time.value : "Đặt ngay · " + now.slice(11) + " (dự kiến)";
        byId("review-total").value = total.value;
        showStep("review");
    };

    // 4. Gửi các ô có thuộc tính form="place-order-form" và giữ dữ liệu nếu gửi lỗi.
    const submit = byId("place-order");
    const back = byId("back-to-time");
    back.onclick = () => showStep("time");
    submit.disabled = false;
    orderForm.onsubmit = async event => {
        event.preventDefault();
        if (submit.disabled || byId("booking-review-panel").hidden) return;
        submit.disabled = back.disabled = true;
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
        submit.disabled = back.disabled = false;
        submit.textContent = "Đặt đơn";
        showError("Chưa thể đặt đơn", message);
    };
}
