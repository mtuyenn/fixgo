var $ = function(id) {
    return document.getElementById(id);
};

// bấm con mắt: hiện hoặc ẩn mật khẩu
var showPassword = function() {
    if ($("password").getAttribute("type") == "password") {
        $("password").setAttribute("type", "text");
    } else {
        $("password").setAttribute("type", "password");
    }
};

window.onload = function() {
    $("show_password").onclick = showPassword;
    $("email").focus();
};
