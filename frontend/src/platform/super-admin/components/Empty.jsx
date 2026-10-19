import { ClipboardList } from 'lucide-react';

export default function Empty({ icon: Icon = ClipboardList, title, description }) { return <div className="empty"><Icon size={32}/><strong>{title}</strong><p>{description}</p></div>; }
