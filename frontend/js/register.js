/* register.js */
(async () => {
  await initShell('register', { auth: false });
  const err = $('#err');
  $('#rf').addEventListener('submit', async e => {
    e.preventDefault(); err.classList.add('hide');
    const contact = $('#uid').value.trim(), email = $('#email').value.trim() || contact;
    if (!email.includes('@')) { err.textContent = 'Add a recovery email so you can receive password reset codes.'; err.classList.remove('hide'); return; }
    try {
      const r = await api('/register', { method: 'POST', body: JSON.stringify({
        name: $('#name').value, contact, email, programme: $('#prog').value,
        year: $('#year').value, gender: $('#gender').value, password: $('#pw').value }) });
      Auth.save(r.token, false);
      location.href = 'rides.html';
    } catch (x) { err.textContent = x.message; err.classList.remove('hide'); }
  });
})();
