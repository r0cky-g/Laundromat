const adminContent = document.getElementById('admin-content');
const adminAccessStatus = document.getElementById('admin-access-status');
const adminRefresh = document.getElementById('admin-refresh');
const machineForm = document.getElementById('admin-machine-form');
const machineFormTitle = document.getElementById('admin-machine-form-title');
const machineSubmit = document.getElementById('admin-machine-submit');
const stopEditing = document.getElementById('admin-stop-editing');
const machineAction = document.getElementById('admin-machine-action');
const cycleDialog = document.getElementById('admin-cycle-dialog');
const cycleForm = document.getElementById('admin-cycle-form');
const cycleTitle = document.getElementById('admin-cycle-title');
const cycleDuration = document.getElementById('cycleDuration');
const cycleStatus = document.getElementById('admin-cycle-status');
const cycleSubmit = document.getElementById('admin-cycle-submit');
const cycleCancel = document.getElementById('admin-cycle-cancel');
const paymentAction = document.getElementById('admin-payment-action');
const adminLogin = './login.html?next=admin';
const adminCount = new Intl.NumberFormat('en-CA');
const adminMachineStatuses = new Map([
  ['AVAIL', ['Available', 'success']], ['RES', ['Reserved', 'warning']],
  ['IN_USE', ['In use', 'info']], ['MAINTENANCE', ['Maintenance', 'warning']],
  ['OUT_OF_SERVICE', ['Out of service', 'error']],
]);
const adminPaymentStatuses = new Map([
  ['SUCCESS', ['Paid', 'success']], ['DECLINED', ['Declined', 'error']], ['REFUNDED', ['Refunded', 'info']],
]);
let editingMachineId = null;
let cycleMachine = null;

function adminStatus(element, message, error = false) {
  element.classList.toggle('form-error', error);
  element.textContent = message;
}

function adminError(error, element, fallback) {
  if (error instanceof ApiError && error.status === 401) {
    auth.logout(adminLogin);
    return;
  }
  const message = error instanceof ApiError && error.status === 403 ? 'Administrator access is required.'
    : error instanceof ApiError && [400, 404, 409].includes(error.status) ? error.message : fallback;
  adminStatus(element, message, true);
}

function tableRows(id, rows) {
  document.getElementById(id).replaceChildren(...rows.map(values => {
    const row = document.createElement('tr');
    for (const value of values) {
      const cell = document.createElement('td');
      cell.append(value);
      row.append(cell);
    }
    return row;
  }));
}

function adminBadge(status, choices) {
  const badge = document.createElement('span');
  const [name, variant] = choices.get(status) ?? ['Status unavailable', 'default'];
  badge.className = `badge badge--${variant}`;
  badge.textContent = name;
  return badge;
}

function adminActionButton(label, description, onClick) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'btn btn--secondary btn--sm';
  button.textContent = label;
  button.setAttribute('aria-label', description);
  button.addEventListener('click', () => onClick(button));
  return button;
}

// Use this form for both adding and editing a machine.
function resetMachineForm() {
  editingMachineId = null;
  machineForm.reset();
  machineForm.elements.machineType.disabled = false;
  machineFormTitle.textContent = 'Add a machine';
  machineSubmit.textContent = 'Add machine';
  stopEditing.hidden = true;
}

function editMachine(machine) {
  if (machineSubmit.disabled) return;
  editingMachineId = machine.machineId;
  const { machineType, capacity, location } = machineForm.elements;
  machineType.value = machine.machineType;
  machineType.disabled = true;
  capacity.value = machine.capacity ?? '';
  location.value = machine.location ?? '';
  machineFormTitle.textContent = `Edit ${machineLabel(machine.machineId, machine.machineType)}`;
  machineSubmit.textContent = 'Save changes';
  stopEditing.hidden = false;
  adminStatus(machineAction, '');
  capacity.focus();
}

async function changeMachineStatus(machine, status, button) {
  const label = machineLabel(machine.machineId, machine.machineType);
  if (button.disabled || (status === 'OUT_OF_SERVICE' && !window.confirm(`Take ${label} out of service?`))) return;

  button.disabled = true;
  adminStatus(machineAction, 'Updating machine status…');
  try {
    await api.patch(`/api/machines/${machine.machineId}/status?${new URLSearchParams({ status })}`, undefined, {
      signal: AbortSignal.timeout(10000),
    });
    adminStatus(machineAction, status === 'AVAIL' ? `${label} is available.` : `${label} is out of service.`);
  } catch (error) {
    adminError(error, machineAction, 'Could not confirm the machine status change.');
  } finally {
    await loadAdminMachines();
    button.disabled = false;
  }
}

