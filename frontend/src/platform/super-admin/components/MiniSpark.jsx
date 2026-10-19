


export default function MiniSpark({ values, color = '#2563eb' }) { const max = Math.max(...values, 1); return <div className="spark">{values.map((v, i) => <span key={i} style={{ height: `${Math.max(10, (v / max) * 100)}%`, background: color, opacity: 0.42 + i * .065 }}/>)}</div>; }

