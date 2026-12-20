var $ = function(id) {
    return document.getElementById(id);
};

// đồng hồ đếm ngược 5 phút ở bước nhập mã xác minh
window.onload = function() {
    var timer = $("timer");
    if (!timer) {
        return;
    }

    var seconds = parseInt(timer.getAttribute("data-seconds"), 10);

    var updateDisplay = function() {
        if (seconds <= 0) {
            timer.textContent = "Hết hạn";
            return;
        }
        var min = Math.floor(seconds / 60);
        var sec = seconds % 60;
        timer.textContent = (min < 10 ? "0" + min : min) + ":" + (sec < 10 ? "0" + sec : sec);
    };

    updateDisplay();
    var interval = setInterval(function() {
        seconds--;
        updateDisplay();
        if (seconds <= 0) {
            clearInterval(interval);
        }
    }, 1000);
};
