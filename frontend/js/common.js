/* common.js - helpers shared by every page: API client, header/nav, sheets, toasts, formatting */

const ICONS = {
  car: '<path d="M5 17h14M6 17l1.5-6h9L18 17M4 17v3M20 17v3M8 7l1-2h6l1 2M8.5 14h.01M15.5 14h.01"/>',
  compass: '<circle cx="12" cy="12" r="9"/><path d="M15 9l-2 5-5 1 2-5z"/>',
  bell: '<path d="M6 8a6 6 0 0112 0c0 7 3 8 3 8H3s3-1 3-8M10 20a2 2 0 004 0"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0116 0"/>',
  lock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 018 0v4"/>',
  eye: '<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
  arrow: '<path d="M5 12h14M13 6l6 6-6 6"/>',
  pin: '<path d="M12 21s7-6 7-12a7 7 0 00-14 0c0 6 7 12 7 12z"/><circle cx="12" cy="9" r="2.5"/>',
  flag: '<path d="M5 21V4M5 4h12l-2 4 2 4H5"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  cal: '<rect x="4" y="5" width="16" height="16" rx="2"/><path d="M4 10h16M9 3v4M15 3v4"/>',
  people: '<circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0112 0M16 5a3 3 0 010 6M18 14a6 6 0 013 6"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  plusc: '<circle cx="12" cy="12" r="9"/><path d="M12 8v8M8 12h8"/>',
  doc: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6"/>',
  x: '<path d="M6 6l12 12M18 6L6 18"/>',
  chev: '<path d="M9 6l6 6-6 6"/>',
  out: '<path d="M9 4H5v16h4M16 8l4 4-4 4M20 12H9"/>',
  swap: '<path d="M7 7h12l-3-3M17 17H5l3 3"/>',
  shield: '<path d="M12 3l8 3v6c0 5-4 8-8 9-4-1-8-4-8-9V6z"/><path d="M9 12l2 2 4-4"/>',
  check: '<path d="M5 12l5 5 9-10"/>',
  edit: '<path d="M4 20l1-4L16 5l3 3L8 19zM14 7l3 3"/>',
  cap: '<path d="M2 9l10-5 10 5-10 5zM6 11v5c3 3 9 3 12 0v-5"/>',
  id: '<rect x="3" y="5" width="18" height="14" rx="2"/><circle cx="9" cy="11" r="2"/><path d="M6 16h6M15 10h3M15 14h3"/>',
  mail: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 7l9 6 9-6"/>',
  key: '<circle cx="8" cy="15" r="4"/><path d="M11 12l9-9M16 7l3 3"/>',
  target: '<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/>'
};
const NAV = [['rides', 'car', 'Rides'], ['post', 'plusc', 'Post'], ['requests', 'doc', 'Requests'], ['profile', 'user', 'Profile']];

const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const icon = n => `<svg viewBox="0 0 24 24" aria-hidden="true">${ICONS[n]}</svg>`;
const paint = (root = document) => $$('[data-i]:not([data-p])', root).forEach(e => { e.insertAdjacentHTML('afterbegin', icon(e.dataset.i)); e.dataset.p = 1; });
const isOn = el => el.getAttribute('aria-checked') === 'true';
const setSw = (el, on) => el.setAttribute('aria-checked', String(!!on));
const qs = o => Object.entries(o).filter(([, v]) => v !== undefined && v !== '' && v !== null).map(([k, v]) => k + '=' + encodeURIComponent(v)).join('&');

/* ---------- formatting ---------- */
const pad = n => String(n).padStart(2, '0');
const isoDate = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const TODAY = isoDate(new Date()), TOMORROW = isoDate(new Date(Date.now() + 864e5));
const dayLabel = d => d === TODAY ? 'Today' : d === TOMORROW ? 'Tomorrow' : d;
const initials = n => n.split(/\s+/).map(w => w[0]).slice(0, 2).join('').toUpperCase();
const AV_COLORS = ['#fcdcc6', '#e8e4de', '#c8f2c2'];
const avColor = n => AV_COLORS[n.charCodeAt(0) % 3];
function until(date, time) {
  const mins = Math.round((new Date(`${date}T${time}:00`) - new Date()) / 60000);
  if (mins <= 0) return 'now';
  if (mins < 60) return `in ${mins}m`;
  if (mins < 1440) return `in ${Math.floor(mins / 60)}h ${mins % 60}m`;
  return `${dayLabel(date)} ${time}`;
}

/* ---------- session + API ---------- */
const Auth = {
  get token() { return localStorage.getItem('tpf-token') || sessionStorage.getItem('tpf-token') || ''; },
  save(token, remember) { this.clear(); (remember ? localStorage : sessionStorage).setItem('tpf-token', token); },
  clear() { localStorage.removeItem('tpf-token'); sessionStorage.removeItem('tpf-token'); }
};
const Session = { user: null };

