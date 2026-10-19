import { MoreHorizontal } from 'lucide-react';
import Panel from './Panel';

export default function Stat({ icon: Icon, title, value, change, tone = 'blue' }) { return <Panel className="stat"><div className="stat-top"><span className={`stat-icon tone-${tone}`}><Icon size={20}/></span><MoreHorizontal size={19} className="muted"/></div><div className="stat-label">{title}</div><div className="stat-value">{value}</div><div className="stat-foot">{change}</div></Panel>; }
