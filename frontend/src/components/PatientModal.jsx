import { useEffect, useRef, useState } from 'react';
import { api } from '../api.js';
import { useToast } from '../toast.jsx';
import { dateTime } from '../utils.js';

/** Patient notes + AI summary. `base` is '/staff' or '/doctor' (different API prefix per role). */
export default function PatientModal({ base, patientId, onClose }) {
  const toast = useToast();
  const [p, setP] = useState(null);
  const [text, setText] = useState('');
  const [saving, setSaving] = useState(false);

  // Keep the latest onClose without making it an effect dependency (the parent re-renders every 5s).
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  useEffect(() => {
    let alive = true;
    api(`${base}/patients/${patientId}`)
      .then((d) => {
        if (alive) setP(d);
      })
      .catch((e) => {
        toast(e.message);
        onCloseRef.current();
      });
    return () => {
      alive = false;
    };
  }, [base, patientId, toast]);

  async function save() {
    setSaving(true);
    try {
      setP(await api(`${base}/patients/${patientId}/notes`, 'POST', { text }));
      setText('');
    } catch (e) {
      toast(e.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="modal d-block app-modal" tabIndex="-1" onClick={onClose}>
      <div className="modal-dialog modal-dialog-scrollable modal-fullscreen-sm-down" onClick={(e) => e.stopPropagation()}>
        <div className="modal-content">
          <div className="modal-header">
            <h5 className="modal-title">{p ? p.name : 'Loading…'}</h5>
            <button type="button" className="btn-close" aria-label="Close" onClick={onClose} />
          </div>
          <div className="modal-body">
            {!p && <div className="text-muted">Loading…</div>}
            {p && (
              <>
                <div className="d-flex justify-content-between align-items-center mb-1">
                  <strong>Summary</strong>
                  {p.summarySource === 'AI' ? (
                    <span className="badge text-bg-success">AI summary</span>
                  ) : (
                    <span className="badge text-bg-secondary">Basic summary (no AI key)</span>
                  )}
                </div>
                <div className="summary-box p-2 mb-1">{p.summary || 'No summary yet.'}</div>
                <div className="small text-muted mb-3">
                  Generated from the notes below. Always verify against the original notes.
                </div>

                <strong>Add note</strong>
                <textarea
                  className="form-control my-2"
                  rows="3"
                  maxLength={4000}
                  placeholder="Visit notes…"
                  value={text}
                  onChange={(e) => setText(e.target.value)}
                />
                <button className="btn btn-brand btn-sm mb-3" disabled={saving || !text.trim()} onClick={save}>
                  {saving ? 'Saving & summarising…' : 'Save note & update summary'}
                </button>

                <div>
                  <strong>Notes</strong> ({p.notes.length})
                </div>
                {p.notes.length === 0 && <div className="text-muted">No notes yet.</div>}
                {p.notes.map((n) => (
                  <div key={n.id} className="note my-2">
                    <div className="small text-muted">{dateTime(n.createdAt)}</div>
                    {n.content}
                  </div>
                ))}
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
