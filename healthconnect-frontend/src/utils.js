export function homePath(role) {
  return role === "DOCTOR" ? "/doctor/appointments" : "/patient/doctors";
}

export function formatDateTime(iso) {
  if (!iso) return "-";
  return new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });
}

/** Value for <input type="datetime-local"> (local time, no seconds). */
export function toLocalInputValue(date) {
  const pad = (n) => String(n).padStart(2, "0");
  return (
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}` +
    `T${pad(date.getHours())}:${pad(date.getMinutes())}`
  );
}

export function formatMoney(amount, currency = "INR") {
  if (amount === null || amount === undefined) return "-";
  return new Intl.NumberFormat("en-IN", { style: "currency", currency }).format(amount);
}

/** One status per appointment for the Payment column: NOT_PAID, PENDING, FAILED, SUCCESS or REFUNDED. */
export function paymentStatusFor(payments, appointmentId) {
  const list = (payments || []).filter((p) => p.appointmentId === appointmentId); // already newest first
  if (list.length === 0) return { status: "NOT_PAID", payment: null };
  const paid = list.find((p) => p.status === "SUCCESS" && !p.refunded);
  if (paid) return { status: "SUCCESS", payment: paid };
  const refunded = list.find((p) => p.refunded);
  if (refunded) return { status: "REFUNDED", payment: refunded };
  return { status: list[0].status, payment: list[0] };
}
