import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import Modal from "../../components/Modal.jsx";
import PrescriptionViewModal from "../../components/PrescriptionViewModal.jsx";
import StatusBadge from "../../components/StatusBadge.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";
import { formatDateTime, paymentStatusFor } from "../../utils.js";

function PrescribeModal({ appointment, onClose, onSaved }) {
  const [form, setForm] = useState({ diagnosis: "", medicines: "", notes: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      // backend also marks the appointment COMPLETED (prescription-service -> Feign -> appointment-service)
      await api.createPrescription({ appointmentId: appointment.id, ...form });
      onSaved();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={`Prescription for ${appointment.patientName}`} onClose={onClose}>
      <p className="muted">
        Appointment #{appointment.id} · {formatDateTime(appointment.appointmentTime)} · {appointment.reason}
      </p>
      <form onSubmit={submit}>
        <Alert>{error}</Alert>
        <label>Diagnosis</label>
        <input name="diagnosis" value={form.diagnosis} onChange={change} required />
        <label>Medicines & dosage</label>
        <textarea name="medicines" rows="4" value={form.medicines} onChange={change} required />
        <label>Notes (optional)</label>
        <textarea name="notes" rows="2" value={form.notes} onChange={change} />
        <button className="btn btn-block" disabled={busy}>
          {busy ? "Saving…" : "Save prescription & complete"}
        </button>
      </form>
    </Modal>
  );
}

export default function Appointments() {
  const { user } = useAuth();
  const { data, loading, error, reload } = useAsync(() => api.getDoctorAppointments(user.id), [user.id]);
  const { data: payments } = useAsync(() => api.getDoctorPayments(user.id).catch(() => []), [user.id]);
  const [actionError, setActionError] = useState("");
  const [prescribing, setPrescribing] = useState(null);
  const [viewing, setViewing] = useState(null);

  async function complete(id) {
    if (!window.confirm("Mark this appointment as completed without a prescription?")) return;
    setActionError("");
    try {
      await api.completeAppointment(id);
      reload();
    } catch (e) {
      setActionError(e.message);
    }
  }

  return (
    <>
      <h2>My Schedule</h2>
      <Alert>{error || actionError}</Alert>
      {loading && <p>Loading…</p>}
      {data && data.length === 0 && <p className="muted">No appointments booked with you yet.</p>}

      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Patient</th>
                <th>Date & time</th>
                <th>Reason</th>
                <th>Status</th>
                <th>Payment</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {data.map((a) => {
                const pay = paymentStatusFor(payments, a.id);
                return (
                <tr key={a.id}>
                  <td>{a.id}</td>
                  <td>{a.patientName}</td>
                  <td>{formatDateTime(a.appointmentTime)}</td>
                  <td>{a.reason}</td>
                  <td>
                    <StatusBadge status={a.status} />
                  </td>
                  <td>
                    <StatusBadge status={pay.status} />
                  </td>
                  <td className="actions">
                    {a.status === "BOOKED" && pay.status === "SUCCESS" && (
                      <Link className="btn btn-sm btn-link" to={`/doctor/consultation/${a.id}`}>
                        Video consultation
                      </Link>
                    )}
                    {a.status === "BOOKED" && (
                      <>
                        <button className="btn btn-sm" onClick={() => setPrescribing(a)}>
                          Write prescription
                        </button>
                        <button className="btn btn-outline btn-sm" onClick={() => complete(a.id)}>
                          Mark completed
                        </button>
                      </>
                    )}
                    {a.status === "COMPLETED" && (
                      <button className="btn btn-outline btn-sm" onClick={() => setViewing(a.id)}>
                        View prescription
                      </button>
                    )}
                  </td>
                </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {prescribing && (
        <PrescribeModal
          appointment={prescribing}
          onClose={() => setPrescribing(null)}
          onSaved={() => {
            setPrescribing(null);
            reload();
          }}
        />
      )}
      {viewing && <PrescriptionViewModal appointmentId={viewing} showFor="doctor" onClose={() => setViewing(null)} />}
    </>
  );
}
