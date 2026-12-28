(function () {
  "use strict";

  const root = document.documentElement;
  const toggleBtn = document.getElementById("themeToggle");
  const themeIcon = document.getElementById("themeIcon");

  function applyTheme(mode) {
    root.setAttribute("data-theme", mode);
    if (themeIcon) {
      themeIcon.textContent = mode === "dark" ? "☀" : "☾";
    }
    try {
      localStorage.setItem("cv-atelier-theme", mode);
    } catch (_e) {
      // Ignore storage errors in restricted contexts.
    }
  }

  let savedTheme = null;
  try {
    savedTheme = localStorage.getItem("cv-atelier-theme");
  } catch (_e) {
    savedTheme = null;
  }
  const prefersDark =
    window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(savedTheme || (prefersDark ? "dark" : "light"));

  if (toggleBtn) {
    toggleBtn.addEventListener("click", function () {
      const current = root.getAttribute("data-theme") === "dark" ? "dark" : "light";
      applyTheme(current === "dark" ? "light" : "dark");
    });
  }

  // Dynamically detect owner/repo on GitHub Pages (https://<owner>.github.io/<repo>/)
  function detectRepository() {
    const host = window.location.hostname || "";
    if (!host.endsWith(".github.io")) return null;
    const owner = host.replace(".github.io", "");
    const parts = window.location.pathname.split("/").filter(Boolean);
    const repo = parts.length > 0 ? parts[0] : owner + ".github.io";
    return owner && repo ? owner + "/" + repo : null;
  }

  const repoSlug = detectRepository();
  if (!repoSlug) return;

  const repoUrl = "https://github.com/" + repoSlug;
  const releasesUrl = repoUrl + "/releases";

  function setHref(id, href) {
    const el = document.getElementById(id);
    if (el) el.setAttribute("href", href);
  }

  setHref("repoLink", repoUrl);
  setHref("releasesBtn", releasesUrl);
  setHref("downloadBtn", releasesUrl + "/latest");
  setHref("changelogLink", repoUrl + "/blob/main/CHANGELOG.md");
  setHref("securityLink", repoUrl + "/blob/main/SECURITY.md");
  setHref("licenseLink", repoUrl + "/blob/main/LICENSE");

  fetch("https://api.github.com/repos/" + repoSlug + "/releases/latest", {
    headers: { Accept: "application/vnd.github+json" },
  })
    .then(function (res) {
      if (!res.ok) return null;
      return res.json();
    })
    .then(function (release) {
      if (!release || !release.tag_name) return;
      const badge = document.getElementById("releaseBadge");
      const label = document.getElementById("downloadLabel");
      const meta = document.getElementById("releaseMeta");
      const downloadBtn = document.getElementById("downloadBtn");

      if (badge) {
        badge.textContent = "Android App • " + release.tag_name;
      }

      const assets = Array.isArray(release.assets) ? release.assets : [];
      const releaseApk = assets.find(function (a) {
        return typeof a.name === "string" && a.name.endsWith("-release.apk");
      });
      const debugApk = assets.find(function (a) {
        return typeof a.name === "string" && a.name.endsWith(".apk");
      });
      const chosen = releaseApk || debugApk;

      if (chosen && chosen.browser_download_url && downloadBtn) {
        downloadBtn.setAttribute("href", chosen.browser_download_url);
        const sizeMb =
          typeof chosen.size === "number"
            ? " (" + (chosen.size / (1024 * 1024)).toFixed(1) + " MB)"
            : "";
        if (label) {
          label.textContent = "Download " + release.tag_name + " APK" + sizeMb;
        }
      }
      if (meta && release.published_at) {
        const pubDate = String(release.published_at).slice(0, 10);
        meta.textContent =
          "Latest release " + release.tag_name + " published " + pubDate + " • Android 7.0+";
      }
    })
    .catch(function () {
      // Gracefully keep generic release link when offline or rate-limited.
    });
})();
