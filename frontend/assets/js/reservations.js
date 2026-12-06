const reservationsList = document.getElementById('reservations-list');
const reservationsStatus = document.getElementById('reservations-status');
const reservationCard = document.getElementById('reservation-card');
const reservationsLogin = './login.html?next=reservations';
let myReservations = [];

function showReservationsStatus(message, error = false) {
  reservationsStatus.classList.toggle('form-error', error);
  reservationsStatus.textContent = message;
}

function requireReservationsLogin(error) {
  if (error instanceof ApiError && error.status === 401) {
    auth.logout(reservationsLogin);
    return true;
  }
  return false;
}

// Allow cancellation only before the booking starts.
function canCancel(reservation, now = Date.now()) {
  return (reservation.status === 'CONFIRMED' || reservation.status === 'PENDING_PAYMENT')
    && Date.parse(reservation.startTime) > now;
}

function renderReservationCard(reservation) {
  const card = reservationCard.content.firstElementChild.cloneNode(true);
  card.querySelector('.card__title').textContent = machineLabel(reservation.machineId, reservation.machineType);
  renderBookingBadge(card.querySelector('.badge'), reservation.status);
  card.querySelector('.reservation-number').textContent = `#${reservation.id}`;
  card.querySelector('.reservation-time').textContent = formatSlot(reservation.startTime, reservation.endTime);
  card.querySelector('.reservation-total').textContent = formatBookingTotal(reservation);

  const link = card.querySelector('.reservation-link');
  link.href = `./reserve.html?${new URLSearchParams({ reservationId: reservation.id })}`;
  if (reservation.status === 'PENDING_PAYMENT') link.textContent = 'Continue to payment';

  const cancel = card.querySelector('.reservation-cancel');
  if (canCancel(reservation)) {
    cancel.hidden = false;
    cancel.setAttribute('aria-label', `Cancel reservation ${reservation.id}`);
    cancel.addEventListener('click', () => cancelReservation(reservation.id, cancel));
  }
  return card;
}

function renderMyReservations() {
  const now = Date.now();
  const active = myReservations.filter(reservation => canCancel(reservation, now)).sort((first, second) =>
    Date.parse(first.startTime) - Date.parse(second.startTime));
  const past = myReservations.filter(reservation => !canCancel(reservation, now)).sort((first, second) =>
    Date.parse(second.startTime) - Date.parse(first.startTime));
  reservationsList.replaceChildren(...[...active, ...past].map(renderReservationCard));
}

// Move the updated reservation to the cancelled list.
function showCancelledReservation(cancelled) {
  myReservations = myReservations.map(reservation => reservation.id === cancelled.id ? cancelled : reservation);
  renderMyReservations();
  showReservationsStatus(`Reservation #${cancelled.id} was cancelled.`);
  reservationsStatus.focus();
}

async function cancelReservation(id, button) {
  if (button.disabled || !window.confirm(`Cancel reservation #${id} and release the time slot?`)) return;
  button.disabled = true;
  showReservationsStatus('Cancelling reservation…');
  try {
    const updated = await api.patch(`/api/reservations/${id}/cancel`, undefined, { signal: AbortSignal.timeout(10000) });
    if (updated?.status !== 'CANCELLED') throw new Error('Missing cancellation result');
    showCancelledReservation(updated);
  } catch (error) {
    if (requireReservationsLogin(error)) return;
    try {
      const current = await api.get(`/api/reservations/${id}`, { signal: AbortSignal.timeout(5000) });
      if (current.status === 'CANCELLED') {
        showCancelledReservation(current);
        return;
      }
    } catch (statusError) {
      if (requireReservationsLogin(statusError)) return;
    }
    showReservationsStatus(error instanceof ApiError && error.status === 409
      ? 'This reservation can no longer be cancelled.'
      : 'Could not cancel the reservation. Please try again.', true);
  } finally {
    button.disabled = false;
  }
}

async function loadMyReservations() {
  if (!auth.isLoggedIn()) {
    window.location.href = reservationsLogin;
    return;
  }

  try {
    const bookings = await api.get('/api/reservations/myreservations', { signal: AbortSignal.timeout(10000) });
    myReservations = [...bookings.pending, ...bookings.confirmed, ...bookings.finished, ...bookings.cancelled];
    renderMyReservations();
    showReservationsStatus(myReservations.length ? '' : 'You have no reservations yet.');
  } catch (error) {
    if (!requireReservationsLogin(error)) {
      showReservationsStatus('Could not load your reservations. Refresh the page to try again.', true);
    }
  }
}

loadMyReservations();
