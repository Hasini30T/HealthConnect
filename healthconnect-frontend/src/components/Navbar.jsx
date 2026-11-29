import { NavLink, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";

const LINKS = {
  PATIENT: [
    ["/patient/doctors", "Find Doctors"],
    ["/patient/appointments", "My Appointments"],
    ["/patient/payments", "Payments & Invoices"],
    ["/patient/prescriptions", "My Prescriptions"],
    ["/patient/profile", "Profile"],
  ],
  DOCTOR: [
    ["/doctor/appointments", "My Schedule"],
    ["/doctor/payments", "Payments"],
    ["/doctor/prescriptions", "Prescriptions"],
    ["/doctor/profile", "Profile"],
  ],
};

export default function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate("/login");
  }

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <span className="brand">🩺 HealthConnect</span>
        <nav>
          {LINKS[user.role].map(([to, label]) => (
            <NavLink key={to} to={to} className={({ isActive }) => (isActive ? "active" : "")}>
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="navbar-user">
          <span>
            {user.role === "DOCTOR" ? "Dr. " : ""}
            {user.name} <small>({user.role.toLowerCase()})</small>
          </span>
          <button className="btn btn-outline btn-sm" onClick={handleLogout}>
            Logout
          </button>
        </div>
      </div>
    </header>
  );
}
