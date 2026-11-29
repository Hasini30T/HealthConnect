# HealthConnect – Multi-Vendor Telemedicine & Virtual Consultation Engine

Simple microservices backend (frontend will be added later).
Doctors act as the "vendors": each doctor registers, lists their specialization and fee, and patients book consultations with them.

## Architecture

```
                 API Gateway (8080)  ── validates JWT
                        │
      ┌────────────┬────┴───────┬───────────────┐
 Patient (8081) Doctor (8082) Appointment (8083) Prescription (8084)
      │             │              │  ▲ Feign        │ Feign
      │             │              └──┘ → Patient,   └→ Appointment
      ▼             ▼                     Doctor
   MySQL         MySQL          MySQL              MySQL      (one database per service)

 Payment (8085)  ── Feign → Appointment, Doctor        (Razorpay test mode or simulation)
 Video   (8086)  ── Feign → Appointment, Payment       (Jitsi Meet rooms)

 Eureka Server (8761) = service discovery (all services register here)
```

| Module | Port | Database | Role |
|---|---|---|---|
| eureka-server | 8761 | – | Service discovery |
| api-gateway | 8080 | – | Single entry point, routes with `lb://`, checks JWT |
| patient-service | 8081 | healthconnect_patient | Patient register/login (issues JWT), profile |
| doctor-service | 8082 | healthconnect_doctor | Doctor register/login (issues JWT), search, availability |
| appointment-service | 8083 | healthconnect_appointment | Book / cancel / complete. **Feign → patient & doctor service** |
| prescription-service | 8084 | healthconnect_prescription | Doctor writes prescription. **Feign → appointment service** |
| payment-service | 8085 | healthconnect_payment | Consultation fee payment, verification, history, invoices, refunds. **Feign → appointment & doctor service** |
| video-consultation-service | 8086 | healthconnect_video | Video rooms (Jitsi Meet), start / join / end. **Feign → appointment & payment service** |

Each service is a separate Maven project with the layers: `controller → service → repository`, plus `dto`, `entity`, `exception`, `security`, `config`.

## Prerequisites
* JDK 25, Maven 3.9+
* MySQL 8 running on `localhost:3306` (databases are created automatically)
* Default DB login is `root` / `root`. Change with env vars: `DB_USERNAME`, `DB_PASSWORD`

## Run

Easiest (Linux / macOS / Git-Bash): `./run-all.sh`

Or manually, one terminal each, **in this order**:
```
cd eureka-server && mvn spring-boot:run
cd patient-service && mvn spring-boot:run
cd doctor-service && mvn spring-boot:run
cd appointment-service && mvn spring-boot:run
cd prescription-service && mvn spring-boot:run
cd payment-service && mvn spring-boot:run
cd video-consultation-service && mvn spring-boot:run
cd api-gateway && mvn spring-boot:run
```
Check `http://localhost:8761` – all 7 services should be registered.

Run tests (JUnit + Mockito, no DB needed): `mvn test` inside any service folder.

## Security (JWT)
* `POST /api/patients/login` and `POST /api/doctors/login` return a JWT containing `userId`, `role` (`PATIENT` / `DOCTOR`) and `name`.
* Send it as `Authorization: Bearer <token>`.
* Gateway rejects requests without a valid token (only register/login are public). Each service validates the token again and checks the role.
* Passwords are stored with **BCrypt**. All services share the same `jwt.secret` (env var `JWT_SECRET`).
* Feign calls forward the caller's token (`FeignAuthInterceptor`).

