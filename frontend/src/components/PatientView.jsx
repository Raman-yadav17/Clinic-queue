import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import AssistantChat from '../assistant/AssistantChat.jsx';
import { useToast } from '../toast.jsx';
import { STATUS_COLOR, STATUS_LABEL, hhmm, todayStr, ymd } from '../utils.js';

export default function PatientView() {
  const toast = useToast();
  const [doctors, setDoctors] = useState([]);
  const [doctorId, setDoctorId] = useState('');
  const [date, setDate] = useState(todayStr());
  const [slots, setSlots] = useState([]);
  const [mine, setMine] = useState([]);

  useEffect(() => {
    api('/doctors')
      .then((list) => {
        setDoctors(list);
        if (list.length) setDoctorId(String(list[0].id));
      })
      .catch((e) => toast(e.message));
  }, [toast]);

  const loadSlots = useCallback(async () => {
    if (!doctorId || !date) return;
    try {
      setSlots(await api(`/doctors/${doctorId}/slots?date=${date}`));
    } catch (e) {
      toast(e.message);
    }
  }, [doctorId, date, toast]);

  const loadMine = useCallback(async () => {
    try {
      setMine(await api('/patient/appointments'));
    } catch (e) {
      toast(e.message);
    }
  }, [toast]);

  // Load now, then refresh every 5 seconds so slots other people take turn grey live.
  useEffect(() => {
    loadSlots();
    loadMine();
    const t = setInterval(() => {
      loadSlots();
      loadMine();
    }, 5000);
    return () => clearInterval(t);
  }, [loadSlots, loadMine]);

  async function book(start) {
    try {
      await api('/patient/appointments', 'POST', { doctorId: Number(doctorId), slotStart: start });
      toast(`Booked for ${hhmm(start)}`, 'success');
    } catch (e) {
      toast(e.message); // 409 -> "slot was just taken"
    }
    loadSlots();
    loadMine();
  }

  async function cancel(id) {
    if (!window.confirm('Cancel this appointment?')) return;
    try {
      await api('/patient/appointments/' + id, 'DELETE');
      toast('Appointment cancelled', 'success');
    } catch (e) {
      toast(e.message);
    }
    loadSlots();
    loadMine();
  }

  return (
    <>
      <AssistantChat
        onBooked={() => {
          loadSlots();
          loadMine();
        }}
      />

      <div className="card p-3 mb-3">
        <h5 className="mb-3">Book an appointment</h5>
        <div className="row g-2 mb-3">
          <div className="col-12 col-sm-7">
            <select className="form-select" value={doctorId} onChange={(e) => setDoctorId(e.target.value)}>
              {doctors.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name} — {d.specialty}
                </option>
              ))}
            </select>
          </div>
          <div className="col-12 col-sm-5">
            <input
              type="date"
              className="form-control"
              value={date}
              min={todayStr()}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>
        </div>
        <div className="slot-grid">
          {slots.map((s) => (
            <button
              key={s.start}
              className="btn btn-outline-success"
              disabled={!s.available}
              onClick={() => book(s.start)}
            >
              {hhmm(s.start)}
            </button>
          ))}
        </div>
        <div className="small text-muted mt-2">Slots update live — greyed-out times are taken.</div>
      </div>

      <div className="card p-3">
        <h5 className="mb-3">My appointments</h5>
        {mine.length === 0 && <div className="text-muted">No appointments yet.</div>}
        {mine.map((a) => (
          <div key={a.id} className="d-flex justify-content-between align-items-center border-bottom py-2">
            <div>
              <div className="fw-semibold">
                {ymd(a.slotStart)} · {hhmm(a.slotStart)}
              </div>
              <div className="small text-muted">
                {a.doctorName} — {a.specialty}
              </div>
            </div>
            <div className="text-end">
              <span className={`badge text-bg-${STATUS_COLOR[a.status]}`}>{STATUS_LABEL[a.status]}</span>
              {a.status === 'BOOKED' && (
                <button className="btn btn-sm btn-link text-danger d-block ms-auto" onClick={() => cancel(a.id)}>
                  Cancel
                </button>
              )}
            </div>
          </div>
        ))}
      </div>
    </>
  );
}
