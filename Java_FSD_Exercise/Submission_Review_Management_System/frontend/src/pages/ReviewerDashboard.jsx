import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import StatusBadge from '../components/StatusBadge.jsx';

const FILTERS = ['', 'PENDING', 'APPROVED', 'REJECTED'];

export default function ReviewerDashboard() {
  const [items, setItems] = useState([]);
  const [filter, setFilter] = useState('');
  const [comments, setComments] = useState({});
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);

  const load = useCallback(async () => {
    try {
      setItems(await api.allSubmissions(filter));
      setError('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, [filter]);
  useEffect(() => { load(); }, [load]);

  const decide = async (id, decision) => {
    setBusyId(id);
    setError('');
    try {
      await api.review(id, { decision, comment: comments[id] || '' });
    } catch (e) {
      setError(e.message);
    } finally {
      setBusyId(null);
      load();
    }
  };

  return (
    <>
      <h2>Reviewer dashboard</h2>
      <div className="row">
        {FILTERS.map((f) => (
          <button key={f || 'ALL'} className={`btn ${filter === f ? '' : 'secondary'}`} onClick={() => setFilter(f)}>
            {f || 'ALL'}
          </button>
        ))}
        <button className="btn secondary" onClick={load}>Refresh</button>
      </div>
      {error && <p className="error">{error}</p>}
      {loading ? <p className="muted">Loading…</p> : items.length === 0 ? (
        <p className="muted">No submissions found.</p>
      ) : (
        <div className="list">
          {items.map((s) => (
            <div className="card" key={s.id}>
              <div className="row between">
                <strong>{s.title}</strong>
                <StatusBadge status={s.status} />
              </div>
              <p className="muted">by {s.contributorName} · resubmissions {s.resubmissionCount}</p>
              <p>{s.description}</p>
              {s.reviewComment && <p className="comment">Comment: {s.reviewComment} {s.reviewedBy && `(${s.reviewedBy})`}</p>}
              {s.status === 'PENDING' && (
                <>
                  <input
                    placeholder="Comment (optional)"
                    maxLength={1000}
                    value={comments[s.id] || ''}
                    onChange={(e) => setComments({ ...comments, [s.id]: e.target.value })}
                  />
                  <div className="row">
                    <button className="btn approve" disabled={busyId === s.id} onClick={() => decide(s.id, 'APPROVED')}>Approve</button>
                    <button className="btn reject" disabled={busyId === s.id} onClick={() => decide(s.id, 'REJECTED')}>Reject</button>
                  </div>
                </>
              )}
            </div>
          ))}
        </div>
      )}
    </>
  );
}
