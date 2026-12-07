// Save and read the login details.

const authPages = new URL('../../pages/', document.currentScript.src);

const TOKEN_KEY = 'auth_token';
const USER_KEY  = 'auth_user';

// Read the saved token.
function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

// Save the token after login.
function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token);
}

function readTokenClaims(token) {
  try {
    return JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
  } catch {
    return null;
  }
}

// Use the saved user details first
function getUser() {
  const stored = localStorage.getItem(USER_KEY);
  if (stored) {
    try {
      return JSON.parse(stored);
    } catch {
      // Try the token if the saved user data is invalid
    }
  }

  // Get the user details from the token
  const payload = readTokenClaims(getToken());
  if (!payload) return null;
  return {
    id:    payload.sub || payload.id,
    email: payload.email,
    name:  payload.name,
    role:  payload.role,
  };
}

// Save the user after login.
function setUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

// Check if there is a saved token.
function isLoggedIn() {
  return !!getToken();
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

// Clear the saved login details and redirect
function logout(redirectTo = new URL('login.html', authPages)) {
  clearSession();
  window.location.href = redirectTo;
}

// Send guests to login and save the page they wanted
function requireAuth() {
  if (!isLoggedIn()) {
    const next = encodeURIComponent(window.location.pathname + window.location.search);
    window.location.href = new URL(`login.html?next=${next}`, authPages);
  }
}

// Use the page that matches the signed-in user's role.
function getLandingPage(role) {
  return new URL(role === 'ADMIN' ? 'admin.html' : 'reservations.html', authPages);
}

// Send signed-in users to their landing page.
function requireGuest() {
  const token = getToken();
  if (!token) return;

  const expiry = readTokenClaims(token)?.exp;
  if (!Number.isFinite(expiry) || expiry * 1000 <= Date.now()) {
    clearSession();
    return;
  }

  window.location.replace(getLandingPage(getUser()?.role));
}

// Let other pages use these functions
window.auth = { getToken, setToken, getUser, setUser, isLoggedIn, clearSession, logout, requireAuth, requireGuest, getLandingPage };

if (document.body.hasAttribute('data-guest-only')) {
  requireGuest();
  window.addEventListener('pageshow', requireGuest);
  // Another tab may sign in while this page is open.
  window.addEventListener('storage', event => {
    if (event.key === TOKEN_KEY) requireGuest();
  });
}
