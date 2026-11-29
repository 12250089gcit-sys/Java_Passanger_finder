/* post.js - create a ride request: search for a match first, otherwise create a new ride */
(async () => {
  const me = await initShell('post'); if (!me) return;
  const type = 'looking';
  let seats = 2;
  const pickup = $('#pickup'), dest = $('#dest'), date = $('#date'), time = $('#time'), err = $('#err');

  const locs = (await api('/locations')).locations.filter(l => ['Town', 'College'].includes(l));
  const locationOptions = locs.map(l => `<option value="${esc(l)}">${esc(l)}</option>`).join('');
  pickup.innerHTML = dest.innerHTML = locationOptions;

  const d = new Date(Date.now() + 30 * 60000);
  const mins = Math.ceil((d.getHours() * 60 + d.getMinutes()) / 5) * 5;
  date.value = mins >= 1440 ? TOMORROW : TODAY; date.min = TODAY;
  time.value = `${pad(Math.floor(mins / 60) % 24)}:${pad(mins % 60)}`;

  function refresh() {
    $('#seats').textContent = seats;
    $('#hint').textContent = type === 'looking'
      ? `Find a taxi with ${seats} available seat${seats > 1 ? 's' : ''}.`
      : `Offer ${seats} free seat${seats > 1 ? 's' : ''} in your taxi.`;
    $('#submitText').textContent = type === 'looking' ? 'Post ride' : 'Offer seats';
  }
  const fail = m => { err.textContent = m; err.classList.remove('hide'); };

  let submitting = false;
  async function submit() {
    if (submitting) return;
    err.classList.add('hide');
    const p = pickup.value, q = dest.value;
    if (!p || !q) return fail('Choose your pickup and destination from the list.');
    if (p === q) return fail('Pickup and destination must be different.');
    if (!date.value || !time.value) return fail('Choose a date and time.');
    const ride = { type, pickup: p, destination: q, date: date.value, time: time.value, seats };
    submitting = true;
    $('#submit').disabled = true;
    try {
      // Workflow: submit -> match found? yes: join an existing ride, no: create a new ride
      const found = (await api('/groups?' + qs({ pickup: p, destination: q, date: date.value, time: time.value,
        seats: type === 'looking' ? seats : 1, type: type === 'looking' ? 'taxi' : 'looking', sort: 'match' }))).groups
        .filter(group => !group.isOwner);
      if (found.length) {
        sessionStorage.setItem('tpf-pending', JSON.stringify(ride));
        location.href = 'rides.html';
      } else {
        await api('/groups', { method: 'POST', body: JSON.stringify(ride) });
        const search = { pickup: p, destination: q, date: date.value };
        try {
          sessionStorage.setItem('tpf-posted-search', JSON.stringify(search));
          localStorage.setItem('tpf-last-ride-search', JSON.stringify(search));
        } catch { /* redirect still works if browser storage is unavailable */ }
        location.href = 'rides.html';
      }
    } catch (e) { submitting = false; $('#submit').disabled = false; fail(e.message); }
  }

  document.addEventListener('click', e => {
    const t = e.target.closest('button'); if (!t) return;
    if (t.id === 'less') { seats = Math.max(1, seats - 1); refresh(); }
    else if (t.id === 'more') { seats = Math.min(3, seats + 1); refresh(); }
    else if (t.id === 'submit') submit();
  });
  sessionStorage.removeItem('tpf-pending');
  pickup.value = 'Town'; dest.value = 'College'; refresh();
})();
