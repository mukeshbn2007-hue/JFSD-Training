import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import StatusBadge from '../components/StatusBadge.jsx';

const empty = { title: '', description: '' };

export default function ContributorDashboard() {
  const [items, setItems] = useState([]);
  const [form, setForm] = useState(empty);
  const [editing, setEditing] = useState(null); // submission being resubmitted
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);

  // Status always comes from the database: reload the list from the API.
  const load = useCallback(async () => {
    try {
      setItems(await api.mySubmissions());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => { load(); }, [load]);

  const startResubmit = (s) => {
    setEditing(s);
    setForm({ title: s.title, description: s.description });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };
  const cancel = () => { setEditing(null); setForm(empty); };

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      if (editing) await api.resubmit(editing.id, form);
      else await api.create(form);
      cancel();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
      load(); // re-sync with the database, also after a rejected attempt
    }
  };

  return (
    <>
      <h2>Contributor dashboard</h2>

      <form className="card" onSubmit={submit}>
        <h3>{editing ? `Resubmit: ${editing.title}` : 'New submission'}</h3>
        {editing && (
          <p className="muted">
            Resubmissions used: {editing.resubmissionCount} / {editing.resubmissionCount + editing.resubmissionsRemaining}
          </p>
        )}
        {error && <p className="error">{error}</p>}
        <label>Title
          <input required maxLength={150} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        </label>
        <label>Description
          <textarea required rows={4} maxLength={5000} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </label>
        <div className="row">
          <button className="btn" disabled={busy}>{busy ? 'Saving…' : editing ? 'Resubmit' : 'Submit'}</button>
          {editing && <button type="button" className="btn secondary" onClick={cancel}>Cancel</button>}
        </div>
      </form>

      <h3>My submissions</h3>
      {loading ? <p className="muted">Loading…</p> : items.length === 0 ? (
        <p className="muted">You have not submitted anything yet.</p>
      ) : (
        <div className="list">
          {items.map((s) => {
            const canResubmit = s.status !== 'APPROVED' && s.resubmissionsRemaining > 0;
            return (
              <div className="card" key={s.id}>
                <div className="row between">
                  <strong>{s.title}</strong>
                  <StatusBadge status={s.status} />
                </div>
                <p>{s.description}</p>
                {s.reviewComment && <p className="comment">Reviewer comment: {s.reviewComment}</p>}
                <div className="row between">
                  <span className="muted">
                    Resubmissions used {s.resubmissionCount} · remaining {s.resubmissionsRemaining}
                  </span>
                  {s.status === 'APPROVED' ? null : canResubmit ? (
                    <button className="btn secondary" onClick={() => startResubmit(s)}>Resubmit</button>
                  ) : (
                    <span className="muted">Resubmission limit reached</span>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </>
  );
}
