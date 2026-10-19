// Fictional static demo data. No API calls, payments, or real hospital records.
export const DEMO_TODAY = '2026-10-18';
export const PLANS = [
  { name: 'Basic', gb: 100, price: 4999, color: '#0f766e', features: ['1 main location', 'Core HMS modules', 'Standard support'] },
  { name: 'Professional', gb: 500, price: 12999, color: '#2563eb', features: ['Advanced HMS workflows', 'Reports & analytics', 'Priority support'] },
  { name: 'Enterprise', gb: 1000, price: 29999, color: '#7c3aed', features: ['Multi-site capabilities', 'Advanced controls', 'Dedicated support'] },
];
export const INITIAL_HOSPITALS = [
  { id: 'H001', name: 'CityCare Hospital', slug: 'citycare', owner: 'Dr. Meera Sharma', email: 'owner@citycare.example', flow: 'FLOW-01', status: 'Active', city: 'Pune', created: '2026-07-12', branches: [{ id: 'B001', name: 'Main Branch', plan: 'Professional', used: 410, addon: 0, expiry: '2026-10-24', subscription: 'Active', admin: 'Nisha Patil' }] },
  { id: 'H002', name: 'Apollo Hospital', slug: 'apollo', owner: 'Rahul Verma', email: 'owner@apollo.example', flow: 'FLOW-02', status: 'Active', city: 'Mumbai', created: '2026-05-08', branches: [{ id: 'B002', name: 'Branch A', plan: 'Basic', used: 95, addon: 0, expiry: '2026-10-19', subscription: 'Active', admin: 'Amit Shah' }, { id: 'B003', name: 'Branch B', plan: 'Professional', used: 460, addon: 0, expiry: '2026-11-15', subscription: 'Active', admin: 'Priya Nair' }, { id: 'B004', name: 'Branch C', plan: 'Enterprise', used: 880, addon: 0, expiry: '2026-10-30', subscription: 'Active', admin: 'Rohan Mehta' }] },
  { id: 'H003', name: 'Sunrise Hospital', slug: 'sunrise', owner: 'Anita Desai', email: 'owner@sunrise.example', flow: 'FLOW-01', status: 'Active', city: 'Nagpur', created: '2026-08-02', branches: [{ id: 'B005', name: 'Main Branch', plan: 'Basic', used: 100, addon: 0, expiry: '2026-10-18', subscription: 'Active', admin: 'Kavita Joshi' }] },
  { id: 'H004', name: 'Green Valley Medical', slug: 'greenvalley', owner: 'Siddharth Rao', email: 'owner@greenvalley.example', flow: 'FLOW-01', status: 'Active', city: 'Nashik', created: '2026-06-23', branches: [{ id: 'B006', name: 'Main Branch', plan: 'Enterprise', used: 375, addon: 0, expiry: '2027-02-12', subscription: 'Active', admin: 'Ayesha Khan' }] },
];
export const INITIAL_INVITATIONS = [
  { id: 'INV-101', hospitalId: 'H001', hospital: 'CityCare Hospital', email: 'owner@citycare.example', role: 'HOSPITAL_OWNER', status: 'Accepted', date: '2026-07-12' },
  { id: 'INV-102', hospitalId: 'H002', hospital: 'Apollo Hospital', email: 'owner@apollo.example', role: 'HOSPITAL_OWNER', status: 'Accepted', date: '2026-05-08' },
  { id: 'INV-103', hospitalId: 'H003', hospital: 'Sunrise Hospital', email: 'owner@sunrise.example', role: 'HOSPITAL_OWNER', status: 'Pending', date: '2026-10-17' },
];
export const INITIAL_BACKUPS = [
  { id: 'BK-101', source: 'PostgreSQL Database', scope: 'Platform shared database', date: '2026-10-18 02:00', status: 'Unverified', size: '—' },
  { id: 'BK-102', source: 'Hospital Documents', scope: 'Document/object storage', date: '2026-10-18 03:00', status: 'Unverified', size: '—' },
  { id: 'BK-103', source: 'DICOM / PACS', scope: 'Imaging archive', date: '2026-10-17 22:00', status: 'Unverified', size: '—' },
];
export const INITIAL_AUDIT = [
  { id: 'AU-100', action: 'DEMO_INITIALIZED', target: 'Command Center', detail: 'Fictional demo dataset loaded', time: '2026-10-18 09:00' },
];
export const RESERVED_SLUGS = ['admin', 'api', 'www', 'auth', 'mail', 'static', 'assets', 'support', 'login', 'app', 'billing', 'help'];
export const getBase = (branch) => PLANS.find((p) => p.name === branch.plan)?.gb || 0;
export const getCapacity = (hospital) => hospital.branches.reduce((sum, branch) => sum + getBase(branch) + (branch.addon || 0), 0);
export const getUsed = (hospital) => hospital.branches.reduce((sum, branch) => sum + branch.used, 0);
export const getPercent = (used, capacity) => Math.round((used / Math.max(capacity, 1)) * 100);
export const getDaysLeft = (expiry) => Math.round((Date.parse(`${expiry}T00:00:00Z`) - Date.parse(`${DEMO_TODAY}T00:00:00Z`)) / 86400000);
export const getAlerts = (hospitals, storageThreshold = 75, expiryDays = 15) => hospitals.flatMap((hospital) => hospital.branches.flatMap((branch) => {
  const result = [];
  const days = getDaysLeft(branch.expiry);
  const usedPercent = getPercent(branch.used, getBase(branch) + (branch.addon || 0));
  if (days <= expiryDays) result.push({ id: `${hospital.id}-${branch.id}-subscription`, hospitalId: hospital.id, hospital: hospital.name, branchId: branch.id, branch: branch.name, type: 'Subscription', severity: days <= 1 ? 'Critical' : 'Warning', title: days < 0 ? 'Subscription expired' : days === 0 ? 'Subscription expires today' : `Subscription expires in ${days} day${days === 1 ? '' : 's'}`, detail: `${branch.plan} · ${branch.expiry}` });
  if (usedPercent >= storageThreshold) result.push({ id: `${hospital.id}-${branch.id}-storage`, hospitalId: hospital.id, hospital: hospital.name, branchId: branch.id, branch: branch.name, type: 'Storage', severity: usedPercent >= 90 ? 'Critical' : 'Warning', title: usedPercent >= 100 ? 'Storage full' : `Storage ${usedPercent}% used`, detail: `${branch.used} / ${getBase(branch) + (branch.addon || 0)} GB` });
  return result;
}));
