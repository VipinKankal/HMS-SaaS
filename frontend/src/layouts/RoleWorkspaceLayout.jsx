import { Bell, ChevronLeft, ChevronRight, LogOut, Menu, UserRound } from 'lucide-react';
import { Link, Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useState } from 'react';
import { useSession } from '../hooks/useSession';

const ROLE_CONFIG = {
  owner: {
    role: 'HOSPITAL_OWNER', label: 'Hospital Owner', home: '/workspace/owner',
    items: [
      ['Overview', '/workspace/owner'], ['My Hospital', '/internal/organization'], ['Branches', '/internal/branches'],
      ['Subscriptions', '/internal/owner/dashboard'], ['Admin Management', '/internal/owner/invite-admin'],
      ['Staff Overview', '/internal/users'], ['Reports', '/internal/reports'], ['Notifications', '/internal/notifications'],
      ['Profile', '/internal/settings'],
    ],
  },
  admin: {
    role: 'HOSPITAL_ADMIN', label: 'Branch Administration', home: '/workspace/admin',
    items: [
      ['Overview', '/workspace/admin'], ['Staff Directory', '/internal/users'], ['Invite Staff', '/internal/admin/dashboard'],
      ['Roles & Access', '/internal/roles'], ['Shifts', '/internal/admin/dashboard'], ['Staff Audit', '/internal/admin/dashboard'],
      ['My Profile', '/internal/settings'],
    ],
  },
  receptionist: {
    role: 'RECEPTIONIST', label: 'Reception', home: '/workspace/receptionist',
    items: [
      ['Overview', '/workspace/receptionist'], ['Patients', '/internal/patients'], ['Register Patient', '/internal/patients/register'],
      ['Appointments', '/internal/appointments'], ['Book Appointment', '/internal/appointments/book'], ['Live Queue', '/internal/opd/queue'],
      ['IPD Requests', '/internal/ipd'], ['Worklist', '/internal/notifications'], ['Profile', '/internal/settings'],
    ],
  },
  doctor: {
    role: 'DOCTOR', label: 'Clinical Workspace', home: '/workspace/doctor',
    items: [
      ['Overview', '/workspace/doctor'], ['Today’s Appointments', '/internal/appointments'], ['Patient Queue', '/internal/opd/queue'],
      ['Consultations', '/internal/opd/consultation'], ['Clinical Notes', '/internal/clinical/notes'], ['Diagnoses', '/internal/diagnoses'],
      ['Prescriptions', '/internal/prescriptions'], ['Laboratory Orders', '/internal/laboratory'], ['Radiology Orders', '/internal/radiology'],
      ['Profile', '/internal/settings'],
    ],
  },
  laboratory: {
    role: 'LAB_TECHNICIAN', label: 'Laboratory', home: '/workspace/laboratory',
    items: [
      ['Overview', '/workspace/laboratory'], ['Lab Worklist', '/internal/laboratory'], ['Sample Collection', '/internal/laboratory'],
      ['Result Entry', '/internal/laboratory'], ['Reports', '/internal/reports'], ['Profile', '/internal/settings'],
    ],
  },
  radiology: {
    role: 'RADIOLOGIST', label: 'Radiology', home: '/workspace/radiology',
    items: [
      ['Overview', '/workspace/radiology'], ['Imaging Worklist', '/internal/radiology'], ['Studies', '/internal/radiology'],
      ['DICOM Viewer', '/internal/dicom'], ['Reports', '/internal/radiology'], ['Profile', '/internal/settings'],
    ],
  },
  accountant: {
    role: 'ACCOUNTANT', label: 'Finance', home: '/workspace/accountant',
    items: [
      ['Overview', '/workspace/accountant'], ['Patient Invoices', '/internal/billing'], ['Payments', '/internal/payments'],
      ['Receipts', '/internal/billing'], ['Refunds', '/internal/refunds'], ['Financial Reports', '/internal/reports'], ['Profile', '/internal/settings'],
    ],
  },
};

