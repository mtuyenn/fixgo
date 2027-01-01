// thêm/xóa dòng vật tư và tạm tính tổng báo giá trên form của thợ (quotation_form.jsp)
document.addEventListener("DOMContentLoaded", function () {
    const form = document.getElementById("quotationForm");
    if (!form) return;

    const laborCost = Number(form.dataset.labor || 0);
    const tbody = document.getElementById("materialRows");
    const addBtn = document.getElementById("addMaterialBtn");
    const noMatChk = document.getElementById("noMaterialChk");
    const matTotalEl = document.getElementById("materialTotal");
    const grandTotalEl = document.getElementById("grandTotal");

    function formatVnd(amount) {
        return Math.max(0, Math.round(amount)).toLocaleString("vi-VN") + " đ";
    }

    function recalc() {
        let materialSum = 0;
        const disabled = noMatChk && noMatChk.checked;
        tbody.querySelectorAll("tr").forEach(function (tr) {
            const qtyEl = tr.querySelector("input[name='quantity']");
            const priceEl = tr.querySelector("input[name='unitPrice']");
            const subEl = tr.querySelector(".row-subtotal");
            const quantity = disabled ? 0 : (Number(qtyEl.value) || 0);
            const unitPrice = disabled ? 0 : (Number(priceEl.value) || 0);
            const subtotal = quantity > 0 && unitPrice > 0 ? quantity * unitPrice : 0;
            materialSum += subtotal;
            if (subEl) subEl.textContent = formatVnd(subtotal);
        });
        if (matTotalEl) matTotalEl.textContent = formatVnd(materialSum);
        if (grandTotalEl) grandTotalEl.textContent = formatVnd(laborCost + materialSum);
    }

    function bindRow(tr) {
        tr.querySelectorAll("input").forEach(function (el) {
            el.addEventListener("input", recalc);
        });
        const del = tr.querySelector(".del_btn");
        if (del) {
            del.addEventListener("click", function () {
                tr.remove();
                recalc();
            });
        }
    }

    if (addBtn) {
        addBtn.addEventListener("click", function () {
            const tr = document.createElement("tr");
            tr.innerHTML =
                '<td><input class="field_input" type="text" name="materialName" maxlength="255" placeholder="Tên vật tư"></td>' +
                '<td class="col_mid"><input class="field_input unit_input" type="text" name="unit" maxlength="255" value="cái"></td>' +
                '<td class="col_mid"><input class="field_input qty_input" type="number" name="quantity" value="1" min="1"></td>' +
                '<td class="col_num"><input class="field_input price_input" type="number" name="unitPrice" value="0" min="0" step="any"></td>' +
                '<td class="col_num"><span class="row-subtotal">0 đ</span><button type="button" class="del_btn">×</button></td>';
            tbody.appendChild(tr);
            bindRow(tr);
            recalc();
        });
    }

    function toggleNoMaterial() {
        const disabled = Boolean(noMatChk && noMatChk.checked);
        tbody.style.opacity = disabled ? "0.4" : "1";
        tbody.querySelectorAll("input, button").forEach(function (el) {
            el.disabled = disabled;
        });
        if (addBtn) {
            addBtn.disabled = disabled;
        }
        recalc();
    }

    if (noMatChk) {
        noMatChk.addEventListener("change", toggleNoMaterial);
    }

    tbody.querySelectorAll("tr").forEach(bindRow);
    toggleNoMaterial();
});
