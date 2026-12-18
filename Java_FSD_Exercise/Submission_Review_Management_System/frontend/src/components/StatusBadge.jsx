export default function StatusBadge({ status }) {
  return <span className={`pill status-${status}`}>{status}</span>;
}
