import { createContext, useCallback, useContext, useRef, useState } from 'react';

const ToastContext = createContext(() => {});

/** const toast = useToast();  toast('Saved', 'success')  or  toast('Something failed') */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }) {
  const [msg, setMsg] = useState(null);
  const timer = useRef(null);

  const toast = useCallback((text, type = 'danger') => {
    setMsg({ text, type });
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setMsg(null), 3500);
  }, []);

  return (
    <ToastContext.Provider value={toast}>
      {children}
      {msg && (
        <div id="toast">
          <div className={`alert alert-${msg.type} shadow py-2 mb-0`}>{msg.text}</div>
        </div>
      )}
    </ToastContext.Provider>
  );
}
