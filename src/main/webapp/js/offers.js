const form = document.getElementById("offers-availability");
const ready = form.dataset.ready === "true";
const gpsMessage = document.getElementById("offers-gps-message");
const loadError = document.getElementById("offers-load-error");
const empty = document.getElementById("offers-empty");
const count = document.getElementById("offers-count");
const offerCards = document.getElementById("offer-cards");
const gpsOptions = {enableHighAccuracy: true, timeout: 15000};
const navigation = performance.getEntriesByType("navigation")[0];
let receivedAt = performance.now();
if (navigation && navigation.responseStart > 0) {
    receivedAt = navigation.responseStart;
}
let orders = readOrders(receivedAt);
let selectedOfferId = new URLSearchParams(window.location.search).get("offer");
let offersNeedRefresh = false;
let loadingOffers = false;
let leaving = false;
let socket;
let reconnectTimer;
let gpsWatchId;
let pendingGpsMessage;
let nextGpsSendTime = 0;

function readOrders(receivedAt) {
    const summaries = offerCards.querySelectorAll(".offer-summary");
    const cards = offerCards.querySelectorAll(".offer-card");
    const orders = [];

    // JSP vẽ danh sách tóm tắt và danh sách chi tiết theo cùng thứ tự.
    for (let index = 0; index < cards.length; index++) {
        const card = cards[index];
        const remainingMillis = Number(card.dataset.remainingMs);
        orders.push({
            id: card.dataset.id,
            card: card,
            summary: summaries[index],
            timer: card.querySelector(".offer-countdown"),
            deadline: receivedAt + remainingMillis
        });
    }
    return orders;
}

function drawTimers() {
    const now = performance.now();
    let activeOrderCount = 0;
    let firstActiveOfferId = null;
    let selectedOfferIsActive = false;

    for (const order of orders) {
        if (order.deadline <= now) {
            continue;
        }
        activeOrderCount++;
        if (firstActiveOfferId === null) {
            firstActiveOfferId = order.id;
        }
        if (order.id === selectedOfferId) {
            selectedOfferIsActive = true;
        }
    }
    if (!selectedOfferIsActive) {
        selectedOfferId = firstActiveOfferId;
    }

    for (const order of orders) {
        const seconds = Math.ceil((order.deadline - now) / 1000);
        const chosen = order.id === selectedOfferId;
        order.card.hidden = seconds <= 0;
        order.summary.hidden = order.card.hidden;
        if (seconds > 0) {
            order.timer.textContent = "Còn " + seconds + " giây";
        }
        order.card.classList.toggle("selected", chosen);
        order.summary.classList.toggle("selected", chosen);
        order.summary.setAttribute("aria-pressed", chosen);
    }
    empty.hidden = activeOrderCount > 0;
    count.hidden = activeOrderCount === 0;
    count.textContent = activeOrderCount + " đơn";
}

async function loadOffers() {
    loadingOffers = true;
    offersNeedRefresh = false;
    try {
        const url = new URL(form.getAttribute("action"), window.location.href);
        url.searchParams.set("view", "cards");
        const response = await fetch(url, {cache: "no-store"});
        const receivedAt = performance.now();
        if (leaving) {
            return;
        }
        if (response.redirected) {
            window.location.assign(response.url);
            return;
        }
        if (response.status === 403) {
            window.location.reload();
            return;
        }
        const serverReady = response.headers.get("X-FixGo-Ready");
        if (!response.ok || serverReady === null) {
            throw new Error("Chưa tải được đơn");
        }
        if (serverReady !== form.dataset.ready) {
            window.location.reload();
            return;
        }
        const cardsHtml = await response.text();
        if (leaving) {
            return;
        }

        // Servlet dùng cùng JSP để vẽ thẻ lúc mở trang và lúc cập nhật.
        offerCards.innerHTML = cardsHtml;
        orders = readOrders(receivedAt);
        drawTimers();
        loadError.hidden = true;
    } catch {
        loadError.hidden = false;
        setTimeout(function () {
            offersNeedRefresh = true;
        }, 3000);
    } finally {
        loadingOffers = false;
    }
}

