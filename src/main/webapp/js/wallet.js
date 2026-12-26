// cập nhật số tiền dự kiến và nút chọn mệnh giá rút nhanh trên trang ví (wallet.jsp)
document.addEventListener("DOMContentLoaded", function () {
    const form = document.querySelector("[data-wallet-form]");
    if (!form) return;

    const rawBalance = form.dataset.balance || "0";
    const balance = Number(rawBalance) || 0;
    const input = form.querySelector("input[name='amount']");
    const chips = form.querySelectorAll("[data-amount]");
    const allBtn = form.querySelector("[data-withdraw-all]");
    const summaryAmt = document.getElementById("summaryAmount");
    const summaryAfter = document.getElementById("summaryAfter");

    function formatVnd(amount) {
        return Math.max(0, Math.round(amount)).toLocaleString("vi-VN") + " đ";
    }

    function updateSummary() {
        const val = Number(input.value) > 0 ? Number(input.value) : 0;
        if (summaryAmt) {
            summaryAmt.textContent = val > 0 ? "-" + formatVnd(val) : "0 đ";
        }
        if (summaryAfter) {
            const overBalance = val > balance;
            summaryAfter.textContent = overBalance ? "Không đủ số dư" : formatVnd(balance - val);
            summaryAfter.className = overBalance ? "text_red" : "price";
        }
        chips.forEach(function (chip) {
            chip.classList.toggle("active", val > 0 && Number(chip.dataset.amount) === val);
        });
    }

    chips.forEach(function (chip) {
        chip.addEventListener("click", function () {
            input.value = chip.dataset.amount;
            updateSummary();
        });
    });

    if (allBtn) {
        allBtn.addEventListener("click", function (e) {
            e.preventDefault();
            input.value = balance > 0 ? rawBalance : "";
            updateSummary();
        });
    }

    input.addEventListener("input", updateSummary);
    updateSummary();
});
