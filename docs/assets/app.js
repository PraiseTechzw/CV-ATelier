(function () {
  "use strict";

  const STORAGE_KEY = "cv_atelier_web_v1";
  const THEME_KEY = "cv-atelier-theme";
  const DB_NAME = "cv_atelier_files_v1";
  const DB_STORE = "files";
  const DAY_MS = 24 * 60 * 60 * 1000;

  const PRIORITY_EMAIL_PREFIXES = [
    "careers@", "jobs@", "hr@", "recruiting@", "recruitment@",
    "talent@", "hiring@", "apply@", "applications@", "people@"
  ];

  const STOP_WORDS = new Set([
    "the", "and", "for", "with", "that", "this", "from", "your", "will", "have", "has",
    "are", "you", "our", "all", "can", "who", "not", "but", "was", "were", "been", "more",
    "about", "into", "their", "them", "they", "would", "could", "should", "must", "may",
    "also", "such", "other", "than", "then", "when", "what", "where", "which", "while",
    "using", "used", "use", "work", "working", "role", "job", "team", "company", "looking",
    "seeking", "apply", "send", "please", "years", "year", "experience", "strong", "skills",
    "skill", "ability", "good", "great", "including", "within", "across", "based", "build",
    "building", "help", "support", "ensure", "develop", "developing", "position", "email",
    "candidate", "required", "preferred", "responsibilities", "requirements", "benefits",
    "full", "part", "time", "remote", "hybrid", "onsite", "salary", "competitive", "join"
  ]);

  // ---------- Safe DOM Helper (no innerHTML with untrusted data) ----------
  function el(tag, attrs, children) {
    const node = document.createElement(tag);
    if (attrs) {
      Object.keys(attrs).forEach(function (key) {
        const val = attrs[key];
        if (val === null || val === undefined || val === false) return;
        if (key === "class") {
          node.className = val;
        } else if (key === "text") {
          node.textContent = String(val);
        } else if (key.startsWith("on") && typeof val === "function") {
          node.addEventListener(key.slice(2).toLowerCase(), val);
        } else if (val === true) {
          node.setAttribute(key, "");
        } else {
          node.setAttribute(key, String(val));
        }
      });
    }
    if (Array.isArray(children)) {
      children.forEach(function (child) {
        if (child === null || child === undefined || child === false) return;
        node.appendChild(typeof child === "string" ? document.createTextNode(child) : child);
      });
    }
    return node;
  }

  function clearNode(node) {
    while (node && node.firstChild) node.removeChild(node.firstChild);
  }

  function uid(prefix) {
    return (prefix || "id") + "_" + Date.now().toString(36) + "_" + Math.random().toString(36).slice(2, 8);
  }

  function formatBytes(bytes) {
    if (!bytes || bytes < 1024) return (bytes || 0) + " B";
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + " KB";
    return (bytes / (1024 * 1024)).toFixed(2) + " MB";
  }

  function todayIso(offsetDays) {
    const d = new Date(Date.now() + (offsetDays || 0) * DAY_MS);
    return d.toISOString().slice(0, 10);
  }

  function showToast(message) {
    const t = document.getElementById("toast");
    if (!t) return;
    t.textContent = message;
    t.classList.add("show");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(function () {
      t.classList.remove("show");
    }, 2800);
  }

  function openDialog(id) {
    const d = document.getElementById(id);
    if (d && typeof d.showModal === "function") d.showModal();
  }

  function closeDialog(id) {
    const d = document.getElementById(id);
    if (d && d.open) d.close();
  }

  // ---------- IndexedDB Binary File Store (Real PDF & Certificate Storage) ----------
  function openFileDb() {
    return new Promise(function (resolve, reject) {
      if (!("indexedDB" in window)) return reject(new Error("IndexedDB unavailable"));
      const req = indexedDB.open(DB_NAME, 1);
      req.onupgradeneeded = function () {
        if (!req.result.objectStoreNames.contains(DB_STORE)) {
          req.result.createObjectStore(DB_STORE, { keyPath: "id" });
        }
      };
      req.onsuccess = function () { resolve(req.result); };
      req.onerror = function () { reject(req.error); };
    });
  }

  function putStoredFile(file) {
    const id = uid("file");
    return openFileDb().then(function (db) {
      return new Promise(function (resolve, reject) {
        const tx = db.transaction(DB_STORE, "readwrite");
        tx.objectStore(DB_STORE).put({
          id: id,
          name: file.name,
          type: file.type || "application/octet-stream",
          size: file.size || 0,
          blob: file
        });
        tx.oncomplete = function () {
          resolve({ id: id, name: file.name, type: file.type || "application/octet-stream", size: file.size || 0 });
        };
        tx.onerror = function () { reject(tx.error); };
      });
    });
  }

  function getStoredFile(id) {
    return openFileDb().then(function (db) {
      return new Promise(function (resolve, reject) {
        const tx = db.transaction(DB_STORE, "readonly");
        const req = tx.objectStore(DB_STORE).get(id);
        req.onsuccess = function () { resolve(req.result || null); };
        req.onerror = function () { reject(req.error); };
      });
    });
  }

  function deleteStoredFile(id) {
    if (!id) return Promise.resolve();
    return openFileDb().then(function (db) {
      return new Promise(function (resolve) {
        const tx = db.transaction(DB_STORE, "readwrite");
        tx.objectStore(DB_STORE).delete(id);
        tx.oncomplete = function () { resolve(); };
        tx.onerror = function () { resolve(); };
      });
    }).catch(function () {});
  }

  // ---------- App State & Persistence ----------
  function defaultState() {
    return {
      baseCvs: [],
      variants: [],
      applications: [],
      channels: []
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      const parsed = JSON.parse(raw);
      return {
        baseCvs: Array.isArray(parsed.baseCvs) ? parsed.baseCvs : [],
        variants: Array.isArray(parsed.variants) ? parsed.variants : [],
        applications: Array.isArray(parsed.applications) ? parsed.applications : [],
        channels: Array.isArray(parsed.channels) ? parsed.channels : []
      };
    } catch (_e) {
      return defaultState();
    }
  }

  let state = loadState();
  let pendingPdfFileMeta = null;
  let pendingCertMetas = [];
  let activeViewerObjectUrl = null;
  let activeAgentContext = null;
  let activeGmailContext = null;

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (_e) {
      showToast("Storage full — export a JSON backup to free space.");
    }
  }

  // ---------- Domain Logic (Mirrors Android Helpers) ----------
  function sanitizeHeader(raw, maxLen) {
    return String(raw || "").replace(/[\r\n\t]+/g, " ").replace(/\s{2,}/g, " ").trim().slice(0, maxLen || 180);
  }

  function extractEmails(text) {
    if (!text) return [];
    const matches = text.match(/[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}/g) || [];
    const seen = new Set();
    const unique = [];
    matches.forEach(function (m) {
      const clean = m.trim().replace(/[.,;:]+$/, "");
      const low = clean.toLowerCase();
      if (!seen.has(low) && clean.length >= 5 && clean.length <= 254) {
        seen.add(low);
        unique.push(clean);
      }
    });
    return unique.sort(function (a, b) {
      const ai = PRIORITY_EMAIL_PREFIXES.findIndex(function (p) { return a.toLowerCase().startsWith(p); });
      const bi = PRIORITY_EMAIL_PREFIXES.findIndex(function (p) { return b.toLowerCase().startsWith(p); });
      return (ai >= 0 ? ai : PRIORITY_EMAIL_PREFIXES.length) - (bi >= 0 ? bi : PRIORITY_EMAIL_PREFIXES.length);
    });
  }

  function normalizeWhatsAppChannelUrl(raw) {
    if (!raw) return null;
    const match = String(raw).match(/https?:\/\/(?:www\.)?whatsapp\.com\/channel\/[A-Za-z0-9_-]{8,}/i);
    if (!match) return null;
    return match[0].replace(/^http:/i, "https:").replace(/\/\/www\./i, "//");
  }

  function cleanWhatsAppFormatting(raw) {
    return String(raw || "")
      .replace(/\*([^*\n]+)\*/g, "$1")
      .replace(/_([^_\n]+)_/g, "$1")
      .replace(/~([^~\n]+)~/g, "$1")
      .replace(/```/g, "")
      .replace(/\n{3,}/g, "\n\n")
      .trim();
  }

  function extractJobMeta(rawText) {
    const cleaned = cleanWhatsAppFormatting(rawText);
    const emails = extractEmails(cleaned);
    const channelUrl = normalizeWhatsAppChannelUrl(cleaned);
    const lines = cleaned.split(/\r?\n/).map(function (l) { return l.trim(); }).filter(Boolean);

    let role = "";
    let company = "";
    let deadline = "";

    lines.forEach(function (line) {
      if (!role) {
        const mRole = line.match(/^(?:role|position|job title|title|vacancy|hiring)\s*[:\-–]\s*(.+)$/i);
        if (mRole) role = mRole[1].trim().slice(0, 80);
      }
      if (!company) {
        const mComp = line.match(/^(?:company|organization|employer|org)\s*[:\-–]\s*(.+)$/i);
        if (mComp) company = mComp[1].trim().slice(0, 60);
      }
      if (!deadline) {
        const mDue = line.match(/(?:deadline|closing date|apply by|closes?)\s*[:\-–]?\s*([A-Za-z0-9 ,\/\-]{4,32})/i);
        if (mDue) deadline = mDue[1].trim().slice(0, 40);
      }
    });

    if (!role && lines.length > 0) {
      const candidate = lines[0].replace(/^[^\w]+/, "").trim();
      const atSplit = candidate.split(/\s+at\s+/i);
      if (atSplit.length >= 2) {
        role = atSplit[0].trim().slice(0, 80);
        if (!company) company = atSplit.slice(1).join(" at ").trim().slice(0, 60);
      } else if (candidate.length <= 72) {
        role = candidate;
      }
    }

    return {
      cleaned: cleaned,
      role: role,
      company: company,
      email: emails[0] || "",
      allEmails: emails,
      channelUrl: channelUrl,
      deadline: deadline
    };
  }

  function extractKeywords(text) {
    const words = String(text || "").toLowerCase().match(/[a-z][a-z0-9+#.\-]{1,24}/g) || [];
    const freq = {};
    words.forEach(function (w) {
      const clean = w.replace(/^[.\-]+|[.\-]+$/g, "");
      if (clean.length < 3 || STOP_WORDS.has(clean) || /^\d+$/.test(clean)) return;
      freq[clean] = (freq[clean] || 0) + 1;
    });
    return Object.keys(freq)
      .sort(function (a, b) { return freq[b] - freq[a]; })
      .slice(0, 22);
  }

  function parseSkillsList(raw) {
    return String(raw || "")
      .split(/[,;\n]+/)
      .map(function (s) { return s.trim(); })
      .filter(Boolean);
  }

  function buildCoverEmail(variant) {
    const name = (variant.fullName || "").trim();
    const role = (variant.jobTitle || "Open Position").trim();
    const company = (variant.companyName || "").trim();
    const greeting = company ? "Dear " + company + " Hiring Team," : "Dear Hiring Team,";
    const topSkills = parseSkillsList(variant.skills).slice(0, 5).join(", ");
    const certNote = (variant.certificatesText || (variant.certificateFiles && variant.certificateFiles.length))
      ? " My relevant education and supporting certificates are preserved and included with this application."
      : "";
    return [
      greeting,
      "",
      "I am excited to apply for the " + role + " position" + (company ? " at " + company : "") + "." +
        (topSkills ? " My background aligns strongly with your requirements across " + topSkills + "." : ""),
      "",
      (variant.summary || "").trim().slice(0, 480),
      "",
      "Please find my tailored CV attached for your review." + certNote + " I would welcome the opportunity to discuss how I can contribute to your team.",
      "",
      name ? "Best regards,\n" + name : "Kind regards,",
      variant.contactHeader || ""
    ].filter(function (line, idx, arr) {
      return !(line === "" && arr[idx - 1] === "");
    }).join("\n").trim();
  }

  function buildWhatsAppMessage(variant) {
    const name = (variant.fullName || "").trim();
    const role = (variant.jobTitle || "the open role").trim();
    const company = (variant.companyName || "").trim();
    const topSkills = parseSkillsList(variant.skills).slice(0, 4).join(", ");
    return (
      "Hello" + (company ? " " + company + " team" : "") + ", " +
      "I am applying for the *" + role + "* position" +
      (name ? " — " + name : "") + ". " +
      (topSkills ? "Key skills: " + topSkills + ". " : "") +
      "I have attached my tailored CV with certificates included. Thank you for your consideration!"
    );
  }

  function buildTailoredVariant(baseCv, jobTitle, companyName, jobDesc, recruiterEmail, deadline) {
    const jdLower = (jobTitle + " " + companyName + " " + jobDesc).toLowerCase();
    const skills = parseSkillsList(baseCv.skills);
    const cvFullLower = [
      baseCv.summary, baseCv.skills, baseCv.experience,
      baseCv.certificatesText, baseCv.refereesText
    ].join(" ").toLowerCase();

    const matchedSkills = [];
    const otherSkills = [];
    skills.forEach(function (sk) {
      if (jdLower.includes(sk.toLowerCase())) matchedSkills.push(sk);
      else otherSkills.push(sk);
    });

    const jdKeywords = extractKeywords(jobTitle + " " + jobDesc);
    const matchedKeywords = [];
    const missingKeywords = [];
    jdKeywords.forEach(function (kw) {
      if (cvFullLower.includes(kw)) matchedKeywords.push(kw);
      else missingKeywords.push(kw);
    });

    const rawScore = jdKeywords.length
      ? Math.round((matchedKeywords.length / Math.min(jdKeywords.length, 14)) * 100)
      : (matchedSkills.length ? 82 : 68);
    const skillBoost = Math.min(20, matchedSkills.length * 4);
    const matchScore = Math.max(38, Math.min(98, rawScore + skillBoost));

    const prioritizedSkills = matchedSkills.concat(otherSkills);
    const baseSummary = (baseCv.summary || "").trim();
    const roleSnippet = jobTitle ? jobTitle : "this role";
    const companySnippet = companyName ? " at " + companyName : "";
    const highlightSkills = matchedSkills.slice(0, 4).join(", ");
    const tailoredSummary = baseSummary
      ? "Targeting " + roleSnippet + companySnippet + ". " + baseSummary +
        (highlightSkills ? " Directly aligned strengths: " + highlightSkills + "." : "")
      : "Motivated candidate targeting " + roleSnippet + companySnippet +
        (highlightSkills ? " with strengths in " + highlightSkills + "." : ".");

    const variant = {
      id: uid("var"),
      baseCvId: baseCv.id,
      fullName: baseCv.fullName || baseCv.title,
      contactHeader: baseCv.contactHeader || "",
      jobTitle: jobTitle || "Tailored Role",
      companyName: companyName || "",
      recruiterEmail: recruiterEmail || "",
      deadline: deadline || "",
      matchScore: matchScore,
      matchedKeywords: Array.from(new Set(matchedSkills.concat(matchedKeywords))).slice(0, 12),
      missingKeywords: missingKeywords.slice(0, 8),
      summary: tailoredSummary,
      skills: prioritizedSkills.join(", "),
      experience: baseCv.experience || "",
      certificatesText: baseCv.certificatesText || "",
      refereesText: baseCv.refereesText || "",
      certificateFiles: Array.isArray(baseCv.certificateFiles) ? baseCv.certificateFiles.slice() : [],
      createdAt: Date.now()
    };
    variant.coverEmail = buildCoverEmail(variant);
    variant.whatsappMessage = buildWhatsAppMessage(variant);
    variant.interviewQuestions = [
      "Walk us through a project where you applied " + (matchedSkills[0] || matchedKeywords[0] || "your core skills") + " to deliver measurable results.",
      "Why are you interested in the " + variant.jobTitle + " role" + (variant.companyName ? " at " + variant.companyName : "") + "?",
      missingKeywords[0]
        ? "How would you ramp up quickly on " + missingKeywords[0] + " (flagged as a keyword gap in this listing)?"
        : "How do you prioritize quality, deadlines, and collaboration across teams?",
      "Which achievement or certification from your CV are you most proud of for this role?"
    ];
    return variant;
  }

  // ---------- Theme ----------
  function applyTheme(mode) {
    const clean = mode === "dark" ? "dark" : "light";
    document.documentElement.setAttribute("data-theme", clean);
    const icons = [document.getElementById("themeIcon"), document.getElementById("themeIconMobile")];
    icons.forEach(function (ic) { if (ic) ic.textContent = clean === "dark" ? "☀" : "☾"; });
    const lbl = document.getElementById("themeLabel");
    if (lbl) lbl.textContent = clean === "dark" ? "Light Mode" : "Dark Mode";
    try { localStorage.setItem(THEME_KEY, clean); } catch (_e) {}
  }

  function initTheme() {
    let saved = null;
    try { saved = localStorage.getItem(THEME_KEY); } catch (_e) {}
    const prefersDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
    applyTheme(saved || (prefersDark ? "dark" : "light"));
    const toggle = function () {
      const cur = document.documentElement.getAttribute("data-theme") === "dark" ? "dark" : "light";
      applyTheme(cur === "dark" ? "light" : "dark");
    };
    const btn1 = document.getElementById("themeToggle");
    const btn2 = document.getElementById("themeToggleMobile");
    if (btn1) btn1.addEventListener("click", toggle);
    if (btn2) btn2.addEventListener("click", toggle);
  }

  // ---------- Navigation ----------
  function switchView(viewName) {
    if (!viewName) return;
    document.querySelectorAll(".app-view").forEach(function (v) {
      v.classList.toggle("active", v.id === "view-" + viewName);
    });
    document.querySelectorAll(".nav-item, .bottom-tab").forEach(function (btn) {
      const isMatch = btn.getAttribute("data-view") === viewName;
      btn.classList.toggle("active", isMatch);
      if (btn.getAttribute("role") === "tab") {
        btn.setAttribute("aria-selected", isMatch ? "true" : "false");
      }
    });
    if (viewName === "tailor") refreshTailorBaseCvOptions();
    if (viewName === "vault") renderVault();
    if (viewName === "variants") renderVariants();
    if (viewName === "tracker") renderTracker();
    if (viewName === "whatsapp") renderWhatsAppChannels();
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  // ---------- Render: Vault ----------
  function renderVault() {
    const container = document.getElementById("vaultList");
    const countPill = document.getElementById("vaultCountPill");
    const q = (document.getElementById("vaultSearch").value || "").trim().toLowerCase();
    clearNode(container);

    const filtered = state.baseCvs.filter(function (cv) {
      if (!q) return true;
      return [cv.title, cv.fullName, cv.skills, cv.summary, cv.certificatesText]
        .join(" ").toLowerCase().includes(q);
    });
    countPill.textContent = state.baseCvs.length + (state.baseCvs.length === 1 ? " CV" : " CVs");

    if (filtered.length === 0) {
      const empty = el("div", { class: "empty-state" }, [
        el("img", { src: "assets/images/vault.jpg", alt: "Empty CV Vault" }),
        el("h3", { text: state.baseCvs.length === 0 ? "Your CV Vault is empty" : "No matching CVs" }),
        el("p", {
          text: state.baseCvs.length === 0
            ? "Add your master CV (upload a PDF/TXT or paste your details) with certificates attached, or load a sample CV to test everything right away."
            : "Try clearing your search filter."
        }),
        state.baseCvs.length === 0
          ? el("div", { class: "inline-actions" }, [
              el("button", { type: "button", class: "btn btn-primary", text: "+ Add Master CV", onClick: function () { openCvEditor(null); } }),
              el("button", { type: "button", class: "btn btn-secondary", text: "Load Sample CV", onClick: loadSampleCv })
            ])
          : null
      ]);
      container.appendChild(empty);
      return;
    }

    filtered.forEach(function (cv) {
      const skills = parseSkillsList(cv.skills).slice(0, 5);
      const certCount = Array.isArray(cv.certificateFiles) ? cv.certificateFiles.length : 0;
      const hasCertsText = Boolean((cv.certificatesText || "").trim());

      const card = el("article", { class: "entity-card" }, [
        el("div", { class: "entity-top" }, [
          el("div", {}, [
            el("h3", { class: "entity-title", text: cv.title }),
            el("div", {
              class: "entity-meta",
              text: (cv.fullName || "Unnamed") + (cv.pdfFile ? " • PDF: " + cv.pdfFile.name : "")
            })
          ]),
          el("span", {
            class: "pill " + (certCount > 0 || hasCertsText ? "success" : ""),
            text: certCount > 0 ? certCount + " cert file" + (certCount === 1 ? "" : "s") : (hasCertsText ? "Certs Kept" : "No certs yet")
          })
        ]),
        cv.summary ? el("p", { class: "entity-summary", text: cv.summary }) : null,
        skills.length ? el("div", { class: "chip-wrap" }, skills.map(function (s) {
          return el("span", { class: "pill", text: s });
        })) : null,
        el("div", { class: "card-actions" }, [
          el("button", {
            type: "button",
            class: "chip-btn primary",
            text: "✦ Tailor",
            onClick: function () {
              switchView("tailor");
              document.getElementById("tailorBaseCvSelect").value = cv.id;
              updateSelectedCertsInfo();
            }
          }),
          el("button", {
            type: "button",
            class: "chip-btn",
            text: "Edit",
            onClick: function () { openCvEditor(cv); }
          }),
          cv.pdfFile ? el("button", {
            type: "button",
            class: "chip-btn",
            text: "View PDF",
            onClick: function () { openStoredFileViewer(cv.pdfFile.id, cv.pdfFile.name); }
          }) : null,
          el("button", {
            type: "button",
            class: "chip-btn",
            text: "Print PDF",
            onClick: function () { printDocument(cv, false); }
          }),
          el("button", {
            type: "button",
            class: "chip-btn danger",
            text: "Delete",
            onClick: function () { deleteBaseCv(cv.id); }
          })
        ])
      ]);
      container.appendChild(card);
    });
  }

  function renderPendingCerts() {
    const box = document.getElementById("pendingCertsList");
    clearNode(box);
    if (pendingCertMetas.length === 0) {
      box.appendChild(el("span", { class: "hint", text: "No extra certificate files attached yet." }));
      return;
    }
    pendingCertMetas.forEach(function (meta, idx) {
      box.appendChild(el("span", { class: "pill success" }, [
        meta.name + " (" + formatBytes(meta.size) + ") ",
        el("button", {
          type: "button",
          class: "chip-btn danger",
          text: "✕",
          "aria-label": "Remove " + meta.name,
          style: "min-height:22px;padding:0 6px;margin-left:4px;",
          onClick: function () {
            pendingCertMetas.splice(idx, 1);
            renderPendingCerts();
          }
        })
      ]));
    });
  }

  function openCvEditor(cv) {
    document.getElementById("cvModalTitle").textContent = cv ? "Edit Master CV" : "Add Master CV";
    document.getElementById("cvIdInput").value = cv ? cv.id : "";
    document.getElementById("cvTitleInput").value = cv ? (cv.title || "") : "";
    document.getElementById("cvFullNameInput").value = cv ? (cv.fullName || "") : "";
    document.getElementById("cvContactInput").value = cv ? (cv.contactHeader || "") : "";
    document.getElementById("cvSummaryInput").value = cv ? (cv.summary || "") : "";
    document.getElementById("cvSkillsInput").value = cv ? (cv.skills || "") : "";
    document.getElementById("cvExperienceInput").value = cv ? (cv.experience || "") : "";
    document.getElementById("cvCertsTextInput").value = cv ? (cv.certificatesText || "") : "";
    document.getElementById("cvRefereesInput").value = cv ? (cv.refereesText || "") : "";
    pendingPdfFileMeta = cv && cv.pdfFile ? Object.assign({}, cv.pdfFile) : null;
    pendingCertMetas = cv && Array.isArray(cv.certificateFiles) ? cv.certificateFiles.slice() : [];
    document.getElementById("cvFileInfo").textContent = pendingPdfFileMeta
      ? "Stored file: " + pendingPdfFileMeta.name + " (" + formatBytes(pendingPdfFileMeta.size) + ")"
      : "";
    renderPendingCerts();
    openDialog("cvModal");
  }

  function deleteBaseCv(id) {
    const cv = state.baseCvs.find(function (c) { return c.id === id; });
    if (!cv) return;
    if (!window.confirm("Delete \"" + cv.title + "\" from your Vault?")) return;
    if (cv.pdfFile && cv.pdfFile.id) deleteStoredFile(cv.pdfFile.id);
    if (Array.isArray(cv.certificateFiles)) {
      cv.certificateFiles.forEach(function (cf) { deleteStoredFile(cf.id); });
    }
    state.baseCvs = state.baseCvs.filter(function (c) { return c.id !== id; });
    saveState();
    renderVault();
    refreshTailorBaseCvOptions();
    showToast("Base CV deleted.");
  }

  function loadSampleCv() {
    const sample = {
      id: uid("cv"),
      title: "Software Engineer Master CV",
      fullName: "Jordan Patel",
      contactHeader: "jordan.patel@example.com • +1 555 0148 • Harare / Remote • github.com/jordanpatel",
      summary: "Product-focused Android & Kotlin engineer with 5 years of experience delivering Jetpack Compose apps, offline-first storage, Firebase cloud sync, and automated CI/CD release pipelines.",
      skills: "Kotlin, Jetpack Compose, Android SDK, Coroutines, Flow, Firebase, Firestore, SQL, REST APIs, Git, GitHub Actions, Material 3, Unit Testing",
      experience: "Senior Android Developer — BrightStack (2023–Present)\n• Built a modular Jetpack Compose app serving 80,000+ monthly active users with 99.6% crash-free sessions.\n• Automated GitHub Actions unit tests, SemVer changelogs, and signed APK releases.\n\nMobile Developer — FinBridge (2021–2023)\n• Implemented offline DataStore/SQLite caching and biometric security workflows.",
      certificatesText: "BSc (Hons) Computer Science — State University (2020)\nGoogle Associate Android Developer Certification (2023)",
      refereesText: "Languages: English (Fluent)\nReferee: Dr. M. Ndlovu, Engineering Manager — m.ndlovu@example.com",
      pdfFile: null,
      certificateFiles: [],
      updatedAt: Date.now()
    };
    state.baseCvs.unshift(sample);
    saveState();
    renderVault();
    refreshTailorBaseCvOptions();
    showToast("Sample CV added — try Tailor Studio now!");
  }

  // ---------- Render: Tailor Studio ----------
  function refreshTailorBaseCvOptions() {
    const sel = document.getElementById("tailorBaseCvSelect");
    const prev = sel.value;
    clearNode(sel);
    if (state.baseCvs.length === 0) {
      sel.appendChild(el("option", { value: "", text: "No Base CVs in Vault — add one first" }));
      updateSelectedCertsInfo();
      return;
    }
    state.baseCvs.forEach(function (cv) {
      sel.appendChild(el("option", { value: cv.id, text: cv.title }));
    });
    if (prev && state.baseCvs.some(function (c) { return c.id === prev; })) {
      sel.value = prev;
    }
    updateSelectedCertsInfo();
  }

  function updateSelectedCertsInfo() {
    const id = document.getElementById("tailorBaseCvSelect").value;
    const info = document.getElementById("selectedCertsInfo");
    const cv = state.baseCvs.find(function (c) { return c.id === id; });
    if (!cv) {
      info.textContent = "Add a Base CV in the Vault so your certificates and referees stay attached to every tailored variant.";
      return;
    }
    const files = Array.isArray(cv.certificateFiles) ? cv.certificateFiles.length : 0;
    const hasText = Boolean((cv.certificatesText || "").trim());
    info.textContent = "Linked to \"" + cv.title + "\": " +
      files + " certificate file" + (files === 1 ? "" : "s") +
      (hasText ? " + education/certificates section preserved." : " (add education/certificates in Edit CV).");
  }

  function runAutoExtract(silent) {
    const raw = document.getElementById("tailorJobDesc").value || "";
    const meta = extractJobMeta(raw);
    if (meta.role && !document.getElementById("tailorJobTitle").value.trim()) {
      document.getElementById("tailorJobTitle").value = meta.role;
    }
    if (meta.company && !document.getElementById("tailorCompany").value.trim()) {
      document.getElementById("tailorCompany").value = meta.company;
    }
    if (meta.email) {
      document.getElementById("tailorEmail").value = meta.email;
    }
    if (meta.deadline && !document.getElementById("tailorDeadline").value.trim()) {
      document.getElementById("tailorDeadline").value = meta.deadline;
    }
    const banner = document.getElementById("detectedBanner");
    const parts = [];
    if (meta.role) parts.push("Role: " + meta.role);
    if (meta.company) parts.push("Company: " + meta.company);
    if (meta.email) parts.push("Email: " + meta.email);
    if (meta.deadline) parts.push("Deadline: " + meta.deadline);
    if (meta.channelUrl) parts.push("WhatsApp Channel detected");
    if (parts.length > 0) {
      banner.textContent = "Auto-detected — " + parts.join(" • ");
      banner.classList.remove("hidden");
      if (!silent) showToast("Job details extracted!");
    } else {
      banner.classList.add("hidden");
      if (!silent) showToast("Paste a job description first.");
    }
  }

  function createVariantFromTailor(openAgent) {
    const cvId = document.getElementById("tailorBaseCvSelect").value;
    const baseCv = state.baseCvs.find(function (c) { return c.id === cvId; });
    if (!baseCv) {
      showToast("Add a Master CV in the Vault first.");
      switchView("vault");
      return;
    }
    const desc = (document.getElementById("tailorJobDesc").value || "").trim();
    if (!desc) {
      showToast("Paste a job description to tailor your CV.");
      document.getElementById("tailorJobDesc").focus();
      return;
    }
    runAutoExtract(true);
    const title = (document.getElementById("tailorJobTitle").value || "").trim() || "Tailored Position";
    const company = (document.getElementById("tailorCompany").value || "").trim();
    const email = (document.getElementById("tailorEmail").value || "").trim();
    const deadline = (document.getElementById("tailorDeadline").value || "").trim();

    const variant = buildTailoredVariant(baseCv, title, company, desc, email, deadline);
    state.variants.unshift(variant);
    saveState();

    if (openAgent) {
      openAgentModal(variant);
    } else {
      switchView("variants");
      openVariantModal(variant.id);
      showToast("Tailored variant created (" + variant.matchScore + "% ATS match)!");
    }
  }

  // ---------- Render: Variants ----------
  function renderVariants() {
    const container = document.getElementById("variantsList");
    const countPill = document.getElementById("variantsCountPill");
    const q = (document.getElementById("variantsSearch").value || "").trim().toLowerCase();
    clearNode(container);

    const filtered = state.variants.filter(function (v) {
      if (!q) return true;
      return [v.jobTitle, v.companyName, v.skills, v.summary].join(" ").toLowerCase().includes(q);
    });
    countPill.textContent = state.variants.length + (state.variants.length === 1 ? " variant" : " variants");

    if (filtered.length === 0) {
      container.appendChild(el("div", { class: "empty-state" }, [
        el("img", { src: "assets/images/variants.jpg", alt: "No tailored variants yet" }),
        el("h3", { text: state.variants.length === 0 ? "No tailored variants yet" : "No matching variants" }),
        el("p", { text: "Paste a job description in Tailor Studio to craft your first role-specific CV variant with certificates preserved." }),
        el("button", { type: "button", class: "btn btn-primary", text: "Open Tailor Studio", onClick: function () { switchView("tailor"); } })
      ]));
      return;
    }

    filtered.forEach(function (v) {
      const scoreClass = v.matchScore >= 78 ? "" : (v.matchScore >= 58 ? "mid" : "low");
      const certFilesCount = Array.isArray(v.certificateFiles) ? v.certificateFiles.length : 0;
      const card = el("article", { class: "entity-card" }, [
        el("div", { class: "entity-top" }, [
          el("div", { style: "display:flex;gap:12px;align-items:center;" }, [
            el("div", { class: "score-badge " + scoreClass, text: v.matchScore + "%" }),
            el("div", {}, [
              el("h3", { class: "entity-title", text: v.jobTitle }),
              el("div", { class: "entity-meta", text: (v.companyName || "General Role") + (v.deadline ? " • Due " + v.deadline : "") })
            ])
          ]),
          el("span", { class: "pill success", text: certFilesCount > 0 ? "+" + certFilesCount + " certs" : "Certs Kept" })
        ]),
        el("div", { class: "ats-bar" }, [el("span", { style: "width:" + v.matchScore + "%;" })]),
        el("p", { class: "entity-summary", text: v.summary }),
        el("div", { class: "card-actions" }, [
          el("button", { type: "button", class: "chip-btn primary", text: "Edit & Review", onClick: function () { openVariantModal(v.id); } }),
          el("button", { type: "button", class: "chip-btn", text: "🖨 PDF", onClick: function () { printDocument(v, true); } }),
          el("button", { type: "button", class: "chip-btn", text: "✉ Gmail", onClick: function () { openGmailModal(v); } }),
          el("button", { type: "button", class: "chip-btn", text: "💬 WhatsApp", onClick: function () { launchWhatsAppVariant(v); } }),
          el("button", { type: "button", class: "chip-btn danger", text: "Delete", onClick: function () { deleteVariant(v.id); } })
        ])
      ]);
      container.appendChild(card);
    });
  }

  function openVariantModal(id) {
    const v = state.variants.find(function (item) { return item.id === id; });
    if (!v) return;
    document.getElementById("varIdInput").value = v.id;
    document.getElementById("variantModalTitle").textContent = v.jobTitle;
    document.getElementById("variantMetaSubtitle").textContent =
      (v.companyName || "Company") + " • " + v.matchScore + "% ATS keyword match";
    document.getElementById("varJobTitleInput").value = v.jobTitle || "";
    document.getElementById("varCompanyInput").value = v.companyName || "";
    document.getElementById("varSummaryInput").value = v.summary || "";
    document.getElementById("varSkillsInput").value = v.skills || "";
    document.getElementById("varExperienceInput").value = v.experience || "";
    document.getElementById("varCertsInput").value = v.certificatesText || "";
    document.getElementById("varRefereesInput").value = v.refereesText || "";

    const kwBox = document.getElementById("variantKeywordBox");
    clearNode(kwBox);
    kwBox.appendChild(el("div", { class: "chip-wrap" }, [
      el("span", { class: "pill success", text: "ATS Match: " + v.matchScore + "%" })
    ].concat((v.matchedKeywords || []).map(function (k) {
      return el("span", { class: "pill", text: "✓ " + k });
    }))));
    if (v.missingKeywords && v.missingKeywords.length) {
      kwBox.appendChild(el("div", { class: "chip-wrap" },
        [el("span", { class: "hint", text: "Keywords to consider adding:" })].concat(
          v.missingKeywords.map(function (k) { return el("span", { class: "pill warning", text: k }); })
        )
      ));
    }

    const certsBox = document.getElementById("varAttachedCertsBox");
    clearNode(certsBox);
    (v.certificateFiles || []).forEach(function (cf) {
      certsBox.appendChild(el("button", {
        type: "button",
        class: "chip-btn",
        text: "📎 " + cf.name,
        onClick: function () { openStoredFileViewer(cf.id, cf.name); }
      }));
    });
    openDialog("variantModal");
  }

  function saveCurrentVariantEdits() {
    const id = document.getElementById("varIdInput").value;
    const v = state.variants.find(function (item) { return item.id === id; });
    if (!v) return null;
    v.jobTitle = document.getElementById("varJobTitleInput").value.trim() || v.jobTitle;
    v.companyName = document.getElementById("varCompanyInput").value.trim();
    v.summary = document.getElementById("varSummaryInput").value.trim();
    v.skills = document.getElementById("varSkillsInput").value.trim();
    v.experience = document.getElementById("varExperienceInput").value.trim();
    v.certificatesText = document.getElementById("varCertsInput").value.trim();
    v.refereesText = document.getElementById("varRefereesInput").value.trim();
    v.coverEmail = buildCoverEmail(v);
    v.whatsappMessage = buildWhatsAppMessage(v);
    saveState();
    renderVariants();
    return v;
  }

  function deleteVariant(id) {
    if (!window.confirm("Delete this tailored variant?")) return;
    state.variants = state.variants.filter(function (v) { return v.id !== id; });
    saveState();
    renderVariants();
    showToast("Variant deleted.");
  }

  // ---------- 4-Step Application Agent Modal ----------
  function openAgentModal(variant) {
    activeAgentContext = variant;
    const box = document.getElementById("agentStepsContainer");
    clearNode(box);
    document.getElementById("agentSubtitle").textContent =
      variant.jobTitle + (variant.companyName ? " • " + variant.companyName : "") + " • " + variant.matchScore + "% match";

    const certCount = (variant.certificateFiles || []).length;
    const steps = [
      {
        title: "Step 1 — Tailored CV Variant Ready (" + variant.matchScore + "% ATS Match)",
        body: "Prioritized skills: " + (variant.skills || "General skills") +
          "\nSummary: " + (variant.summary || "")
      },
      {
        title: "Step 2 — Certificates & Credentials Preserved",
        body: (variant.certificatesText || "No text education/certificates entered yet.") +
          (certCount > 0 ? "\n\nAttached files: " + variant.certificateFiles.map(function (c) { return c.name; }).join(", ") : "")
      },
      {
        title: "Step 3 — Gmail & WhatsApp Drafts Prepared",
        body: "Gmail Subject: Application: " + variant.jobTitle + (variant.companyName ? " — " + variant.companyName : "") +
          "\nTo: " + (variant.recruiterEmail || "(enter email in next step)") +
          "\n\nWhatsApp Message:\n" + variant.whatsappMessage
      },
      {
        title: "Step 4 — Interview Prep Questions",
        body: (variant.interviewQuestions || []).map(function (q, idx) { return (idx + 1) + ". " + q; }).join("\n")
      }
    ];
    steps.forEach(function (st) {
      box.appendChild(el("div", { class: "agent-step-card" }, [
        el("h4", { text: st.title }),
        el("pre", { text: st.body })
      ]));
    });
    openDialog("agentModal");
  }

  // ---------- Gmail & WhatsApp Apply + Tracker Auto-Log ----------
  function openGmailModal(variant, existingApp) {
    activeGmailContext = { variant: variant || null, existingApp: existingApp || null };
    const to = existingApp ? (existingApp.contact || "") : (variant ? (variant.recruiterEmail || "") : "");
    const title = existingApp ? existingApp.role : (variant ? variant.jobTitle : "Open Position");
    const company = existingApp ? existingApp.company : (variant ? variant.companyName : "");
    const subject = existingApp
      ? "Follow-up: " + title + (company ? " — " + company : "")
      : sanitizeHeader("Application: " + title + (company ? " — " + company : ""), 160);
    const body = existingApp
      ? "Dear " + (company || "Hiring") + " Team,\n\nI wanted to kindly follow up on my application for the " + title + " position. I remain very interested in the opportunity and would be glad to share any additional details.\n\nKind regards,"
      : (variant ? (variant.coverEmail || buildCoverEmail(variant)) : "");
    document.getElementById("gmailToInput").value = to;
    document.getElementById("gmailSubjectInput").value = subject;
    document.getElementById("gmailBodyInput").value = body;
    openDialog("gmailModal");
  }

  function recordApplication(entry) {
    const app = {
      id: entry.id || uid("app"),
      role: entry.role || "Open Position",
      company: entry.company || "",
      stage: entry.stage || "Applied",
      channel: entry.channel || "Gmail",
      contact: entry.contact || "",
      followUpDate: entry.followUpDate || todayIso(7),
      notes: entry.notes || "",
      updatedAt: Date.now()
    };
    const existingIdx = state.applications.findIndex(function (a) { return a.id === app.id; });
    if (existingIdx >= 0) state.applications[existingIdx] = app;
    else state.applications.unshift(app);
    saveState();
    renderTracker();
    return app;
  }

  function launchWhatsAppVariant(variant) {
    const msg = variant.whatsappMessage || buildWhatsAppMessage(variant);
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(msg).catch(function () {});
    }
    recordApplication({
      role: variant.jobTitle,
      company: variant.companyName,
      stage: "Applied",
      channel: activeAgentContext && activeAgentContext.id === variant.id ? "Agent" : "WhatsApp",
      contact: variant.recruiterEmail || "WhatsApp",
      notes: "WhatsApp message copied (" + variant.matchScore + "% match)."
    });
    window.open("https://wa.me/?text=" + encodeURIComponent(msg), "_blank", "noopener,noreferrer");
    showToast("WhatsApp draft opened & logged in Tracker!");
  }

  // ---------- Print / Export ATS PDF ----------
  function printDocument(doc, isVariant) {
    const area = document.getElementById("printArea");
    clearNode(area);
    const name = doc.fullName || doc.title || "Curriculum Vitae";
    area.appendChild(el("h1", { text: name }));
    if (doc.contactHeader) {
      area.appendChild(el("div", { class: "print-contact", text: doc.contactHeader }));
    }
    function addSection(title, content) {
      if (!content || !String(content).trim()) return;
      area.appendChild(el("div", { class: "print-section" }, [
        el("h2", { text: title }),
        el("p", { text: String(content).trim() })
      ]));
    }
    if (isVariant && doc.jobTitle) {
      addSection("Target Role", doc.jobTitle + (doc.companyName ? " — " + doc.companyName : ""));
    }
    addSection("Professional Summary", doc.summary);
    addSection("Core Skills", doc.skills);
    addSection("Experience & Projects", doc.experience);
    addSection("Education & Certificates", doc.certificatesText);
    if (Array.isArray(doc.certificateFiles) && doc.certificateFiles.length) {
      addSection(
        "Attached Supporting Certificates",
        doc.certificateFiles.map(function (cf) { return "• " + cf.name + " (" + formatBytes(cf.size) + ")"; }).join("\n")
      );
    }
    addSection("Languages, Awards & Referees", doc.refereesText);
    window.print();
  }

  // ---------- Document / PDF File Viewer ----------
  function openStoredFileViewer(fileId, fallbackName) {
    getStoredFile(fileId).then(function (record) {
      if (!record || !record.blob) {
        showToast("File is not available on this device.");
        return;
      }
      if (activeViewerObjectUrl) URL.revokeObjectURL(activeViewerObjectUrl);
      activeViewerObjectUrl = URL.createObjectURL(record.blob);
      document.getElementById("pdfViewerTitle").textContent = record.name || fallbackName || "Document";
      const dl = document.getElementById("pdfDownloadLink");
      dl.setAttribute("href", activeViewerObjectUrl);
      dl.setAttribute("download", record.name || "document");
      const box = document.getElementById("pdfViewerContainer");
      clearNode(box);
      if ((record.type || "").startsWith("image/")) {
        box.appendChild(el("img", { src: activeViewerObjectUrl, alt: record.name }));
      } else {
        box.appendChild(el("iframe", { src: activeViewerObjectUrl, title: record.name }));
      }
      openDialog("pdfViewerModal");
    }).catch(function () {
      showToast("Could not open stored file.");
    });
  }

  // ---------- Render: Tracker ----------
  function renderTracker() {
    const list = document.getElementById("trackerList");
    clearNode(list);
    const today = todayIso(0);
    const total = state.applications.length;
    const applied = state.applications.filter(function (a) { return a.stage === "Applied"; }).length;
    const interview = state.applications.filter(function (a) { return a.stage === "Interview"; }).length;
    const offer = state.applications.filter(function (a) { return a.stage === "Offer"; }).length;
    const due = state.applications.filter(function (a) {
      return a.stage === "Applied" && a.followUpDate && a.followUpDate <= today;
    }).length;

    document.getElementById("statTotal").textContent = String(total);
    document.getElementById("statApplied").textContent = String(applied);
    document.getElementById("statInterview").textContent = String(interview);
    document.getElementById("statOffer").textContent = String(offer);
    document.getElementById("statDue").textContent = String(due);

    const q = (document.getElementById("trackerSearch").value || "").trim().toLowerCase();
    const stageFilter = document.getElementById("trackerStageFilter").value;
    const channelFilter = document.getElementById("trackerChannelFilter").value;

    const filtered = state.applications.filter(function (a) {
      if (stageFilter !== "ALL" && a.stage !== stageFilter) return false;
      if (channelFilter !== "ALL" && a.channel !== channelFilter) return false;
      if (q && ![a.role, a.company, a.contact, a.notes].join(" ").toLowerCase().includes(q)) return false;
      return true;
    });

    if (filtered.length === 0) {
      list.appendChild(el("div", { class: "empty-state" }, [
        el("img", { src: "assets/images/tracker.jpg", alt: "Application Tracker" }),
        el("h3", { text: total === 0 ? "No applications tracked yet" : "No matching applications" }),
        el("p", { text: "Send a tailored CV via Gmail, WhatsApp, or the Agent to auto-log it here — or add an application manually." }),
        el("button", { type: "button", class: "btn btn-primary", text: "+ Log Application", onClick: function () { openTrackerEditor(null); } })
      ]));
      return;
    }

    filtered.forEach(function (app) {
      const isDue = app.stage === "Applied" && app.followUpDate && app.followUpDate <= today;
      const stagePillClass = app.stage === "Offer" ? "success" : (app.stage === "Interview" ? "accent" : (app.stage === "Rejected" ? "danger" : ""));
      list.appendChild(el("article", { class: "entity-card" }, [
        el("div", { class: "entity-top" }, [
          el("div", {}, [
            el("h3", { class: "entity-title", text: app.role + (app.company ? " — " + app.company : "") }),
            el("div", {
              class: "entity-meta",
              text: app.channel + (app.contact ? " • " + app.contact : "") + (app.followUpDate ? " • Follow-up: " + app.followUpDate : "")
            })
          ]),
          el("div", { class: "chip-wrap" }, [
            el("span", { class: "pill " + stagePillClass, text: app.stage }),
            isDue ? el("span", { class: "pill warning", text: "Follow-up Due" }) : null
          ])
        ]),
        app.notes ? el("p", { class: "entity-summary", text: app.notes }) : null,
        el("div", { class: "card-actions" }, [
          el("button", { type: "button", class: "chip-btn primary", text: "Edit", onClick: function () { openTrackerEditor(app); } }),
          el("button", { type: "button", class: "chip-btn", text: "✉ Follow-up", onClick: function () { openGmailModal(null, app); } }),
          el("button", {
            type: "button",
            class: "chip-btn danger",
            text: "Delete",
            onClick: function () {
              state.applications = state.applications.filter(function (x) { return x.id !== app.id; });
              saveState();
              renderTracker();
              showToast("Application removed.");
            }
          })
        ])
      ]));
    });
  }

  function openTrackerEditor(app) {
    document.getElementById("trackerModalTitle").textContent = app ? "Edit Application" : "Log Application";
    document.getElementById("appIdInput").value = app ? app.id : "";
    document.getElementById("appRoleInput").value = app ? app.role : "";
    document.getElementById("appCompanyInput").value = app ? (app.company || "") : "";
    document.getElementById("appStageInput").value = app ? app.stage : "Applied";
    document.getElementById("appChannelInput").value = app ? app.channel : "Gmail";
    document.getElementById("appFollowUpInput").value = app ? (app.followUpDate || "") : todayIso(7);
    document.getElementById("appContactInput").value = app ? (app.contact || "") : "";
    document.getElementById("appNotesInput").value = app ? (app.notes || "") : "";
    openDialog("trackerModal");
  }

  // ---------- Render: WhatsApp Channels ----------
  function renderWhatsAppChannels() {
    const list = document.getElementById("waChannelsList");
    const hint = document.getElementById("waCountHint");
    clearNode(list);
    hint.textContent = state.channels.length + " saved offline";

    if (state.channels.length === 0) {
      list.appendChild(el("p", { class: "hint", text: "Save your favorite WhatsApp job channel links (https://whatsapp.com/channel/…) on the left." }));
      return;
    }

    state.channels.forEach(function (ch) {
      list.appendChild(el("div", { class: "agent-step-card" }, [
        el("div", { class: "entity-top" }, [
          el("div", {}, [
            el("h4", { text: ch.name }),
            el("p", { class: "hint", text: ch.category + " • " + ch.url })
          ]),
          el("div", { class: "inline-actions" }, [
            el("a", {
              class: "chip-btn primary",
              href: ch.url,
              target: "_blank",
              rel: "noopener noreferrer",
              text: "Open"
            }),
            el("button", {
              type: "button",
              class: "chip-btn danger",
              text: "Remove",
              onClick: function () {
                state.channels = state.channels.filter(function (x) { return x.id !== ch.id; });
                saveState();
                renderWhatsAppChannels();
              }
            })
          ])
        ])
      ]));
    });
  }

  // ---------- Export / Import Backup ----------
  function downloadTextFile(filename, content, mime) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
  }

  function exportCsv() {
    const header = ["Role", "Company", "Stage", "Channel", "Contact", "Follow-Up Date", "Notes"];
    const rows = state.applications.map(function (a) {
      return [a.role, a.company, a.stage, a.channel, a.contact, a.followUpDate, a.notes]
        .map(function (cell) { return "\"" + String(cell || "").replace(/"/g, "\"\"") + "\""; })
        .join(",");
    });
    downloadTextFile("cv-atelier-applications.csv", [header.join(",")].concat(rows).join("\n"), "text/csv;charset=utf-8");
    showToast("CSV exported.");
  }

  // ---------- GitHub Release APK Auto-Link ----------
  function bindGitHubLinks() {
    const host = window.location.hostname || "";
    if (!host.endsWith(".github.io")) return;
    const owner = host.replace(".github.io", "");
    const parts = window.location.pathname.split("/").filter(Boolean);
    const repo = parts.length > 0 ? parts[0] : owner + ".github.io";
    if (!owner || !repo) return;
    const slug = owner + "/" + repo;
    const repoUrl = "https://github.com/" + slug;
    const latestUrl = repoUrl + "/releases/latest";

    const setHref = function (id, url) {
      const node = document.getElementById(id);
      if (node) node.setAttribute("href", url);
    };
    setHref("repoLink", repoUrl);
    setHref("changelogLink", repoUrl + "/blob/main/CHANGELOG.md");
    setHref("securityLink", repoUrl + "/blob/main/SECURITY.md");
    setHref("licenseLink", repoUrl + "/blob/main/LICENSE");
    setHref("apkDownloadRail", latestUrl);
    setHref("apkDownloadTop", latestUrl);

    fetch("https://api.github.com/repos/" + slug + "/releases/latest", {
      headers: { Accept: "application/vnd.github+json" }
    })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (rel) {
        if (!rel || !rel.tag_name) return;
        const assets = Array.isArray(rel.assets) ? rel.assets : [];
        const apk = assets.find(function (a) { return typeof a.name === "string" && a.name.endsWith("-release.apk"); })
          || assets.find(function (a) { return typeof a.name === "string" && a.name.endsWith(".apk"); });
        const url = (apk && apk.browser_download_url) ? apk.browser_download_url : latestUrl;
        setHref("apkDownloadRail", url);
        setHref("apkDownloadTop", url);
        document.getElementById("versionTag").textContent = "Web + Android " + rel.tag_name;
        document.getElementById("apkLabelRail").textContent = "APK " + rel.tag_name;
        document.getElementById("apkLabelTop").textContent = "Get APK " + rel.tag_name;
      })
      .catch(function () {});
  }

  // ---------- Wire Events ----------
  function initEvents() {
    document.querySelectorAll("[data-view]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        switchView(btn.getAttribute("data-view"));
      });
    });
    document.querySelectorAll("[data-close]").forEach(function (btn) {
      btn.addEventListener("click", function () { closeDialog(btn.getAttribute("data-close")); });
    });

    document.getElementById("openWhatsappMobile").addEventListener("click", function () { switchView("whatsapp"); });
    document.getElementById("openBackupBtn").addEventListener("click", function () { openDialog("backupModal"); });
    document.getElementById("openBackupMobile").addEventListener("click", function () { openDialog("backupModal"); });

    // Vault
    document.getElementById("addCvBtn").addEventListener("click", function () { openCvEditor(null); });
    document.getElementById("loadSampleBtn").addEventListener("click", loadSampleCv);
    document.getElementById("vaultSearch").addEventListener("input", renderVault);

    document.getElementById("cvFileInput").addEventListener("change", function (ev) {
      const file = ev.target.files && ev.target.files[0];
      if (!file) return;
      if (!document.getElementById("cvTitleInput").value.trim()) {
        document.getElementById("cvTitleInput").value = file.name.replace(/\.[^.]+$/, "");
      }
      if (file.type === "text/plain" || /\.(txt|md)$/i.test(file.name)) {
        const reader = new FileReader();
        reader.onload = function () {
          const text = String(reader.result || "");
          if (!document.getElementById("cvExperienceInput").value.trim()) {
            document.getElementById("cvExperienceInput").value = text;
          }
          document.getElementById("cvFileInfo").textContent = "Imported text from " + file.name;
        };
        reader.readAsText(file);
      } else {
        putStoredFile(file).then(function (meta) {
          pendingPdfFileMeta = meta;
          document.getElementById("cvFileInfo").textContent = "PDF saved offline: " + meta.name + " (" + formatBytes(meta.size) + ")";
        }).catch(function () {
          showToast("Could not store PDF locally.");
        });
      }
      ev.target.value = "";
    });

    document.getElementById("certFileInput").addEventListener("change", function (ev) {
      const files = Array.from(ev.target.files || []);
      if (!files.length) return;
      Promise.all(files.map(putStoredFile)).then(function (metas) {
        pendingCertMetas = pendingCertMetas.concat(metas);
        renderPendingCerts();
        showToast(metas.length + " certificate file(s) attached.");
      }).catch(function () {
        showToast("Could not attach certificate file.");
      });
      ev.target.value = "";
    });

    document.getElementById("cvForm").addEventListener("submit", function (ev) {
      ev.preventDefault();
      const id = document.getElementById("cvIdInput").value || uid("cv");
      const cv = {
        id: id,
        title: document.getElementById("cvTitleInput").value.trim() || "Untitled CV",
        fullName: document.getElementById("cvFullNameInput").value.trim(),
        contactHeader: document.getElementById("cvContactInput").value.trim(),
        summary: document.getElementById("cvSummaryInput").value.trim(),
        skills: document.getElementById("cvSkillsInput").value.trim(),
        experience: document.getElementById("cvExperienceInput").value.trim(),
        certificatesText: document.getElementById("cvCertsTextInput").value.trim(),
        refereesText: document.getElementById("cvRefereesInput").value.trim(),
        pdfFile: pendingPdfFileMeta,
        certificateFiles: pendingCertMetas.slice(),
        updatedAt: Date.now()
      };
      const idx = state.baseCvs.findIndex(function (c) { return c.id === id; });
      if (idx >= 0) state.baseCvs[idx] = cv;
      else state.baseCvs.unshift(cv);
      saveState();
      closeDialog("cvModal");
      renderVault();
      refreshTailorBaseCvOptions();
      showToast("Master CV saved!");
    });

    // Tailor Studio
    document.getElementById("tailorBaseCvSelect").addEventListener("change", updateSelectedCertsInfo);
    document.getElementById("autoExtractBtn").addEventListener("click", function () { runAutoExtract(false); });
    document.getElementById("clearTailorBtn").addEventListener("click", function () {
      document.getElementById("tailorJobTitle").value = "";
      document.getElementById("tailorCompany").value = "";
      document.getElementById("tailorEmail").value = "";
      document.getElementById("tailorDeadline").value = "";
      document.getElementById("tailorJobDesc").value = "";
      document.getElementById("detectedBanner").classList.add("hidden");
    });
    document.getElementById("tailorJobDesc").addEventListener("paste", function () {
      setTimeout(function () { runAutoExtract(true); }, 60);
    });
    document.getElementById("jobImageInput").addEventListener("change", function (ev) {
      const file = ev.target.files && ev.target.files[0];
      if (!file) return;
      const url = URL.createObjectURL(file);
      const img = document.getElementById("advertImagePreview");
      img.setAttribute("src", url);
      document.getElementById("advertImagePreviewBox").classList.remove("hidden");
      ev.target.value = "";
    });
    document.getElementById("removeAdvertImageBtn").addEventListener("click", function () {
      document.getElementById("advertImagePreviewBox").classList.add("hidden");
      document.getElementById("advertImagePreview").removeAttribute("src");
    });
    document.getElementById("tailorGenerateBtn").addEventListener("click", function () { createVariantFromTailor(false); });
    document.getElementById("runAgentBtn").addEventListener("click", function () { createVariantFromTailor(true); });

    // Variants
    document.getElementById("variantsSearch").addEventListener("input", renderVariants);
    document.getElementById("varSaveBtn").addEventListener("click", function () {
      saveCurrentVariantEdits();
      showToast("Variant updated.");
    });
    document.getElementById("varPrintPdfBtn").addEventListener("click", function () {
      const v = saveCurrentVariantEdits();
      if (v) printDocument(v, true);
    });
    document.getElementById("varGmailBtn").addEventListener("click", function () {
      const v = saveCurrentVariantEdits();
      if (v) { closeDialog("variantModal"); openGmailModal(v); }
    });
    document.getElementById("varWhatsappBtn").addEventListener("click", function () {
      const v = saveCurrentVariantEdits();
      if (v) launchWhatsAppVariant(v);
    });

    // Agent Modal
    document.getElementById("agentPrintBtn").addEventListener("click", function () {
      if (activeAgentContext) printDocument(activeAgentContext, true);
    });
    document.getElementById("agentWaBtn").addEventListener("click", function () {
      if (activeAgentContext) launchWhatsAppVariant(activeAgentContext);
    });
    document.getElementById("agentGmailBtn").addEventListener("click", function () {
      if (activeAgentContext) { closeDialog("agentModal"); openGmailModal(activeAgentContext); }
    });

    // Gmail Modal
    document.getElementById("gmailCopyBtn").addEventListener("click", function () {
      const txt = "Subject: " + document.getElementById("gmailSubjectInput").value + "\n\n" +
        document.getElementById("gmailBodyInput").value;
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(txt).then(function () { showToast("Draft copied!"); });
      }
    });
    document.getElementById("gmailOpenBtn").addEventListener("click", function () {
      const to = document.getElementById("gmailToInput").value.trim();
      const subject = sanitizeHeader(document.getElementById("gmailSubjectInput").value, 180);
      const body = document.getElementById("gmailBodyInput").value;
      const href = "mailto:" + encodeURIComponent(to) +
        "?subject=" + encodeURIComponent(subject) +
        "&body=" + encodeURIComponent(body);
      if (activeGmailContext && activeGmailContext.variant) {
        recordApplication({
          role: activeGmailContext.variant.jobTitle,
          company: activeGmailContext.variant.companyName,
          stage: "Applied",
          channel: activeAgentContext && activeAgentContext.id === activeGmailContext.variant.id ? "Agent" : "Gmail",
          contact: to,
          notes: "Applied via email draft (" + activeGmailContext.variant.matchScore + "% match)."
        });
      } else if (activeGmailContext && activeGmailContext.existingApp) {
        const a = activeGmailContext.existingApp;
        a.followUpDate = todayIso(7);
        a.notes = (a.notes ? a.notes + "\n" : "") + "Follow-up email sent on " + todayIso(0) + ".";
        saveState();
        renderTracker();
      }
      window.location.href = href;
      closeDialog("gmailModal");
      showToast("Email opened & logged in Tracker!");
    });

    // Tracker
    document.getElementById("addApplicationBtn").addEventListener("click", function () { openTrackerEditor(null); });
    document.getElementById("exportCsvBtn").addEventListener("click", exportCsv);
    document.getElementById("trackerSearch").addEventListener("input", renderTracker);
    document.getElementById("trackerStageFilter").addEventListener("change", renderTracker);
    document.getElementById("trackerChannelFilter").addEventListener("change", renderTracker);
    document.getElementById("trackerForm").addEventListener("submit", function (ev) {
      ev.preventDefault();
      recordApplication({
        id: document.getElementById("appIdInput").value || null,
        role: document.getElementById("appRoleInput").value.trim(),
        company: document.getElementById("appCompanyInput").value.trim(),
        stage: document.getElementById("appStageInput").value,
        channel: document.getElementById("appChannelInput").value,
        followUpDate: document.getElementById("appFollowUpInput").value,
        contact: document.getElementById("appContactInput").value.trim(),
        notes: document.getElementById("appNotesInput").value.trim()
      });
      closeDialog("trackerModal");
      showToast("Application saved!");
    });

    // WhatsApp Channels
    document.getElementById("saveWaChannelBtn").addEventListener("click", function () {
      const name = document.getElementById("waChannelName").value.trim() || "WhatsApp Job Channel";
      const category = document.getElementById("waChannelCategory").value.trim() || "Jobs";
      const rawUrl = document.getElementById("waChannelUrl").value.trim();
      const norm = normalizeWhatsAppChannelUrl(rawUrl);
      if (!norm) {
        showToast("Enter a valid https://whatsapp.com/channel/… link.");
        return;
      }
      const dupIdx = state.channels.findIndex(function (c) { return c.url.toLowerCase() === norm.toLowerCase(); });
      const item = { id: dupIdx >= 0 ? state.channels[dupIdx].id : uid("wa"), name: name, category: category, url: norm };
      if (dupIdx >= 0) state.channels[dupIdx] = item;
      else state.channels.unshift(item);
      saveState();
      document.getElementById("waChannelName").value = "";
      document.getElementById("waChannelUrl").value = "";
      renderWhatsAppChannels();
      showToast("Channel saved offline!");
    });

    document.getElementById("parseWaPostBtn").addEventListener("click", function () {
      const raw = document.getElementById("waRawPost").value.trim();
      if (!raw) {
        showToast("Paste a WhatsApp job message first.");
        return;
      }
      const meta = extractJobMeta(raw);
      document.getElementById("tailorJobDesc").value = meta.cleaned;
      document.getElementById("tailorJobTitle").value = meta.role || "";
      document.getElementById("tailorCompany").value = meta.company || "";
      document.getElementById("tailorEmail").value = meta.email || "";
      document.getElementById("tailorDeadline").value = meta.deadline || "";
      switchView("tailor");
      runAutoExtract(true);
      showToast("Cleaned post sent to Tailor Studio!");
    });

    // Backup & Restore
    document.getElementById("exportJsonBtn").addEventListener("click", function () {
      downloadTextFile("cv-atelier-backup-" + todayIso(0) + ".json", JSON.stringify(state, null, 2), "application/json");
      showToast("JSON backup downloaded.");
    });
    document.getElementById("importJsonInput").addEventListener("change", function (ev) {
      const file = ev.target.files && ev.target.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = function () {
        try {
          const imported = JSON.parse(String(reader.result || "{}"));
          state = {
            baseCvs: Array.isArray(imported.baseCvs) ? imported.baseCvs : [],
            variants: Array.isArray(imported.variants) ? imported.variants : [],
            applications: Array.isArray(imported.applications) ? imported.applications : [],
            channels: Array.isArray(imported.channels) ? imported.channels : []
          };
          saveState();
          renderVault();
          renderVariants();
          renderTracker();
          renderWhatsAppChannels();
          refreshTailorBaseCvOptions();
          closeDialog("backupModal");
          showToast("Backup restored!");
        } catch (_e) {
          showToast("Invalid JSON backup file.");
        }
      };
      reader.readAsText(file);
      ev.target.value = "";
    });
    document.getElementById("clearAllDataBtn").addEventListener("click", function () {
      if (!window.confirm("Reset all local CV Atelier web data on this device?")) return;
      state = defaultState();
      saveState();
      if ("indexedDB" in window) indexedDB.deleteDatabase(DB_NAME);
      renderVault();
      renderVariants();
      renderTracker();
      renderWhatsAppChannels();
      refreshTailorBaseCvOptions();
      closeDialog("backupModal");
      showToast("Local data cleared.");
    });
  }

  // ---------- Boot ----------
  initTheme();
  initEvents();
  bindGitHubLinks();
  renderVault();
  refreshTailorBaseCvOptions();
  renderVariants();
  renderTracker();
  renderWhatsAppChannels();

  if ("serviceWorker" in navigator) {
    window.addEventListener("load", function () {
      navigator.serviceWorker.register("sw.js").catch(function () {});
    });
  }
})();
