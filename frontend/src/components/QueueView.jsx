import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import { useToast } from '../toast.jsx';
import { STATUS_COLOR, STATUS_LABEL, hhmm, todayStr } from '../utils.js';
import PatientModal from './PatientModal.jsx';

/**
 * Day queue. mode 'staff'  -> all doctors, Arrived/Start/Done, can register walk-in patients.
 *            mode 'doctor' -> only my patients, Start/Done.
 * (Admins reuse the 'staff' mode and get a Back button.)
 */
export default function QueueView({ mode, onBack }) {
  const toast = useToast();
  const base = mode === 'doctor' ? '/doctor' : '/staff';
  const [date, setDate] = useState(todayStr());
  const [list, setList] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [openPatientId, setOpenPatientId] = useState(null);

  const load = useCallback(async () => {
    try {
      setList(await api(`${base}/queue?date=${date}`));
      setLoaded(true);
    } catch (e) {
      toast(e.message);
    }
  }, [base, date, toast]);

  useEffect(() => {
    load();
    const t = setInterval(load, 5000);
    return () => clearInterval(t);
  }, [load]);

  async function setStatus(id, status) {
    try {
      await api(`${base}/appointments/${id}/status`, 'PATCH', { status });
    } catch (e) {
      toast(e.message);
    }
    load();
  }

  const closeModal = useCallback(() => setOpenPatientId(null), []);

  return (
    <>
      {onBack && (
        <button className="btn btn-sm btn-outline-secondary mb-2" onClick={onBack}>
          ← Back to admin
        </button>
      )}

      <div className="card p-3">
        <div className="d-flex justify-content-between align-items-center mb-3 gap-2">
          <h5 className="mb-0">{mode === 'doctor' ? 'My queue' : 'Day queue'}</h5>
          <input
            type="date"
            className="form-control"
            style={{ maxWidth: 170 }}
            value={date}
            onChange={(e) => setDate(e.target.value)}
          />
        </div>

        {loaded && list.length === 0 && <div className="text-muted">No appointments for this day.</div>}
        {list.map((a) => (
          <div key={a.id} className="border-bottom py-2">
            <div className="d-flex justify-content-between align-items-start">
              <div>
                <span className="fw-bold">{hhmm(a.slotStart)}</span> · {a.patientName}
                {mode !== 'doctor' && <div className="small text-muted">{a.doctorName}</div>}
              </div>
              <span className={`badge text-bg-${STATUS_COLOR[a.status]}`}>{STATUS_LABEL[a.status]}</span>
            </div>
            <div className="d-flex gap-1 flex-wrap mt-2">
              {mode !== 'doctor' && (
                <button className="btn btn-sm btn-outline-warning" onClick={() => setStatus(a.id, 'WAITING')}>
                  Arrived
                </button>
              )}
              <button className="btn btn-sm btn-outline-primary" onClick={() => setStatus(a.id, 'IN_CONSULTATION')}>
                Start
              </button>
              <button className="btn btn-sm btn-outline-success" onClick={() => setStatus(a.id, 'DONE')}>
                Done
              </button>
              <button className="btn btn-sm btn-brand ms-auto" onClick={() => setOpenPatientId(a.patientId)}>
                Notes &amp; summary
              </button>
            </div>
          </div>
        ))}
        <div className="small text-muted mt-2">
          {mode === 'doctor' ? 'Shows only your patients. ' : ''}Refreshes every 5 seconds.
        </div>
      </div>

      {mode !== 'doctor' && <RegisterPatientCard />}

      {openPatientId && <PatientModal base={base} patientId={openPatientId} onClose={closeModal} />}
    </>
  );
}

function RegisterPatientCard() {
  const toast = useToast();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  async function submit(e) {
    e.preventDefault();
    try {
      const u = await api('/staff/patients', 'POST', { name, email, password });
      toast(`Registered ${u.name}`, 'success');
      setName('');
      setEmail('');
      setPassword('');
    } catch (err) {
      toast(err.message);
    }
  }

  return (
    <div className="card p-3 mt-3">
      <h6 className="mb-2">Register a walk-in patient</h6>
      <form onSubmit={submit} className="vstack gap-2">
        <input className="form-control" placeholder="Full name" value={name} onChange={(e) => setName(e.target.value)} required />
        <input
          className="form-control"
          type="email"
          placeholder="Email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <input
          className="form-control"
          placeholder="Temporary password (min 6 characters)"
          minLength={6}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button className="btn btn-brand btn-sm">Register patient</button>
      </form>
      <div className="small text-muted mt-2">
        Give the patient this email and temporary password so they can log in and book.
      </div>
    </div>
  );
}
