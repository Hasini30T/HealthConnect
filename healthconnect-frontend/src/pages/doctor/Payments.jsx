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
  const { data, loading, error, reload } = useAsync(() => api.getDoctorPayments(user.id), [user.id]);
  const [refunding, setRefunding] = useState(null);
  const [notice, setNotice] = useState("");

  const earned = (data || []).filter((p) => p.status === "SUCCESS" && !p.refunded);
  const total = earned.reduce((sum, p) => sum + Number(p.amount), 0);

  return (
    <>
      <h2>Payments received</h2>
      <Alert>{error}</Alert>
      <Alert type="success">{notice}</Alert>
      {loading && <p>Loading…</p>}

      {data && (
        <div className="stat-row">
          <div className="stat">
            <b>{formatMoney(total)}</b>
            <span>Earned (after refunds)</span>
          </div>
          <div className="stat">
            <b>{earned.length}</b>
            <span>Paid consultations</span>
          </div>
          <div className="stat">
            <b>{data.filter((p) => p.refunded).length}</b>
            <span>Refunded</span>
          </div>
        </div>
      )}

      {data && data.length === 0 && <p className="muted">No payments received yet.</p>}
      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Patient</th>
                <th>Appointment</th>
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
                  <td>{p.patientName}</td>
                  <td>
                    #{p.appointmentId} · {formatDateTime(p.appointmentTime)}
                  </td>
                  <td>{formatMoney(p.amount, p.currency)}</td>
                  <td>
                    <StatusBadge status={p.refunded ? "REFUNDED" : p.status} />
                  </td>
                  <td>{formatDateTime(p.paidAt || p.createdAt)}</td>
                  <td className="actions">
                    {p.status === "SUCCESS" && (
                      <Link className="btn btn-outline btn-sm btn-link" to={`/doctor/invoices/${p.id}`}>
                        Invoice
                      </Link>
                    )}
                    {p.status === "SUCCESS" && !p.refunded && (
                      <button className="btn btn-outline btn-sm" onClick={() => setRefunding(p)}>
                        Refund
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
          role="DOCTOR"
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
