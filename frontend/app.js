const API = (window.PAGETRAIL_API || "").replace(/\/$/, "") + "/api/v1";
const $ = s => document.querySelector(s);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const fmt = iso => iso ? new Date(iso).toLocaleString("en-GB", {day:"2-digit",month:"short",hour:"2-digit",minute:"2-digit",second:"2-digit"}) : "-";
let secondsPerDay = 86400, members = [], currentBook = null;

async function api(path, opts = {}) {
  const res = await fetch(API + path, {headers: {"Content-Type": "application/json"}, ...opts});
  if (res.status === 204) return null;
  const body = await res.json().catch(() => null);
  if (!res.ok) {
    const fields = body?.fieldErrors ? " — " + Object.entries(body.fieldErrors).map(([k, v]) => `${k}: ${v}`).join(", ") : "";
    throw new Error(`${body?.code || res.status}: ${body?.detail || res.statusText}${fields}`);
  }
  return body;
}
function toast(msg, cls = "") {
  const t = document.createElement("div"); t.className = "toast " + cls; t.textContent = msg;
  $("#toasts").appendChild(t); setTimeout(() => t.remove(), 5000);
}
const run = fn => async (...a) => { try { await fn(...a); } catch (e) { toast(e.message, "err"); } };

// ---------- colours: each book gets a stable spine colour from its ISBN ----------
function spineColor(isbn) {
  let h = 0; for (const c of isbn) h = (h * 31 + c.charCodeAt(0)) % 360;
  return `hsl(${h} 42% 38%)`;
}

// ---------- tabs ----------
function switchTab(tab) {
  document.querySelectorAll("nav button").forEach(x => x.classList.toggle("active", x.dataset.tab === tab));
  document.querySelectorAll(".panel").forEach(p => p.classList.toggle("hidden", p.id !== "tab-" + tab));
}
document.querySelectorAll("nav button").forEach(b => b.onclick = () => { switchTab(b.dataset.tab); refresh(b.dataset.tab); });
const activeTab = () => document.querySelector("nav button.active").dataset.tab;

// ---------- stats ----------
async function loadStats() {
  const s = await api("/stats"); secondsPerDay = s.secondsPerDay;
  const items = [["Books", s.books], ["Copies", s.copies], ["On shelf", s.availableCopies], ["Members", s.members],
    ["Active loans", s.activeLoans], ["Overdue", s.overdueLoans], ["Waiting", s.waitingReservations], ["Holds ready", s.readyHolds]];
  $("#stats").innerHTML = items.map(([k, v]) => `<div class="stat"><b>${v}</b><span>${k}</span></div>`).join("") +
    `<div class="stat"><b>${secondsPerDay === 86400 ? "real" : secondsPerDay + "s"}</b><span>1 library day</span></div>`;
}

// ---------- shelf ----------
async function loadShelf() {
  const q = encodeURIComponent($("#q").value), g = encodeURIComponent($("#genre").value);
  const page = await api(`/books?q=${q}&genre=${g}`);
  const detailed = await Promise.all(page.content.map(b => api("/books/" + b.id)));
  $("#shelf").innerHTML = detailed.map(b => `
    <div class="spine" style="background:${spineColor(b.isbn)}" data-id="${b.id}" title="${esc(b.title)} — ${b.availableCopies}/${b.totalCopies} on shelf">
      ${b.waitlistLength ? `<span class="wl">${b.waitlistLength} waiting</span>` : ""}
      <div class="t">${esc(b.title)}</div><div class="a">${esc(b.author)}</div>
      <div class="dots">${b.copies.map(c => `<span class="dot ${c.status}" title="#${c.id} ${c.barcode}: ${c.status}"></span>`).join("")}</div>
    </div>`).join("") || `<p class="muted">No books match.</p>`;
  document.querySelectorAll(".spine").forEach(s => s.onclick = () => openBorrow(detailed.find(b => b.id == s.dataset.id)));
}
async function loadGenres() {
  const genres = await api("/books/genres");
  $("#genre").innerHTML = `<option value="">All genres</option>` + genres.map(g => `<option>${esc(g)}</option>`).join("");
}
$("#q").oninput = () => { clearTimeout(window._qt); window._qt = setTimeout(run(loadShelf), 250); };
$("#genre").onchange = run(loadShelf);
$("#btnNewBook").onclick = () => $("#bookForm").classList.toggle("hidden");
$("#bookForm").onsubmit = run(async e => {
  e.preventDefault();
  const f = Object.fromEntries(new FormData(e.target));
  f.publishedYear = f.publishedYear ? +f.publishedYear : null; f.initialCopies = +f.initialCopies;
  await api("/books", {method: "POST", body: JSON.stringify(f)});
  toast("Book catalogued"); e.target.reset(); loadShelf(); loadGenres();
});

