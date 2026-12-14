# Learning flows: email verification and dummy payment

Verification and password-reset links are delivered through Brevo SMTP when stockflow.mail.enabled=true. Payments are simulated.

## Verify an email

1. Send `POST /api/auth/register` with `accountType` set to `CUSTOMER` or `SELLER`.
2. In offline development mode, copy `verificationToken` from the response. The token is only exposed in development; it expires after 30 minutes and is stored as a hash.
3. Send `POST /api/auth/verify-email` with this JSON:

   ```json
   {
     "verificationToken": "paste-the-token-here"
   }
   ```

4. Log in with `POST /api/auth/login`. Unverified accounts cannot log in.

If a verification token expires, sign in with your registered details and select **Verify account** to generate a fresh local token.

Email changes also require verification. `PATCH /api/users/me/email` returns a dev-only `verificationToken`; verify it the same way, then log in with the new address.

## Simulate payment

1. Log in as a customer, add products to the cart, and check out with `POST /api/orders`. Checkout may create one order per seller; each order starts `PENDING` and `UNPAID` with stock reserved.
2. For each returned order ID, send `POST /api/payments/orders/{orderId}/dummy` with the customer bearer token.
3. To simulate success, send:

   ```json
   {
     "outcome": "SUCCESS",
     "method": "UPI"
   }
   ```

   The order becomes `PAID`; the seller can then confirm and ship it.
4. To simulate failure instead, use `"outcome": "FAILURE"`. The order becomes `CANCELLED`, payment becomes `FAILED`, and reserved stock is released.

Cancelling a paid order changes its payment status to `REFUNDED`; this is only a database simulation and does not move money.

## Recover an account by email

Select Forgot password and enter the registered email. Open the emailed link to set a new password. Links expire after 30 minutes and work once. Previous login sessions become invalid after the reset. Unknown addresses receive the same confirmation message.

## SMTP configuration

Set BREVO_SMTP_LOGIN, BREVO_SMTP_KEY and STOCKFLOW_MAIL_FROM in the ignored application-dev.properties or environment. The sender must be verified in Brevo. SMTP uses smtp-relay.brevo.com on port 587 with required STARTTLS.

Set STOCKFLOW_FRONTEND_URL to the address recipients can open. The default http://127.0.0.1:5173 works on the computer running the frontend. Use a public HTTPS address after deployment.

Account emails are queued transactionally and delivered every five seconds. Failed messages retry once a minute up to five attempts. Delivered and expired links are removed from the queue. Check Brevo transactional logs and backend warning IDs if delivery fails, correct the credentials, then request a fresh link.

With email delivery enabled, registration and email changes withhold tokens from API responses even in development. Users follow the verification link in their inbox. After requesting another verification email, wait one minute before requesting again.

For offline development only, set stockflow.mail.enabled=false and app.email-verification.expose-token=true. This restores local verification tokens and the local_recovery_mail database mailbox. Automated tests disable email scheduling and mock the mail sender.

## Resume checkout and fulfillment

After choosing delivery, the checkout URL points to the saved order or orders. Reloading it resumes payment. **Orders → Pay now** opens the same checkout for an unpaid order. Repeating payment for an order returns the recorded outcome and transaction reference. On the seller dashboard, confirm a paid order, start processing, then ship individual units or the remaining order. Mark it delivered after shipping.

Customers and sellers can open **Alerts** for order and payment updates. The seller and administrators also receive an alert when available stock drops to five units or fewer. The inventory report records on-hand and reserved quantities after each stock change.
