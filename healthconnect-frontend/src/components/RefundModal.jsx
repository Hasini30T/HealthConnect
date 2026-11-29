import { useState } from "react";
import { api } from "../api/client.js";
import { formatMoney } from "../utils.js";
import Alert from "./Alert.jsx";
import Modal from "./Modal.jsx";

/** POST /api/payments/{id}/refund  (patient: only after the appointment is cancelled; doctor: any time) */
export default function RefundModal({ payment, role, onClose, onRefunded }) {
  const [reason, setReason] = useState(role === "PATIENT" ? "Appointment cancelled" : "");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      await api.refundPayment(payment.id, reason);
      onRefunded();
    } catch (err) {
      setError(err.message); // e.g. "A refund can be requested only after the appointment is cancelled"
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={`Refund payment #${payment.id}`} onClose={onClose}>
      <p className="muted">
        {formatMoney(payment.amount, payment.currency)} · appointment #{payment.appointmentId}
        {role === "PATIENT" && " · refunds are available after you cancel the appointment"}
      </p>
      <form onSubmit={submit}>
        <Alert>{error}</Alert>
        <label>Reason</label>
        <textarea rows="3" value={reason} onChange={(e) => setReason(e.target.value)} required />
        <button className="btn btn-block" disabled={busy}>
          {busy ? "Processing…" : "Refund full amount"}
        </button>
      </form>
    </Modal>
  );
}
