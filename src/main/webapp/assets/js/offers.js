const form = document.getElementById("offers-availability");
const ready = form.dataset.ready === "true";
const list = document.getElementById("offer-cards");
const empty = document.getElementById("offers-empty");
const count = document.getElementById("offers-count");
let selectedId = null;
let countdownTimer = null;

// Khi bật sẵn sàng, lấy GPS một lần rồi gửi form. Tạm nghỉ thì gửi trực tiếp.
if (!ready) {
    form.addEventListener("submit", function (event) {
        event.preventDefault();
        const message = document.getElementById("offers-gps-message");
        const buttons = document.querySelectorAll('button[form="offers-availability"]'); // lấy 3 nút bật sẵn sàng trên trang để mở khóa cùng lúc

        function showError() {
            message.textContent = "Bạn cần bật GPS và cho phép truy cập vị trí để tìm đơn hàng.";
            message.hidden = false;
            for (let i = 0; i < buttons.length; i++) {
                buttons[i].disabled = false;
            }
        }

        if (!navigator.geolocation) { // kiểm tra trình duyệt có hỗ trợ API định vị không
            showError();
            return;
        }

        message.hidden = true;
        for (let i = 0; i < buttons.length; i++) {
            buttons[i].disabled = true; // khóa tạm nút lại trong lúc chờ chấp nhận định vị
        }

        navigator.geolocation.getCurrentPosition(function (position) {
            form.elements.latitude.value = position.coords.latitude;
            form.elements.longitude.value = position.coords.longitude;
            form.submit();
        }, showError, { enableHighAccuracy: true, timeout: 15000 });
    });
}

// Cập nhật đồng hồ đếm ngược, ẩn thẻ hết giờ và tô sáng đơn đang chọn.
function renderCards() {
    const cards = list.querySelectorAll(".offer-card");
    const summaries = list.querySelectorAll(".offer-summary");
    let activeCount = 0;
    let firstActiveId = null;
    let selectedStillActive = false;

    for (let i = 0; i < cards.length; i++) {
        const seconds = Number(cards[i].dataset.remainingSeconds);
        if (seconds > 0) {
            activeCount++;
            if (firstActiveId === null) {
                firstActiveId = cards[i].dataset.id;
            }
            if (cards[i].dataset.id === selectedId) {
                selectedStillActive = true;
            }
        }
    }

    if (!selectedStillActive) {
        selectedId = firstActiveId;
    }

    for (let i = 0; i < cards.length; i++) {
        const card = cards[i];
        const button = summaries[i];
        const seconds = Number(card.dataset.remainingSeconds);
        const expired = seconds <= 0;
        const chosen = !expired && card.dataset.id === selectedId;

        card.hidden = expired;
        if (button) {
            button.hidden = expired;
            if (chosen) {
                button.classList.add("selected");
            } else {
                button.classList.remove("selected");
            }
        }
        if (chosen) {
            card.classList.add("selected");
        } else {
            card.classList.remove("selected");
        }
        if (!expired) {
            card.querySelector(".offer-countdown").textContent = "Còn " + seconds + " giây";
        }
    }

    empty.hidden = activeCount > 0;
    count.hidden = activeCount === 0;
    count.textContent = activeCount + " đơn";
    if (activeCount === 0 && countdownTimer !== null) {
        clearInterval(countdownTimer);
        countdownTimer = null;
    }
}

function tickCountdown() {
    const cards = list.querySelectorAll(".offer-card");
    for (let i = 0; i < cards.length; i++) {
        const seconds = Number(cards[i].dataset.remainingSeconds);
        if (seconds > 0) {
            cards[i].dataset.remainingSeconds = seconds - 1;
        }
    }
    renderCards();
}

list.addEventListener("click", function (event) {
    const button = event.target.closest(".offer-summary");
    if (!button) {
        return;
    }
    selectedId = button.value;
    renderCards();
});

// Nghe WebSocket từ server; khi danh sách đơn mời đổi thì tải lại trang.
function connectSocket() {
    const protocol = location.protocol === "https:" ? "wss://" : "ws://";
    const ws = new WebSocket(protocol + location.host + form.dataset.socket);
    ws.onmessage = function (event) {
        if (event.data === "offers") {
            window.location.reload();
        }
    };
    ws.onclose = function (event) {
        if (event.code !== 1000 && event.code !== 1008) {
            setTimeout(connectSocket, 3000);
        }
    };
}

renderCards();
if (ready) {
    if (list.querySelector(".offer-card")) {
        countdownTimer = setInterval(tickCountdown, 1000);
    }
    connectSocket();
}
