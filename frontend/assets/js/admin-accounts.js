const adminAccountDialog = document.getElementById('admin-account-dialog');
const adminAccountForm = document.getElementById('admin-account-form');
const adminAccountSubmit = document.getElementById('admin-account-submit');
const adminAccountCancel = document.getElementById('admin-account-cancel');
const adminAccountStatus = document.getElementById('admin-account-status');
const customerAction = document.getElementById('admin-customer-action');
const customerStatuses = new Map([
  ['ACTIVE', ['Active', 'success']],
  ['DEACTIVATED', ['Deactivated', 'default']],
  ['PENDING_ACTIVATION', ['Reactivation requested', 'warning']],
]);
let accountBeingEdited = null;
// Keep the same customer from being updated twice at once.
const updatingCustomers = new Set();

// Use the same dialog to edit a customer or create an administrator.
function openAccountDialog(customer) {
  accountBeingEdited = customer ?? null;
  adminAccountForm.reset();
  const { firstName, lastName, email, password } = adminAccountForm.elements;
  firstName.value = customer?.firstName ?? '';
  lastName.value = customer?.lastName ?? '';
  email.value = customer?.email ?? '';
  password.disabled = Boolean(customer);
  password.required = !customer;
  document.getElementById('admin-account-password-group').hidden = Boolean(customer);
  document.getElementById('admin-account-title').textContent = customer
    ? `Edit customer #${customer.accountId}` : 'Add administrator';
  adminAccountSubmit.textContent = customer ? 'Save changes' : 'Add administrator';
  adminStatus(adminAccountStatus, '');
  adminAccountDialog.showModal();
  firstName.focus();
}

async function updateCustomerStatus(customer, status, button) {
  const { accountId } = customer;
  if (updatingCustomers.has(accountId) || !window.confirm(`${button.textContent} for account #${accountId}?`)) return;

  updatingCustomers.add(accountId);
  button.disabled = true;
  adminStatus(customerAction, 'Updating account status…');
  try {
    const updated = await api.patch(`/api/admin/accounts/${accountId}/status`, { status }, {
      signal: AbortSignal.timeout(10000),
    });
    const [label] = customerStatuses.get(updated.status);
    adminStatus(customerAction, `Account #${accountId} is now ${label.toLowerCase()}.`);
  } catch (error) {
    adminError(error, customerAction, 'Could not confirm the change. Check the account status.');
  } finally {
    await loadAdminCustomers();
    updatingCustomers.delete(accountId);
    button.disabled = false;
  }
}

// Show the available actions for this account status.
function customerActions(customer) {
  const actions = document.createElement('div');
  actions.className = 'admin-actions';
  const label = `account #${customer.accountId}`;
  actions.append(adminActionButton('Edit', `Edit ${label}`, () => openAccountDialog(customer)));
  if (customer.status === 'ACTIVE') {
    actions.append(adminActionButton('Deactivate', `Deactivate ${label}`,
      button => updateCustomerStatus(customer, 'DEACTIVATED', button)));
  } else if (customer.status === 'PENDING_ACTIVATION') {
    actions.append(
      adminActionButton('Approve reactivation', `Approve reactivation for ${label}`,
        button => updateCustomerStatus(customer, 'ACTIVE', button)),
      adminActionButton('Decline request', `Decline reactivation request for ${label}`,
        button => updateCustomerStatus(customer, 'DEACTIVATED', button)),
    );
  } else if (customer.status === 'DEACTIVATED') {
    actions.append(adminActionButton('Reactivate', `Reactivate ${label}`,
      button => updateCustomerStatus(customer, 'ACTIVE', button)));
  }
  return actions;
}

function loadAdminCustomers() {
  return loadAdminTable('admin-customers', '/api/admin/accounts', customers =>
    customers.sort((left, right) => left.accountId - right.accountId).map(customer => [
      `#${customer.accountId}`, `${customer.firstName} ${customer.lastName}`, customer.email,
      adminBadge(customer.status, customerStatuses), customerActions(customer),
    ]), 'No customers yet.', 'Could not load customers.');
}

adminAccountForm.addEventListener('submit', async event => {
  event.preventDefault();
  if (adminAccountSubmit.disabled || !adminAccountDialog.open) return;

  const { firstName, lastName, email, password } = adminAccountForm.elements;
  const details = { firstName: firstName.value.trim(), lastName: lastName.value.trim(), email: email.value.trim() };
  const customerId = accountBeingEdited?.accountId;
  if (customerId == null) {
    const complaint = newPasswordError(password.value);
    if (complaint) {
      adminStatus(adminAccountStatus, complaint, true);
      password.focus();
      return;
    }
    details.password = password.value;
  }

  adminAccountSubmit.disabled = true;
  adminAccountCancel.disabled = true;
  adminStatus(adminAccountStatus, 'Saving account…');
  try {
    const options = { signal: AbortSignal.timeout(10000) };
    const account = customerId == null ? await api.post('/api/admin/accounts', details, options)
      : await api.patch(`/api/admin/accounts/${customerId}`, details, options);
    adminAccountDialog.close();
    adminStatus(customerAction, customerId == null
      ? `Administrator added. Account ID: ${account.accountId}.`
      : `Customer #${account.accountId} was updated.`);
    if (customerId != null) await loadAdminCustomers();
  } catch (error) {
    adminError(error, adminAccountStatus, 'Could not confirm the account was saved.');
  } finally {
    adminAccountSubmit.disabled = false;
    adminAccountCancel.disabled = false;
  }
});

document.getElementById('admin-add-administrator').addEventListener('click', () => openAccountDialog());
adminAccountCancel.addEventListener('click', () => adminAccountDialog.close());
adminAccountDialog.addEventListener('cancel', event => {
  if (adminAccountSubmit.disabled) event.preventDefault();
});
adminAccountDialog.addEventListener('close', () => adminAccountForm.reset());
