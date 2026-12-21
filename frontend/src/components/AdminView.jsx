import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import { useToast } from '../toast.jsx';

export default function AdminView({ onOpenQueue }) {
  const toast = useToast();
  const [doctors, setDoctors] = useState([]);
  const [staff, setStaff] = useState([]);

  const loadDoctors = useCallback(async () => {
    try {
      setDoctors(await api('/doctors'));
    } catch (e) {
      toast(e.message);
    }
  }, [toast]);

  const loadStaff = useCallback(async () => {
    try {
      setStaff(await api('/admin/staff'));
    } catch (e) {
      toast(e.message);
    }
  }, [toast]);

  useEffect(() => {
    loadDoctors();
    loadStaff();
  }, [loadDoctors, loadStaff]);

  async function removeDoctor(id) {
    if (!window.confirm('Remove this doctor and their login?')) return;
    try {
      await api('/admin/doctors/' + id, 'DELETE');
      toast('Doctor removed', 'success');
    } catch (e) {
      toast(e.message); // e.g. doctor still has appointments
    }
    loadDoctors();
  }

  async function removeStaff(id) {
    if (!window.confirm('Remove this staff account?')) return;
    try {
      await api('/admin/staff/' + id, 'DELETE');
      toast('Staff account removed', 'success');
    } catch (e) {
      toast(e.message);
    }
    loadStaff();
  }

  return (
    <>
      <div className="d-flex justify-content-between align-items-center mb-2">
        <h5 className="mb-0">Admin</h5>
        <button className="btn btn-sm btn-brand" onClick={onOpenQueue}>
          Open day queue
        </button>
      </div>

      <div className="card p-3 mb-3">
        <h6>Doctors</h6>
        <div className="mb-2">
          {doctors.length === 0 && <div className="text-muted">No doctors yet.</div>}
          {doctors.map((d) => (
            <Row key={d.id} title={d.name} sub={`— ${d.specialty}`} onRemove={() => removeDoctor(d.id)} />
          ))}
        </div>
        <AddDoctorForm onAdded={loadDoctors} />
      </div>

      <div className="card p-3">
        <h6>Staff accounts (receptionists)</h6>
        <div className="mb-2">
          {staff.length === 0 && <div className="text-muted">No staff accounts yet.</div>}
          {staff.map((u) => (
            <Row key={u.id} title={u.name} sub={`— ${u.email}`} onRemove={() => removeStaff(u.id)} />
          ))}
        </div>
        <AddStaffForm onAdded={loadStaff} />
      </div>
    </>
  );
}

function Row({ title, sub, onRemove }) {
  return (
    <div className="d-flex justify-content-between align-items-center border-bottom py-2">
      <div>
        {title} <span className="text-muted small">{sub}</span>
      </div>
      <button className="btn btn-sm btn-outline-danger" onClick={onRemove}>
        Remove
      </button>
    </div>
  );
}

function AddDoctorForm({ onAdded }) {
  const toast = useToast();
  const [name, setName] = useState('');
  const [specialty, setSpecialty] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  async function submit(e) {
    e.preventDefault();
    try {
      await api('/admin/doctors', 'POST', { name, specialty, email, password });
      toast('Doctor added. Share the login email and temporary password with them.', 'success');
      setName('');
      setSpecialty('');
      setEmail('');
      setPassword('');
      onAdded();
    } catch (err) {
      toast(err.message);
    }
  }

  return (
    <form onSubmit={submit} className="vstack gap-2">
      <input className="form-control" placeholder="Doctor name" value={name} onChange={(e) => setName(e.target.value)} required />
      <input
        className="form-control"
        placeholder="Specialty"
        value={specialty}
        onChange={(e) => setSpecialty(e.target.value)}
        required
      />
      <input
        className="form-control"
        type="email"
        placeholder="Doctor login email"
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
      <button className="btn btn-brand btn-sm">Add doctor with login</button>
    </form>
  );
}

function AddStaffForm({ onAdded }) {
  const toast = useToast();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  async function submit(e) {
    e.preventDefault();
    try {
      await api('/admin/staff', 'POST', { name, email, password });
      toast('Staff account created', 'success');
      setName('');
      setEmail('');
      setPassword('');
      onAdded();
    } catch (err) {
      toast(err.message);
    }
  }

  return (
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
      <button className="btn btn-brand btn-sm">Add staff account</button>
    </form>
  );
}
