'use strict';

export function PatientAvatar({ initials, size = 'md' }) {
  return (
    <span
      aria-hidden="true"
      className={`inline-grid shrink-0 place-items-center rounded-full border border-brand-line bg-brand-tint font-semibold text-brand ${size === 'lg' ? 'size-14 text-[18px]' : 'size-9 text-[12px]'}`}
    >
      {initials || '\u2014'}
    </span>
  );
}
export function StatusPill({ status }) {
  const active = status === 'Active';
  return (
    <span className={`pill ${active ? 'pill-active' : 'pill-inactive'}`}>
      <i aria-hidden="true" />
      {status}
    </span>
  );
}
