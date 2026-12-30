var $ = function(id) {
    return document.getElementById(id);
};

// mở, đóng menu trên điện thoại: body có class menu_open là menu đang mở
var toggleMenu = function() {
    var body = document.getElementsByTagName("body")[0];
    if (body.hasAttribute("class")) {
        body.removeAttribute("class");
    } else {
        body.setAttribute("class", "menu_open");
    }
};

// Mỗi lần bấm mũi tên thì cuộn qua một nhóm dịch vụ.
var setupGroups = function() {
    var groups = $("groups");
    var previous = $("previous_group");
    var next = $("next_group");

    var updateButtons = function() {
        var end = groups.scrollWidth - groups.clientWidth;
        previous.hidden = end <= 1;
        next.hidden = end <= 1;
        previous.disabled = groups.scrollLeft <= 1;
        next.disabled = groups.scrollLeft >= end - 1;
    };

    var moveGroup = function(direction) {
        var distance = groups.children[1].offsetLeft - groups.children[0].offsetLeft;
        groups.scrollBy({ left: direction * distance, behavior: "smooth" });
    };

    previous.onclick = function() { moveGroup(-1); };
    next.onclick = function() { moveGroup(1); };
    groups.onscroll = updateButtons;
    window.addEventListener("resize", updateButtons);
    updateButtons();
};

window.onload = function() {
    if ($("groups") && $("groups").children.length > 1) {
        setupGroups();
    }

    const menuButton = $("menu_button");
    const menu = $("menu");
    if (!menuButton || !menu) {
        return;
    }
    menuButton.onclick = toggleMenu;

    // bấm một mục trong menu thì đóng menu lại
    var menuLinks = menu.getElementsByTagName("a");
    for (var i = 0; i < menuLinks.length; i++) {
        menuLinks[i].onclick = function() {
            var body = document.getElementsByTagName("body")[0];
            if (body.hasAttribute("class")) {
                toggleMenu();
            }
        };
    }
};
