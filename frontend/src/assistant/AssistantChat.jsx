import { useState } from 'react';
import { api } from '../api.js';
import { useToast } from '../toast.jsx';
import { hhmm, ymd } from '../utils.js';

export default function AssistantChat({ onBooked }) {
  const toast = useToast();
  const [messages, setMessages] = useState([]);
  const [text, setText] = useState('');
  const [proposal, setProposal] = useState(null);
  const [busy, setBusy] = useState(false);

  async function send(e) {
    e.preventDefault();
    const content = text.trim();
    if (!content) return;
    const next = [...messages, { role: 'user', content }];
    setMessages(next);
    setText('');
    setProposal(null);
    setBusy(true);
    try {
      const res = await api('/patient/assistant', 'POST', { messages: next });
      setMessages([...next, { role: 'assistant', content: res.reply }]);
      setProposal(res.proposal);
    } catch (err) {
      toast(err.message);
      setMessages(messages);
      setText(content);
    }
    setBusy(false);
  }

  // Booking happens only here, after the patient presses Confirm.
  async function confirm() {
    setBusy(true);
    try {
      const { doctorId, slotStart } = proposal;
      await api('/patient/appointments', 'POST', { doctorId, slotStart });
      const done = `Booked: ${ymd(slotStart)} at ${hhmm(slotStart)}.`;
      setMessages((m) => [...m, { role: 'assistant', content: done }]);
      toast(done, 'success');
    } catch (err) {
      toast(err.message);
    }
    setProposal(null);
    setBusy(false);
    onBooked();
  }

  return (
    <div className="card p-3 mb-3">
      <h5 className="mb-1">Booking assistant</h5>
      <div className="small text-muted mb-2">
        AI chat. Messages are sent to an outside AI service, so don&apos;t type personal details.
      </div>
      {messages.map((m, i) => (
        <div key={i} className={m.role === 'user' ? 'text-end mb-2' : 'mb-2'}>
          <span
            className={`d-inline-block rounded px-2 py-1 ${m.role === 'user' ? 'text-bg-success' : 'bg-light border'}`}
            style={{ whiteSpace: 'pre-wrap', textAlign: 'left' }}
          >
            {m.content}
          </span>
        </div>
      ))}
      {proposal && (
        <div className="alert alert-success py-2">
          <div className="mb-2">
            {proposal.doctorName} — {proposal.specialty}, {ymd(proposal.slotStart)} at {hhmm(proposal.slotStart)}
          </div>
          <button type="button" className="btn btn-brand btn-sm" disabled={busy} onClick={confirm}>
            Confirm booking
          </button>
        </div>
      )}
      <form onSubmit={send} className="d-flex gap-2">
        <input
          className="form-control"
          placeholder="e.g. Any free time tomorrow morning?"
          maxLength={500}
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        <button className="btn btn-brand" disabled={busy || !text.trim()}>
          {busy ? '…' : 'Send'}
        </button>
      </form>
    </div>
  );
}
