// bấm con mắt: hiện hoặc ẩn mật khẩu
const passwordField = document.getElementById("password");
const passwordButton = document.getElementById("show_password");
passwordButton.addEventListener("click", function () {
    const show = passwordField.type === "password";
    passwordField.type = show ? "text" : "password";
    passwordButton.setAttribute("aria-label", show ? "Ẩn mật khẩu" : "Hiện mật khẩu");
});
