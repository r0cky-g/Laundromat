const loginForm = document.getElementById('login-form');
const loginSubmit = document.getElementById('login-submit');
const loginStatus = document.getElementById('login-status');
const requestActivation = document.getElementById('request-activation');

loginForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (loginSubmit.disabled) return;

  const { accountId, password } = loginForm.elements;
  loginSubmit.disabled = true;
  requestActivation.hidden = true;
  loginStatus.classList.remove('form-error');
  loginStatus.textContent = 'Logging in…';

  try {
    const account = await api.post('/api/auth/login', {
      accountId: accountId.value,
      password: password.value,
    }, { signal: AbortSignal.timeout(10000) });
    if (typeof account?.token !== 'string' || !account.token || account.accountId == null) {
      throw new Error('Missing login details');
    }

    auth.setUser({ id: account.accountId, name: account.firstName, email: account.email, role: account.role });
    auth.setToken(account.token);
    loginForm.reset();
    const params = new URLSearchParams(window.location.search);
    // Return to the booking or account page when the login was requested there.
    const next = params.get('next');
    if (next === 'reserve') {
      const booking = new URLSearchParams();
      for (const key of ['machineId', 'reservationId']) {
        const value = params.get(key);
        if (value && /^[1-9]\d*$/.test(value)) booking.set(key, value);
      }
      window.location.href = booking.size ? `./reserve.html?${booking}` : './machines.html';
    } else if (next === 'reservations') {
      window.location.href = './reservations.html';
    } else if (next === 'notifications') {
      window.location.href = './notifications.html';
    } else if (next === 'account') {
      window.location.href = './account.html';
    } else {
      window.location.href = account.role === 'ADMIN' ? './admin.html' : '../index.html';
    }
  } catch (error) {
    loginStatus.classList.add('form-error');
    const code = error instanceof ApiError ? error.data?.code : null;
    if (code === 'ACCOUNT_DEACTIVATED' || code === 'ACTIVATION_PENDING') {
      loginStatus.textContent = error.message;
      requestActivation.hidden = code !== 'ACCOUNT_DEACTIVATED';
    } else {
      loginStatus.textContent = error instanceof ApiError && error.status === 400
        ? 'Check your Account ID and password.'
        : 'Could not log in. Please try again.';
    }
    loginSubmit.disabled = false;
  }
});

loginForm.addEventListener('input', () => {
  if (requestActivation.hidden) return;
  requestActivation.hidden = true;
  loginStatus.textContent = '';
});

// Use the entered credentials to request reactivation.
requestActivation.addEventListener('click', async () => {
  if (loginSubmit.disabled || requestActivation.hidden || !loginForm.reportValidity()) return;

  const { accountId, password } = loginForm.elements;
  loginSubmit.disabled = true;
  requestActivation.disabled = true;
  loginStatus.classList.remove('form-error');
  loginStatus.textContent = 'Requesting reactivation…';
  try {
    await api.post('/api/auth/activation-request', {
      accountId: accountId.value,
      password: password.value,
    }, { signal: AbortSignal.timeout(10000) });
    loginForm.reset();
    requestActivation.hidden = true;
    loginStatus.textContent = 'Reactivation requested. An administrator will review your request.';
  } catch (error) {
    loginStatus.classList.add('form-error');
    loginStatus.textContent = error instanceof ApiError && error.status === 409
      ? 'Log in again to check your account status.'
      : 'Could not request reactivation. Please try logging in again.';
  } finally {
    loginSubmit.disabled = false;
    requestActivation.disabled = false;
  }
});

loginSubmit.disabled = false;
if (new URLSearchParams(window.location.search).get('deactivated') === '1') {
  loginStatus.textContent = 'Your account was deactivated.';
}
