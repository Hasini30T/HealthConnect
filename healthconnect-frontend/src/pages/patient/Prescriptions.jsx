import { api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import PrescriptionCard from "../../components/PrescriptionCard.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import useAsync from "../../hooks/useAsync.js";

export default function Prescriptions() {
  const { user } = useAuth();
  const { data, loading, error } = useAsync(() => api.getPatientPrescriptions(user.id), [user.id]);

  return (
    <>
      <h2>My Prescriptions</h2>
      <Alert>{error}</Alert>
      {loading && <p>Loading…</p>}
      {data && data.length === 0 && <p className="muted">No prescriptions yet.</p>}
      <div className="grid">
        {data?.map((p) => (
          <PrescriptionCard key={p.id} prescription={p} showFor="patient" />
        ))}
      </div>
    </>
  );
}
