# Testing guide – Payment & Video services

Everything goes through the gateway: `http://localhost:8080`.
Import `postman/HealthConnect.postman_collection.json` into Postman – it stores tokens/ids automatically (run folder 0 first).

## 1. Databases
Nothing to create by hand: each service creates its own database on first start (`createDatabaseIfNotExist=true`, `ddl-auto: update`).

| Service | Database |
|---|---|
| payment-service | `healthconnect_payment` (tables `payments`, `invoices`, `refunds`) |
| video-consultation-service | `healthconnect_video` (table `consultations`) |

MySQL 8 on `localhost:3306`. Credentials default to the ones already in your other services; override with `DB_USERNAME` / `DB_PASSWORD` environment variables.

## 2. Run everything
Order: Eureka → patient, doctor, appointment, prescription, **payment, video** → gateway (or `./run-all.sh`).
In STS: *Import → Maven → Existing Maven Projects* (select the backend folder), then *Run As → Spring Boot App* for each `*Application` class.
Eureka (`http://localhost:8761`) must list 7 services (+ the gateway).

Optional environment variables
| Variable | Service | Meaning |
|---|---|---|
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` | payment | Razorpay **test** keys → real Razorpay Checkout. Empty = simulation |
| `JITSI_DOMAIN` | video | default `meet.jit.si` |
| `REQUIRE_PAYMENT` | video | `false` = skip the payment check |
| `JWT_SECRET` | all | must be identical everywhere (default already is) |

## 3. Test flow with sample bodies (SIMULATION mode)
Prepare (Postman folder 0): register doctor + patient, login both (`PT` = patient token, `DT` = doctor token), book an appointment with a **future** date → appointment id `1`.

### Payment
1. `GET /api/payments/config` (PT) → `{"mode":"SIMULATION","razorpayKeyId":null,"currency":"INR"}`
2. `POST /api/payments/initiate` (PT)
   ```json
   { "appointmentId": 1 }
   ```
   → `201`
   ```json
   { "paymentId": 1, "appointmentId": 1, "amount": 500.00, "amountInPaise": 50000, "currency": "INR",
     "mode": "SIMULATION", "razorpayOrderId": "sim_order_3f9a…", "razorpayKeyId": null, "status": "PENDING",
     "patientName": "Asha", "doctorName": "Rao", "appointmentTime": "2027-01-15T10:30:00" }
   ```
3. `POST /api/payments/simulate` (PT) `{ "paymentId": 1, "success": false }` → `200`, `"status":"FAILED"`, `"failureReason":"Payment declined (simulated)"`
4. `POST /api/payments/simulate` (PT) `{ "paymentId": 1, "success": true }` → `200`
   ```json
   { "id": 1, "appointmentId": 1, "status": "SUCCESS", "mode": "SIMULATION", "razorpayPaymentId": "sim_pay_…",
     "refunded": false, "amount": 500.00, "paidAt": "2026-…" }
   ```
5. `GET /api/payments/1/invoice` (PT or DT) → `{ "invoiceNumber": "INV-20261128-00001", "amount": 500.00, "description": "Online consultation with Dr. Rao (appointment #1)", … }`
6. `GET /api/payments/patient/1` (PT) → history list; `GET /api/payments/doctor/1` (DT) → payments received.
7. Checks that must fail:
   * `POST /api/payments/initiate` again → `409 "This appointment is already paid"`
   * `POST /api/payments/initiate` with the doctor token → `403`
   * `POST /api/payments/1/refund` (PT) while the appointment is still BOOKED → `400 "A refund can be requested only after the appointment is cancelled"`

### Refund (use a second appointment, or do this last)
1. `PUT /api/appointments/{id}/cancel` (PT)
2. `POST /api/payments/{paymentId}/refund` (PT) `{ "reason": "Appointment cancelled" }` → `201`
   ```json
   { "id": 1, "paymentId": 1, "amount": 500.00, "reason": "Appointment cancelled", "requestedBy": "PATIENT",
     "status": "PROCESSED", "razorpayRefundId": "sim_rfnd_…" }
   ```
   The payment now shows `"refunded": true`. A doctor can refund any time with the doctor token.

### Video consultation
Before paying: `POST /api/consultations` `{ "appointmentId": 1 }` → `402 "Payment is required before the video consultation (payment status: NOT_PAID)"`.
After paying:
1. `POST /api/consultations` (PT or DT) `{ "appointmentId": 1 }` → `201`
   ```json
   { "id": 1, "appointmentId": 1, "status": "SCHEDULED", "roomName": "HealthConnect-1-9c1e…",
     "meetingLink": "https://meet.jit.si/HealthConnect-1-9c1e…", "patientName": "Asha", "doctorName": "Rao", … }
   ```
2. `POST /api/consultations/1/join` (PT) → `409 "The doctor has not started the consultation yet. Please wait."`
3. `POST /api/consultations/1/start` (DT) → `200`
   ```json
   { "consultationId": 1, "roomName": "HealthConnect-1-9c1e…", "meetingLink": "https://meet.jit.si/…",
     "jitsiDomain": "meet.jit.si", "displayName": "Dr. Rao", "role": "DOCTOR", "status": "IN_PROGRESS" }
   ```
4. `POST /api/consultations/1/join` (PT) → `200` with `"displayName":"Asha","role":"PATIENT"`. Open `meetingLink` in two browsers to see the real call.
5. `POST /api/consultations/1/end` (DT) → `"status":"COMPLETED"`
6. `POST /api/prescriptions` (DT) → appointment becomes COMPLETED (existing flow).

## 4. Testing in the React UI
1. Register a doctor (fee e.g. 500) and a patient, log in as the patient → **Find Doctors** → book a future slot.
2. **My Appointments** → **Pay now** → "Pay ₹500" (or "Simulate failure" then "Retry payment"). Status turns SUCCESS.
3. **Payments & Invoices** → open **Invoice** (Print / Save as PDF).
4. Log in as the doctor in another browser/profile → **My Schedule** → **Video consultation** → **Start consultation**.
5. Patient: **My Appointments → Video consultation** (page waits, then shows **Join video call**).
6. Doctor: **End consultation** → **Write prescription** → patient sees it under **My Prescriptions**.
7. Refund: patient cancels another paid appointment → **Payments & Invoices → Request refund**.

### Using real Razorpay (test mode)
Set `RAZORPAY_KEY_ID=rzp_test_xxxx` and `RAZORPAY_KEY_SECRET=xxxx` before starting payment-service. `GET /api/payments/config` then shows `"mode":"RAZORPAY"` and the **Pay now** button opens Razorpay Checkout (test card `4111 1111 1111 1111`, any future expiry, any CVV, OTP `1234` where asked – see Razorpay's test-card docs). Refunds are sent to Razorpay's refund API.

### Notes on Jitsi
The UI embeds Jitsi via its iframe API. The free public server `meet.jit.si` may limit or require a login for embedded rooms; every consultation page therefore also has an **"Open the meeting in a new tab"** link, which always works. For a clean embed use your own Jitsi server and set `JITSI_DOMAIN`.