function openCycleDialog(machine) {
  cycleMachine = machine;
  cycleTitle.textContent = `Start cycle · ${machineLabel(machine.machineId, machine.machineType)}`;
  cycleForm.reset();
  adminStatus(cycleStatus, '');
  cycleDialog.showModal();
  cycleDuration.focus();
}

async function completeMachineCycle(machine, button) {
  const label = machineLabel(machine.machineId, machine.machineType);
  if (button.disabled || !window.confirm(`Complete the cycle for ${label}?`)) return;

  button.disabled = true;
  adminStatus(machineAction, 'Completing cycle…');
  try {
    await api.post(`/api/machines/${machine.machineId}/complete`, undefined, { signal: AbortSignal.timeout(10000) });
    adminStatus(machineAction, `Cycle completed for ${label}.`);
  } catch (error) {
    adminError(error, machineAction, 'Could not confirm the cycle completion. Check the machine status.');
  } finally {
    await loadAdminMachines();
    button.disabled = false;
  }
}

// Show actions that match the current machine status.
function machineActions(machine) {
  const actions = document.createElement('div');
  actions.className = 'admin-actions';
  const edit = document.createElement('button');
  edit.type = 'button';
  edit.className = 'btn btn--secondary btn--sm';
  edit.textContent = 'Edit';
  edit.setAttribute('aria-label', `Edit ${machineLabel(machine.machineId, machine.machineType)}`);
  edit.addEventListener('click', () => editMachine(machine));
  actions.append(edit);

  if (machine.status === 'RES' || machine.status === 'IN_USE') {
    const label = machineLabel(machine.machineId, machine.machineType);
    const canStart = machine.status === 'RES';
    const cycle = document.createElement('button');
    cycle.type = 'button';
    cycle.className = 'btn btn--primary btn--sm';
    cycle.textContent = canStart ? 'Start cycle' : 'Complete cycle';
    cycle.setAttribute('aria-label', `${cycle.textContent} for ${label}`);
    cycle.addEventListener('click', () => canStart ? openCycleDialog(machine) : completeMachineCycle(machine, cycle));
    actions.append(cycle);
  }

  if (['AVAIL', 'OUT_OF_SERVICE', 'MAINTENANCE'].includes(machine.status)) {
    const available = machine.status === 'AVAIL';
    const status = available ? 'OUT_OF_SERVICE' : 'AVAIL';
    const toggle = document.createElement('button');
    toggle.type = 'button';
    toggle.className = 'btn btn--secondary btn--sm';
    toggle.textContent = available ? 'Deactivate' : 'Set available';
    toggle.setAttribute('aria-label', `${toggle.textContent} ${machineLabel(machine.machineId, machine.machineType)}`);
    toggle.addEventListener('click', () => changeMachineStatus(machine, status, toggle));
    actions.append(toggle);
  }
  return actions;
}

async function loadAdminTable(id, endpoint, rowsFor, emptyMessage, errorMessage, countFor = (_, rows) => rows.length) {
  const status = document.getElementById(`${id}-status`);
  const count = document.getElementById(`${id}-count`);
  try {
    const data = await api.get(endpoint, { signal: AbortSignal.timeout(10000) });
    const rows = rowsFor(data);
    tableRows(id, rows);
    if (count) count.textContent = adminCount.format(countFor(data, rows));
    adminStatus(status, rows.length ? '' : emptyMessage);
  } catch (error) {
    tableRows(id, []);
    if (count) count.textContent = '—';
    adminError(error, status, errorMessage);
  }
}

function loadAdminMachines() {
  return loadAdminTable('admin-machines', '/api/machines', machines =>
    machines.sort((left, right) => left.machineId - right.machineId).map(machine => [
      machineLabel(machine.machineId, machine.machineType),
      machine.capacity == null ? '—' : `${machine.capacity} kg`, machine.location || '—',
      adminBadge(machine.status, adminMachineStatuses), machineActions(machine),
    ]), 'No machines have been added.', 'Could not load machines.');
}

// Refund the payment and refresh the list and payment count.
async function refundPayment(paymentId, button) {
  if (button.disabled || !window.confirm(`Refund payment #${paymentId}?`)) return;

  button.disabled = true;
  adminStatus(paymentAction, 'Refunding payment…');
  try {
    await api.post(`/api/payments/${paymentId}/refund`, undefined, { signal: AbortSignal.timeout(10000) });
    adminStatus(paymentAction, `Payment #${paymentId} was refunded.`);
  } catch (error) {
    adminError(error, paymentAction, 'Could not confirm the refund. Check the payment status.');
  } finally {
    await loadAdminPayments();
    button.disabled = false;
  }
}

