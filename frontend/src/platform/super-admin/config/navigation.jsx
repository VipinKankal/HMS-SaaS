import { BarChart3, Bell, Building2, CreditCard, Database, HardDrive, Hospital, LayoutDashboard, PlusCircle, Settings, ShieldCheck, UserCircle2, Users } from 'lucide-react';

export const NAV = [
  { title: 'WORKSPACE', items: [['Overview', LayoutDashboard, 'overview'], ['Hospitals', Hospital, 'hospitals'], ['Create Hospital', PlusCircle, 'create-hospital'], ['Hospital Details', Building2, 'hospital-details']] },
  { title: 'MANAGEMENT', items: [['Plans & Subscriptions', CreditCard, 'subscriptions'], ['Branch Management', Building2, 'branch-requests'], ['Storage Management', HardDrive, 'storage'], ['Alerts Center', Bell, 'alerts'], ['Backups & Recovery', Database, 'backups'], ['Users & Invitations', Users, 'users']] },
  { title: 'PLATFORM', items: [['Analytics & Reports', BarChart3, 'analytics'], ['Security & Audit', ShieldCheck, 'security'], ['Settings', Settings, 'settings'], ['My Profile', UserCircle2, 'profile']] },
];
export const LABELS = Object.fromEntries(NAV.flatMap((g) => g.items.map(([name, , key]) => [key, name])));