// ---------- borrow dialog ----------
async function openBorrow(book) {
  currentBook = book;
  members = await api("/members");
  $("#borrowTitle").innerHTML = `${esc(book.title)} <small>${book.availableCopies}/${book.totalCopies} on shelf · copies: ${
    book.copies.map(c => `<a href="#" class="pp" data-c="${c.id}">#${c.id}</a>`).join(" ")}</small>`;
  $("#borrowMember").innerHTML = members.map(m => `<option value="${m.id}">${esc(m.fullName)} — ${m.tier} (${m.openLoans}/${m.loanLimit})</option>`).join("");
  document.querySelectorAll(".pp").forEach(a => a.onclick = ev => { ev.preventDefault(); $("#borrowDlg").close(); showPassport(a.dataset.c); });
  $("#borrowDlg").returnValue = ""; $("#borrowDlg").showModal();
}
$("#borrowDlg").addEventListener("close", run(async () => {
  const action = $("#borrowDlg").returnValue, memberId = +$("#borrowMember").value;
  if (!currentBook || action === "cancel" || !action) return;
  const body = JSON.stringify({memberId, bookId: currentBook.id});
  if (action === "borrow") { const l = await api("/loans", {method: "POST", body}); toast(`Loan #${l.id}: copy ${l.barcode}, due ${fmt(l.dueAt)}`); }
  else { await api("/reservations", {method: "POST", body}); toast("Joined the waitlist"); }
  refresh();
}));

// ---------- members ----------
async function loadMembers() {
  members = await api("/members");
  const notifs = await Promise.all(members.map(m => api(`/members/${m.id}/notifications`)));
  $("#members").innerHTML = members.map((m, i) => `
    <div class="card member">
      <b>${esc(m.fullName)}</b> <span class="tier ${m.tier}">${m.tier}</span>
      <div class="muted">${esc(m.email)}</div>
      <div class="gauge"><i style="width:${m.trustScore}%;background:${m.trustScore >= 80 ? "#c49a1d" : m.trustScore >= 40 ? "#8a95a3" : "#a0612f"}"></i></div>
      Trust <b>${m.trustScore}</b>/100 · holding ${m.openLoans}/${m.loanLimit}
      ${m.unreadNotifications ? ` · <a href="#" data-read="${m.id}">${m.unreadNotifications} unread</a>` : ""}
      <div class="notifs">${notifs[i].map(n => `<div class="${n.read ? "" : "unread"}">${esc(n.message)} <small>${fmt(n.createdAt)}</small></div>`).join("") || "<span class='muted'>No notifications</span>"}</div>
    </div>`).join("");
  document.querySelectorAll("[data-read]").forEach(a => a.onclick = run(async ev => {
    ev.preventDefault(); await api(`/members/${a.dataset.read}/notifications/read`, {method: "POST"}); loadMembers();
  }));
}
$("#memberForm").onsubmit = run(async e => {
  e.preventDefault();
  await api("/members", {method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(e.target)))});
  toast("Member added"); e.target.reset(); loadMembers();
});

