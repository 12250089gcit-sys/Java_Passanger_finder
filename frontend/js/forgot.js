(async () => {
  await initShell('forgot', { auth: false });
  const requestForm = $('#requestResetForm'), completeForm = $('#completeResetForm');
  const requestError = $('#requestError'), completeError = $('#completeError');
  let contact = '';

  function showError(element, message) {
    element.textContent = message;
    element.classList.remove('hide');
  }
  function clearError(element) {
    element.textContent = '';
    element.classList.add('hide');
  }

  requestForm.addEventListener('submit', async event => {
    event.preventDefault(); clearError(requestError);
    contact = $('#resetContact').value.trim();
    if (!contact) return showError(requestError, 'Enter the student ID or email on your account.');
    const button = $('#requestCode'); button.disabled = true; button.textContent = 'Preparing code…';
    try {
      const result = await api('/forgot-password', { method: 'POST', body: JSON.stringify({ contact }) });
      $('#codeInstructions').textContent = result.message;
      requestForm.classList.add('hide'); completeForm.classList.remove('hide');
      $('#resetCode').focus();
    } catch (error) { showError(requestError, error.message); }
    finally { button.disabled = false; button.textContent = 'Get reset code'; }
  });

  completeForm.addEventListener('submit', async event => {
    event.preventDefault(); clearError(completeError);
    const code = $('#resetCode').value.trim();
    const password = $('#newPassword').value;
    if (!/^\d{6}$/.test(code)) return showError(completeError, 'Enter the 6-digit reset code.');
    if (password.length < 6) return showError(completeError, 'Use a password with at least 6 characters.');
    if (password !== $('#confirmPassword').value) return showError(completeError, 'The passwords do not match.');
    const button = $('#resetPassword'); button.disabled = true; button.textContent = 'Resetting…';
    try {
      const result = await api('/reset-password', { method: 'POST', body: JSON.stringify({ contact, code, password }) });
      Auth.save(result.token, false);
      sessionStorage.removeItem('tpf-pending');
      sessionStorage.removeItem('tpf-posted-search');
      location.href = 'rides.html';
    } catch (error) { showError(completeError, error.message); }
    finally { button.disabled = false; button.textContent = 'Verify code & continue'; }
  });

  $('#requestAnotherCode').addEventListener('click', () => {
    clearError(completeError); completeForm.classList.add('hide'); requestForm.classList.remove('hide');
    $('#resetCode').value = ''; $('#newPassword').value = ''; $('#confirmPassword').value = '';
  });
})();
