import { api } from "../api/client.js";
import useAsync from "../hooks/useAsync.js";
import Alert from "./Alert.jsx";
import Modal from "./Modal.jsx";
import PrescriptionCard from "./PrescriptionCard.jsx";

/** Loads GET /api/prescriptions/appointment/{id} and shows it in a popup. */
export default function PrescriptionViewModal({ appointmentId, showFor, onClose }) {
  const { data, loading, error } = useAsync(() => api.getPrescriptionByAppointment(appointmentId), [appointmentId]);

  return (
    <Modal title="Prescription" onClose={onClose}>
      {loading && <p>Loading…</p>}
      {error && <Alert>{error}</Alert>}
      {data && <PrescriptionCard prescription={data} showFor={showFor} />}
    </Modal>
  );
}