function loadAdminPayments() {
  return loadAdminTable('admin-payments', '/api/payments', payments =>
    payments.sort((left, right) => right.paymentId - left.paymentId).map(payment => [
      `#${payment.paymentId}`, `#${payment.reservationId}`, String(payment.accountId),
      formatBookingTotal({ total: payment.amount, currency: payment.currency }),
      adminBadge(payment.status, adminPaymentStatuses),
      payment.status === 'SUCCESS' ? adminActionButton('Refund', `Refund payment #${payment.paymentId}`,
        button => refundPayment(payment.paymentId, button)) : '—',
    ]), 'No payments yet.', 'Could not load payments.',
  payments => payments.filter(payment => payment.status === 'SUCCESS').length);
}

// Load each admin section and refresh its summary count.
async function refreshAdministration() {
  adminRefresh.disabled = true;
  await Promise.all([
    loadAdminMachines(),
    loadAdminCustomers(),
    loadAdminTable('admin-reservations', '/api/reservations/all', bookings =>
      [...bookings.pending, ...bookings.confirmed, ...bookings.cancelled, ...bookings.finished]
        .sort((left, right) => Date.parse(right.startTime) - Date.parse(left.startTime)).map(booking => [
          `#${booking.id}`, machineLabel(booking.machineId, booking.machineType),
          formatSlot(booking.startTime, booking.endTime), formatBookingTotal(booking),
          adminBadge(booking.status, bookingStatuses),
        ]), 'No reservations yet.', 'Could not load reservations.'),
    loadAdminPayments(),
  ]);
  adminRefresh.disabled = false;
}

machineForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (machineSubmit.disabled) return;

  const { machineType, capacity, location } = machineForm.elements;
  const details = { capacity: Number(capacity.value), location: location.value.trim() };
  if (!details.location) {
    adminStatus(machineAction, 'Enter a machine location.', true);
    location.focus();
    return;
  }

  const machineId = editingMachineId;
  const options = { signal: AbortSignal.timeout(10000) };
  machineSubmit.disabled = true;
  stopEditing.disabled = true;
  adminStatus(machineAction, 'Saving machine…');
  try {
    if (machineId === null) {
      const machine = await api.post('/api/machines', { ...details, machineType: machineType.value }, options);
      adminStatus(machineAction, `${machineLabel(machine.machineId, machine.machineType)} was added.`);
    } else {
      await api.patch(`/api/machines/${machineId}`, details, options);
      adminStatus(machineAction, 'Machine details updated.');
    }
    resetMachineForm();
  } catch (error) {
    adminError(error, machineAction, 'Could not confirm the machine changes. Check the list before trying again.');
  } finally {
    await loadAdminMachines();
    machineSubmit.disabled = false;
    stopEditing.disabled = false;
  }
});

stopEditing.addEventListener('click', () => {
  resetMachineForm();
  adminStatus(machineAction, '');
});

// Start the reserved machine for the number of minutes entered.
cycleForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (!cycleDialog.open || cycleSubmit.disabled || !cycleMachine) return;

  const duration = cycleDuration.valueAsNumber;
  if (!Number.isInteger(duration) || duration < 1 || duration > 2147483647) {
    adminStatus(cycleStatus, 'Enter a valid whole number of minutes.', true);
    cycleDuration.focus();
    return;
  }

  const machine = cycleMachine;
  cycleSubmit.disabled = true;
  cycleCancel.disabled = true;
  adminStatus(cycleStatus, 'Starting cycle…');
  try {
    const query = new URLSearchParams({ duration });
    await api.post(`/api/machines/${machine.machineId}/start?${query}`, undefined, { signal: AbortSignal.timeout(10000) });
    cycleDialog.close();
    adminStatus(machineAction, `Cycle started for ${machineLabel(machine.machineId, machine.machineType)}.`);
  } catch (error) {
    adminError(error, cycleStatus, 'Could not confirm the cycle started. Check the machine status.');
  } finally {
    await loadAdminMachines();
    cycleSubmit.disabled = false;
    cycleCancel.disabled = false;
  }
});

cycleCancel.addEventListener('click', () => cycleDialog.close());
cycleDialog.addEventListener('cancel', event => {
  if (cycleSubmit.disabled) event.preventDefault();
});
adminRefresh.addEventListener('click', refreshAdministration);

if (!auth.isLoggedIn()) {
  window.location.href = adminLogin;
} else if (auth.getUser()?.role !== 'ADMIN') {
  adminStatus(adminAccessStatus, 'Administrator access is required.', true);
} else {
  adminContent.hidden = false;
  refreshAdministration();
}
