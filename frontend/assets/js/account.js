const accountForm = document.getElementById('account-form');
const accountSave = document.getElementById('account-save');
const accountStatus = document.getElementById('account-status');
const deactivateAccount = document.getElementById('account-deactivate');
const accountLogin = './login.html?next=account';

function profileStatus(message, isError = false) {
  accountStatus.classList.toggle('form-error', isError);
  accountStatus.textContent = message;
}

function profileError(error, fallback) {
  if (error instanceof ApiError && error.status === 401) {
    auth.logout(accountLogin);
    return;
  }
  const hasDetails = error instanceof ApiError && [400, 403, 409].includes(error.status);
  profileStatus(hasDetails ? error.message : fallback, true);
}

// Use the saved profile to update the form and navbar.
function showProfile(profile) {
  const { firstName, lastName, email } = accountForm.elements;
  firstName.value = profile.firstName;
  lastName.value = profile.lastName;
  email.value = profile.email;
  document.getElementById('account-id').textContent = profile.accountId;
  document.getElementById('account-deactivation').hidden = profile.role !== 'CUSTOMER';
  accountForm.hidden = false;
  auth.setUser({ id: profile.accountId, name: profile.firstName, email: profile.email, role: profile.role });
  _applyAuthState();
}

async function loadProfile() {
  try {
    showProfile(await api.get('/api/accounts/me', { signal: AbortSignal.timeout(10000) }));
    profileStatus('');
  } catch (error) {
    profileError(error, 'Could not load your profile. Please reload the page.');
  }
}

accountForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (accountSave.disabled) return;
  const { firstName, lastName, email } = accountForm.elements;
  const details = { firstName: firstName.value.trim(), lastName: lastName.value.trim(), email: email.value.trim() };
  accountSave.disabled = true;
  deactivateAccount.disabled = true;
  profileStatus('Saving your profile…');
  try {
    showProfile(await api.put('/api/accounts/me', details, { signal: AbortSignal.timeout(10000) }));
    profileStatus('Your profile was updated.');
  } catch (error) {
    profileError(error, 'Could not confirm the update. Reload the page to check your profile.');
  } finally {
    accountSave.disabled = false;
    deactivateAccount.disabled = false;
  }
});

// Ask for confirmation before deactivating the account and signing out.
deactivateAccount.addEventListener('click', async () => {
  if (deactivateAccount.disabled
      || !window.confirm('Deactivate your account and log out? You can request reactivation from the login page.')) return;

  accountSave.disabled = true;
  deactivateAccount.disabled = true;
  profileStatus('Deactivating your account…');
  try {
    await api.post('/api/accounts/me/deactivate', undefined, { signal: AbortSignal.timeout(10000) });
    auth.logout('./login.html?deactivated=1');
  } catch (error) {
    profileError(error, 'Could not confirm deactivation. Reload the page to check your account.');
  } finally {
    accountSave.disabled = false;
    deactivateAccount.disabled = false;
  }
});

if (auth.isLoggedIn()) {
  loadProfile();
} else {
  window.location.href = accountLogin;
}
