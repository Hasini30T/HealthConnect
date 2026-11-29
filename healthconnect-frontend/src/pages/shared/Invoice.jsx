import { Link, useParams } from "react-router-dom";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";
import { formatDateTime, formatMoney } from "../../utils.js";

/** GET /api/payments/{paymentId}/invoice - printable invoice (Print -> "Save as PDF"). Used by patient and doctor. */
export default function Invoice() {
  const { paymentId } = useParams();
  const { user } = useAuth();
  const { data: inv, loading, error } = useAsync(() => api.getInvoice(paymentId), [paymentId]);
  const back = user.role === "DOCTOR" ? "/doctor/payments" : "/patient/payments";

  return (
    <>
      <div className="page-head no-print">
        <h2>Invoice</h2>
        <div className="actions">
          <Link className="btn btn-outline btn-sm btn-link" to={back}>
            ← Back
          </Link>
          {inv && (
            <button className="btn btn-sm" onClick={() => window.print()}>
              Print / Save as PDF
            </button>
          )}
        </div>
      </div>
      <Alert>{error}</Alert>
      {loading && <p>Loading…</p>}

      {inv && (
        <div className="invoice">
          <div className="invoice-head">
            <div>
              <h1>🩺 HealthConnect</h1>
              <div className="muted">Telemedicine & Virtual Consultation</div>
            </div>
            <div style={{ textAlign: "right" }}>
              <b>{inv.invoiceNumber}</b>
              <div className="muted">Issued {formatDateTime(inv.issuedAt)}</div>
              <span className={`stamp ${inv.refunded ? "refunded" : ""}`}>{inv.refunded ? "REFUNDED" : "PAID"}</span>
            </div>
          </div>

          <dl>
            <dt>Billed to</dt>
            <dd>{inv.patientName}</dd>
            <dt>Doctor</dt>
            <dd>Dr. {inv.doctorName}</dd>
            <dt>Consultation date</dt>
            <dd>{formatDateTime(inv.appointmentTime)}</dd>
          </dl>

          <table>
            <thead>
              <tr>
                <th>Description</th>
                <th style={{ textAlign: "right" }}>Amount</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>{inv.description}</td>
                <td style={{ textAlign: "right" }}>{formatMoney(inv.amount, inv.currency)}</td>
              </tr>
            </tbody>
          </table>
          <div className="invoice-total">Total: {formatMoney(inv.amount, inv.currency)}</div>

          <p className="muted">
            Payment #{inv.paymentId} · {inv.paymentMode === "RAZORPAY" ? "Razorpay (test mode)" : "Demo payment (simulation)"} ·
            Ref {inv.razorpayPaymentId}
          </p>
        </div>
      )}
    </>
  );
}
