// All backend calls live in this one file. Every path below matches a controller in the Spring services
// and goes through the API Gateway (proxied by Vite in development).

// Where the API Gateway lives.
//  - local dev : leave VITE_API_URL unset -> BASE is "" and Vite's proxy (vite.config.js) forwards /api to localhost:8080
//  - Vercel    : set VITE_API_URL = public URL of the gateway on Render, e.g. https://api-gateway-xxxx.onrender.com
// A trailing "/" or a trailing "/api" is removed, so both forms work.
const BASE = (import.meta.env.VITE_API_URL ?? "")
  .trim()
  .replace(/\/+$/, "")
  .replace(/\/api$/i, "");
const STORAGE_KEY = "hc_user";

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

export function getStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY));
  } catch {
    return null;
  }
}
export function storeUser(user) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(user));
}
export function clearUser() {
  localStorage.removeItem(STORAGE_KEY);
}

async function request(method, path, body, { auth = true } = {}) {
  const headers = {};
  if (body !== undefined) headers["Content-Type"] = "application/json";
  const user = getStoredUser();
  if (auth && user?.token) headers.Authorization = `Bearer ${user.token}`;

  let res;
  try {
    res = await fetch(BASE + path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    // fetch() itself failed: server down / wrong URL / blocked by CORS / mixed content (http backend on https page)
    let msg = "Cannot reach the server. Is the API Gateway running on port 8080?";
    if (!import.meta.env.DEV) {
      msg = BASE
        ? `Cannot reach the API at ${BASE}. Check the URL, that the gateway is running, and that CORS_ALLOWED_ORIGINS on the gateway includes ${window.location.origin}`
        : "Backend URL is not configured. Set VITE_API_URL to your API Gateway URL and redeploy.";
    }
    throw new ApiError(0, msg);
  }

  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }

  if (!res.ok) {
    // Backend error format: { timestamp, status, message }
    if (res.status === 401 && auth) {
      clearUser();
      window.dispatchEvent(new Event("hc-unauthorized")); // AuthContext logs the user out
    }
    let fallback = `Request failed (${res.status})`;
    if (res.status === 401) fallback = "Session expired. Please login again.";
    // A 404 without a { message } body never came from our services (hosting page or gateway "no route")
    if (res.status === 404 && !(data && data.message) && !import.meta.env.DEV) {
      fallback = BASE
        ? `API route not found at ${BASE}${path}. VITE_API_URL must be the gateway URL only.`
        : "Backend URL is not configured. Set VITE_API_URL to your API Gateway URL and redeploy.";
    }
    throw new ApiError(res.status, (data && data.message) || fallback);
  }
  return data;
}

const get = (path) => request("GET", path);
const post = (path, body, opts) => request("POST", path, body, opts);
const put = (path, body) => request("PUT", path, body);

export const api = {
  // ---- patient-service
  registerPatient: (data) => post("/api/patients/register", data, { auth: false }),
  loginPatient: (data) => post("/api/patients/login", data, { auth: false }),
  getPatient: (id) => get(`/api/patients/${id}`),
  updatePatient: (id, data) => put(`/api/patients/${id}`, data),

  // ---- doctor-service
  registerDoctor: (data) => post("/api/doctors/register", data, { auth: false }),
  loginDoctor: (data) => post("/api/doctors/login", data, { auth: false }),
  listDoctors: (specialization) =>
    get("/api/doctors" + (specialization ? `?specialization=${encodeURIComponent(specialization)}` : "")),
  getDoctor: (id) => get(`/api/doctors/${id}`),
  setAvailability: (id, available) => put(`/api/doctors/${id}/availability?available=${available}`),

  // ---- appointment-service
  bookAppointment: (data) => post("/api/appointments", data),
  getPatientAppointments: (patientId) => get(`/api/appointments/patient/${patientId}`),
  getDoctorAppointments: (doctorId) => get(`/api/appointments/doctor/${doctorId}`),
  cancelAppointment: (id) => put(`/api/appointments/${id}/cancel`),
  completeAppointment: (id) => put(`/api/appointments/${id}/complete`),

  // ---- prescription-service
  createPrescription: (data) => post("/api/prescriptions", data),
  getPatientPrescriptions: (patientId) => get(`/api/prescriptions/patient/${patientId}`),
  getDoctorPrescriptions: (doctorId) => get(`/api/prescriptions/doctor/${doctorId}`),
  getPrescriptionByAppointment: (appointmentId) => get(`/api/prescriptions/appointment/${appointmentId}`),

  // ---- payment-service
  getPaymentConfig: () => get("/api/payments/config"),
  initiatePayment: (appointmentId) => post("/api/payments/initiate", { appointmentId }),
  verifyPayment: (data) => post("/api/payments/verify", data), // Razorpay mode
  simulatePayment: (paymentId, success) => post("/api/payments/simulate", { paymentId, success }), // demo mode
  markPaymentFailed: (paymentId, reason) => post(`/api/payments/${paymentId}/failed`, { reason }),
  getPatientPayments: (patientId) => get(`/api/payments/patient/${patientId}`),
  getDoctorPayments: (doctorId) => get(`/api/payments/doctor/${doctorId}`),
  getInvoice: (paymentId) => get(`/api/payments/${paymentId}/invoice`),
  refundPayment: (paymentId, reason) => post(`/api/payments/${paymentId}/refund`, { reason }),
  getRefunds: (paymentId) => get(`/api/payments/${paymentId}/refunds`),

  // ---- video-service (Jitsi Meet)
  createConsultation: (appointmentId) => post("/api/consultations", { appointmentId }),
  getConsultationByAppointment: (appointmentId) => get(`/api/consultations/appointment/${appointmentId}`),
  startConsultation: (id) => post(`/api/consultations/${id}/start`), // doctor
  joinConsultation: (id) => post(`/api/consultations/${id}/join`),
  endConsultation: (id) => post(`/api/consultations/${id}/end`), // doctor
  cancelConsultation: (id) => post(`/api/consultations/${id}/cancel`),
};
