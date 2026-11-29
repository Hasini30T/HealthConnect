import { useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import PaymentModal from "../../components/PaymentModal.jsx";
import PrescriptionViewModal from "../../components/PrescriptionViewModal.jsx";
import StatusBadge from "../../components/StatusBadge.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";
import { formatDateTime, paymentStatusFor } from "../../utils.js";

export default function Appointments() {
  const { user } = useAuth();
  const { data, loading, error, reload } = useAsync(() => api.getPatientAppointments(user.id), [user.id]);
  // payment status per appointment (payment-service); a failure here must not break the page
  const { data: payments, reload: reloadPayments } = useAsync(
    () => api.getPatientPayments(user.id).catch(() => []),
    [user.id]
  );
  const [actionError, setActionError] = useState("");
  const [viewing, setViewing] = useState(null);
  const [paying, setPaying] = useState(null);

  async function cancel(id) {
    if (!window.confirm("Cancel this appointment?")) return;
    setActionError("");
    try {
      await api.cancelAppointment(id);
      reload();
    } catch (e) {
      setActionError(e.message);
    }
  }

  return (
    <>
      <h2>My Appointments</h2>
      <Alert>{error || actionError}</Alert>
      {loading && <p>Loading…</p>}
      {data && data.length === 0 && <p className="muted">You have no appointments yet.</p>}

      {data && data.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Doctor</th>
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
                  <td>Dr. {a.doctorName}</td>
                  <td>{formatDateTime(a.appointmentTime)}</td>
                  <td>{a.reason}</td>
                  <td>
                    <StatusBadge status={a.status} />
                  </td>
                  <td>
                    <StatusBadge status={pay.status} />
                  </td>
                  <td className="actions">
                    {a.status === "BOOKED" && pay.status !== "SUCCESS" && (
                      <button className="btn btn-sm" onClick={() => setPaying(a)}>
                        {pay.status === "FAILED" ? "Retry payment" : "Pay now"}
                      </button>
                    )}
                    {a.status === "BOOKED" && pay.status === "SUCCESS" && (
                      <Link className="btn btn-sm btn-link" to={`/patient/consultation/${a.id}`}>
                        Video consultation
                      </Link>
                    )}
                    {a.status === "BOOKED" && (
                      <button className="btn btn-danger btn-sm" onClick={() => cancel(a.id)}>
                        Cancel
                      </button>
                    )}
                    {a.status === "CANCELLED" && pay.status === "SUCCESS" && (
                      <Link className="btn btn-outline btn-sm btn-link" to="/patient/payments">
                        Request refund
                      </Link>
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

      {paying && (
        <PaymentModal
          appointment={paying}
          onClose={() => setPaying(null)}
          onDone={reloadPayments}
        />
      )}
      {viewing && <PrescriptionViewModal appointmentId={viewing} showFor="patient" onClose={() => setViewing(null)} />}
    </>
  );
}
