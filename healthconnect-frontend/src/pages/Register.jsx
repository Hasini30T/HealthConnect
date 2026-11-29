import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import Alert from "../components/Alert.jsx";
import { api } from "../api/client.js";
import { useAuth } from "../context/AuthContext.jsx";
import { homePath } from "../utils.js";

const EMPTY = {
  name: "",
  email: "",
  password: "",
  age: "",
  gender: "Female",
  phone: "",
  specialization: "",
  experienceYears: "",
  consultationFee: "",
};

export default function Register() {
  const { user } = useAuth(); // only used to bounce already-logged-in users
  const navigate = useNavigate();
  const [role, setRole] = useState("PATIENT");
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to={homePath(user.role)} replace />;

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      if (role === "PATIENT") {
        await api.registerPatient({
          name: form.name,
          email: form.email,
          password: form.password,
          age: Number(form.age),
          gender: form.gender,
          phone: form.phone,
        });
      } else {
        await api.registerDoctor({
          name: form.name,
          email: form.email,
          password: form.password,
          specialization: form.specialization,
          experienceYears: Number(form.experienceYears),
          consultationFee: Number(form.consultationFee),
        });
      }
      // Registration OK. Do NOT log in and do NOT store a token:
      // send the user to the login page (with the matching role tab) and show a success message.
      navigate("/login", { state: { registered: true, role } });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <h1>Create account</h1>
        <div className="tabs">
          <button type="button" className={role === "PATIENT" ? "tab active" : "tab"} onClick={() => setRole("PATIENT")}>
            Patient
          </button>
          <button type="button" className={role === "DOCTOR" ? "tab active" : "tab"} onClick={() => setRole("DOCTOR")}>
            Doctor
          </button>
        </div>

        <Alert>{error}</Alert>

        <label>Full name</label>
        <input name="name" value={form.name} onChange={change} required />
        <label>Email</label>
        <input name="email" type="email" value={form.email} onChange={change} required />
        <label>Password (min 6 characters)</label>
        <input name="password" type="password" minLength={6} value={form.password} onChange={change} required />

        {role === "PATIENT" ? (
          <>
            <div className="row">
              <div>
                <label>Age</label>
                <input name="age" type="number" min="0" max="120" value={form.age} onChange={change} required />
              </div>
              <div>
                <label>Gender</label>
                <select name="gender" value={form.gender} onChange={change}>
                  <option>Female</option>
                  <option>Male</option>
                  <option>Other</option>
                </select>
              </div>
            </div>
            <label>Phone (10 digits)</label>
            <input name="phone" pattern="\d{10}" title="10 digit phone number" value={form.phone} onChange={change} required />
          </>
        ) : (
          <>
            <label>Specialization</label>
            <input name="specialization" placeholder="e.g. Cardiology" value={form.specialization} onChange={change} required />
            <div className="row">
              <div>
                <label>Experience (years)</label>
                <input name="experienceYears" type="number" min="0" value={form.experienceYears} onChange={change} required />
              </div>
              <div>
                <label>Consultation fee (₹)</label>
                <input name="consultationFee" type="number" min="1" step="any" value={form.consultationFee} onChange={change} required />
              </div>
            </div>
          </>
        )}

        <button className="btn btn-block" disabled={busy}>
          {busy ? "Creating…" : "Register"}
        </button>
        <p className="center">
          Already registered? <Link to="/login">Login</Link>
        </p>
      </form>
    </div>
  );
}