// ---------- loans (with live countdown in library days) ----------
async function loadLoans() {
  const loans = await api("/loans?status=" + $("#loanFilter").value);
  $("#loans").innerHTML = loans.map(l => `
    <tr><td>${l.id}</td><td>${esc(l.bookTitle)}</td><td><a href="#" data-pp="${l.copyId}">${l.barcode}</a></td><td>${esc(l.memberName)}</td>
      <td>${l.returnedAt ? fmt(l.dueAt) : `<span class="countdown" data-due="${l.dueAt}"></span>`}</td>
      <td><span class="badge ${l.status}">${l.status}</span>${l.renewCount ? ` <small>↻${l.renewCount}</small>` : ""}</td>
      <td>${+l.fine ? l.fine + " TL" : ""}</td>
      <td>${l.status !== "RETURNED" ? `<button class="sm" data-ret="${l.id}">Return</button> <button class="sm ghost" data-ren="${l.id}">Renew</button>` : ""}</td></tr>`).join("")
    || `<tr><td colspan="8" class="muted">No loans</td></tr>`;
  document.querySelectorAll("[data-ret]").forEach(b => b.onclick = run(async () => {
    const l = await api(`/loans/${b.dataset.ret}/return`, {method: "POST"});
    toast(+l.fine ? `Returned late — fine ${l.fine} TL` : "Returned on time"); refresh();
  }));
  document.querySelectorAll("[data-ren]").forEach(b => b.onclick = run(async () => {
    const l = await api(`/loans/${b.dataset.ren}/renew`, {method: "POST"}); toast("Renewed until " + fmt(l.dueAt)); refresh();
  }));
  document.querySelectorAll("[data-pp]").forEach(a => a.onclick = ev => { ev.preventDefault(); showPassport(a.dataset.pp); });
  tick();
}
$("#loanFilter").onchange = run(loadLoans);
function tick() {
  document.querySelectorAll(".countdown").forEach(el => {
    const ms = new Date(el.dataset.due) - Date.now(), days = Math.abs(ms) / 1000 / secondsPerDay;
    el.classList.toggle("late", ms < 0);
    el.textContent = (ms < 0 ? "late " : "") + days.toFixed(1) + " library days" + (ms < 0 ? "" : " left");
  });
  $("#clock").textContent = new Date().toLocaleTimeString("en-GB");
}
setInterval(tick, 1000);

// ---------- waitlist ----------
async function loadReservations() {
  const rs = await api("/reservations");
  $("#reservations").innerHTML = rs.map(r => `
    <tr><td>${r.id}</td><td>${esc(r.bookTitle)}</td><td>${esc(r.memberName)}</td><td><span class="badge ${r.status}">${r.status}</span></td>
    <td>${r.holdBarcode || ""}</td><td>${fmt(r.holdExpiresAt)}</td>
    <td>${r.status === "READY" ? `<button class="sm" data-pick="${r.id}" data-m="${r.memberId}" data-b="${r.bookId}">Pick up</button> ` : ""}<button class="sm ghost" data-cancel="${r.id}">Cancel</button></td></tr>`).join("")
    || `<tr><td colspan="7" class="muted">Nobody is waiting</td></tr>`;
  document.querySelectorAll("[data-pick]").forEach(b => b.onclick = run(async () => {
    await api("/loans", {method: "POST", body: JSON.stringify({memberId: +b.dataset.m, bookId: +b.dataset.b})}); toast("Held copy picked up"); refresh();
  }));
  document.querySelectorAll("[data-cancel]").forEach(b => b.onclick = run(async () => {
    await api(`/reservations/${b.dataset.cancel}`, {method: "DELETE"}); toast("Reservation cancelled"); refresh();
  }));
}

