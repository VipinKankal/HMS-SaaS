import { ArrowUpRight } from 'lucide-react';

export default function PricingStats({ cards }) {
  return (
    <div className="stats-grid doctor-stats">
      {cards.map(({ icon: Icon, label, value, note, tone, trend }) => (
        <div className="stat-card" key={label}>
          <div className={`stat-icon stat-${tone}`}>
            <Icon size={18} />
          </div>
          <span className="stat-label">{label}</span>
          <div className="stat-value">
            {value}
            {trend && (
              <span className="trend">
                <ArrowUpRight size={15} />
              </span>
            )}
          </div>
          <div className="stat-note">{note}</div>
        </div>
      ))}
    </div>
  );
}
