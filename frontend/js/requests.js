/* requests.js - my active requests and history */
(async () => {
  const me = await initShell('requests'); if (!me) return;
  let tab = 'active', data = { active: [], history: [] };

  const bubble = m => m.you && me.photo
    ? `<span class="bub me" title="${esc(m.name)}"><img src="${esc(me.photo)}" alt=""></span>`
    : `<span class="bub ${m.you ? 'me' : ''}" title="${esc(m.name)}">${esc(initials(m.name))}</span>`;

  const card = r => {
    const full = r.seatsLeft === 0;
    return `<div class="card">
      <div class="rb"><span class="badge ${full ? 'full' : ''}"><i class="dot"></i>${r.isOwner ? 'Posted by you' : full ? 'Ride full' : 'Joined ride'} • ${r.taken}/${r.capacity} joined</span>
        <span class="in">${icon('clock')} ${until(r.date, r.time)}</span></div>
      <div class="rr">
        <div class="side"><span class="tile">${icon('pin')}</span><b>${esc(r.pickup)}</b><small>PICKUP</small></div>
        <div class="mid"><span class="time">${r.time}</span></div>
        <div class="side end"><span class="tile">${icon('flag')}</span><b>${esc(r.destination)}</b><small>DROPOFF</small></div></div>
      <div class="share">${r.members.map(bubble).join('')}${'<span class="bub">+</span>'.repeat(r.seatsLeft)}<span class="amt">FARE<b>Not set</b></span></div>
      <div class="acts"><button type="button" data-d="${r.groupId}">${icon('people')}Details</button>
        <button type="button" data-m="${r.id}">${icon('edit')}Modify</button>
        <button type="button" class="x" data-x="${r.id}">${icon('x')}Cancel</button></div></div>`;
  };
  const past = h => `<div class="card"><div class="rb"><b>${esc(h.pickup)} → ${esc(h.destination)}</b>
    <span class="pill ${h.status === 'Completed' ? 'g' : 'r'}">${h.status}</span></div>
    <p class="small mut" style="margin-top:6px">${dayLabel(h.date)} · ${h.time} · Fare not set</p></div>`;

  function render() {
    $$('#tabs button').forEach(b => b.classList.toggle('on', b.dataset.tab === tab));
    $('#na').textContent = data.active.length; $('#nh').textContent = data.history.length;
    const list = data[tab];
    $('#list').innerHTML = list.length ? list.map(tab === 'active' ? card : past).join('')
      : `<div class="emptyState"><span class="emptyIcon">${icon(tab === 'active' ? 'doc' : 'clock')}</span><h3>${tab === 'active' ? 'No active rides' : 'No ride history yet'}</h3><p>${tab === 'active' ? 'Your upcoming ride groups will appear here. Post a ride to get started.' : 'Completed and cancelled rides will appear here.'}</p>${tab === 'active' ? `<a class="emptyAction" href="post.html">Post a ride ${icon('arrow')}</a>` : ''}</div>`;
  }
  async function load() { try { data = await api('/requests'); render(); } catch (e) { toast(e.message); } }

  function modify(id) {
    const r = data.active.find(x => x.id == id); if (!r) return;
    sheet(`<h3 class="h">Modify request</h3>
      ${r.isOwner ? `<label class="l" for="mt">Departure time</label><div class="field"><span data-i="clock"></span><input id="mt" type="time" value="${r.time}"></div>`
        : '<p class="hint">Only the person who posted the ride can change the time.</p>'}
      <label class="l" for="mp">Seats you use</label>
      <div class="field"><span data-i="people"></span><input id="mp" type="number" min="1" max="${r.capacity}" value="${r.passengers}"></div>
      <p class="err hide" id="merr" role="alert"></p>
      <button type="button" class="btn" id="save" style="margin-top:14px">Save changes</button>`);
    $('#save').onclick = async () => {
      try {
        await api('/requests/' + id, { method: 'PUT', body: JSON.stringify({ time: r.isOwner ? $('#mt').value : '', passengers: $('#mp').value }) });
        closeSheet(); toast('Request updated'); load();
      } catch (e) { $('#merr').textContent = e.message; $('#merr').classList.remove('hide'); }
    };
  }

  document.addEventListener('click', async e => {
    const t = e.target.closest('button'); if (!t) return;
    if (t.dataset.tab) { tab = t.dataset.tab; render(); }
    else if (t.dataset.d) showGroup(t.dataset.d);
    else if (t.dataset.m) modify(t.dataset.m);
    else if (t.dataset.x) {
      try { await api('/requests/' + t.dataset.x, { method: 'DELETE' }); toast('Request cancelled'); load(); }
      catch (err) { toast(err.message); }
    }
  });
  load();
  setInterval(load, 10000);
})();
