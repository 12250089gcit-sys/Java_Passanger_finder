/* rides.js - search, match, sort and join rides */
(async () => {
  const me = await initShell('rides'); if (!me) return;
  let groups = [], type = '', pending = null;
  try { pending = JSON.parse(sessionStorage.getItem('tpf-pending')); } catch { /* none */ }

  const from = $('#from'), to = $('#to'), date = $('#date'), sort = $('#sort'), auto = $('#auto');
  const locs = (await api('/locations')).locations;
  from.innerHTML = to.innerHTML = locs.map(l => `<option>${esc(l)}</option>`).join('');
  from.value = 'College'; to.value = 'Town'; date.value = TODAY; date.min = TODAY;
  setSw(auto, me.autoAlert);
  if (pending) {            // coming from "Post a ride" with matches
    from.value = pending.pickup; to.value = pending.destination; date.value = pending.date;
    type = pending.type === 'looking' ? 'taxi' : 'looking'; sort.value = 'match';
  }
  const seatsNeeded = () => pending && pending.type === 'looking' ? pending.seats : 1;

  async function load() {
    try {
      groups = (await api('/groups?' + qs({ pickup: from.value, destination: to.value, date: date.value, time: pending && pending.time,
        seats: seatsNeeded(), type, sort: sort.value }))).groups;
      render();
    } catch (e) { toast(e.message); }
  }

  function render() {
    $('#dlabel').textContent = dayLabel(date.value) || 'Date';
    $$('.chip[data-type]').forEach(c => c.classList.toggle('on', c.dataset.type === type));
    $('#banner').innerHTML = pending ? '<div class="banner">Match found! Join a ride below, or <button type="button" id="postNew">post yours as a new ride</button></div>' : '';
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
          <button type="button" class="join ${taxi ? '' : 'alt'}" data-j="${g.id}">${taxi ? 'Join' : 'Request'} ${icon('arrow')}</button></div></div>`;
    }).join('') : '<div class="empty">No rides match yet. Try another place, date or filter, or post your own request.</div>';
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
    try {
      await api('/groups', { method: 'POST', body: JSON.stringify(pending) });
      sessionStorage.removeItem('tpf-pending');
      toast('Ride posted. We will notify you when a suitable passenger is found.');
      setTimeout(() => { location.href = 'requests.html'; }, 900);
    } catch (e) { toast(e.message); }
  }

  document.addEventListener('click', e => {
    const t = e.target.closest('button,label'); if (!t) return;
    if (t.dataset.d) showGroup(t.dataset.d);
    else if (t.dataset.j) join(t.dataset.j);
    else if (t.id === 'postNew') postNew();
    else if (t.dataset.type) { type = type === t.dataset.type ? '' : t.dataset.type; load(); }
    else if (t.id === 'swap') { [from.value, to.value] = [to.value, from.value]; load(); }
    else if (t.classList.contains('datepill')) { try { date.showPicker(); } catch { /* browser without showPicker */ } }
  });
  [from, to, date, sort].forEach(el => el.addEventListener('change', load));
  auto.addEventListener('toggle', async () => {
    try { await api('/me/preferences', { method: 'PUT', body: JSON.stringify({ autoAlert: isOn(auto) }) }); toast(isOn(auto) ? 'Auto-alert on' : 'Auto-alert off'); }
    catch (e) { setSw(auto, !isOn(auto)); toast(e.message); }
  });
  load();
  setInterval(load, 10000);   // Refreshes demo data while the page is open.
})();
