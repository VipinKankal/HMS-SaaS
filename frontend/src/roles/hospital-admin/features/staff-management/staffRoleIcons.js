import {
  ScanLine,
  Building2,
  Stethoscope,
  FlaskConical,
  ClipboardList,
  BriefcaseMedical,
} from 'lucide-react';

const staffRoleIcons = {
  doctor: Stethoscope,
  receptionist: ClipboardList,
  'lab staff': FlaskConical,
  'laboratory staff': FlaskConical,
  'radiology staff': ScanLine,
  'hospital admin': Building2,
  'hospital administrator': Building2,
};

export function getStaffRoleIcon(role, fallback = BriefcaseMedical) {
  const normalizedRole = String(role || '')
    .trim()
    .toLowerCase()
    .replace(/[_-]+/g, ' ')
    .replace(/\s+/g, ' ');

  return staffRoleIcons[normalizedRole] || fallback;
}
