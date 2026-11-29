/* register.js */
(async () => {
  await initShell('register', { auth: false });
  const err = $('#err');
  $('#rf').addEventListener('submit', async e => {
    e.preventDefault(); err.classList.add('hide');
    const email = $('#uid').value.trim();
    const contact = email;
    if (!email.includes('@')) { err.textContent = 'Enter a valid email address.'; err.classList.remove('hide'); return; }
    const password = $('#pw').value;
    if (password !== $('#confirmPw').value) { err.textContent = 'Passwords do not match.'; err.classList.remove('hide'); return; }
    try {
      const r = await api('/register', { method: 'POST', body: JSON.stringify({
        name: $('#name').value, contact, email, programme: $('#prog').value,
        year: $('#year').value, gender: $('#gender').value, password }) });
      Auth.save(r.token, false);
      location.href = 'rides.html';
    } catch (x) { err.textContent = x.message; err.classList.remove('hide'); }
  });
})();
