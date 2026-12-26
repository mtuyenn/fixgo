// bấm con mắt: hiện hoặc ẩn mật khẩu
function showPassword() {
    const passwordField = document.getElementById("password");
    if (passwordField.getAttribute("type") === "password") {
        passwordField.setAttribute("type", "text");
    } else {
        passwordField.setAttribute("type", "password");
    }
}

window.onload = function() {
    document.getElementById("show_password").onclick = showPassword;
    document.getElementById("email").focus();
};
