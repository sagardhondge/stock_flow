# Learning flows: email verification and dummy payment

These flows are for local learning. No email is sent and no real payment is processed.

## Verify an email

1. Send `POST /api/auth/register` with `accountType` set to `CUSTOMER` or `SELLER`.
2. In the `dev` profile, copy `verificationToken` from the response. The token is only exposed in development; it expires after 30 minutes and is stored as a hash.
3. Send `POST /api/auth/verify-email` with this JSON:

   ```json
   {
     "verificationToken": "paste-the-token-here"
   }
   ```

4. Log in with `POST /api/auth/login`. Unverified accounts cannot log in.

Email changes also require verification. `PATCH /api/users/me/email` returns a dev-only `verificationToken`; verify it the same way, then log in with the new address.

## Simulate payment

1. Log in as a customer, add products to the cart, and check out with `POST /api/orders`. Checkout may create one order per seller; each order starts `PENDING` and `UNPAID` with stock reserved.
2. For each returned order ID, send `POST /api/payments/orders/{orderId}/dummy` with the customer bearer token.
3. To simulate success, send:

   ```json
   {
     "outcome": "SUCCESS"
   }
   ```

   The order becomes `PAID`; the seller can then confirm and ship it.
4. To simulate failure instead, use `"outcome": "FAILURE"`. The order becomes `CANCELLED`, payment becomes `FAILED`, and reserved stock is released.

Cancelling a paid order changes its payment status to `REFUNDED`; this is only a database simulation and does not move money.
