const notificationList = document.getElementById('notification-list');
const notificationStatus = document.getElementById('notification-status');
const notificationCard = document.getElementById('notification-card');
const deliveryStatus = new Map([
  ['PENDING', ['Email pending', 'warning']],
  ['SENT', ['Email sent', 'success']],
  ['FAILED', ['Email failed to send', 'error']],
]);
const notificationDate = new Intl.DateTimeFormat('en-CA', { dateStyle: 'medium', timeStyle: 'short' });
const notificationsLogin = './login.html?next=notifications';

function renderNotification(notification) {
  const row = notificationCard.content.firstElementChild.cloneNode(true);
  row.querySelector('.card__title').textContent = notification.subject;
  const [label, variant] = deliveryStatus.get(notification.status) ?? ['Email status unavailable', 'default'];
  const badge = row.querySelector('.badge');
  badge.textContent = label;
  badge.classList.add(`badge--${variant}`);

  if (notification.createdAt) {
    const timestamp = notification.sentAt ? `${notification.sentAt}Z` : notification.createdAt;
    const date = new Date(timestamp);
    if (!Number.isNaN(date.getTime())) {
      const time = row.querySelector('time');
      time.dateTime = timestamp;
      time.textContent = notificationDate.format(date);
    }
  }

  // Fetch the message the first time the customer opens the notification.
  const details = row.querySelector('details');
  const body = row.querySelector('.card__body');
  let opened = false;
  details.addEventListener('toggle', async () => {
    if (!details.open || opened) return;
    opened = true;
    body.textContent = 'Loading notification…';
    try {
      const detail = await api.get(`/api/notifications/${notification.notificationId}`, { signal: AbortSignal.timeout(10000) });
      body.textContent = detail.message || 'No email message is available.';
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        auth.logout(notificationsLogin);
        return;
      }
      body.textContent = 'Could not load the notification. Close and reopen it to try again.';
      opened = false;
    }
  });
  return row;
}

async function loadNotifications() {
  if (!auth.isLoggedIn()) {
    window.location.href = notificationsLogin;
    return;
  }

  try {
    const notifications = await api.get('/api/notifications', { signal: AbortSignal.timeout(10000) });
    notificationList.replaceChildren(...notifications.map(renderNotification));
    notificationStatus.textContent = notifications.length ? '' : 'You have no notifications yet.';
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      auth.logout(notificationsLogin);
      return;
    }
    notificationStatus.textContent = 'Could not load notifications. Refresh the page to try again.';
  }
}

loadNotifications();
