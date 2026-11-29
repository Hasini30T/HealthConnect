export default function StatusBadge({ status }) {
  return <span className={`badge badge-${status.toLowerCase().replace(/_/g, "-")}`}>{status.replace(/_/g, " ")}</span>;
}
