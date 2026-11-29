import { formatDateTime } from "../utils.js";

export default function PrescriptionCard({ prescription: p, showFor }) {
  return (
    <div className="card">
      <div className="card-head">
        <h3>Prescription #{p.id}</h3>
        <small>{formatDateTime(p.createdAt)}</small>
      </div>
      <p className="muted">
        {showFor === "doctor" ? `Patient: ${p.patientName}` : `Doctor: Dr. ${p.doctorName}`} · Appointment #
        {p.appointmentId}
      </p>
      <dl>
        <dt>Diagnosis</dt>
        <dd>{p.diagnosis}</dd>
        <dt>Medicines</dt>
        <dd className="pre">{p.medicines}</dd>
        {p.notes && (
          <>
            <dt>Notes</dt>
            <dd className="pre">{p.notes}</dd>
          </>
        )}
      </dl>
    </div>
  );
}
