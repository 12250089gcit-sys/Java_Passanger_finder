/* post.js - create a ride request: search for a match first, otherwise create a new ride */
(async () => {
  const me = await initShell('post'); if (!me) return;
  let type = 'looking', seats = 2;
  const CORRIDORS = [['Royal Campus Hub', 'Clock Tower'], ['Clock Tower', 'Royal Campus Hub']];
  const pickup = $('#pickup'), dest = $('#dest'), date = $('#date'), time = $('#time'), err = $('#err');

  const locs = (await api('/locations')).locations;
  $('#locs').innerHTML = locs.map(l => `<option value="${esc(l)}">`).join('');
  const canon = v => locs.find(l => l.toLowerCase() === v.trim().toLowerCase());

  const d = new Date(Date.now() + 30 * 60000);
  const mins = Math.ceil((d.getHours() * 60 + d.getMinutes()) / 5) * 5;
  date.value = mins >= 1440 ? TOMORROW : TODAY; date.min = TODAY;
  time.value = `${pad(Math.floor(mins / 60) % 24)}:${pad(mins % 60)}`;

  function setCorridor(i) {
    [pickup.value, dest.value] = CORRIDORS[i];
    $$('#corr .chip').forEach(c => c.classList.toggle('on', +c.dataset.c === i));
  }
  function refresh() {
    $('#seats').textContent = seats;
    $('#hint').textContent = type === 'looking'
      ? `You need ${seats} seat${seats > 1 ? 's' : ''} in a standard 4-seat taxi.`
      : `You have a taxi and ${seats} free seat${seats > 1 ? 's' : ''} to share.`;
    $$('#mode button').forEach(b => b.classList.toggle('on', b.dataset.type === type));
  }
  const fail = m => { err.textContent = m; err.classList.remove('hide'); };

  async function submit() {
    err.classList.add('hide');
    const p = canon(pickup.value), q = canon(dest.value);
    if (!p || !q) return fail('Choose your pickup and destination from the list.');
    if (p === q) return fail('Pickup and destination must be different.');
    if (!date.value || !time.value) return fail('Choose a date and time.');
    const ride = { type, pickup: p, destination: q, date: date.value, time: time.value, seats };
    try {
      // Workflow: submit -> match found? yes: join an existing ride, no: create a new ride
      const found = (await api('/groups?' + qs({ pickup: p, destination: q, date: date.value, time: time.value,
        seats: type === 'looking' ? seats : 1, type: type === 'looking' ? 'taxi' : 'looking', sort: 'match' }))).groups;
      if (found.length) {
        sessionStorage.setItem('tpf-pending', JSON.stringify(ride));
        location.href = 'rides.html';
      } else {
        await api('/groups', { method: 'POST', body: JSON.stringify(ride) });
        toast('Ride posted. We will notify you when a suitable passenger is found.');
        setTimeout(() => { location.href = 'requests.html'; }, 900);
      }
    } catch (e) { fail(e.message); }
  }

  document.addEventListener('click', e => {
    const t = e.target.closest('button'); if (!t) return;
    if (t.dataset.c) setCorridor(+t.dataset.c);
    else if (t.dataset.type) { type = t.dataset.type; refresh(); }
    else if (t.id === 'less') { seats = Math.max(1, seats - 1); refresh(); }
    else if (t.id === 'more') { seats = Math.min(3, seats + 1); refresh(); }
    else if (t.id === 'pick') { pickup.value = ''; pickup.focus(); }
    else if (t.id === 'submit') submit();
  });
  sessionStorage.removeItem('tpf-pending');
  setCorridor(0); refresh();
})();
