const registerForm = document.getElementById('register-form');
const registerSubmit = document.getElementById('register-submit');
const registerStatus = document.getElementById('register-status');
const registerResult = document.getElementById('register-result');

registerForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (registerSubmit.disabled) return;

  const { firstName, lastName, email, password } = registerForm.elements;
  const registration = {
    firstName: firstName.value.trim(),
    lastName: lastName.value.trim(),
    email: email.value.trim(),
    password: password.value,
  };

  if (!registration.firstName || !registration.lastName) {
    registerStatus.classList.add('form-error');
    registerStatus.textContent = 'Enter your first and last name.';
    (registration.firstName ? lastName : firstName).focus();
    return;
  }

  const passwordError = newPasswordError(registration.password);
  if (passwordError) {
    registerStatus.classList.add('form-error');
    registerStatus.textContent = passwordError;
    password.focus();
    return;
  }

  registerSubmit.disabled = true;
  registerStatus.classList.remove('form-error');
  registerStatus.textContent = 'Creating your account…';

  try {
    const response = await api.post('/api/auth/register', registration, { signal: AbortSignal.timeout(10000) });
    const accountId = response?.accountId;
    if ((typeof accountId !== 'string' && !Number.isSafeInteger(accountId))
        || !/^[0-9]+$/.test(String(accountId))) {
      throw new Error('Missing or invalid account ID');
    }

    // Show the generated account ID so the customer can use it to log in.
    document.getElementById('new-account-id').textContent = String(accountId);
    document.getElementById('register-login-prompt').textContent = 'Ready to log in?';
    registerStatus.textContent = '';
    registerForm.reset();
    registerForm.hidden = true;
    registerResult.hidden = false;
    registerResult.focus();
  } catch (error) {
    registerStatus.classList.add('form-error');
    if (error instanceof ApiError && error.status === 409 && error.data?.code === 'EMAIL_ALREADY_REGISTERED') {
      registerStatus.textContent = 'This email is already registered.';
      email.focus();
    } else if (error instanceof ApiError && error.status === 400) {
      registerStatus.textContent = 'Check your registration details and try again.';
    } else {
      registerStatus.textContent = 'Could not confirm registration. Please try again.';
    }
  } finally {
    registerSubmit.disabled = !registerResult.hidden;
  }
});

registerSubmit.disabled = false;
