(function () {
    "use strict";
    var toggle = document.querySelector("[data-sidebar-toggle]");
    var sidebar = document.querySelector("[data-sidebar]");
    if (toggle && sidebar) {
        toggle.addEventListener("click", function () { sidebar.classList.toggle("is-open"); });
        document.addEventListener("click", function (event) {
            if (window.innerWidth <= 900 && sidebar.classList.contains("is-open") &&
                !sidebar.contains(event.target) && !toggle.contains(event.target)) {
                sidebar.classList.remove("is-open");
            }
        });
    }
    document.querySelectorAll("form[data-confirm]").forEach(function (form) {
        form.addEventListener("submit", function (event) {
            if (!window.confirm(form.getAttribute("data-confirm") || "مطمئنی؟")) event.preventDefault();
        });
    });
    document.querySelectorAll("[data-copy]").forEach(function (button) {
        button.addEventListener("click", function () {
            var value = button.getAttribute("data-copy");
            if (navigator.clipboard && value) {
                navigator.clipboard.writeText(value).then(function () {
                    var old = button.textContent;
                    button.textContent = "کپی شد";
                    setTimeout(function () { button.textContent = old; }, 1400);
                });
            }
        });
    });
})();