// ---------- book passport ----------
async function showPassport(copyId) {
  switchTab("passport");
  $("#copyId").value = copyId;
  const p = await api(`/copies/${copyId}/passport`).catch(e => { toast(e.message, "err"); return null; });
  if (!p) return;
  $("#passport").innerHTML = `
    <div class="card"><h3>📘 ${esc(p.bookTitle)} <small>${esc(p.author)}</small></h3>
      Copy <b>${p.copy.barcode}</b> · status <span class="badge">${p.copy.status}</span> ·
      borrowed <b>${p.copy.timesBorrowed}</b>× by <b>${p.distinctReaders}</b> reader(s) · <b>${p.totalDaysOnLoan}</b> library days away from the shelf</div>
    <div class="card"><h3>Journey</h3><div class="timeline">${p.journey.map(e =>
      `<div><code>${e.routingKey}</code> <small>${fmt(e.occurredAt)}</small><br>${esc(e.summary)}</div>`).join("") || "<span class='muted'>No events yet</span>"}</div></div>`;
}
$("#btnPassport").onclick = () => $("#copyId").value && showPassport($("#copyId").value);

// ---------- message pipeline ----------
const QDESC = {"q.notifications": "loan.* · reservation.* · member.tier-changed", "q.trust-score": "loan.returned · loan.overdue",
  "q.waitlist": "loan.returned · copy.added · reservation.expired/cancelled", "q.audit": "# (everything)",
  "q.delay.due-soon": "parking: due-soon reminders (TTL)", "q.delay.due": "parking: due dates (TTL)", "q.delay.hold": "parking: hold expiry (TTL)", "q.timers": "expired timers (dead-lettered from q.delay.*)", "q.dead-letters": "failed after 3 attempts"};
async function loadPipeline() {
  const qs = await api("/messaging/queues");
  $("#topology").innerHTML = qs.map(q => `<div class="q ${q.queue === "q.dead-letters" ? "dead" : ""} ${q.reachable ? "" : "down"}">
    <b>${q.queue}</b><div class="n">${q.messages}</div><small>${q.consumers} consumer(s)<br>${QDESC[q.queue] || ""}</small></div>`).join("");
}
$("#btnPoison").onclick = run(async () => { await api("/messaging/poison", {method: "POST"}); toast("Poison message sent", "note"); setTimeout(loadPipeline, 3500); });

// ---------- live event stream (Server-Sent Events) ----------
function addFeed(e, prepend = true) {
  const li = document.createElement("li");
  li.className = e.routingKey.split(".")[0] + (/overdue|expired|poison/i.test(e.routingKey + e.summary) ? " bad" : "");
  li.innerHTML = `<time>${fmt(e.occurredAt)}</time><code>${esc(e.routingKey)}</code><br>${esc(e.summary)}`;
  prepend ? $("#feed").prepend(li) : $("#feed").append(li);
  while ($("#feed").children.length > 60) $("#feed").lastChild.remove();
}
function connectStream() {
  const es = new EventSource(API + "/events/stream");
  es.onopen = () => { $("#conn").textContent = "● live"; $("#conn").className = "conn on"; };
  es.onerror = () => { $("#conn").textContent = "● reconnecting"; $("#conn").className = "conn off"; };
  es.addEventListener("library-event", m => { addFeed(JSON.parse(m.data)); clearTimeout(window._rt); window._rt = setTimeout(() => refresh(), 400); });
  es.addEventListener("notification", m => { const n = JSON.parse(m.data); toast(`🔔 ${n.memberName}: ${n.message}`, "note"); });
}

// ---------- refresh ----------
async function refresh(tab = activeTab()) {
  try {
    await loadStats();
    ({shelf: loadShelf, members: loadMembers, loans: loadLoans, waitlist: loadReservations, pipeline: loadPipeline,
      passport: async () => $("#copyId").value && showPassport($("#copyId").value)})[tab]?.();
  } catch (e) { toast(e.message, "err"); }
}
(async () => {
  await refresh(); loadGenres().catch(() => {});
  (await api("/events").catch(() => [])).forEach(e => addFeed(e, false));
  connectStream();
})();
