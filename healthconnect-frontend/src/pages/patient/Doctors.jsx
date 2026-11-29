import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import Modal from "../../components/Modal.jsx";
import useAsync from "../../hooks/useAsync.js";
import { toLocalInputValue } from "../../utils.js";

function BookModal({ doctor, onClose, onBooked }) {
  const minTime = toLocalInputValue(new Date(Date.now() + 60 * 60 * 1000)); // at least 1 hour from now
  const [time, setTime] = useState(minTime);
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      await api.bookAppointment({
        doctorId: doctor.id,
        appointmentTime: time.length === 16 ? `${time}:00` : time, // LocalDateTime format
        reason,
      });
      onBooked();
    } catch (err) {
      setError(err.message); // e.g. "Doctor already has an appointment at this time"
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={`Book Dr. ${doctor.name}`} onClose={onClose}>
      <p className="muted">
        {doctor.specialization} · Fee ₹{doctor.consultationFee}
      </p>
      <form onSubmit={submit}>
        <Alert>{error}</Alert>
        <label>Date & time</label>
        <input type="datetime-local" min={minTime} value={time} onChange={(e) => setTime(e.target.value)} required />
        <label>Reason for consultation</label>
        <textarea rows="3" value={reason} onChange={(e) => setReason(e.target.value)} required />
        <button className="btn btn-block" disabled={busy}>
          {busy ? "Booking…" : "Confirm booking"}
        </button>
      </form>
    </Modal>
  );
}

export default function Doctors() {
  const [search, setSearch] = useState("");
  const [applied, setApplied] = useState("");
  const [selected, setSelected] = useState(null);
  const [success, setSuccess] = useState("");
  const { data: doctors, loading, error } = useAsync(() => api.listDoctors(applied), [applied]);

  function submit(e) {
    e.preventDefault();
    setApplied(search.trim());
  }

  return (
    <>
      <h2>Find a Doctor</h2>
      <form className="search-bar" onSubmit={submit}>
        <input
          placeholder="Search by specialization (e.g. Cardiology)"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <button className="btn">Search</button>
        {applied && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              setSearch("");
              setApplied("");
            }}
          >
            Clear
          </button>
        )}
      </form>

      {success && (
        <Alert type="success">
          {success} <Link to="/patient/appointments">View my appointments</Link>
        </Alert>
      )}
      <Alert>{error}</Alert>
      {loading && <p>Loading doctors…</p>}
      {doctors && doctors.length === 0 && <p className="muted">No doctors found.</p>}

      <div className="grid">
        {doctors?.map((d) => (
          <div className="card" key={d.id}>
            <div className="card-head">
              <h3>Dr. {d.name}</h3>
              <span className={d.available ? "badge badge-completed" : "badge badge-cancelled"}>
                {d.available ? "Available" : "Unavailable"}
              </span>
            </div>
            <p className="muted">{d.specialization}</p>
            <p>
              {d.experienceYears} yrs experience · <strong>₹{d.consultationFee}</strong>
            </p>
            <button className="btn btn-block" disabled={!d.available} onClick={() => setSelected(d)}>
              Book appointment
            </button>
          </div>
        ))}
      </div>

      {selected && (
        <BookModal
          doctor={selected}
          onClose={() => setSelected(null)}
          onBooked={() => {
            setSuccess(`Appointment booked with Dr. ${selected.name}.`);
            setSelected(null);
          }}
        />
      )}
    </>
  );
}
