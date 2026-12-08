const bookingParams = new URLSearchParams(window.location.search);
const reserveForm = document.getElementById('reserve-form');
const paymentForm = document.getElementById('payment-form');
const reserveButton = document.getElementById('reserve-submit');
const payButton = document.getElementById('pay-submit');
const reserveStatus = document.getElementById('reserve-status');
const slotStatus = document.getElementById('slot-status');
const paymentStatus = document.getElementById('payment-status');
const bookingTitle = document.getElementById('reserve-title');
const slotSection = document.getElementById('slot-section');
const checkoutSection = document.getElementById('checkout-section');
const scheduleSection = document.getElementById('schedule-section');
const scheduleStatus = document.getElementById('schedule-status');
const scheduleList = document.getElementById('schedule-list');
const bookingBadge = document.getElementById('booking-status');
const chooseAgain = document.getElementById('choose-again');
let scheduleRequest;
let selectedMachine;
const { startDate, startTime, endDate, endTime } = reserveForm.elements;
const slotTime = new Intl.DateTimeFormat('en-CA', {
  hour: 'numeric', minute: '2-digit', timeZone: 'UTC',
});

// Offer half-hour slots for the selected date.
for (let hour = 0; hour < 24; hour++) {
  for (const minute of [0, 30]) {
    const value = [hour, minute].map(part => String(part).padStart(2, '0')).join(':');
    const label = slotTime.format(new Date('2000-01-01T' + value + ':00Z'));
    startTime.add(new Option(label, value));
    endTime.add(new Option(label, value));
  }
}

const now = new Date();
const today = [now.getFullYear(), now.getMonth() + 1, now.getDate()]
  .map(part => String(part).padStart(2, '0')).join('-');
startDate.min = today;
startDate.value = today;
endDate.min = today;
endDate.value = today;

startDate.addEventListener('change', () => {
  const previousStart = endDate.min;
  endDate.min = startDate.value || today;
  if (endDate.value === previousStart || endDate.value < endDate.min) {
    endDate.value = endDate.min;
  }
});

function readBookingId(key) {
  const value = bookingParams.get(key);
  return value && /^[1-9]\d*$/.test(value) ? value : null;
}

function openBookingLogin() {
  const loginParams = new URLSearchParams({ next: 'reserve' });
  for (const key of ['machineId', 'reservationId']) {
    const id = readBookingId(key);
    if (id) loginParams.set(key, id);
  }
  auth.logout(`./login.html?${loginParams}`);
}

function requireBookingLogin(error) {
  if (error instanceof ApiError && error.status === 401) {
    openBookingLogin();
    return true;
  }
  return false;
}

function showBookingStatus(element, message, isError = false) {
  element.classList.toggle('form-error', isError);
  element.textContent = message;
}

reserveForm.addEventListener('change', () => {
  if (slotStatus.classList.contains('form-error')) showBookingStatus(slotStatus, '');
});

// Convert the browser time to the timestamp used by the API.
function readLocalSlot(value) {
  const match = /T(\d{2}):(00|30)$/.exec(value);
  const date = new Date(value);
  if (!match || date.getHours() !== Number(match[1]) || date.getMinutes() !== Number(match[2])) {
    return null;
  }
  return date;
}

async function loadSchedule(machineId) {
  scheduleSection.hidden = false;
  scheduleRequest?.abort();
  const request = new AbortController();
  scheduleRequest = request;
  try {
    const slots = await api.get(`/api/reservations/machine/${machineId}/schedule`, {
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(5000)]),
    });
    if (request.signal.aborted) return;
    const upcoming = slots.filter(slot => Date.parse(slot.endTime) > Date.now())
      .sort((first, second) => Date.parse(first.startTime) - Date.parse(second.startTime));
    scheduleList.replaceChildren(...upcoming.map(slot => {
      const entry = document.createElement('li');
      entry.textContent = formatSlot(slot.startTime, slot.endTime);
      return entry;
    }));
    scheduleStatus.textContent = upcoming.length ? '' : 'No upcoming confirmed time slots.';
  } catch {
    if (request.signal.aborted) return;
    scheduleStatus.textContent = 'Could not load the schedule. Availability will be checked when you reserve.';
  }
}