## API (all through the gateway, `http://localhost:8080`)

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | /api/patients/register | public | Register patient |
| POST | /api/patients/login | public | Login → JWT |
| GET | /api/patients/{id} | logged in | Get patient |
| PUT | /api/patients/{id} | own patient | Update profile |
| POST | /api/doctors/register | public | Register doctor |
| POST | /api/doctors/login | public | Login → JWT |
| GET | /api/doctors?specialization=Cardiology | logged in | List / search doctors |
| GET | /api/doctors/{id} | logged in | Get doctor |
| PUT | /api/doctors/{id}/availability?available=false | own doctor | Toggle availability |
| POST | /api/appointments | PATIENT | Book appointment |
| GET | /api/appointments/{id} | its patient / doctor | Get appointment |
| GET | /api/appointments/patient/{patientId} | own patient | My appointments |
| GET | /api/appointments/doctor/{doctorId} | own doctor | My schedule |
| PUT | /api/appointments/{id}/cancel | its patient | Cancel |
| PUT | /api/appointments/{id}/complete | its doctor | Mark completed |
| POST | /api/prescriptions | DOCTOR | Write prescription (also completes the appointment) |
| GET | /api/prescriptions/{id} | its patient / doctor | Get prescription |
| GET | /api/prescriptions/appointment/{appointmentId} | its patient / doctor | By appointment |
| GET | /api/prescriptions/patient/{patientId} | own patient | My prescriptions |
| GET | /api/prescriptions/doctor/{doctorId} | own doctor | Prescriptions I wrote |
| GET | /api/payments/config | logged in | Payment mode (`RAZORPAY` / `SIMULATION`) |
| POST | /api/payments/initiate | PATIENT | Start paying for an appointment (creates PENDING payment + order) |
| POST | /api/payments/verify | PATIENT | Razorpay mode: verify signature → SUCCESS + invoice |
| POST | /api/payments/simulate | PATIENT | Simulation mode: `{paymentId, success}` → SUCCESS/FAILED |
| POST | /api/payments/{id}/failed | PATIENT | Mark a PENDING payment FAILED (Razorpay checkout failure) |
| GET | /api/payments/{id} | its patient / doctor | Get payment |
| GET | /api/payments/appointment/{appointmentId} | its patient / doctor | Latest payment of an appointment |
| GET | /api/payments/appointment/{appointmentId}/status | its patient / doctor | `{paid, status}` (used by video-consultation-service) |
| GET | /api/payments/patient/{patientId} | own patient | Payment history |
| GET | /api/payments/doctor/{doctorId} | own doctor | Payments received |
| GET | /api/payments/{id}/invoice | its patient / doctor | Invoice |
| POST | /api/payments/{id}/refund | its patient (after cancellation) / its doctor | Full refund |
| GET | /api/payments/{id}/refunds | its patient / doctor | Refunds of a payment |
| POST | /api/consultations | patient / doctor of the appointment | Create (or fetch) the video room – needs a paid BOOKED appointment |
| GET | /api/consultations/{id} | its patient / doctor | Get consultation |
| GET | /api/consultations/appointment/{appointmentId} | its patient / doctor | Consultation of an appointment |
| GET | /api/consultations/patient/{patientId} | own patient | My consultations |
| GET | /api/consultations/doctor/{doctorId} | own doctor | My consultations |
| POST | /api/consultations/{id}/start | its DOCTOR | SCHEDULED → IN_PROGRESS, returns Jitsi join details |
| POST | /api/consultations/{id}/join | its patient / doctor | Join (only while IN_PROGRESS) |
| POST | /api/consultations/{id}/end | its DOCTOR | IN_PROGRESS → COMPLETED |
| POST | /api/consultations/{id}/cancel | its patient / doctor | Cancel (only while SCHEDULED) |

Errors are returned as JSON: `{ "timestamp": "...", "status": 409, "message": "Email already registered" }`.

## Quick demo (curl)

