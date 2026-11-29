import { useEffect, useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import Alert from "../components/Alert.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import { homePath } from "../utils.js";

export default function Login() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  // Coming from the Register page: preselect the same role tab and show a success message
  const [role, setRole] = useState(location.state?.role ?? "PATIENT");
  const [success, setSuccess] = useState(location.state?.registered ? "Registration successful! Please login." : "");
  const [form, setForm] = useState({ email: "", password: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  // Clear the router state so the message does not come back after a page refresh
  useEffect(() => {
    if (location.state) navigate(location.pathname, { replace: true, state: null });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  if (user) return <Navigate to={homePath(user.role)} replace />;

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError("");
    setSuccess("");
    setBusy(true);
    try {
      // the token is stored only here, after a successful login
      const data = await login(role, form);
      navigate(homePath(data.role));
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <h1>🩺 HealthConnect</h1>
        <p className="muted">Virtual consultations with trusted doctors</p>

        <div className="tabs">
          <button type="button" className={role === "PATIENT" ? "tab active" : "tab"} onClick={() => setRole("PATIENT")}>
            I'm a Patient
          </button>
          <button type="button" className={role === "DOCTOR" ? "tab active" : "tab"} onClick={() => setRole("DOCTOR")}>
            I'm a Doctor
          </button>
        </div>

        <Alert type="success">{success}</Alert>
        <Alert>{error}</Alert>
        <label>Email</label>
        <input name="email" type="email" value={form.email} onChange={change} required />
        <label>Password</label>
        <input name="password" type="password" value={form.password} onChange={change} required />

        <button className="btn btn-block" disabled={busy}>
          {busy ? "Logging in…" : "Login"}
        </button>
        <p className="center">
          New here? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </div>
  );
}
