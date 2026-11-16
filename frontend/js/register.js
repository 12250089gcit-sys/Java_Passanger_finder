/* register.js */
(async () => {
  await initShell('register', { auth: false });
  const err = $('#err');
  $('#rf').addEventListener('submit', async e => {
    e.preventDefault(); err.classList.add('hide');
    try {
      const r = await api('/register', { method: 'POST', body: JSON.stringify({
        name: $('#name').value, contact: $('#uid').value, programme: $('#prog').value,
        year: $('#year').value, gender: $('#gender').value, password: $('#pw').value }) });
      Auth.save(r.token, false);
      location.href = 'rides.html';
    } catch (x) { err.textContent = x.message; err.classList.remove('hide'); }
  });
})();