```bash
G=http://localhost:8080

# 1. register a doctor and a patient
curl -X POST $G/api/doctors/register -H "Content-Type: application/json" -d '{
  "name":"Dr. Rao","email":"rao@mail.com","password":"secret1",
  "specialization":"Cardiology","experienceYears":10,"consultationFee":500}'
curl -X POST $G/api/patients/register -H "Content-Type: application/json" -d '{
  "name":"Asha","email":"asha@mail.com","password":"secret1",
  "age":25,"gender":"F","phone":"9876543210"}'

# 2. login (copy the "token" values)
curl -X POST $G/api/patients/login -H "Content-Type: application/json" -d '{"email":"asha@mail.com","password":"secret1"}'
curl -X POST $G/api/doctors/login  -H "Content-Type: application/json" -d '{"email":"rao@mail.com","password":"secret1"}'
PT=<patient token>   DT=<doctor token>

# 3. patient finds doctors and books (use a FUTURE date)
curl $G/api/doctors?specialization=Cardiology -H "Authorization: Bearer $PT"
curl -X POST $G/api/appointments -H "Authorization: Bearer $PT" -H "Content-Type: application/json" -d '{
  "doctorId":1,"appointmentTime":"2027-01-15T10:30:00","reason":"Chest pain"}'

# 4. doctor writes a prescription -> appointment becomes COMPLETED
curl -X POST $G/api/prescriptions -H "Authorization: Bearer $DT" -H "Content-Type: application/json" -d '{
  "appointmentId":1,"diagnosis":"Mild angina","medicines":"Aspirin 75mg once daily","notes":"Rest for a week"}'

# 5. patient reads it
curl $G/api/prescriptions/patient/1 -H "Authorization: Bearer $PT"
```

## Viva cheat-sheet
* **Why microservices?** Each business area has its own code, database and can be deployed/scaled separately.
* **Eureka**: services register by name (`spring.application.name`); gateway and Feign use names (`lb://doctor-service`) instead of hard-coded ports.
* **Gateway**: one public entry point; routes by path; rejects requests without a valid JWT.
* **Feign**: declarative REST client, e.g. `AppointmentService` calls `DoctorClient.getDoctor(id)` to check the doctor exists and is available.
* **JWT**: stateless login – no session on the server; the role is inside the token.
* **Database per service**: services store only IDs of other services' data (e.g. `patientId` in an appointment), never a foreign key across databases.
* **Prescription flow**: `@Transactional` – if the Feign call that completes the appointment fails, the saved prescription is rolled back.

## Notes
* Versions: Spring Boot 4.0.7, Spring Cloud 2025.1.2 (Oakwood), JJWT 0.12.6. Patch versions can be raised in each `pom.xml`.
* Kept simple on purpose: no Lombok, no caching, no message broker, DTOs are Java records.

## Payment & Video services (added later)

* **Payment mode** – with `RAZORPAY_KEY_ID` + `RAZORPAY_KEY_SECRET` (test-mode keys) set, payments go through Razorpay (order → Checkout → signature verification). With them empty, the service runs in **SIMULATION** mode (no gateway; a demo "Pay / Simulate failure" screen).
* **Payment rules** – only a patient can pay, only for his own `BOOKED` appointment; the amount is the doctor's `consultationFee`; one successful payment per appointment. Status: `PENDING → SUCCESS | FAILED` (a refund sets `refunded=true`). An invoice (`INV-yyyyMMdd-00007`) is created on success. Refund: patient only after the appointment is `CANCELLED`; doctor any time; full amount.
* **Video rules** – needs a paid, `BOOKED` appointment (disable with `REQUIRE_PAYMENT=false`). The doctor starts the call, then the patient can join. Room = `https://<JITSI_DOMAIN>/HealthConnect-<appointmentId>-<random>` (`JITSI_DOMAIN` defaults to `meet.jit.si`). Ending the call does **not** complete the appointment – writing the prescription does (existing behaviour).
* New services read `DB_USERNAME` / `DB_PASSWORD` (defaults: `root` / the password already used in your other `application.yml` files).
* Gateway: `/api/payments/**` → payment-service, `/api/consultations/**` → video-consultation-service. JWT rules are unchanged.
* See `TESTING-GUIDE.md` and `postman/HealthConnect.postman_collection.json`.
