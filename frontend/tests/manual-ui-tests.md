# Manual UI tests

Start the full app with Docker Compose using the [repository README](../../README.md). Open `http://localhost:8080` and use a test customer, an administrator, and a machine with an open future time slot. Enable email with a test mailbox to verify delivery.

## Reservation, payment retry, and confirmation

1. Log in as the test customer. In **Find a machine**, select a washer or dryer and reserve an open time slot.
2. Select **Declined payment** and submit. Verify that the page reports the decline and still allows payment for the same reservation.
3. Select **Successful payment** and submit. Verify that **My Reservations** shows the same reservation as **Confirmed**, with the machine and time slot you selected.
4. Open **Notifications** and expand **Reservation confirmed** for this booking. Verify that the message shows the selected machine and time slot. With test email enabled, verify the **Email sent** badge and check the test inbox.

## Administrator access and analytics

1. While signed in as the test customer, open `/pages/admin.html` directly. Verify that the page displays **Administrator access is required** and hides analytics and management controls.
2. Log out, then log in as an administrator and open **Admin**. Verify that **Analytics** shows numeric values for **Total machines**, **Total reservations**, and **Successful payments**. Compare each value with the corresponding table, counting only successful rows for payments.
3. Select **Refresh data**. Verify that the counts load again and the button becomes usable when the refresh finishes. If the data stayed the same, the counts should match the first load.
