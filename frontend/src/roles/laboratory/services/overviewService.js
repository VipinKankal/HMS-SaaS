import { Clock3, Activity, FlaskConical, AlertTriangle } from 'lucide-react';

export const metrics = [{
  label: 'Today’s orders',
  value: '128',
  change: '+12.8%',
  trend: 'up',
  icon: FlaskConical,
  color: 'blue',
  caption: 'vs. previous day'
}, {
  label: 'Collected',
  value: '86',
  change: '+8.2%',
  trend: 'up',
  icon: Activity,
  color: 'mint',
  caption: '67% of today’s orders'
}, {
  label: 'Awaiting results',
  value: '24',
  change: '−4.3%',
  trend: 'down',
  icon: Clock3,
  color: 'amber',
  caption: '7 less than yesterday'
}, {
  label: 'Critical alerts',
  value: '03',
  change: 'Requires review',
  trend: 'alert',
  icon: AlertTriangle,
  color: 'coral',
  caption: '2 new in the last hour'
}];

export const requests = [{
  id: 'LAB-28491',
  patient: 'Olivia Rhye',
  initials: 'OR',
  test: 'Complete blood count',
  department: 'Hematology',
  time: '08:42 AM',
  status: 'Processing',
  tone: 'processing'
}, {
  id: 'LAB-28490',
  patient: 'Phoenix Baker',
  initials: 'PB',
  test: 'Lipid profile',
  department: 'Chemistry',
  time: '08:36 AM',
  status: 'Collected',
  tone: 'collected'
}, {
  id: 'LAB-28489',
  patient: 'Lana Steiner',
  initials: 'LS',
  test: 'Thyroid panel',
  department: 'Immunology',
  time: '08:19 AM',
  status: 'Awaiting',
  tone: 'awaiting'
}, {
  id: 'LAB-28488',
  patient: 'Demi Wilkinson',
  initials: 'DW',
  test: 'Metabolic panel',
  department: 'Chemistry',
  time: '08:05 AM',
  status: 'Ready',
  tone: 'ready'
}];

export const resultQueue = [{
  accession: 'ACC-1042',
  patient: 'R. Sharma',
  test: 'CBC',
  department: 'Hematology',
  collected: '09:15 AM',
  state: 'In progress',
  tone: 'processing'
}, {
  accession: 'ACC-1041',
  patient: 'M. Iyer',
  test: 'Lipid Profile',
  department: 'Biochemistry',
  collected: '09:02 AM',
  state: 'In progress',
  tone: 'processing'
}, {
  accession: 'ACC-1039',
  patient: 'A. Khan',
  test: 'CBC',
  department: 'Hematology',
  collected: '08:48 AM',
  state: 'In progress',
  tone: 'processing'
}];

export const availableTests = [{
  code: 'CBC',
  name: 'Complete Blood Count',
  department: 'Hematology'
}, {
  code: 'LFT',
  name: 'Liver Function Test',
  department: 'Biochemistry'
}, {
  code: 'HBA1C',
  name: 'HbA1c',
  department: 'Biochemistry'
}, {
  code: 'LIPID',
  name: 'Lipid Profile',
  department: 'Biochemistry'
}];
