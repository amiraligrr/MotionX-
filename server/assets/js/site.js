(function () {
    "use strict";

    var root = document.documentElement;
    var params = new URLSearchParams(window.location.search);
    var themeParam = params.get("theme");
    if (themeParam === "light" || themeParam === "dark") {
        root.setAttribute("data-theme", themeParam);
        try { localStorage.setItem("mx-theme", themeParam); } catch (e) {}
    }
    var themeToggle = document.querySelector("[data-theme-toggle]");
    var navToggle = document.querySelector("[data-nav-toggle]");
    var nav = document.querySelector("[data-nav]");
    var header = document.querySelector("[data-header]");
    var announcement = document.querySelector("[data-announcement]");

    function setTheme(theme) {
        root.setAttribute("data-theme", theme);
        try { localStorage.setItem("mx-theme", theme); } catch (e) {}
        var meta = document.querySelector('meta[name="theme-color"]');
        if (meta) meta.setAttribute("content", theme === "light" ? "#f6f5fb" : "#06070b");
    }

    if (themeToggle) {
        themeToggle.addEventListener("click", function () {
            setTheme(root.getAttribute("data-theme") === "dark" ? "light" : "dark");
        });
    }

    if (navToggle && nav) {
        navToggle.addEventListener("click", function () {
            nav.classList.toggle("is-open");
        });
        nav.querySelectorAll("a").forEach(function (link) {
            link.addEventListener("click", function () { nav.classList.remove("is-open"); });
        });
    }

    function onScroll() {
        if (!header) return;
        header.classList.toggle("is-scrolled", window.scrollY > 12);
    }
    window.addEventListener("scroll", onScroll, { passive: true });
    onScroll();

    var revealItems = document.querySelectorAll(".reveal");
    root.classList.add("js-reveal");
    if ("IntersectionObserver" in window && !window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
        var observer = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add("in");
                    observer.unobserve(entry.target);
                }
            });
        }, { threshold: 0.12, rootMargin: "0px 0px -40px 0px" });
        revealItems.forEach(function (item) { observer.observe(item); });
        window.setTimeout(function () {
            revealItems.forEach(function (item) { item.classList.add("in"); });
        }, 1400);
    } else {
        revealItems.forEach(function (item) { item.classList.add("in"); });
    }

    if (announcement) {
        var close = announcement.querySelector("[data-announcement-close]");
        try {
            if (sessionStorage.getItem("mx-announcement") === "closed") announcement.style.display = "none";
        } catch (e) {}
        if (close) {
            close.addEventListener("click", function () {
                announcement.style.display = "none";
                try { sessionStorage.setItem("mx-announcement", "closed"); } catch (e) {}
            });
        }
    }

    document.querySelectorAll(".faq-item").forEach(function (item) {
        item.addEventListener("toggle", function () {
            if (item.open) {
                document.querySelectorAll(".faq-item[open]").forEach(function (other) {
                    if (other !== item) other.removeAttribute("open");
                });
            }
        });
    });
})();
