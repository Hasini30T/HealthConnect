import { useState } from "react";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";

export default function Profile() {
  const { user } = useAuth();
  const { data, loading, error, reload } = useAsync(() => api.getDoctor(user.id), [user.id]);
  const [actionError, setActionError] = useState("");
  const [busy, setBusy] = useState(false);

  async function toggle() {
    setActionError("");
    setBusy(true);
    try {
      await api.setAvailability(user.id, !data.available);
      reload();
    } catch (e) {
      setActionError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <h2>My Profile</h2>
      <Alert>{error || actionError}</Alert>
      {loading && <p>Loading…</p>}
      {data && (
        <div className="card form-card">
          <h3>Dr. {data.name}</h3>
          <dl>
            <dt>Email</dt>
            <dd>{data.email}</dd>
            <dt>Specialization</dt>
            <dd>{data.specialization}</dd>
            <dt>Experience</dt>
            <dd>{data.experienceYears} years</dd>
            <dt>Consultation fee</dt>
            <dd>₹{data.consultationFee}</dd>
            <dt>Status</dt>
            <dd>
              <span className={data.available ? "badge badge-completed" : "badge badge-cancelled"}>
                {data.available ? "Accepting appointments" : "Not accepting appointments"}
              </span>
            </dd>
          </dl>
          <button className="btn" onClick={toggle} disabled={busy}>
            {data.available ? "Mark me unavailable" : "Mark me available"}
          </button>
        </div>
      )}
    </>
  );
}
