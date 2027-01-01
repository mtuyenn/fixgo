// bấm con mắt: hiện hoặc ẩn mật khẩu
const passwordField = document.getElementById("password");
const passwordButton = document.getElementById("show_password");
passwordButton.addEventListener("click", function () {
    if (passwordField.type === "password") {
        passwordField.type = "text";
    } else {
        passwordField.type = "password";
    }
});
