


export default function Meter({ value, color, size = 'normal' }) { const v = Math.min(100, Math.max(0, value)); return <div className={`meter ${size === 'sm' ? 'meter-sm' : ''}`}><div style={{ width: `${v}%`, background: color || (value >= 90 ? '#dc3545' : value >= 75 ? '#e9a23b' : '#3779e6') }}/></div>; }
