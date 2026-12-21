// The server sends LocalDateTime strings like "2026-12-15T10:30:00"; slice instead of using Date
// so there is no time zone conversion.
export const hhmm = (iso) => String(iso).slice(11, 16);
export const ymd = (iso) => String(iso).slice(0, 10);
export const dateTime = (iso) => String(iso).replace('T', ' ').slice(0, 16);
export const todayStr = () => new Date().toLocaleDateString('en-CA'); // YYYY-MM-DD, local time

export const STATUS_LABEL = {
  BOOKED: 'Booked',
  WAITING: 'Waiting',
  IN_CONSULTATION: 'In consultation',
  DONE: 'Done',
};

export const STATUS_COLOR = {
  BOOKED: 'secondary',
  WAITING: 'warning',
  IN_CONSULTATION: 'primary',
  DONE: 'success',
};
