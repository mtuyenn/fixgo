const form = document.getElementById("offers-availability");
const ready = form.dataset.ready === "true";
const list = document.getElementById("offer-cards");
const empty = document.getElementById("offers-empty");
const count = document.getElementById("offers-count");
const loadError = document.getElementById("offers-load-error");
let selected = new URLSearchParams(location.search).get("offer");
let cards, summaries;
let socket, reconnectTimer;
let refresh = false;
let loading = false;

// Khi bật sẵn sàng, lấy GPS đúng một lần rồi gửi form. Tạm nghỉ thì gửi trực tiếp.
if (!ready) {
    form.onsubmit = event => {
        event.preventDefault();
        const message = document.getElementById("offers-gps-message");
        const buttons = document.querySelectorAll('button[form="offers-availability"]');
        function denied() {
            message.textContent = "Bạn cần bật GPS và cho phép truy cập vị trí để tìm đơn hàng.";
            message.hidden = false;
            for (const button of buttons) button.disabled = false;
        }
        if (!navigator.geolocation) return denied();
        message.hidden = true;
        for (const button of buttons) button.disabled = true;
        navigator.geolocation.getCurrentPosition(position => {
            form.elements.latitude.value = position.coords.latitude;
            form.elements.longitude.value = position.coords.longitude;
            form.submit();
        }, denied, {enableHighAccuracy: true, timeout: 15000});
    };
}

// JSP vẽ nút tóm tắt và thẻ chi tiết theo cùng thứ tự.
function readCards(receivedAt) {
    cards = Array.from(list.querySelectorAll(".offer-card"));
    summaries = list.querySelectorAll(".offer-summary");
    for (const card of cards) {
        card.deadline = receivedAt + Number(card.dataset.remainingMs);
    }
    drawTimers();
}

function drawTimers() {
    const now = performance.now();
    const active = cards.filter(card => card.deadline > now);
    if (!active.some(card => card.dataset.id === selected)) {
        selected = active[0]?.dataset.id;
    }
    cards.forEach((card, index) => {
        const seconds = Math.ceil((card.deadline - now) / 1000);
        const chosen = card.dataset.id === selected;
        const button = summaries[index];
        button.hidden = card.hidden = seconds <= 0;
        if (seconds > 0) card.querySelector(".offer-countdown").textContent = "Còn " + seconds + " giây";
        card.classList.toggle("selected", chosen);
        button.classList.toggle("selected", chosen);
        button.setAttribute("aria-pressed", chosen);
    });
    empty.hidden = active.length > 0;
    count.hidden = active.length === 0;
    count.textContent = active.length + " đơn";
}

list.onclick = event => {
    const button = event.target.closest(".offer-summary");
    if (!button) return;
    selected = button.value;
    const url = new URL(location.href);
    url.searchParams.set("offer", selected);
    history.replaceState(null, "", url);
    drawTimers();
};

// Chỉ nạp lại phần thẻ khi có thông báo, không hỏi máy chủ mỗi giây.
async function loadOffers() {
    loading = true;
    refresh = false;
    try {
        const response = await fetch(form.getAttribute("action") + "?view=cards", {cache: "no-store"});
        const receivedAt = performance.now();
        if (!socket) return;
        if (response.redirected) return location.assign(response.url);
        if (response.status === 403) return location.reload();
        const serverReady = response.headers.get("X-FixGo-Ready");
        if (!response.ok || serverReady === null) throw new Error();
        if (serverReady !== form.dataset.ready) return location.reload();
        list.innerHTML = await response.text();
        readCards(receivedAt);
        loadError.hidden = true;
    } catch {
        loadError.hidden = false;
        setTimeout(() => refresh = true, 3000);
    } finally {
        loading = false;
    }
}

function connect() {
    const url = new URL(form.dataset.socket, location.href);
    url.protocol = location.protocol === "https:" ? "wss:" : "ws:";
    socket = new WebSocket(url);
    socket.onmessage = event => {
        if (event.data === "offers") refresh = true;
    };
    socket.onclose = event => {
        if (!socket) return;
        refresh = true;
        if (event.code !== 1000 && event.code !== 1008) reconnectTimer = setTimeout(connect, 3000);
    };
}

document.body.classList.add("offers-interactive");
readCards(performance.getEntriesByType("navigation")[0]?.responseStart || performance.now());
if (ready) {
    connect();
    const timer = setInterval(() => {
        drawTimers();
        if (refresh && !loading) loadOffers();
    }, 1000);
    document.onvisibilitychange = () => {
        if (!document.hidden) refresh = true;
    };
    window.addEventListener("pagehide", () => {
        clearInterval(timer);
        clearTimeout(reconnectTimer);
        socket?.close();
        socket = null;
    });
}
window.addEventListener("pageshow", event => {
    if (event.persisted) location.reload();
});
