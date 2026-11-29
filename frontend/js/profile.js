/* profile.js - profile, preferences, password, photo, log out */
(async () => {
  let me = await initShell('profile'); if (!me) return;
  const COP = { coed: ['Co-ed', 'Any / Co-ed groups'], women: ['Women only', 'Rides with women only'], men: ['Men only', 'Rides with men only'] };
  const YEARS = { 1: '1st Year', 2: '2nd Year', 3: '3rd Year', 4: '4th Year', 5: '5th Year', 6: '6th Year' };

  function fill() {
    $('#photo').innerHTML = me.photo ? `<img src="${esc(me.photo)}" alt="Your photo">` : esc(initials(me.name));
    $('#pname').textContent = me.name;
    $('#psub').textContent = [me.programme, YEARS[me.year]].filter(Boolean).join(' • ') || me.contact;
    setSw($('#alerts'), me.alerts);
    $('#coptag').textContent = COP[me.coPassenger][0]; $('#copsub').textContent = COP[me.coPassenger][1];
    $('#inst').textContent = me.institution;
    $('#recoveryEmailLabel').textContent = me.email || 'Add an email for password resets';
  }
  async function save(prefs) {
    try { me = (await api('/me/preferences', { method: 'PUT', body: JSON.stringify(prefs) })).user; fill(); }
    catch (e) { toast(e.message); fill(); }
  }

  $('#alerts').addEventListener('toggle', () => { save({ alerts: isOn($('#alerts')) }); toast(isOn($('#alerts')) ? 'Ride alerts on' : 'Ride alerts off'); });

  $('#cop').onclick = () => {
    sheet('<h3 class="h">Co-passenger filter</h3><p class="hint">Only show rides whose passengers match your choice.</p>' +
      Object.entries(COP).map(([k, [label, sub]]) => `<button type="button" class="opt ${k === me.coPassenger ? 'on' : ''}" data-cop="${k}"><span>${label}<small class="mut" style="display:block;font-weight:500">${sub}</small></span></button>`).join('') + closeBtn);
    $$('[data-cop]').forEach(b => b.onclick = async () => { await save({ coPassenger: b.dataset.cop }); closeSheet(); });
  };

  $('#pass').onclick = () => {
    sheet(`<h3 class="h">Change password</h3>
      <label class="l" for="cur">Current password</label><div class="field"><span data-i="lock"></span><input id="cur" type="password" autocomplete="current-password"></div>
      <label class="l" for="nxt">New password (min. 6)</label><div class="field"><span data-i="key"></span><input id="nxt" type="password" autocomplete="new-password"></div>
      <p class="err hide" id="perr" role="alert"></p>
      <button type="button" class="btn" id="chg" style="margin-top:14px">Update password</button>`);
    $('#chg').onclick = async () => {
      try {
        await api('/me/password', { method: 'POST', body: JSON.stringify({ current: $('#cur').value, next: $('#nxt').value }) });
        closeSheet(); toast('Password updated');
      } catch (e) { $('#perr').textContent = e.message; $('#perr').classList.remove('hide'); }
    };
  };

  $('#verify').onclick = () => sheet(`<h3 class="h">Student details</h3>
    <div class="mem"><b>${esc(me.contact)}</b><small>${esc(me.institution)}</small></div>
    <p class="hint" style="margin:10px 0">This prototype does not verify student identities. Do not use real account credentials.</p>${closeBtn}`);

  $('#recoveryEmail').onclick = () => {
    sheet(`<h3 class="h">Recovery email</h3><p class="hint">We’ll send password reset codes to this address.</p>
      <label class="l" for="recoveryAddress">Email address</label><div class="field"><span data-i="mail"></span><input id="recoveryAddress" type="email" autocomplete="email" value="${esc(me.email || '')}" placeholder="you@example.com"></div>
      <label class="l" for="recoveryPassword">Current password</label><div class="field"><span data-i="lock"></span><input id="recoveryPassword" type="password" autocomplete="current-password"></div>
      <p class="err hide" id="emailError" role="alert"></p><button type="button" class="btn" id="saveRecoveryEmail" style="margin-top:14px">Save recovery email</button>`);
    $('#saveRecoveryEmail').onclick = async () => {
      try {
        me = (await api('/me/email', { method: 'PUT', body: JSON.stringify({ email: $('#recoveryAddress').value, password: $('#recoveryPassword').value }) })).user;
        fill(); closeSheet(); toast('Recovery email saved');
      } catch (e) { $('#emailError').textContent = e.message; $('#emailError').classList.remove('hide'); }
    };
  };

  $('#edit').onclick = () => $('#file').click();
  $('#file').onchange = async e => {
    const file = e.target.files[0]; if (!file) return;
    try {
      const photo = await resize(file);
      me = (await api('/me/photo', { method: 'POST', body: JSON.stringify({ photo }) })).user;
      fill(); toast('Photo updated');
    } catch (err) { toast(err.message); }
  };
  function resize(file) {   // shrink to 256px so it stays small
    return new Promise((res, rej) => {
      const img = new Image();
      img.onload = () => {
        const r = Math.min(1, 256 / Math.max(img.width, img.height)), c = document.createElement('canvas');
        c.width = Math.round(img.width * r); c.height = Math.round(img.height * r);
        c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
        res(c.toDataURL('image/jpeg', 0.82));
      };
      img.onerror = () => rej(new Error('Could not read that image.'));
      img.src = URL.createObjectURL(file);
    });
  }

  $('#logout').onclick = async () => {
    try { await api('/logout', { method: 'POST' }); } catch { /* already signed out */ }
    Auth.clear(); location.href = 'login.html';
  };
  fill();
})();
