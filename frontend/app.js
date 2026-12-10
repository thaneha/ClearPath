const API = (window.CONFIG && window.CONFIG.API_URL || "").replace(/\/$/, "");
const view = document.getElementById("view"), chips = document.getElementById("chips"), q = document.getElementById("q");
let all = [], cat = "", local = null;
const PII = [/\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b/, /\b[A-Za-z]{5}\d{4}[A-Za-z]\b/, /\b\d{9,18}\b/, /[\w.+-]+@[\w-]+\.[\w.]+/];
const PII_MSG = "Please don't type personal numbers (Aadhaar, PAN, account, phone) or e-mail here. Search with plain words, e.g. 'PAN correction'.";
const h = (t, a = {}, ...k) => { const e = document.createElement(t);
  for (const [n, v] of Object.entries(a)) e.setAttribute(n, v); e.append(...k.flat().filter(x => x != null)); return e; };
const brief = g => ({ id: g.id, title: g.title, category: g.category, summary: g.summary, tags: g.tags, last_verified: g.last_verified });
const low = x => JSON.stringify(x || "").toLowerCase();
function score(g, toks) {
  const f = [[g.title, 5], [g.tags, 3], [g.summary, 2], [g.steps, 1], [g.problems, 1], [g.documents, 1], [g.overview, 1]]; let t = 0;
  for (const k of toks) { const s = f.reduce((a, [x, w]) => a + (low(x).includes(k) ? w : 0), 0); if (!s) return 0; t += s; }
  return t;
}
async function localApi(path) {                       // used when no API_URL, or the API cannot be reached
  if (!local) { const r = await fetch("guides.json", { cache: "no-cache" }); if (!r.ok) throw new Error("Could not load guides."); local = await r.json(); }
  const u = new URL(path, "http://x");
  if (u.pathname === "/guides") return { guides: local.map(brief) };
  if (u.pathname.startsWith("/guides/")) { const g = local.find(x => x.id === decodeURIComponent(u.pathname.slice(8))); if (!g) throw new Error("Guide not found"); return g; }
  const text = (u.searchParams.get("q") || "").slice(0, 100);
  if (PII.some(p => p.test(text))) throw new Error(PII_MSG);
  const toks = (text.toLowerCase().match(/[a-z0-9]{2,}/g) || []).slice(0, 8);
  return { results: toks.length ? local.map(g => [score(g, toks), g]).filter(x => x[0] > 0).sort((a, b) => b[0] - a[0]).map(x => brief(x[1])) : [] };
}
async function api(path) {
  if (API) { try { const r = await fetch(API + path); const d = await r.json().catch(() => ({}));
      if (!r.ok) { const e = new Error(d.error || "Request failed"); e.fromApi = true; throw e; } return d;
    } catch (e) { if (e.fromApi) throw e; } }       // network error: fall back to local data
  return localApi(path);
}
const verified = d => h("span", { class: "badge" + (d ? "" : " old") }, d ? "Last verified " + d : "Not yet reviewed against official site");
const show = (...n) => view.replaceChildren(...n);
const sec = (title, ...k) => h("section", { class: "sec", id: "s-" + title.split(" ")[0].toLowerCase() }, h("h3", {}, title), ...k);
const bullets = a => h("ul", {}, (a || []).map(x => h("li", {}, x)));

function cards(list, heading) {
  if (!list.length) return show(heading, h("p", {}, "No guides found. Try simpler words like “PAN”, “bank” or “Aadhaar”."));
  show(heading, ...list.map(g => h("article", { class: "card" }, h("span", { class: "badge" }, g.category), " ", verified(g.last_verified),
    h("h3", {}, h("a", { href: "#/g/" + encodeURIComponent(g.id) }, g.title)), h("p", {}, g.summary))));
}
const safeUrl = u => { try { const x = new URL(u); return x.protocol === "https:" ? x.href : null; } catch { return null; } };

function formMock(sf) {
  let filled = false;
  const body = h("div", { class: "fm-body" }), btn = h("button", { type: "button", class: "chip", "aria-pressed": "false" });
  const draw = () => {
    body.replaceChildren(...sf.fields.map((f, i) => h("div", { class: "fm-row" }, h("span", { class: "num" }, String(i + 1)),
      h("div", { class: "fm-main" }, h("div", { class: "fm-label" }, f.l + (f.req ? " *" : "")),
        h("div", { class: "fm-input" + (filled ? " filled" : "") }, filled ? f.ex : "✎ " + f.h)))));
    btn.textContent = filled ? "Show blank form" : "Show filled example"; btn.setAttribute("aria-pressed", String(filled));
  };
  btn.onclick = () => { filled = !filled; draw(); }; draw();
  return h("section", { class: "formmock", id: "sf-" + sf.id },
    h("div", { class: "fm-bar" }, "SAMPLE (not the official form) · " + sf.title), h("p", { class: "small" }, sf.note), btn, body,
    h("p", { class: "small" }, "* = required"), h("h4", {}, "Field by field: what to write"),
    h("ol", {}, sf.fields.map(f => h("li", {}, h("strong", {}, f.l + ": "), h("em", {}, f.ex), " – " + f.h + ". ", f.x ? h("span", { class: "warn" }, "⚠ " + f.x) : null))));
}

