import { useEffect, useState } from 'react';
import { api, setToken, setUnauthorizedHandler } from './api.js';
import { ToastProvider } from './toast.jsx';
import Login from './components/Login.jsx';
import PatientView from './components/PatientView.jsx';
import QueueView from './components/QueueView.jsx';
import AdminView from './components/AdminView.jsx';

// Restore the saved login. The token is set synchronously so child components can call the API on mount.
function loadSession() {
  try {
    const s = JSON.parse(localStorage.getItem('session') || 'null');
    if (s) setToken(s.token);
    return s;
  } catch (_) {
    return null;
  }
}

export default function App() {
  return (
    <ToastProvider>
      <Shell />
    </ToastProvider>
  );
}

function Shell() {
  const [session, setSession] = useState(loadSession);
  const [adminInQueue, setAdminInQueue] = useState(false);

  function clearSession() {
    setToken(null);
    localStorage.removeItem('session');
    setAdminInQueue(false);
    setSession(null);
  }

  // If the server says our login expired (401), go back to the login screen.
  useEffect(() => {
    setUnauthorizedHandler(clearSession);
  }, []);

  function handleLogin(s) {
    setToken(s.token);
    localStorage.setItem('session', JSON.stringify(s));
    setSession(s);
  }

  async function logout() {
    try {
      await api('/logout', 'POST');
    } catch (_) {
      // ignore: we are leaving anyway
    }
    clearSession();
  }

  let screen;
  if (!session) screen = <Login onLogin={handleLogin} />;
  else if (session.role === 'PATIENT') screen = <PatientView />;
  else if (session.role === 'DOCTOR') screen = <QueueView mode="doctor" />;
  else if (session.role === 'STAFF') screen = <QueueView mode="staff" />;
  else if (session.role === 'ADMIN')
    screen = adminInQueue ? (
      <QueueView mode="staff" onBack={() => setAdminInQueue(false)} />
    ) : (
      <AdminView onOpenQueue={() => setAdminInQueue(true)} />
    );

  return (
    <>
      <nav className="navbar navbar-dark">
        <div className="container">
          <span className="navbar-brand fw-bold mb-0">🩺 ClinicQueue</span>
          {session && (
            <div className="text-white small">
              {session.name} ·{' '}
              <a
                href="#"
                className="text-white"
                onClick={(e) => {
                  e.preventDefault();
                  logout();
                }}
              >
                Logout
              </a>
            </div>
          )}
        </div>
      </nav>
      <main className="container py-3" style={{ maxWidth: 760 }}>
        {screen}
      </main>
    </>
  );
}
