const bookingServices = document.querySelector("#booking-services");

if (bookingServices) {
    const rows = Array.from(bookingServices.querySelectorAll("[data-service-id]"));
    const laborTotal = document.querySelector("#labor-total");
    const quantityError = document.querySelector("#quantity-error");
    const numberFormat = new Intl.NumberFormat("vi-VN");

    // Nhân đơn giá với số lượng rồi cộng tiền công của các dịch vụ đã chọn.
    function updateLaborTotal() {
        let totalCents = 0n;
        let invalidQuantity = false;

        for (const row of rows) {
            if (row.hidden) {
                continue;
            }

            const quantity = row.querySelector("input");
            const decrease = row.querySelector('[data-step="-1"]');
            const increase = row.querySelector('[data-step="1"]');
            decrease.disabled = !quantity.validity.valid || quantity.valueAsNumber <= Number(quantity.min);
            increase.disabled = quantity.validity.valid && quantity.valueAsNumber >= Number(quantity.max);
            if (!quantity.validity.valid) {
                quantity.setAttribute("aria-invalid", "true");
                invalidQuantity = true;
                continue;
            }

            quantity.removeAttribute("aria-invalid");
            // Đổi đơn giá sang số nguyên theo phần trăm đồng để cộng chính xác.
            const [whole, fraction = ""] = row.dataset.price.split(".");
            const priceCents = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, "0"));
            totalCents += priceCents * BigInt(quantity.valueAsNumber);
        }

        const fractionCents = totalCents % 100n;
        const fractionText = fractionCents === 0n ? "" : "," + String(fractionCents).padStart(2, "0");
        laborTotal.value = invalidQuantity ? "—" : numberFormat.format(totalCents / 100n) + fractionText + " đ";
    }

    // Tính lại tiền ngay khi khách gõ số lượng.
    bookingServices.addEventListener("input", (event) => {
        if (event.target.matches('input[type="number"]')) {
            updateLaborTotal();
        }
    });

    // Báo lỗi khi khách nhập xong và đưa con trỏ về ô cần sửa.
    let invalidInput;
    bookingServices.addEventListener("change", (event) => {
        if (event.target.matches('input[type="number"]') && !event.target.validity.valid && !quantityError.open) {
            invalidInput = event.target;
            quantityError.showModal();
        }
    });

    quantityError.addEventListener("close", () => {
        invalidInput?.focus();
    });

    // Xử lý nút tăng và giảm số lượng.
    bookingServices.addEventListener("click", (event) => {
        const step = event.target.closest("[data-step]");
        if (!step) {
            return;
        }
        const quantity = step.closest(".order-form__stepper").querySelector("input");
        if (!quantity.validity.valid) {
            quantity.value = quantity.min;
        } else if (step.dataset.step === "1") {
            quantity.stepUp();
        } else {
            quantity.stepDown();
        }
        updateLaborTotal();
    });

    const toggle = document.querySelector("#toggle-extra-service");
    if (toggle) {
        const pickerPanel = document.querySelector("#extra-service-panel");
        const picker = document.querySelector("#extra-service");
        const addButton = document.querySelector("#add-service");
        const options = Array.from(picker.options).filter((option) => option.value);

        // Mở hoặc đóng danh sách dịch vụ cùng nhóm.
        function setPickerOpen(open) {
            pickerPanel.hidden = !open;
            toggle.setAttribute("aria-expanded", String(open));
        }

        toggle.hidden = false;
        toggle.addEventListener("click", () => {
            const open = pickerPanel.hidden;
            setPickerOpen(open);
            if (open) {
                picker.focus();
            }
        });

        picker.addEventListener("change", () => {
            addButton.disabled = !picker.value;
        });

        // Hiện dòng vừa thêm với số lượng 1 và ẩn lựa chọn đã dùng.
        addButton.addEventListener("click", () => {
            const row = rows.find((item) => item.dataset.serviceId === picker.value);
            if (!row || !row.hidden) {
                return;
            }

            const option = picker.selectedOptions[0];
            const quantity = row.querySelector("input");
            row.hidden = false;
            quantity.disabled = false;
            quantity.value = "1";
            option.disabled = true;
            option.hidden = true;
            picker.value = "";
            addButton.disabled = true;
            setPickerOpen(false);
            toggle.hidden = options.every((item) => item.disabled);
            updateLaborTotal();
            quantity.focus();
        });

        // Xóa dòng khỏi đơn và cho phép chọn lại dịch vụ đó.
        bookingServices.addEventListener("click", (event) => {
            const removeButton = event.target.closest("[data-remove-service]");
            if (!removeButton) {
                return;
            }

            const row = removeButton.closest("[data-service-id]");
            const option = options.find((item) => item.value === row.dataset.serviceId);
            row.hidden = true;
            row.querySelector("input").disabled = true;
            option.disabled = false;
            option.hidden = false;
            toggle.hidden = false;
            updateLaborTotal();
            toggle.focus();
        });
    }

    const bookingSteps = ["service", "location", "time", "review"];

    // Hiện một bước và cập nhật thanh tiến trình.
    function showBookingStep(activeStep) {
        const activeIndex = bookingSteps.indexOf(activeStep);
        bookingSteps.forEach((name, index) => {
            const panel = document.querySelector("#booking-" + name + "-panel");
            const step = document.querySelector("#booking-" + name + "-step");
            panel.hidden = name !== activeStep;
            step.classList.toggle("is-complete", index < activeIndex);
            if (name === activeStep) {
                step.setAttribute("aria-current", "step");
                panel.querySelector("h1").focus();
            } else {
                step.removeAttribute("aria-current");
            }
        });
        document.querySelector(".booking-steps ol").style.setProperty(
            "--booking-progress", 100 * activeIndex / (bookingSteps.length - 1) + "%"
        );
    }

    function setupLocationStep() {
        const locationPanel = document.querySelector("#booking-location-panel");
        const continueButton = document.querySelector("#continue-location");
        const locationTitle = document.querySelector("#booking-location-title");
        const locationHelp = document.querySelector("#booking-location-help");
        const savedPanel = document.querySelector("#saved-location-panel");
        const savedAddress = document.querySelector("#saved-address");
        const pinPanel = document.querySelector("#pinned-location-panel");
        const pinnedAddress = document.querySelector("#pinned-address");
        const latitude = document.querySelector("#booking-latitude");
        const longitude = document.querySelector("#booking-longitude");
        const pinStatus = document.querySelector("#pin-map-status");
        const savedMapStatus = document.querySelector("#saved-map-status");
        const locationError = document.querySelector("#location-error");
        const chosenAddress = document.querySelector("#booking-chosen-address");
        const desktop = window.matchMedia("(min-width: 701px)");
        const isLocalPreview = ["localhost", "127.0.0.1", "[::1]"].includes(window.location.hostname);
        const geocoderUrl = pinnedAddress.dataset.geocoderUrl
            || (isLocalPreview ? "https://photon.komoot.io/api/" : "");
        const pinHint = geocoderUrl ? "Nhấn Enter để tìm địa chỉ hoặc bấm lên bản đồ để đặt ghim."
            : "Bấm lên bản đồ để đặt ghim.";
        let pickingLocation = !savedPanel;
        let addressLookup;
        let leafletLoading;
        let pinMap;
        let savedMap;
        let savedMapPosition;

        // Chỉ tải Leaflet khi khách mở bước địa điểm.
        function loadLeaflet() {
            if (window.L) {
                return Promise.resolve();
            }
            if (!leafletLoading) {
                if (!document.querySelector("#booking-leaflet-style")) {
                    const stylesheet = document.createElement("link");
                    stylesheet.id = "booking-leaflet-style";
                    stylesheet.rel = "stylesheet";
                    stylesheet.href = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css";
                    document.head.append(stylesheet);
                }
                const script = document.createElement("script");
                script.src = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js";
                leafletLoading = new Promise((resolve, reject) => {
                    script.addEventListener("load", resolve, {once: true});
                    script.addEventListener("error", reject, {once: true});
                    document.head.append(script);
                }).catch((error) => {
                    script.remove();
                    leafletLoading = undefined;
                    throw error;
                });
            }
            return leafletLoading;
        }

        function readCoordinates(lat, lng) {
            if (!lat?.trim() || !lng?.trim()) {
                return null;
            }
            const position = [Number(lat), Number(lng)];
            return position.every(Number.isFinite)
                && Math.abs(position[0]) <= 90 && Math.abs(position[1]) <= 180 ? position : null;
        }

        function readSavedLocation() {
            const option = savedAddress?.selectedOptions[0];
            return option ? {
                address: option.textContent.trim(),
                position: readCoordinates(option.dataset.latitude, option.dataset.longitude)
            } : null;
        }

        // Chỉ khởi tạo bản đồ sau khi khung chứa đã hiện.
        async function refreshLocationMap() {
            const picking = !pinPanel.hidden;
            if (locationPanel.hidden || (!picking && !desktop.matches)) {
                return;
            }

            const status = picking ? pinStatus : savedMapStatus;
            const savedLocation = picking ? null : readSavedLocation();
            if (!picking && !savedLocation?.position) {
                savedMap?.remove();
                savedMap = undefined;
                savedMapPosition = undefined;
                status.textContent = "Địa chỉ đã lưu chưa có tọa độ.";
                status.hidden = false;
                return;
            }

            try {
                await loadLeaflet();
                if (locationPanel.hidden || picking !== !pinPanel.hidden) {
                    return;
                }

                if (picking) {
                    if (!pinMap) {
                        pinMap = initPickerMap("booking-map", latitude.id, longitude.id);
                        pinMap.on("click", () => {
                            cancelAddressLookup();
                            pinStatus.textContent = "Đã đặt ghim. Bạn có thể bấm vị trí khác để đổi ghim.";
                        });
                    }
                    pinMap.invalidateSize();
                    if (!addressLookup) {
                        status.textContent = latitude.value ? "Đã đặt ghim." : pinHint;
                    }
                } else if (desktop.matches) {
                    const currentLocation = readSavedLocation();
                    if (!currentLocation?.position) {
                        return;
                    }
                    const position = currentLocation.position.join(",");
                    if (savedMapPosition !== position) {
                        savedMap?.remove();
                        savedMap = initViewMap("saved-location-map", ...currentLocation.position);
                        savedMapPosition = position;
                    }
                    savedMap.invalidateSize();
                    status.hidden = true;
                }
            } catch {
                status.textContent = picking
                    ? "Không tải được bản đồ. Thử mở lại bước địa điểm để tải lại."
                    : "Không tải được bản đồ. Bạn vẫn có thể dùng địa chỉ đã lưu.";
                status.hidden = false;
            }
        }

        function cancelAddressLookup() {
            addressLookup?.abort();
            addressLookup = undefined;
        }

        // Khi địa chỉ thay đổi, yêu cầu đặt lại ghim để tránh gửi tọa độ cũ.
        pinnedAddress.addEventListener("input", () => {
            cancelAddressLookup();
            pinMap?.clearPickerPosition();
            pinStatus.textContent = pinHint;
        });

        pinnedAddress.addEventListener("keydown", async (event) => {
            if (event.key !== "Enter" || event.isComposing || event.repeat) {
                return;
            }
            event.preventDefault();
            const address = pinnedAddress.value.trim();
            if (!address || !geocoderUrl || addressLookup) {
                pinStatus.textContent = !address ? "Nhập địa chỉ cần tìm." : geocoderUrl
                    ? "Đang tìm địa chỉ…" : pinHint;
                return;
            }

            const lookup = new AbortController();
            addressLookup = lookup;
            pinStatus.textContent = "Đang tìm địa chỉ…";
            const timeout = window.setTimeout(() => lookup.abort(), 8000);
            try {
                const result = await findBookingAddress(address, geocoderUrl, lookup.signal);
                window.clearTimeout(timeout);
                if (addressLookup !== lookup) {
                    return;
                }
                if (!result) {
                    pinStatus.textContent = "Không tìm thấy địa chỉ. Bạn có thể nhập rõ hơn hoặc đặt ghim trên bản đồ.";
                    return;
                }

                if (!pinMap) {
                    await refreshLocationMap();
                }
                if (addressLookup !== lookup || lookup.signal.aborted) {
                    return;
                }
                if (!pinMap) {
                    return;
                }
                pinMap.setPickerPosition(result.latitude, result.longitude);
                pinMap.setView([result.latitude, result.longitude], result.approximate ? 17 : 18);
                pinStatus.textContent = result.approximate
                    ? "Đã ghim gần " + result.label + ". Hãy kiểm tra và chỉnh ghim nếu cần."
                    : "Đã đặt ghim tại " + result.label + ". Hãy kiểm tra trước khi xác nhận.";
            } catch {
                if (addressLookup === lookup) {
                    pinStatus.textContent = "Chưa tìm được địa chỉ. Bạn có thể thử lại hoặc đặt ghim trên bản đồ.";
                }
            } finally {
                window.clearTimeout(timeout);
                if (addressLookup === lookup) {
                    addressLookup = undefined;
                }
            }
        });

        function showLocationMode(picking) {
            if (!picking) {
                cancelAddressLookup();
            }
            pickingLocation = picking;
            if (savedPanel) {
                savedPanel.hidden = picking;
                document.querySelector("#saved-address-note").textContent =
                    "Địa chỉ đã lưu · " + (readSavedLocation()?.address ?? "");
            }
            pinPanel.hidden = !picking;
            locationTitle.textContent = picking ? "Chọn điểm ghim mới" : "Địa điểm sửa chữa";
            locationHelp.textContent = picking ? "Chọn địa chỉ sẽ dùng cho đơn này."
                : "Dùng địa chỉ đã lưu hoặc chọn một điểm khác trên bản đồ.";
            locationTitle.focus();
            refreshLocationMap();
        }

        function openLocationStep() {
            showBookingStep("location");
            showLocationMode(pickingLocation);
        }

        continueButton.disabled = false;
        continueButton.addEventListener("click", () => {
            const invalidQuantity = rows.filter((row) => !row.hidden)
                    .map((row) => row.querySelector("input"))
                    .find((input) => !input.validity.valid);
            if (invalidQuantity) {
                invalidInput = invalidQuantity;
                if (!quantityError.open) {
                    quantityError.showModal();
                }
                return;
            }

            openLocationStep();
        });

        document.querySelector("#back-to-service").addEventListener("click", () => {
            cancelAddressLookup();
            showBookingStep("service");
            continueButton.focus();
        });
        document.querySelector("#back-to-location").addEventListener("click", openLocationStep);

        document.querySelector("#choose-new-pin")?.addEventListener("click", () => showLocationMode(true));
        savedAddress?.addEventListener("change", refreshLocationMap);
        desktop.addEventListener("change", refreshLocationMap);

        // Chốt địa chỉ và tọa độ từ cùng một lựa chọn.
        locationPanel.addEventListener("click", (event) => {
            const button = event.target.closest("[data-use-location]");
            if (!button) {
                return;
            }
            const source = button.dataset.useLocation;
            const location = source === "saved" ? readSavedLocation() : {
                address: pinnedAddress.value.trim(),
                position: readCoordinates(latitude.value, longitude.value)
            };
            if (!location?.address || !location.position) {
                document.querySelector("#location-error-message").textContent = source === "saved"
                    ? "Địa chỉ đã lưu này thiếu vị trí. Hãy chọn điểm ghim mới."
                    : "Nhập địa chỉ và đặt ghim trên bản đồ trước khi dùng địa chỉ này.";
                locationError.showModal();
                return;
            }

            chosenAddress.value = location.address;
            chosenAddress.dataset.source = source;
            [chosenAddress.dataset.latitude, chosenAddress.dataset.longitude] = location.position;
            document.querySelector("#booking-location-choice").hidden = false;
            cancelAddressLookup();
            pickingLocation = source === "pin";
            showBookingStep("time");
        });
    }

    function setupTimeStep() {
        const timePanel = document.querySelector("#booking-time-panel");
        const scheduledFields = document.querySelector("#scheduled-appointment");
        const dateInput = document.querySelector("#appointment-date");
        const timeInput = document.querySelector("#appointment-time");
        const errorDialog = document.querySelector("#appointment-error");
        const errorMessage = document.querySelector("#appointment-error-message");
        const reviewRows = document.querySelector("#review-services");
        const rowTemplate = document.querySelector("#review-service-row");
        const vietnamClock = new Intl.DateTimeFormat("en-GB", {
            timeZone: "Asia/Ho_Chi_Minh",
            year: "numeric", month: "2-digit", day: "2-digit",
            hour: "2-digit", minute: "2-digit", hourCycle: "h23"
        });
        let invalidAppointmentField;

        // Định dạng theo giờ Việt Nam dù thiết bị ở múi giờ khác.
        function currentBookingTime() {
            const parts = Object.fromEntries(vietnamClock.formatToParts().map(({type, value}) => [type, value]));
            return {
                date: parts.year + "-" + parts.month + "-" + parts.day,
                time: parts.hour + ":" + parts.minute
            };
        }

        function isScheduled() {
            return timePanel.querySelector('input[name="bookingType"]:checked').value === "SCHEDULED_BOOKING";
        }

        function updateTimeChoice() {
            const scheduled = isScheduled();
            scheduledFields.hidden = !scheduled;
            dateInput.disabled = !scheduled;
            timeInput.disabled = !scheduled;
            dateInput.min = currentBookingTime().date;
        }

        function showAppointmentError(field, message) {
            invalidAppointmentField = field;
            errorMessage.textContent = message;
            errorDialog.showModal();
        }

        errorDialog.addEventListener("close", () => invalidAppointmentField?.focus());
        timePanel.querySelectorAll('input[name="bookingType"]').forEach((radio) => {
            radio.addEventListener("change", updateTimeChoice);
        });
        updateTimeChoice();
        document.querySelector("#back-to-time").addEventListener("click", () => showBookingStep("time"));

        // Lấy số lượng hiện tại và địa chỉ đã được khách xác nhận.
        function showReview(appointment, scheduled) {
            const serviceRows = document.createDocumentFragment();
            for (const row of rows) {
                if (row.hidden) {
                    continue;
                }
                const reviewRow = rowTemplate.content.cloneNode(true);
                reviewRow.querySelector("[data-review-service]").textContent = row.querySelector("strong").textContent;
                reviewRow.querySelector("[data-review-price]").textContent = row.querySelector(".order-form__price > :last-child").textContent.trim();
                reviewRow.querySelector("[data-review-quantity]").textContent = row.querySelector("input").value;
                serviceRows.append(reviewRow);
            }
            reviewRows.replaceChildren(serviceRows);
            document.querySelector("#review-address").textContent = document.querySelector("#booking-chosen-address").value;
            document.querySelector("#review-date").textContent = appointment.date.split("-").reverse().join("/");
            document.querySelector("#review-time").textContent = scheduled ? appointment.time : "Đặt ngay · " + appointment.time + " (dự kiến)";
            document.querySelector("#review-total").value = laborTotal.value;
            showBookingStep("review");
        }

        document.querySelector("#review-booking").addEventListener("click", () => {
            const now = currentBookingTime();
            const scheduled = isScheduled();
            if (!scheduled) {
                showReview(now, false);
                return;
            }

            const date = dateInput.value;
            const time = timeInput.value;
            dateInput.min = now.date;
            if (!date || dateInput.validity.badInput || dateInput.validity.rangeOverflow) {
                showAppointmentError(dateInput, "Chọn ngày hẹn hợp lệ.");
                return;
            }
            if (!time || !timeInput.validity.valid) {
                showAppointmentError(timeInput, "Chọn giờ hẹn từ 08:00 đến 18:00.");
                return;
            }
            if (date + "T" + time <= now.date + "T" + now.time) {
                showAppointmentError(date < now.date ? dateInput : timeInput, "Ngày và giờ hẹn phải sau thời điểm hiện tại.");
                return;
            }
            showReview({date, time}, true);
        });
    }

    function setupOrderSubmission() {
        const form = document.querySelector("#place-order-form");
        const submitButton = document.querySelector("#place-order");
        const backButton = document.querySelector("#back-to-time");
        const chosenAddress = document.querySelector("#booking-chosen-address");
        const errorDialog = document.querySelector("#booking-submit-error");
        const errorMessage = document.querySelector("#booking-submit-message");

        submitButton.disabled = false;
        form.addEventListener("submit", async (event) => {
            event.preventDefault();
            if (submitButton.disabled) {
                return;
            }

            const body = new URLSearchParams(new FormData(form));
            const type = document.querySelector('input[name="bookingType"]:checked').value;
            body.set("bookingType", type);
            if (type === "SCHEDULED_BOOKING") {
                body.set("appointmentDate", document.querySelector("#appointment-date").value);
                body.set("appointmentTime", document.querySelector("#appointment-time").value);
            }
            body.set("address", chosenAddress.value);
            body.set("locationSource", chosenAddress.dataset.source);
            body.set("latitude", chosenAddress.dataset.latitude);
            body.set("longitude", chosenAddress.dataset.longitude);
            for (const row of rows) {
                if (!row.hidden) {
                    body.append("serviceId", row.dataset.serviceId);
                    body.append("quantity", String(row.querySelector("input").valueAsNumber));
                    body.append("reviewedPrice", row.dataset.price);
                }
            }

            // Giữ form tại chỗ để khách có thể sửa hoặc gửi lại khi có lỗi.
            submitButton.disabled = true;
            backButton.disabled = true;
            submitButton.textContent = "Đang đặt đơn…";
            let navigating = false;
            try {
                const response = await fetch(form.action, {method: "POST", body});
                const destination = response.headers.get("Location");
                if (response.status === 201 && destination) {
                    window.location.assign(destination);
                    navigating = true;
                    return;
                }
                if (response.headers.get("Content-Type")?.startsWith("text/plain")) {
                    errorMessage.textContent = await response.text();
                } else {
                    errorMessage.textContent = "Chưa thể đặt đơn. Vui lòng thử lại.";
                }
            } catch {
                errorMessage.textContent = "Không kết nối được máy chủ. Vui lòng thử lại.";
            } finally {
                if (!navigating) {
                    submitButton.disabled = false;
                    backButton.disabled = false;
                    submitButton.textContent = "Đặt đơn";
                }
            }
            errorDialog.showModal();
        });
    }

    setupLocationStep();
    setupTimeStep();
    setupOrderSubmission();
    updateLaborTotal();
}
