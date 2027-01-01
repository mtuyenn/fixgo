// Mỗi lần bấm mũi tên thì cuộn qua một nhóm dịch vụ.
function setupGroups(groups) {
    const previous = document.getElementById("previous_group");
    const next = document.getElementById("next_group");

    function updateButtons() {
        const end = groups.scrollWidth - groups.clientWidth;
        previous.hidden = end <= 1;
        next.hidden = end <= 1;
        previous.disabled = groups.scrollLeft <= 1;
        next.disabled = groups.scrollLeft >= end - 1;
    }

    function moveGroup(direction) {
        const distance = groups.children[1].offsetLeft - groups.children[0].offsetLeft;
        groups.scrollBy({ left: direction * distance, behavior: "smooth" });
    }

    previous.onclick = function() { moveGroup(-1); };
    next.onclick = function() { moveGroup(1); };
    groups.onscroll = updateButtons;
    window.addEventListener("resize", updateButtons);
    updateButtons();
}

document.addEventListener("DOMContentLoaded", function () {
    const menuButton = document.getElementById("menu_button");
    const menu = document.getElementById("menu");
    if (menuButton && menu) {
        function setMenuOpen(open) {
            document.body.classList.toggle("menu_open", open);
            menuButton.setAttribute("aria-expanded", open);
            menuButton.setAttribute("aria-label", open ? "Đóng menu" : "Mở menu");
        }

        menuButton.addEventListener("click", function () {
            setMenuOpen(!document.body.classList.contains("menu_open"));
        });

        menu.addEventListener("click", function (event) {
            if (event.target.closest("a")) {
                setMenuOpen(false);
            }
        });
    }

    const groups = document.getElementById("groups");
    if (groups && groups.children.length > 1) {
        setupGroups(groups);
    }
});
