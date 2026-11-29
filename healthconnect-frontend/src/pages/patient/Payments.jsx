import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import RefundModal from "../../components/RefundModal.jsx";
import StatusBadge from "../../components/StatusBadge.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";
import { formatDateTime, formatMoney } from "../../utils.js";

export default function Payments() {
  const { user } = useAuth();
  const { data, loading, error, reload } = useAsync(() => api.getPatientPayments(user.id), [user.id]);
  const [refunding, setRefunding] = useState(null);
  const [notice, setNotice] = useState("");

  return (
    <>
      <h2>Payments & Invoices</h2>
      <Alert>{error}</Alert>
      <Alert type="success">{notice}</Alert>
      {loading && <p>Loading…</p>}
      {data && data.length === 0 && (
        <p className="muted">
          No payments yet. Pay for a booked appointment from <Link to="/patient/appointments">My Appointments</Link>.
        </p>
      )}

      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Appointment</th>
                <th>Doctor</th>
                <th>Amount</th>
                <th>Status</th>
                <th>Date</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {data.map((p) => (
                <tr key={p.id}>
                  <td>{p.id}</td>
                  <td>
                    #{p.appointmentId} · {formatDateTime(p.appointmentTime)}
                  </td>
                  <td>Dr. {p.doctorName}</td>
                  <td>{formatMoney(p.amount, p.currency)}</td>
                  <td>
                    <StatusBadge status={p.refunded ? "REFUNDED" : p.status} />
                    {p.status === "FAILED" && p.failureReason && <div className="muted">{p.failureReason}</div>}
                  </td>
                  <td>{formatDateTime(p.paidAt || p.createdAt)}</td>
                  <td className="actions">
                    {p.status === "SUCCESS" && (
                      <Link className="btn btn-outline btn-sm btn-link" to={`/patient/invoices/${p.id}`}>
                        Invoice
                      </Link>
                    )}
                    {p.status === "SUCCESS" && !p.refunded && (
                      <button className="btn btn-outline btn-sm" onClick={() => setRefunding(p)}>
                        Request refund
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {refunding && (
        <RefundModal
          payment={refunding}
          role="PATIENT"
          onClose={() => setRefunding(null)}
          onRefunded={() => {
            setRefunding(null);
            setNotice("Refund processed.");
            reload();
          }}
        />
      )}
    </>
  );
}
