import './Dashboard.css';

import { useNavigate } from 'react-router-dom';
import {
  Users,
  Clock3,
  DoorOpen,
  UserPlus,
  BedDouble,
  HeartPulse,
  CalendarDays,
  ClipboardList,
} from 'lucide-react';

import { Button, LinearProgress } from '@mui/material';

import { today } from '../../mock/seed';
import { useDemo } from '../../context/DemoContext';
import QueueCards from '../../components/QueueCards';
import { Page, Panel, Timeline } from '../../components/Shared';

export default function Dashboard() {
  const { state: s } = useDemo();
  const navigate = useNavigate();
  const available = s.beds.filter((b) => b.status === 'Available').length;
  const occupied = s.beds.filter((b) => b.status === 'Occupied').length;
  const pendingAdmission = s.requests.filter((r) => r.status === 'Pending Approval').length;
  const pendingDischarge = s.ipd.filter((r) => r.status === 'Admitted' && r.clinical).length;
  const metrics = [
    [
      "Today's Appointments",
      s.appointments.filter((a) => a.date === today() && a.status !== 'Cancelled').length,
      CalendarDays,
    ],
    ['Registered Patients', s.patients.length, Users],
    [
      'Waiting Patients',
      s.appointments.filter((a) => a.date === today() && ['Checked-in', 'Late'].includes(a.status))
        .length,
      Clock3,
    ],
    ['Available Beds', available, BedDouble],
    ['Occupied Beds', occupied, HeartPulse],
    ['Pending Admissions', pendingAdmission, UserPlus],
    ['Pending Discharges', pendingDischarge, DoorOpen],
    [
      'Action Required',
      pendingAdmission +
        pendingDischarge +
        s.tasks.filter((t) => t.status === 'Pending').length +
        s.followups.filter((f) => f.status === 'Due').length,
      ClipboardList,
    ],
  ];
  return (
    <Page
      title="Front desk overview"
      subtitle={`Welcome back, ${s.profile.name.split(' ')[0]}. Here’s what needs your attention today.`}
      action={
        <Button
          variant="contained"
          startIcon={<UserPlus size={17} />}
          onClick={() => navigate('/receptionist/patient-registration')}
        >
          Register patient
        </Button>
      }
    >
      <div className="rx-metrics">
        {metrics.map(([label, count, Icon]) => (
          <div className="rx-metric" key={label}>
            <div className="rx-icon-tile">
              <Icon size={22} />
            </div>
            <div>
              <b>{count}</b>
              <span>{label}</span>
            </div>
          </div>
        ))}
      </div>
      <div className="rx-two-col">
        <Panel title="Quick actions" subtitle="Keep the next step moving">
          <div className="rx-panel-body rx-quick-actions">
            {[
              ['Book appointment', 'appointments', CalendarDays],
              ['Collect payment', 'billing-payments', ClipboardList],
              ['Admission & discharge', 'ipd-admission-discharge', BedDouble],
              ['Shift handover', 'tasks-handover', Users],
            ].map(([label, path, Icon]) => (
              <button key={path} onClick={() => navigate(`/receptionist/${path}`)}>
                <Icon size={23} />
                <span>{label}</span>
                <b>↗</b>
              </button>
            ))}
          </div>
        </Panel>
        <Panel title="Bed occupancy" subtitle="Live across all wards">
          <div className="rx-panel-body">
            <div className="rx-occupancy-number">
              {Math.round((occupied / s.beds.length) * 100)}
              <small>%</small>
              <span>
                {occupied} of {s.beds.length} beds occupied
              </span>
            </div>
            <LinearProgress
              variant="determinate"
              value={(occupied / s.beds.length) * 100}
              sx={{ height: 9, borderRadius: 5, my: 2 }}
            />
            <div className="rx-flex rx-between">
              <span className="rx-muted">{available} available</span>
              <span className="rx-muted">
                {s.beds.length - available - occupied} reserved / unavailable
              </span>
            </div>
          </div>
        </Panel>
      </div>
      <Panel
        title="Doctor-wise live queue"
        subtitle="Current consultations and checked-in patients"
        action={
          <Button onClick={() => navigate('/receptionist/live-queue')}>View all queues →</Button>
        }
      >
        <QueueCards />
      </Panel>
      <Panel title="Recent activities" subtitle="Your front desk activity trail">
        <Timeline rows={s.audit.slice(0, 7).reverse()} />
      </Panel>
    </Page>
  );
}
