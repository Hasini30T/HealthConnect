import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ApiError, api } from "../../api/client.js";
import Alert from "../../components/Alert.jsx";
import JitsiMeeting from "../../components/JitsiMeeting.jsx";
import StatusBadge from "../../components/StatusBadge.jsx";
import { useAuth } from "../../context/AuthContext.jsx";
import { formatDateTime } from "../../utils.js";

/**
 * Video consultation for one appointment (patient and doctor share this page).
 * Flow: room is created (once) -> doctor STARTS -> patient JOINS -> doctor ENDS -> prescription.
 */
export default function Consultation() {
  const { appointmentId } = useParams();
  const { user } = useAuth();
  const isDoctor = user.role === "DOCTOR";
  const base = isDoctor ? "/doctor" : "/patient";

  const [c, setC] = useState(null); // consultation
  const [join, setJoin] = useState(null); // JoinResponse while the call is open
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  // Only one load may run at a time. React StrictMode (dev) runs the mount effect twice and the 4-second
  // polling could overlap a slow request; without this guard two "create room" calls are sent at once.
  const inflight = useRef(null);

  const load = useCallback(
    (silent = false) => {
      if (inflight.current) return inflight.current;

      const run = (async () => {
        if (!silent) setLoading(true);
        try {
          let data;
          try {
            data = await api.getConsultationByAppointment(appointmentId);
          } catch (e) {
            if (!(e instanceof ApiError) || e.status !== 404) throw e;
            try {
              data = await api.createConsultation(appointmentId); // first visit: create the room
            } catch (e2) {
              if (!(e2 instanceof ApiError) || e2.status !== 409) throw e2;
              data = await api.getConsultationByAppointment(appointmentId); // someone created it a moment ago
            }
          }
          setC(data);
          if (!silent) setError("");
        } catch (e) {
          if (!silent) setError(e.message);
        } finally {
          if (!silent) setLoading(false);
          inflight.current = null;
        }
      })();

      inflight.current = run;
      return run;
    },
    [appointmentId]
  );

  useEffect(() => {
    load();
  }, [load]);

  // patient waits for the doctor: re-check every 4 seconds
  useEffect(() => {
    if (isDoctor || !c || c.status !== "SCHEDULED") return undefined;
    const t = setInterval(() => load(true), 4000);
    return () => clearInterval(t);
  }, [isDoctor, c, load]);

  async function act(fn) {
    setError("");
    setBusy(true);
    try {
      await fn();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  const start = () =>
    act(async () => {
      setJoin(await api.startConsultation(c.id));
      await load(true);
    });
  const joinCall = () =>
    act(async () => {
      setJoin(await api.joinConsultation(c.id));
      await load(true);
    });
  const end = () =>
    act(async () => {
      if (!window.confirm("End this consultation for everyone?")) return;
      await api.endConsultation(c.id);
      setJoin(null);
      await load(true);
    });
  const cancel = () =>
    act(async () => {
      if (!window.confirm("Cancel this video consultation?")) return;
      await api.cancelConsultation(c.id);
      await load(true);
    });

  return (
    <>
      <div className="page-head">
        <h2>Video consultation · Appointment #{appointmentId}</h2>
        <Link className="btn btn-outline btn-sm btn-link" to={`${base}/appointments`}>
          ← Appointments
        </Link>
      </div>
      <Alert>{error}</Alert>
      {error.toLowerCase().includes("payment") && !isDoctor && (
        <p>
          <Link to="/patient/appointments">Go to My Appointments to pay →</Link>
        </p>
      )}
      {loading && <p>Loading…</p>}

      {c && (
        <div className="consult-panel">
          <div className="consult-info">
            <div>
              <div className="muted">Doctor</div>
              <b>Dr. {c.doctorName}</b>
            </div>
            <div>
              <div className="muted">Patient</div>
              <b>{c.patientName}</b>
            </div>
            <div>
              <div className="muted">Appointment</div>
              <b>{formatDateTime(c.appointmentTime)}</b>
            </div>
            <div>
              <div className="muted">Status</div>
              <StatusBadge status={c.status} />
            </div>
          </div>

          {/* ---- not started */}
          {c.status === "SCHEDULED" && isDoctor && (
            <div className="actions">
              <button className="btn" disabled={busy} onClick={start}>
                Start consultation
              </button>
              <button className="btn btn-outline" disabled={busy} onClick={cancel}>
                Cancel room
              </button>
            </div>
          )}
          {c.status === "SCHEDULED" && !isDoctor && (
            <div className="waiting">
              <span className="pulse" />
              Waiting for Dr. {c.doctorName} to start the consultation… this page updates automatically.
            </div>
          )}

          {/* ---- running */}
          {c.status === "IN_PROGRESS" && !join && (
            <div className="actions">
              <button className="btn" disabled={busy} onClick={isDoctor ? start : joinCall}>
                {isDoctor ? "Rejoin call" : "Join video call"}
              </button>
              {isDoctor && (
                <button className="btn btn-danger" disabled={busy} onClick={end}>
                  End consultation
                </button>
              )}
            </div>
          )}
          {c.status === "IN_PROGRESS" && join && (
            <>
              <div className="actions">
                <button className="btn btn-outline btn-sm" onClick={() => setJoin(null)}>
                  Leave call
                </button>
                {isDoctor && (
                  <button className="btn btn-danger btn-sm" disabled={busy} onClick={end}>
                    End consultation
                  </button>
                )}
              </div>
              <JitsiMeeting join={join} onLeave={() => setJoin(null)} />
            </>
          )}

          {/* ---- finished */}
          {c.status === "COMPLETED" && (
            <>
              <Alert type="success">Consultation ended{c.endedAt ? ` at ${formatDateTime(c.endedAt)}` : ""}.</Alert>
              {isDoctor ? (
                <p>
                  Next step: <Link to="/doctor/appointments">write the prescription</Link> (this also completes the
                  appointment).
                </p>
              ) : (
                <p>
                  Your doctor will send a digital prescription. Check{" "}
                  <Link to="/patient/prescriptions">My Prescriptions</Link> once it is ready.
                </p>
              )}
            </>
          )}
          {c.status === "CANCELLED" && <p className="muted">This consultation was cancelled.</p>}
        </div>
      )}
    </>
  );
}
