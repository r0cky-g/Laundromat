const slotDate = new Intl.DateTimeFormat('en-CA', { dateStyle: 'medium', timeStyle: 'short' });
const bookingStatuses = new Map([
  ['PENDING_PAYMENT', ['Awaiting payment', 'warning']],
  ['CONFIRMED', ['Confirmed', 'success']],
  ['CANCELLED', ['Cancelled', 'error']],
  ['FINISHED', ['Finished', 'info']],
]);

function machineLabel(id, type) {
  return `${type === 'D' || type === 'DRYER' ? 'Dryer' : 'Washer'} ${String(id).padStart(2, '0')}`;
}

function formatSlot(start, end) {
  return slotDate.formatRange(new Date(start), new Date(end));
}

// Display the total returned by the server, including tax.
function formatBookingTotal(reservation) {
  return new Intl.NumberFormat('en-CA', {
    style: 'currency', currency: reservation.currency, currencyDisplay: 'code',
  }).format(reservation.total);
}

function renderBookingBadge(badge, status) {
  const [label, variant] = bookingStatuses.get(status) ?? ['Status unavailable', 'default'];
  badge.textContent = label;
  badge.className = `badge badge--${variant}`;
}
