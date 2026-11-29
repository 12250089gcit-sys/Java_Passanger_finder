/* rides.js - search, match, sort and join rides */
(async () => {
  const me = await initShell('rides'); if (!me) return;
  let groups = [], type = '', pending = null, postedSearch = null, rememberedSearch = null;
  try { pending = JSON.parse(sessionStorage.getItem('tpf-pending')); } catch { /* none */ }
  try { postedSearch = JSON.parse(sessionStorage.getItem('tpf-posted-search')); } catch { /* none */ }
  try { rememberedSearch = JSON.parse(localStorage.getItem('tpf-last-ride-search')); } catch { /* none */ }
  sessionStorage.removeItem('tpf-posted-search');

  const from = $('#from'), to = $('#to'), date = $('#date'), sort = $('#sort');
  const locs = (await api('/locations')).locations;
  const locationOptions = `<option value="*">All locations</option>${locs.map(l => `<option value="${esc(l)}">${esc(l)}</option>`).join('')}`;
  from.innerHTML = to.innerHTML = locationOptions;
  from.value = '*'; to.value = '*'; date.value = ''; date.min = TODAY;
  if (!pending && !postedSearch && rememberedSearch) {
    if (rememberedSearch.pickup) from.value = rememberedSearch.pickup;
    if (rememberedSearch.destination) to.value = rememberedSearch.destination;
    if (rememberedSearch.date) date.value = rememberedSearch.date;
  }
  if (pending) {            // coming from "Post a ride" with matches
    from.value = pending.pickup; to.value = pending.destination; date.value = pending.date;
    type = pending.type === 'looking' ? 'taxi' : 'looking'; sort.value = 'match';
  }
  if (postedSearch) {
    from.value = postedSearch.pickup; to.value = postedSearch.destination; date.value = postedSearch.date;
  }
  const rememberSearch = () => {
    try { localStorage.setItem('tpf-last-ride-search', JSON.stringify({ pickup: from.value, destination: to.value, date: date.value })); }
    catch { /* ride listing still works if storage is unavailable */ }
  };
  if (postedSearch) rememberSearch();
  const seatsNeeded = () => pending && pending.type === 'looking' ? pending.seats : 1;

  async function load() {
    try {
      groups = (await api('/groups?' + qs({ pickup: from.value, destination: to.value, date: date.value, time: pending && pending.time,
        seats: seatsNeeded(), type, sort: sort.value }))).groups.filter(g => !pending || !g.isOwner);
      render();
    } catch (e) { toast(e.message); }
  }

  function render() {
    $('#dlabel').textContent = dayLabel(date.value) || 'All dates';
    $('#banner').innerHTML = pending
      ? '<div class="banner">Match found! Join a ride below, or <button type="button" id="postNew">post yours as a new ride</button></div>'
      : postedSearch ? '<div class="banner">Your ride was posted and is shown below.</div>' : '';
    $('#count').textContent = `Available departures (${groups.length})`;
    $('#list').innerHTML = groups.length ? groups.map(g => {
      const low = g.seatsLeft === 1, taxi = g.type === 'taxi';
      return `<div class="card ride">
        <div class="top"><button type="button" class="who" data-d="${g.id}">
          <span class="av" style="background:${avColor(g.owner)}">${esc(initials(g.owner))}</span>
          <span class="nm">${esc(g.owner)}${g.ownerVerified ? ` <span class="vf">${icon('shield')}</span>` : ''}<small>Departs ${g.time}${g.date !== TODAY ? ' · ' + dayLabel(g.date) : ''}</small></span></button>
          <span class="seat ${low ? 'low' : ''}"><i class="dot"></i>${low ? '1 seat left' : g.seatsLeft + ' seats'}</span></div>
        <div class="route"><span class="a">${esc(g.pickup)}</span><i class="ln">${icon(taxi ? 'car' : 'people')}</i><span class="b">${esc(g.destination)}</span></div>
        <div class="rb"><div class="price">Seat sharing<small>fare agreed directly</small></div>
          ${g.isOwner ? '<span class="ownTag">Your ride</span>' : `<button type="button" class="join ${taxi ? '' : 'alt'}" data-j="${g.id}">${taxi ? 'Join' : 'Request'} ${icon('arrow')}</button>`}</div></div>`;
    }).join('') : `<div class="emptyState"><span class="emptyIcon">${icon('car')}</span><h3>No matching rides</h3><p>There are no departures for this route and date yet. Change your search or post a ride to find fellow travellers.</p><a class="emptyAction" href="post.html">Post a ride ${icon('arrow')}</a></div>`;
  }

  async function join(id) {
    try {
      await api(`/groups/${id}/join`, { method: 'POST', body: JSON.stringify({ passengers: seatsNeeded() }) });
      sessionStorage.removeItem('tpf-pending');
      toast('You joined the ride');
      setTimeout(() => { location.href = 'requests.html'; }, 700);
    } catch (e) { toast(e.message); }
  }

  async function postNew() {
    if (postNew.busy) return;
    postNew.busy = true;
    try {
      await api('/groups', { method: 'POST', body: JSON.stringify(pending) });
      sessionStorage.removeItem('tpf-pending');
      const search = { pickup: pending.pickup, destination: pending.destination, date: pending.date };
      try {
        sessionStorage.setItem('tpf-posted-search', JSON.stringify(search));
        localStorage.setItem('tpf-last-ride-search', JSON.stringify(search));
      } catch { /* redirect still works if browser storage is unavailable */ }
      location.href = 'rides.html';
    } catch (e) { postNew.busy = false; toast(e.message); }
  }

  document.addEventListener('click', e => {
    const t = e.target.closest('button,label'); if (!t) return;
    if (t.dataset.d) showGroup(t.dataset.d);
    else if (t.dataset.j) join(t.dataset.j);
    else if (t.id === 'postNew') postNew();
    else if (t.id === 'swap') { [from.value, to.value] = [to.value, from.value]; rememberSearch(); load(); }
    else if (t.classList.contains('datepill')) { try { date.showPicker(); } catch { /* browser without showPicker */ } }
  });
  [from, to, date].forEach(el => el.addEventListener('change', () => { rememberSearch(); load(); }));
  sort.addEventListener('change', load);
  load();
  setInterval(load, 10000);   // Refreshes ride data while the page is open.
})();
