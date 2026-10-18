


export default function Tabs({ items, active, onChange }) { return <div className="tabs">{items.map((t) => <button key={t} className={`tab ${active === t ? 'tab-active' : ''}`} onClick={() => onChange(t)}>{t}</button>)}</div>; }