// Shared with routing and its focused regression test; the component itself remains the default export.
// eslint-disable-next-line react-refresh/only-export-components
export function roleConfig(key) { return ROLE_CONFIG[key]; }

export default function RoleWorkspaceLayout({ roleKey }) {
  const config = ROLE_CONFIG[roleKey];
  const { roles, user, organization, selectedBranch, logout } = useSession();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  if (!config || !roles.includes(config.role)) return <Navigate to="/access-denied" replace />;

  const leave = () => { logout(); navigate('/login', { replace: true }); };
  const isActive = (href) => location.pathname === href;

  return (
    <div className="min-h-screen bg-slate-100 text-slate-800">
      {mobileOpen && <button type="button" aria-label="Close navigation" className="fixed inset-0 z-30 bg-slate-950/40 lg:hidden" onClick={() => setMobileOpen(false)} />}
      <aside className={`fixed inset-y-0 left-0 z-40 flex flex-col bg-[#17283F] text-slate-100 transition-all duration-200 ${collapsed ? 'w-20' : 'w-72'} ${mobileOpen ? 'translate-x-0' : '-translate-x-full'} lg:translate-x-0`}>
        <div className="flex h-16 items-center gap-3 border-b border-white/10 px-4">
          <div className="grid h-9 w-9 shrink-0 place-items-center rounded-lg bg-cyan-400 font-bold text-[#101D32]">H</div>
          {!collapsed && <div className="min-w-0"><p className="font-semibold">HMS SaaS</p><p className="truncate text-xs text-slate-300">{config.label}</p></div>}
        </div>
        <nav className="flex-1 overflow-y-auto px-3 py-5" aria-label={`${config.label} navigation`}>
          {config.items.map(([label, href]) => (
            <Link key={href + label} to={href} onClick={() => setMobileOpen(false)} title={collapsed ? label : undefined}
              className={`mb-1 flex items-center rounded-lg px-3 py-2.5 text-sm transition-colors ${isActive(href) ? 'bg-[#2C496A] text-white' : 'text-slate-300 hover:bg-white/10 hover:text-white'}`}>
              <span className="mr-3 inline-block h-2 w-2 shrink-0 rounded-full bg-cyan-300" />{!collapsed && label}
            </Link>
          ))}
        </nav>
        <button type="button" onClick={() => setCollapsed((value) => !value)} className="hidden border-t border-white/10 p-4 text-left text-slate-300 hover:bg-white/10 lg:block" aria-label="Toggle sidebar">
          {collapsed ? <ChevronRight size={18} /> : <><ChevronLeft className="mr-2 inline" size={18} /> Collapse</>}
        </button>
      </aside>
      <div className={`min-h-screen transition-[margin] duration-200 ${collapsed ? 'lg:ml-20' : 'lg:ml-72'}`}>
        <header className="sticky top-0 z-20 flex h-16 items-center justify-between bg-[#101D32] px-4 text-white shadow-sm sm:px-6">
          <button type="button" className="rounded p-2 hover:bg-white/10 lg:hidden" onClick={() => setMobileOpen(true)} aria-label="Open navigation"><Menu size={20} /></button>
          <div className="hidden min-w-0 sm:block"><p className="truncate text-sm font-medium">{organization?.name || 'Hospital workspace'}</p><p className="text-xs text-slate-300">{selectedBranch?.name || 'Authorized organization scope'}</p></div>
          <div className="ml-auto flex items-center gap-3"><Link className="rounded p-2 hover:bg-white/10" to="/internal/notifications" aria-label="Notifications"><Bell size={19} /></Link><div className="hidden text-right sm:block"><p className="text-sm">{user?.name || 'Authenticated user'}</p><p className="text-xs text-slate-300">{config.label}</p></div><UserRound size={20} /><button type="button" onClick={leave} className="rounded p-2 hover:bg-white/10" aria-label="Log out"><LogOut size={19} /></button></div>
        </header>
        <main className="mx-auto max-w-7xl p-4 sm:p-6"><Outlet /></main>
      </div>
    </div>
  );
}
