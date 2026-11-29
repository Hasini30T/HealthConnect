import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api/client.js";
import { formatDateTime, formatMoney } from "../utils.js";
import Alert from "./Alert.jsx";
import Modal from "./Modal.jsx";

const CHECKOUT_SRC = "https://checkout.razorpay.com/v1/checkout.js";

function loadRazorpayScript() {
  return new Promise((resolve, reject) => {
    if (window.Razorpay) return resolve();
    const script = document.createElement("script");
    script.src = CHECKOUT_SRC;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error("Could not load Razorpay Checkout. Check your internet connection."));
    document.body.appendChild(script);
  });
}

/**
 * Pays the consultation fee of one appointment.
 *  - POST /api/payments/initiate  -> creates a PENDING payment (+ Razorpay order)
 *  - RAZORPAY mode:   opens Razorpay Checkout, then POST /api/payments/verify
 *  - SIMULATION mode: demo card screen, then POST /api/payments/simulate
 */
export default function PaymentModal({ appointment, onClose, onDone }) {
  const [order, setOrder] = useState(null);
  const [result, setResult] = useState(null); // final payment response on success
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const started = useRef(false); // StrictMode runs effects twice in dev - create only one order

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    api
      .initiatePayment(appointment.id)
      .then(setOrder)
      .catch((e) => setError(e.message));
  }, [appointment.id]);

  async function paySimulated(success) {
    setError("");
    setBusy(true);
    try {
      const res = await api.simulatePayment(order.paymentId, success);
      if (res.status === "SUCCESS") {
        setResult(res);
        onDone();
      } else {
        setError("Payment declined (simulated). You can try again.");
      }
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function payWithRazorpay() {
    setError("");
    setBusy(true);
    try {
      await loadRazorpayScript();
      const rzp = new window.Razorpay({
        key: order.razorpayKeyId,
        order_id: order.razorpayOrderId,
        amount: order.amountInPaise,
        currency: order.currency,
        name: "HealthConnect",
        description: `Consultation with Dr. ${order.doctorName}`,
        handler: async (response) => {
          try {
            const res = await api.verifyPayment({
              paymentId: order.paymentId,
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            setResult(res);
            onDone();
          } catch (e) {
            setError(e.message);
          } finally {
            setBusy(false);
          }
        },
        modal: { ondismiss: () => setBusy(false) },
        theme: { color: "#0f766e" },
      });
      rzp.on("payment.failed", (resp) => {
        api.markPaymentFailed(order.paymentId, resp?.error?.description).catch(() => {});
        setError(resp?.error?.description || "Payment failed. Please try again.");
        setBusy(false);
      });
      rzp.open();
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }

  if (result) {
    return (
      <Modal title="Payment successful" onClose={onClose}>
        <Alert type="success">
          {formatMoney(result.amount, result.currency)} paid to Dr. {result.doctorName}.
        </Alert>
        <p className="muted">
          Payment #{result.id} · {result.razorpayPaymentId}
        </p>
        <div className="btn-row">
          <Link className="btn btn-link" to={`/patient/invoices/${result.id}`}>
            View invoice
          </Link>
          <Link className="btn btn-outline btn-link" to={`/patient/consultation/${result.appointmentId}`}>
            Go to video consultation
          </Link>
        </div>
      </Modal>
    );
  }

  return (
    <Modal title="Pay consultation fee" onClose={onClose}>
      <Alert>{error}</Alert>
      {!order && !error && <p>Preparing payment…</p>}

      {order && (
        <>
          <div className="pay-summary">
            <div className="row">
              <span>Doctor</span>
              <span>Dr. {order.doctorName}</span>
            </div>
            <div className="row">
              <span>Appointment</span>
              <span>
                #{order.appointmentId} · {formatDateTime(order.appointmentTime)}
              </span>
            </div>
            <div className="row total">
              <span>Total</span>
              <span>{formatMoney(order.amount, order.currency)}</span>
            </div>
          </div>

          {order.mode === "RAZORPAY" ? (
            <>
              <p className="muted">Secure payment via Razorpay (test mode). Use Razorpay's test card / UPI details.</p>
              <button className="btn btn-block" disabled={busy} onClick={payWithRazorpay}>
                {busy ? "Waiting for payment…" : `Pay ${formatMoney(order.amount, order.currency)} with Razorpay`}
              </button>
            </>
          ) : (
            <>
              <div className="sim-box">
                <b>Demo payment (simulation mode).</b> No Razorpay keys are configured on the server, so no real
                gateway is used and no card is charged. Choose an outcome below.
              </div>
              <label>Card number</label>
              <input value="4111 1111 1111 1111" readOnly />
              <div className="btn-row">
                <button className="btn" disabled={busy} onClick={() => paySimulated(true)}>
                  {busy ? "Processing…" : `Pay ${formatMoney(order.amount, order.currency)}`}
                </button>
                <button className="btn btn-danger" disabled={busy} onClick={() => paySimulated(false)}>
                  Simulate failure
                </button>
              </div>
            </>
          )}
        </>
      )}
    </Modal>
  );
}