function stopGps() {
    if (gpsWatchId !== undefined) {
        navigator.geolocation.clearWatch(gpsWatchId);
        gpsWatchId = undefined;
    }
    pendingGpsMessage = undefined;
}

function connect() {
    const url = new URL(form.dataset.socket, window.location.href);
    if (url.protocol === "https:") {
        url.protocol = "wss:";
    } else {
        url.protocol = "ws:";
    }
    socket = new WebSocket(url);
    socket.onmessage = function (event) {
        if (event.data === "offers") {
            offersNeedRefresh = true;
        }
    };
    socket.onclose = function (event) {
        if (leaving) {
            return;
        }
        offersNeedRefresh = true;
        // Đóng bình thường hoặc server từ chối phiên thì dừng theo dõi GPS.
        if (event.code === 1000 || event.code === 1008) {
            stopGps();
        } else {
            reconnectTimer = setTimeout(connect, 3000);
        }
    };
}

function updateOfferPage() {
    if (leaving) {
        return;
    }
    drawTimers();
    if (offersNeedRefresh && !loadingOffers) {
        loadOffers();
    }
    sendGpsIfDue();
}

function sendGpsIfDue() {
    if (pendingGpsMessage === undefined || socket === undefined) {
        return;
    }
    if (socket.readyState !== WebSocket.OPEN) {
        return;
    }
    const now = performance.now();
    if (now < nextGpsSendTime) {
        return;
    }
    socket.send(pendingGpsMessage);
    pendingGpsMessage = undefined;
    nextGpsSendTime = now + 5000;
}

form.addEventListener("submit", function (event) {
    const latitudeField = form.elements.latitude;
    const longitudeField = form.elements.longitude;
    if (ready || latitudeField.value) {
        return;
    }
    event.preventDefault();
    const buttons = document.querySelectorAll('button[form="offers-availability"]');
    function denied() {
        gpsMessage.textContent = "Bạn cần bật GPS và cho phép truy cập vị trí để tìm đơn hàng.";
        gpsMessage.hidden = false;
        for (const button of buttons) {
            button.disabled = false;
        }
    }
    if (!navigator.geolocation) {
        denied();
        return;
    }
    for (const button of buttons) {
        button.disabled = true;
    }
    gpsMessage.hidden = true;
    navigator.geolocation.getCurrentPosition(function (result) {
        latitudeField.value = result.coords.latitude;
        longitudeField.value = result.coords.longitude;
        form.requestSubmit();
    }, denied, gpsOptions);
});

offerCards.addEventListener("click", function (event) {
    const summary = event.target.closest(".offer-summary");
    if (summary === null) {
        return;
    }

    selectedOfferId = summary.value;
    const url = new URL(window.location.href);
    url.searchParams.set("offer", selectedOfferId);
    history.replaceState(null, "", url);
    drawTimers();
});
document.body.classList.add("offers-interactive");
drawTimers();

if (ready) {
    connect();
    if (navigator.geolocation) {
        gpsWatchId = navigator.geolocation.watchPosition(function (result) {
            const coords = result.coords;
            pendingGpsMessage = "gps," + coords.latitude + "," + coords.longitude;
            gpsMessage.hidden = true;
        }, function () {
            gpsMessage.textContent = "Chưa lấy được GPS mới. Hệ thống đang dùng vị trí đã lưu.";
            gpsMessage.hidden = false;
        }, gpsOptions);
    }
    setInterval(updateOfferPage, 1000);
    document.addEventListener("visibilitychange", function () {
        if (!document.hidden) {
            offersNeedRefresh = true;
        }
    });
}
window.addEventListener("pagehide", function () {
    leaving = true;
    clearTimeout(reconnectTimer);
    stopGps();
    if (socket !== undefined) {
        socket.close();
    }
});
window.addEventListener("pageshow", function (event) {
    if (event.persisted) {
        window.location.reload();
    }
});