async function api(path, opts = {}) {
  const headers = new Headers(opts.headers || {});
  if (opts.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  if (Auth.token) headers.set('Authorization', `Bearer ${Auth.token}`);
  const response = await fetch('/api' + path, { ...opts, headers });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || `Request failed (${response.status})`);
  return data;
}

/* ---------- toast + sheet ---------- */
let toastTimer;
function toast(msg) {
  const t = $('#toast'); if (!t) return;
  t.textContent = msg; t.classList.add('on');
  clearTimeout(toastTimer); toastTimer = setTimeout(() => t.classList.remove('on'), 2800);
}
function sheet(html) { $('#sheetBody').innerHTML = html; paint($('#sheetBody')); $('#sheet').classList.remove('hide'); }
const closeSheet = () => $('#sheet').classList.add('hide');
const closeBtn = '<button type="button" class="btn" data-close style="margin-top:8px">Close</button>';

/* ---------- notifications (bell) ---------- */
let notes = [], unread = 0;
async function loadNotes() {
  try {
    notes = (await api('/notifications')).notifications;
    const n = notes.filter(x => !x.read).length;
    if (n > unread) toast(notes[0].text);
    unread = n;
    const b = $('#bd'); b.textContent = n; b.classList.toggle('hide', !n);
  } catch { /* offline: try again on the next tick */ }
}
async function openNotes() {
  await loadNotes();
  sheet('<h3 class="h">Notifications</h3>' + (notes.length
    ? notes.map(n => `<div class="nt ${n.read ? '' : 'new'}">${esc(n.text)}<small>${esc(n.at)}</small></div>`).join('')
    : '<div class="empty">No notifications yet.</div>') + closeBtn);
  try { await api('/notifications/read', { method: 'POST' }); unread = 0; loadNotes(); } catch { /* ignore */ }
}

/* ---------- ride details sheet (used by Rides and Requests) ---------- */
async function showGroup(id) {
  try {
    const g = (await api('/groups/' + id)).group;
    sheet(`<h3 class="h">Ride details</h3>
      <div class="route"><span class="a">${esc(g.pickup)}</span><i class="ln"></i><span class="b">${esc(g.destination)}</span></div>
      <p class="small mut" style="margin-bottom:6px">${dayLabel(g.date)} · ${g.time} · ${g.seatsLeft} of ${g.capacity} seats free · Fare arranged by passengers</p>
      ${g.members.map(m => `<div class="mem"><b>${esc(m.name)}</b>${m.you ? ' (you)' : ''}<small>${m.passengers} passenger${m.passengers > 1 ? 's' : ''}${m.contact ? ' · ' + esc(m.contact) : ''}</small></div>`).join('')}
      ${g.isMember ? '' : '<p class="hint" style="margin:10px 0">Contact details are shared once you join this ride.</p>'}${closeBtn}`);
  } catch (e) { toast(e.message); }
}

/* ---------- page shell: header, bottom nav, sheet, toast ---------- */
async function initShell(page, { auth = true } = {}) {
  const app = $('.app');
  if (auth) app.insertAdjacentHTML('afterbegin', `<header>
    <a class="logo" href="rides.html" aria-label="Taxi Passenger Finder home"><img src="assets/taxi-passenger-logo.png" alt="Taxi Passenger Finder logo"></a>
    <div class="t"><h1 class="h">Taxi Passenger Finder</h1></div>
    <button type="button" class="ib" id="bell" aria-label="Notifications"><span data-i="bell"></span><span class="bd hide" id="bd">0</span></button>
    <a class="ib p" href="profile.html" aria-label="Profile" data-i="user"></a></header>`);
  app.insertAdjacentHTML('beforeend', '<div class="sheet hide" id="sheet"><div id="sheetBody"></div></div><div class="toast" id="toast" role="status"></div>');
  if (auth) {
    if (!Auth.token) { location.replace('login.html'); return null; }
    try { Session.user = (await api('/me')).user; } catch (e) { Auth.clear(); location.replace('login.html'); return null; }
    app.insertAdjacentHTML('beforeend', `<nav>${NAV.map(([p, i, label]) => `<a href="${p}.html" class="${p === page ? 'on' : ''}"><span data-i="${i}"></span>${label}</a>`).join('')}</nav>`);
    loadNotes(); setInterval(loadNotes, 8000);
  }
  paint();
  return Session.user;
}

document.addEventListener('click', e => {
  if (e.target.id === 'sheet') return closeSheet();
  const t = e.target.closest('button,a'); if (!t) return;
  if (t.hasAttribute('data-close')) closeSheet();
  else if (t.classList.contains('sw')) { setSw(t, !isOn(t)); t.dispatchEvent(new CustomEvent('toggle')); }
  else if (t.classList.contains('eye')) { const i = t.parentElement.querySelector('input'); i.type = i.type === 'password' ? 'text' : 'password'; }
  else if (t.id === 'bell') openNotes();
});