function renderReservation(reservation) {
  bookingTitle.textContent = machineLabel(reservation.machineId, reservation.machineType);
  renderBookingBadge(bookingBadge, reservation.status);
  document.getElementById('booking-number').textContent = `#${reservation.id}`;
  document.getElementById('booking-time').textContent = formatSlot(reservation.startTime, reservation.endTime);
  document.getElementById('booking-total').textContent = formatBookingTotal(reservation);

  bookingParams.set('reservationId', reservation.id);
  bookingParams.set('machineId', reservation.machineId);
  window.history.replaceState(null, '', `?${bookingParams}`);
  slotSection.hidden = true;
  checkoutSection.hidden = false;
  paymentForm.hidden = reservation.status !== 'PENDING_PAYMENT';
  chooseAgain.href = `./reserve.html?machineId=${reservation.machineId}`;
  chooseAgain.hidden = reservation.status !== 'CANCELLED';
  showBookingStatus(reserveStatus, '');
  document.getElementById('checkout-heading').focus();
}

async function loadReservation(id) {
  const reservation = await api.get(`/api/reservations/${id}`, { signal: AbortSignal.timeout(8000) });
  renderReservation(reservation);
  return reservation;
}

function loadMyBookings() {
  return api.get('/api/reservations/myreservations', { signal: AbortSignal.timeout(5000) });
}

// Look for a matching booking if the request result was unclear.
async function recoverMatchingReservation(machineId, start, end) {
  const bookings = await loadMyBookings();
  return [...bookings.pending, ...bookings.confirmed].find(reservation =>
    String(reservation.machineId) === machineId
    && Date.parse(reservation.startTime) === start.getTime()
    && Date.parse(reservation.endTime) === end.getTime());
}

reserveForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (reserveButton.disabled) return;
  const machineId = readBookingId('machineId');
  const start = readLocalSlot(startDate.value + 'T' + startTime.value);
  const end = readLocalSlot(endDate.value + 'T' + endTime.value);
  if (!start || !end || start.getTime() <= Date.now() || end - start < 30 * 60_000) {
    showBookingStatus(slotStatus, 'Choose a future time slot of at least 30 minutes on the hour or half hour.', true);
    return;
  }
  const cycleEndsAt = selectedMachine?.cycleEndsAt && Date.parse(selectedMachine.cycleEndsAt);
  if (selectedMachine?.status === 'IN_USE' && (!cycleEndsAt || start.getTime() < cycleEndsAt && end.getTime() > Date.now())) {
    showBookingStatus(slotStatus, 'This machine is in use. Choose a time after the current cycle.', true);
    return;
  }

  reserveButton.disabled = true;
  showBookingStatus(slotStatus, 'Checking your time slot…');
  try {
    let bookings;
    try {
      bookings = await loadMyBookings();
    } catch (error) {
      if (requireBookingLogin(error)) return;
      // The server still checks for overlaps if booking history is unavailable.
    }
    const pending = bookings?.pending?.find(reservation =>
      String(reservation.machineId) === machineId
      && Date.parse(reservation.startTime) < end.getTime()
      && Date.parse(reservation.endTime) > start.getTime());
    if (pending) {
      showBookingStatus(slotStatus, `Reservation #${pending.id} overlaps this time slot and is awaiting payment. Continue payment in My Reservations or choose another time.`, true);
      return;
    }

    showBookingStatus(slotStatus, 'Reserving your time slot…');
    const reservation = await api.post('/api/reservations/reserve', {
      machineId: Number(machineId), startTime: start.toISOString(), endTime: end.toISOString(),
    }, { signal: AbortSignal.timeout(10000) });
    renderReservation(reservation);
  } catch (error) {
    if (requireBookingLogin(error)) return;
    if (!(error instanceof ApiError) || error.status >= 500) {
      try {
        const reservation = await recoverMatchingReservation(machineId, start, end);
        if (reservation) {
          renderReservation(reservation);
          return;
        }
      } catch (recoveryError) {
        if (requireBookingLogin(recoveryError)) return;
      }
    }
    showBookingStatus(slotStatus, error instanceof ApiError && error.status === 409
      ? error.data?.message || error.data?.error || 'That time slot is unavailable. Choose another time.'
      : 'Could not reserve the selected time slot. Check the time and try again.', true);
  } finally {
    reserveButton.disabled = slotSection.hidden;
  }
});

paymentForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (payButton.disabled || paymentForm.hidden) return;

  payButton.disabled = true;
  showBookingStatus(paymentStatus, 'Processing simulated payment…');
  const id = readBookingId('reservationId');
  try {
    const payment = await api.post('/api/payments', {
      reservationId: id, simulatedOutcome: paymentForm.elements.paymentOutcome.value,
    }, { signal: AbortSignal.timeout(10000) });
    if (payment.status === 'DECLINED') {
      showBookingStatus(paymentStatus, 'Payment declined. You can try again while the reservation is pending.', true);
      return;
    }
    if (payment.status !== 'SUCCESS') throw new Error('Missing payment result');
    // Check the booking status before showing a successful payment.
    const reservation = await loadReservation(id);
    if (reservation.status !== 'CONFIRMED' && reservation.status !== 'FINISHED') {
      throw new Error('Missing reservation confirmation');
    }
    showBookingStatus(paymentStatus, 'Simulated payment succeeded. Your reservation is confirmed.');
    await loadSchedule(reservation.machineId);
  } catch (error) {
    if (requireBookingLogin(error)) return;
    try {
      const reservation = await loadReservation(id);
      if (reservation.status === 'CONFIRMED' || reservation.status === 'FINISHED' || reservation.status === 'CANCELLED') {
        showBookingStatus(paymentStatus, reservation.status === 'CANCELLED'
          ? 'This reservation has been cancelled. Choose another time.'
          : 'Your reservation was confirmed.');
        await loadSchedule(reservation.machineId);
        return;
      }
    } catch (statusError) {
      if (requireBookingLogin(statusError)) return;
    }
    showBookingStatus(paymentStatus, 'Could not confirm the payment result. Try again to check your reservation.', true);
  } finally {
    payButton.disabled = paymentForm.hidden;
  }
});

async function loadBookingPage() {
  if (!auth.isLoggedIn()) {
    openBookingLogin();
    return;
  }
  const reservationId = readBookingId('reservationId');
  const machineId = readBookingId('machineId');
  try {
    if (reservationId) {
      const reservation = await loadReservation(reservationId);
      await loadSchedule(reservation.machineId);
      return;
    }
    if (!machineId) {
      showBookingStatus(reserveStatus, 'Select a machine to reserve a time slot.', true);
      return;
    }
    const machine = await api.get(`/api/machines/${machineId}`, { signal: AbortSignal.timeout(5000) });
    selectedMachine = machine;
    bookingTitle.textContent = `Reserve ${machineLabel(machine.machineId, machine.machineType)}`;
    const unavailable = machine.status === 'MAINTENANCE' || machine.status === 'OUT_OF_SERVICE';
    const statusNote = machine.status === 'IN_USE'
      ? 'This machine is in use. You can still reserve a later slot that starts after the current cycle.'
      : machine.status === 'RES'
        ? 'This machine has a current reservation. You can still book a slot that does not overlap an existing one.'
        : '';
    showBookingStatus(reserveStatus, unavailable
      ? 'This machine is currently unavailable for reservation.'
      : statusNote);
    slotSection.hidden = unavailable;
    reserveButton.disabled = unavailable;
    await loadSchedule(machineId);
  } catch (error) {
    if (requireBookingLogin(error)) return;
    showBookingStatus(reserveStatus, error instanceof ApiError && error.status === 404
      ? 'This machine or reservation is unavailable.'
      : 'Could not load the booking. Refresh the page to try again.', true);
  }
}

loadBookingPage();
