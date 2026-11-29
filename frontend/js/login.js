/* login.js */
(async () => {
  await initShell('login', { auth: false });
  if (Auth.token) { try { await api('/me'); location.replace('rides.html'); return; } catch { /* stale token */ } }
  const err = $('#err');
  $('#lf').addEventListener('submit', async e => {
    e.preventDefault(); err.classList.add('hide');
    try {
      const r = await api('/login', { method: 'POST', body: JSON.stringify({ contact: $('#uid').value, password: $('#pw').value }) });
      Auth.save(r.token, isOn($('#remember')));
      location.href = 'rides.html';
    } catch (x) { err.textContent = x.message; err.classList.remove('hide'); }
  });
})();
