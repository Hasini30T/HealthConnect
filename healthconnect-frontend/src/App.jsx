import { Navigate, Outlet, Route, Routes } from "react-router-dom";
import { useAuth } from "./context/AuthContext.jsx";
import Navbar from "./components/Navbar.jsx";
import ProtectedRoute from "./components/ProtectedRoute.jsx";
import { homePath } from "./utils.js";

import Login from "./pages/Login.jsx";
import Register from "./pages/Register.jsx";
import PatientDoctors from "./pages/patient/Doctors.jsx";
import PatientAppointments from "./pages/patient/Appointments.jsx";
import PatientPrescriptions from "./pages/patient/Prescriptions.jsx";
import PatientProfile from "./pages/patient/Profile.jsx";
import DoctorAppointments from "./pages/doctor/Appointments.jsx";
import DoctorPrescriptions from "./pages/doctor/Prescriptions.jsx";
import DoctorProfile from "./pages/doctor/Profile.jsx";
import PatientPayments from "./pages/patient/Payments.jsx";
import DoctorPayments from "./pages/doctor/Payments.jsx";
import Invoice from "./pages/shared/Invoice.jsx";
import Consultation from "./pages/shared/Consultation.jsx";

function Layout() {
  return (
    <>
      <Navbar />
      <main className="container">
        <Outlet />
      </main>
    </>
  );
}

function Home() {
  const { user } = useAuth();
  return <Navigate to={user ? homePath(user.role) : "/login"} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />

      <Route
        path="/patient"
        element={
          <ProtectedRoute role="PATIENT">
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route index element={<Navigate to="doctors" replace />} />
        <Route path="doctors" element={<PatientDoctors />} />
        <Route path="appointments" element={<PatientAppointments />} />
        <Route path="prescriptions" element={<PatientPrescriptions />} />
        <Route path="payments" element={<PatientPayments />} />
        <Route path="invoices/:paymentId" element={<Invoice />} />
        <Route path="consultation/:appointmentId" element={<Consultation />} />
        <Route path="profile" element={<PatientProfile />} />
      </Route>

      <Route
        path="/doctor"
        element={
          <ProtectedRoute role="DOCTOR">
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route index element={<Navigate to="appointments" replace />} />
        <Route path="appointments" element={<DoctorAppointments />} />
        <Route path="prescriptions" element={<DoctorPrescriptions />} />
        <Route path="payments" element={<DoctorPayments />} />
        <Route path="invoices/:paymentId" element={<Invoice />} />
        <Route path="consultation/:appointmentId" element={<Consultation />} />
        <Route path="profile" element={<DoctorProfile />} />
      </Route>

      <Route path="*" element={<Home />} />
    </Routes>
  );
}