function jumpBar(sfs) {
  const items = [["Steps", "s-step"], [sfs.length ? "📄 Sample forms (" + sfs.length + ")" : "", "s-sample"], ["Problems", "s-common"], ["Official links", "s-official"]];
  return h("nav", { class: "jump", "aria-label": "Jump to section" }, items.filter(i => i[0]).map(([t, id]) => {
    const b = h("button", { type: "button", class: "chip" }, t); b.onclick = () => document.getElementById(id) && document.getElementById(id).scrollIntoView({ behavior: "smooth" }); return b; }));
}
async function formsLibrary() {
  chips.hidden = true; if (!all.length) all = (await api("/guides")).guides;
  const full = await Promise.all(all.map(g => api("/guides/" + encodeURIComponent(g.id))));
  show(h("h2", {}, "Sample forms library"), h("p", { class: "small" }, "Illustrative mock-ups with fictional data. Tap a form to see how it looks, a filled example and what to write in each box."),
    ...full.flatMap(g => (g.sample_forms || []).map(sf => h("details", { class: "card" }, h("summary", {}, sf.title + " · " + g.category),
      formMock(sf), h("p", {}, h("a", { href: "#/g/" + encodeURIComponent(g.id) }, "Open the full “" + g.title + "” guide →"))))));
}
function detail(g) {
  const key = "chk:" + g.id, saved = JSON.parse(localStorage.getItem(key) || "{}"), o = g.overview || {}, sfs = g.sample_forms || [];
  show(h("a", { href: "#/" }, "← All guides"), h("h2", {}, g.title), h("p", {}, g.summary), verified(g.last_verified), jumpBar(sfs),
    o.what ? sec("What is this?", h("p", {}, o.what), h("p", {}, h("strong", {}, "Who needs it: "), o.who),
      h("p", {}, h("strong", {}, "Time: "), o.time, " ", h("strong", {}, "Cost: "), o.cost)) : null,
    o.how_it_works ? sec("How it works (the big picture)", h("ol", {}, o.how_it_works.map(x => h("li", {}, x)))) : null,
    g.before_you_start ? sec("Before you start", bullets(g.before_you_start)) : null,
    sec("Step by step", h("ol", { class: "steps" }, g.steps.map(s => h("li", {}, h("strong", {}, s.t), h("p", {}, s.d),
      s.why ? h("p", { class: "why" }, "💡 Why: " + s.why) : null, s.watch ? h("p", { class: "watch" }, "⚠ Watch out: " + s.watch) : null)))),
    sec("Document checklist", h("ul", { class: "nolist" }, (g.documents || []).map((d, i) => {
      const c = h("input", { type: "checkbox" }); c.checked = !!saved[i];
      c.onchange = () => { saved[i] = c.checked; localStorage.setItem(key, JSON.stringify(saved)); };
      return h("li", {}, h("label", {}, c, d)); }))),
    sec("Filling the form: tips", bullets(g.form_tips)),
    sfs.length ? sec("Sample forms (how it looks and a filled example)", ...sfs.map(formMock)) : null,
    g.after ? sec("After you finish", bullets(g.after)) : null,
    sec("Common problems and fixes", ...g.problems.map(p => h("details", {}, h("summary", {}, p.q), h("p", {}, p.a)))),
    sec("Official websites", h("ul", {}, g.official_links.map(l => { const u = safeUrl(l.url); if (!u) return null;
      const sf = sfs.find(s => s.links.includes(l.url)), b = sf ? h("button", { type: "button", class: "chip" }, "See sample form ↓") : null;
      if (b) b.onclick = () => document.getElementById("sf-" + sf.id).scrollIntoView({ behavior: "smooth" });
      return h("li", {}, h("a", { href: u, target: "_blank", rel: "noopener noreferrer" }, l.label + " ↗"), " ", h("small", {}, new URL(u).hostname), " ", b); }))));
  scrollTo(0, 0);
}
function drawChips() {
  chips.replaceChildren(...["", ...new Set(all.map(g => g.category))].map(c => {
    const b = h("button", { type: "button", class: "chip", "aria-pressed": String(c === cat) }, c || "All");
    b.onclick = () => { cat = c; drawChips(); cards(all.filter(g => !cat || g.category === cat)); }; return b; }));
}
async function route() {                               // the URL hash is the single source of truth
  const g = location.hash.match(/^#\/g\/(.+)$/), s = location.hash.match(/^#\/s\/(.*)$/);
  try {
    if (location.hash === "#/forms") return formsLibrary();
    if (g) { chips.hidden = true; return detail(await api("/guides/" + g[1])); }
    chips.hidden = true;
    if (s) { const text = decodeURIComponent(s[1]); q.value = text;
      const r = (await api("/search?q=" + encodeURIComponent(text))).results;
      return cards(r, h("p", { class: "small" }, r.length + " result(s) for “" + text + "” · ", h("a", { href: "#/" }, "clear search"))); }
    chips.hidden = false; q.value = "";
    if (!all.length) all = (await api("/guides")).guides;
    drawChips(); cards(all.filter(x => !cat || x.category === cat));
  } catch (e) { show(h("p", { role: "alert", class: "warn" }, e.message)); }
}
function go() { const t = q.value.trim(), nh = t ? "#/s/" + encodeURIComponent(t) : "#/";
  if (location.hash === nh) route(); else location.hash = nh; }
document.getElementById("sf").onsubmit = ev => { ev.preventDefault(); go(); };
addEventListener("hashchange", route); route();
