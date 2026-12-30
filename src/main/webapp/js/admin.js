document.addEventListener("DOMContentLoaded", function () {
    document.querySelectorAll("[data-open-dialog]").forEach(function (button) {
        button.addEventListener("click", function () {
            var dialog = document.getElementById(button.dataset.openDialog);
            if (dialog) dialog.showModal();
        });
    });

    document.querySelectorAll("[data-close-dialog]").forEach(function (button) {
        button.addEventListener("click", function () {
            var dialog = button.closest("dialog");
            if (dialog) dialog.close();
        });
    });

    var tabs = document.querySelectorAll("[data-admin-tab]");
    var panels = document.querySelectorAll("[data-admin-panel]");
    function selectTab(name) {
        tabs.forEach(function (tab) {
            var selected = tab.dataset.adminTab === name;
            tab.setAttribute("aria-selected", String(selected));
            tab.tabIndex = selected ? 0 : -1;
        });
        panels.forEach(function (panel) {
            panel.hidden = panel.dataset.adminPanel !== name;
        });
    }
    if (tabs.length) {
        tabs.forEach(function (tab) {
            tab.addEventListener("click", function () { selectTab(tab.dataset.adminTab); });
        });
        var params = new URLSearchParams(window.location.search);
        selectTab(params.has("email") || params.has("role") ? "accounts" : "profiles");
    }

    var search = document.getElementById("query");
    if (search) {
        search.addEventListener("input", function () {
            var keyword = search.value.trim().toLocaleLowerCase("vi");
            var visible = 0;
            document.querySelectorAll("[data-service-name]").forEach(function (row) {
                var matches = row.dataset.serviceName.toLocaleLowerCase("vi").includes(keyword);
                row.hidden = !matches;
                if (matches) visible++;
            });
            var count = document.getElementById("count");
            if (count) count.textContent = "Tổng cộng " + visible + " dịch vụ";
            var empty = document.getElementById("no-service-results");
            if (empty) empty.hidden = visible !== 0;
        });
    }
});
