import { useState } from 'react';
import { api } from '../api.js';
import { useToast } from '../toast.jsx';

export default function Login({ onLogin }) {
  const toast = useToast();
  const [register, setRegister] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    try {
      const body = { email, password };
      if (register) body.name = name;
      const session = await api(register ? '/register' : '/login', 'POST', body);
      onLogin(session);
    } catch (err) {
      toast(err.message);
      setBusy(false);
    }
  }

  return (
    <div className="card p-3 mt-3">
      <h4 className="mb-3">{register ? 'Create patient account' : 'Welcome'}</h4>
      <form onSubmit={submit} className="vstack gap-2">
        {register && (
          <input
            className="form-control"
            placeholder="Full name"
            autoComplete="name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
        )}
        <input
          className="form-control"
          type="email"
          placeholder="Email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <input
          className="form-control"
          type="password"
          placeholder="Password"
          autoComplete={register ? 'new-password' : 'current-password'}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button className="btn btn-brand" disabled={busy}>
          {register ? 'Sign up' : 'Log in'}
        </button>
      </form>

      <button type="button" className="btn btn-link mt-1" onClick={() => setRegister(!register)}>
        {register ? 'I already have an account' : 'New patient? Create an account'}
      </button>
    </div>
  );
}