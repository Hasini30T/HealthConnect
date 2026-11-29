# HealthConnect – Frontend (React + Vite)

Frontend for the HealthConnect microservices backend. It talks **only to the API Gateway (port 8080)**.

## Requirements
* Node.js 20.19+ (or 22+) and npm
* The backend running (Eureka → 6 services → API Gateway, see the backend README)

## Run
```
npm install
npm run dev
```
Open **http://localhost:5173**.

In development, Vite proxies every `/api/...` request to `http://localhost:8080` (see `vite.config.js`), so no CORS setup is needed.
For a production build (`npm run build`) served from another host, copy `.env.example` to `.env` and set `VITE_API_URL`.

## Pages and the backend APIs they use

| Page (route) | Role | Backend calls |
|---|---|---|
| `/login` | both | `POST /api/patients/login`, `POST /api/doctors/login` |
| `/register` | both | `POST /api/patients/register`, `POST /api/doctors/register` (then redirect to `/login`, no auto-login) |
| `/patient/doctors` | patient | `GET /api/doctors?specialization=`, `POST /api/appointments` |
| `/patient/appointments` | patient | `GET /api/appointments/patient/{id}`, `PUT /api/appointments/{id}/cancel`, `GET /api/prescriptions/appointment/{id}` |
| `/patient/prescriptions` | patient | `GET /api/prescriptions/patient/{id}` |
| `/patient/profile` | patient | `GET /api/patients/{id}`, `PUT /api/patients/{id}` |
| `/doctor/appointments` | doctor | `GET /api/appointments/doctor/{id}`, `POST /api/prescriptions`, `PUT /api/appointments/{id}/complete`, `GET /api/prescriptions/appointment/{id}` |
| `/doctor/prescriptions` | doctor | `GET /api/prescriptions/doctor/{id}` |
| `/doctor/profile` | doctor | `GET /api/doctors/{id}`, `PUT /api/doctors/{id}/availability` |
| `/patient/appointments` (Pay now) | patient | `POST /api/payments/initiate`, then `POST /api/payments/simulate` (demo) or Razorpay Checkout + `POST /api/payments/verify` |
| `/patient/payments` | patient | `GET /api/payments/patient/{id}`, `POST /api/payments/{id}/refund` |
| `/patient/invoices/:paymentId`, `/doctor/invoices/:paymentId` | both | `GET /api/payments/{id}/invoice` (Print / Save as PDF) |
| `/doctor/payments` | doctor | `GET /api/payments/doctor/{id}`, `POST /api/payments/{id}/refund` |
| `/patient/consultation/:appointmentId`, `/doctor/consultation/:appointmentId` | both | `GET/POST /api/consultations…` (create, start, join, end) + embedded **Jitsi Meet** |

## How it stays in sync with the backend logic
* **Registration never logs you in**: after a successful register you are sent to `/login` (same role tab preselected) with a success message. No token is created or stored until you log in.
* **JWT**: login response `{token, id, name, role}` is saved in `localStorage`; `src/api/client.js` adds `Authorization: Bearer <token>` to every call. A `401` clears the session and sends the user to `/login`.
* **Roles**: `ProtectedRoute` shows patient pages only to `PATIENT` and doctor pages only to `DOCTOR` (the backend enforces the same rules).
* **Booking rules**: doctor must be available (button disabled otherwise), time must be in the future, double-booking returns the backend's `409` message, shown inside the booking popup.
* **Status flow**: `BOOKED → COMPLETED` (doctor writes a prescription, which makes the backend complete the appointment) or `BOOKED → CANCELLED` (patient). Buttons are shown only for the valid states.
* **Errors**: backend errors look like `{ "status": 409, "message": "..." }`; the message is shown to the user as is (validation errors show `field: message`).

## Folder structure
```
src/
  api/client.js        all fetch calls in one place
  context/AuthContext  login / logout / current user
  hooks/useAsync.js    tiny data-loading hook
  components/          Navbar, Modal, Alert, StatusBadge, PrescriptionCard, ...
  pages/               Login, Register
  pages/patient/       Doctors, Appointments, Prescriptions, Profile
  pages/doctor/        Appointments, Prescriptions, Profile
```

## Payment & video notes
* **Pay now** opens `components/PaymentModal.jsx`. If the server has Razorpay test keys it opens Razorpay Checkout; otherwise it shows a demo screen (Pay / Simulate failure).
* The video page (`pages/shared/Consultation.jsx`) creates the room on first visit, the doctor clicks *Start consultation*, the patient's page refreshes every 4 s and then offers *Join video call*. Jitsi is loaded from `https://<jitsiDomain>/external_api.js` (no npm package needed). An "open in new tab" link is always shown as a fallback.
* Needs internet access (Jitsi script, and Razorpay script in Razorpay mode).

## Quick demo flow
1. Register a **doctor** (e.g. Cardiology) → "Registration successful! Please login." → login as doctor → *My Schedule*. Logout.
2. Register a **patient** → login → *Find Doctors* → Book appointment (pick a future time).
3. Logout, login as the doctor → *Write prescription* on the appointment.
4. Login as the patient → *My Appointments* shows COMPLETED; open *View prescription* or *My Prescriptions*.

Full flow with the new services: book → **Pay now** → doctor **Start consultation** → patient **Join video call** → doctor **End** and **Write prescription** → patient reads the prescription. See `TESTING-GUIDE.md` in the backend.

No UI library, no state library, no TypeScript – just React, React Router and plain CSS.
