const requestResetForm = document.getElementById('request-reset-form');
const confirmResetForm = document.getElementById('confirm-reset-form');
const requestResetButton = document.getElementById('request-reset-button');
const confirmResetButton = document.getElementById('confirm-reset-button');
const requestResetStatus = document.getElementById('request-reset-status');
const confirmResetStatus = document.getElementById('confirm-reset-status');
const resetAccountId = requestResetForm.elements.accountId;
const resetCode = confirmResetForm.elements.code;
const newPassword = confirmResetForm.elements.newPassword;
let requestedAccountId;

// Clear the confirmation form if the account ID changes.
resetAccountId.addEventListener('input', () => {
  requestedAccountId = undefined;
  confirmResetForm.hidden = true;
  confirmResetForm.reset();
  requestResetStatus.textContent = '';
  confirmResetStatus.textContent = '';
});

requestResetForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (requestResetButton.disabled) return;

  const accountId = resetAccountId.value;
  resetAccountId.readOnly = true;
  requestResetButton.disabled = true;
  confirmResetButton.disabled = true;
  requestResetStatus.classList.remove('form-error');
  requestResetStatus.textContent = 'Requesting a verification code…';

  try {
    await api.post('/api/auth/password-reset/request', { accountId }, { signal: AbortSignal.timeout(15000) });
    // Keep the account ID used to request this code.
    requestedAccountId = accountId;
    requestResetStatus.textContent = 'If the account is eligible, a code will be sent to its registered email. Wait one minute before requesting another code.';
    confirmResetStatus.textContent = '';
    resetCode.value = '';
    confirmResetForm.hidden = false;
    resetCode.focus();
  } catch (error) {
    requestResetStatus.classList.add('form-error');
    requestResetStatus.textContent = error instanceof ApiError && error.status === 400
      ? 'Check your Account ID and try again.'
      : 'Could not request a code. Please try again.';
  } finally {
    resetAccountId.readOnly = false;
    requestResetButton.disabled = false;
    confirmResetButton.disabled = false;
  }
});

confirmResetForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (confirmResetButton.disabled || !requestedAccountId) return;

  const passwordError = newPasswordError(newPassword.value);
  if (passwordError) {
    confirmResetStatus.classList.add('form-error');
    confirmResetStatus.textContent = passwordError;
    newPassword.focus();
    return;
  }

  resetAccountId.readOnly = true;
  requestResetButton.disabled = true;
  confirmResetButton.disabled = true;
  confirmResetStatus.classList.remove('form-error');
  confirmResetStatus.textContent = 'Updating your password…';

  try {
    await api.post('/api/auth/password-reset/confirm', {
      accountId: requestedAccountId,
      code: resetCode.value,
      newPassword: newPassword.value,
    }, { signal: AbortSignal.timeout(10000) });
    requestResetForm.hidden = true;
    confirmResetForm.hidden = true;
    confirmResetForm.reset();
    const resetResult = document.getElementById('reset-result');
    resetResult.hidden = false;
    resetResult.focus();
  } catch (error) {
    confirmResetStatus.classList.add('form-error');
    confirmResetStatus.textContent = error instanceof ApiError && error.status === 400
      ? 'Check the code and password. If the code expired, request a new one.'
      : 'Could not confirm the password update. Please try again.';
  } finally {
    resetAccountId.readOnly = false;
    requestResetButton.disabled = false;
    confirmResetButton.disabled = false;
  }
});

requestResetButton.disabled = false;
