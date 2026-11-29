// All backend calls live in this one file. Every path below matches a controller in the Spring services
// and goes through the API Gateway (proxied by Vite in development).

const BASE = import.meta.env.VITE_API_URL ?? "";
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
    throw new ApiError(0, "Cannot reach the server. Is the API Gateway running on port 8080?");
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
    const fallback = res.status === 401 ? "Session expired. Please login again." : `Request failed (${res.status})`;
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
