const requestResetForm = document.getElementById('request-reset-form');
const verifyResetForm = document.getElementById('verify-reset-form');
const confirmResetForm = document.getElementById('confirm-reset-form');
const requestResetButton = document.getElementById('request-reset-button');
const verifyResetButton = document.getElementById('verify-reset-button');
const confirmResetButton = document.getElementById('confirm-reset-button');
const restartResetButton = document.getElementById('restart-reset-button');
const requestResetStatus = document.getElementById('request-reset-status');
const verifyResetStatus = document.getElementById('verify-reset-status');
const confirmResetStatus = document.getElementById('confirm-reset-status');
const resetAccountId = requestResetForm.elements.accountId;
const resetCode = verifyResetForm.elements.code;
const newPassword = confirmResetForm.elements.newPassword;
let requestedAccountId;
let resetToken;

function setResetBusy(busy) {
  resetAccountId.readOnly = busy;
  requestResetButton.disabled = busy;
  verifyResetButton.disabled = busy;
  confirmResetButton.disabled = busy;
  restartResetButton.disabled = busy;
}

function showResetStatus(status, message, isError = false) {
  status.classList.toggle('form-error', isError);
  status.textContent = message;
}

function clearResetProgress() {
  requestedAccountId = undefined;
  resetToken = undefined;
  verifyResetForm.hidden = true;
  confirmResetForm.hidden = true;
  verifyResetForm.reset();
  confirmResetForm.reset();
  showResetStatus(requestResetStatus, '');
  showResetStatus(verifyResetStatus, '');
  showResetStatus(confirmResetStatus, '');
}

resetAccountId.addEventListener('input', clearResetProgress);
restartResetButton.addEventListener('click', () => {
  clearResetProgress();
  requestResetForm.hidden = false;
  resetAccountId.focus();
});

requestResetForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (requestResetButton.disabled) return;

  const accountId = resetAccountId.value;
  clearResetProgress();
  setResetBusy(true);
  showResetStatus(requestResetStatus, 'Requesting a verification code…');

  try {
    await api.post('/api/auth/password-reset/request', { accountId }, { signal: AbortSignal.timeout(15000) });
    requestedAccountId = accountId;
    showResetStatus(requestResetStatus, 'If the account is eligible, a code will be sent to its registered email. Wait one minute before requesting another code.');
    verifyResetForm.hidden = false;
    resetCode.focus();
  } catch (error) {
    showResetStatus(requestResetStatus, error instanceof ApiError && error.status === 400
      ? 'Check your Account ID and try again.'
      : 'Could not request a code. Please try again.', true);
  } finally {
    setResetBusy(false);
  }
});

verifyResetForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (verifyResetButton.disabled || !requestedAccountId) return;

  setResetBusy(true);
  showResetStatus(verifyResetStatus, 'Verifying the code…');
  try {
    const verification = await api.post('/api/auth/password-reset/verify', {
      accountId: requestedAccountId,
      code: resetCode.value,
    }, { signal: AbortSignal.timeout(10000) });
    if (!verification?.resetToken) throw new Error('Missing password reset token');

    resetToken = verification.resetToken;
    requestResetForm.hidden = true;
    verifyResetForm.reset();
    verifyResetForm.hidden = true;
    confirmResetForm.hidden = false;
    newPassword.focus();
  } catch (error) {
    showResetStatus(verifyResetStatus, error instanceof ApiError && error.status === 400
      ? 'The code could not be verified. Check the code or request a new one.'
      : 'Could not verify the code. If it was already used, request a new one.', true);
  } finally {
    setResetBusy(false);
  }
});

confirmResetForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (confirmResetButton.disabled || !resetToken) return;

  const passwordError = newPasswordError(newPassword.value);
  if (passwordError) {
    showResetStatus(confirmResetStatus, passwordError, true);
    newPassword.focus();
    return;
  }

  setResetBusy(true);
  showResetStatus(confirmResetStatus, 'Updating your password…');
  try {
    await api.post('/api/auth/password-reset/confirm', {
      accountId: requestedAccountId,
      resetToken,
      newPassword: newPassword.value,
    }, { signal: AbortSignal.timeout(10000) });
    auth.clearSession();
    clearResetProgress();
    const resetResult = document.getElementById('reset-result');
    resetResult.hidden = false;
    resetResult.focus();
  } catch (error) {
    showResetStatus(confirmResetStatus, error instanceof ApiError && error.status === 400
      ? 'The password could not be updated. Check the password or request a new code.'
      : 'Could not confirm the password update. Please try again.', true);
  } finally {
    setResetBusy(false);
  }
});

requestResetButton.disabled = false;
