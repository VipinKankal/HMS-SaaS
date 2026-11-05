import { useState, useEffect } from 'react';

import { isDemoDataReset } from '../../../../services/demoDataReset.js';

const STORAGE_KEY = 'hms-super-admin-branch-workflow-v1';
const EVENT_NAME = 'hms-super-admin-branch-workflow-change';

function timelineEvent(requestId, type, description, actor = 'SUPER_ADMIN', referenceId = null, metadata = {}) {
  return {
    id: `TML-${requestId}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    requestId,
    type,
    actor,
    at: new Date().toISOString(),
    label: description,
    description,
    referenceId,
    metadata,
  };
}

const hospitals = [
  ['CityCare Hospital', 'North Branch', 'Pune'],
  ['Sunrise Multispeciality Hospital', 'East Branch', 'Mumbai'],
  ['MetroCare Hospital', 'Central Branch', 'Nagpur'],
  ['LifeCare Hospital', 'West Branch', 'Nashik'],
  ['Green Valley Hospital', 'South Branch', 'Aurangabad'],
  ['Shree Medical Centre', 'New Branch', 'Kolhapur'],
];

function createDemoInspectionReport(result) {
  return {
    checklist: [
      ['Branch location verified', 'VERIFIED'],
      ['Beds and capacity checked', result === 'BLOCKED' ? 'NOT_VERIFIED' : 'VERIFIED'],
      ['Doctors and staff availability checked', 'VERIFIED'],
      ['Clinical facilities checked', 'VERIFIED'],
      ['Site visit findings reviewed', 'VERIFIED'],
    ],
    note:
      result === 'BLOCKED'
        ? 'Inspection identified items requiring correction before onboarding can proceed.'
        : 'Location, operational setup and submitted documents were reviewed during the site visit.',
  };
}

function createSeed() {
  const requests = Array.from({ length: 20 }, (_, index) => {
    const [hospital, branch, city] = hospitals[index % hospitals.length];
    const id = `BRQ-${1001 + index}`;
    const status =
      index === 0
        ? 'UNDER_REVIEW'
        : ['NEW', 'UNDER_REVIEW', 'VISIT_REQUIRED', 'RECOMMENDED'][index % 4];
    return {
      id,
      hospitalId: `HOSP-${(index % hospitals.length) + 1}`,
      hospital,
      owner: `${hospital.replace(' Hospital', '').replace(' Centre', '')} Owner`,
      branch: index === 0 ? 'North Branch' : branch,
      branchCode: `BR${String(index + 1).padStart(3, '0')}`,
      city,
      state: 'Maharashtra',
      beds: 30 + (index % 6) * 20,
      email: `branch${index + 1}@demo-hospital.in`,
      phone: `+91 98${String(10000000 + index).slice(-8)}`,
      address: `${index + 10}, Medical Campus Road, ${city}`,
      pin: `41${String(1000 + index).slice(-4)}`,
      services: 'OPD, IPD, Diagnostics',
      submittedAt: `2026-10-${String((index % 25) + 1).padStart(2, '0')}T10:00:00.000Z`,
      status,
      siteVisitRequired: index % 3 !== 1,
      siteVisitStatus: index % 3 === 0 ? 'SCHEDULED' : index % 3 === 1 ? 'NOT_REQUIRED' : 'PENDING',
      timeline: [
        { at: '2026-10-01T10:00:00.000Z', label: 'Branch request submitted by demo owner' },
      ],
    };
  });
  const demoRequests = [
    {
      id: 'BR-OWNER-001', source: 'HOSPITAL_OWNER', hospitalId: 'HMS-DEMO-001', hospital: 'Sunrise Multispeciality Hospital', owner: 'Amit Sharma', branch: 'Pune North Branch', branchCode: 'PUN-NORTH-001', city: 'Pune', state: 'Maharashtra', beds: 75, consultationRooms: 8, operatingTheatres: 2, icuBeds: 10, laboratory: 'AVAILABLE', radiology: 'AVAILABLE', emergencyDepartment: 'AVAILABLE', preferredPlan: 'basic', status: 'PENDING_REVIEW', siteVisitRequired: true, siteVisitStatus: 'PENDING', submittedAt: '2026-11-01T09:00:00.000Z', timeline: [{ at: '2026-11-01T09:00:00.000Z', label: 'Hospital Owner submitted branch request' }],
    },
    {
      id: 'BR-ADMIN-001', source: 'SUPER_ADMIN', hospitalId: 'HMS-DEMO-001', hospital: 'Sunrise Multispeciality Hospital', owner: 'Amit Sharma', branch: 'Pune East Branch', branchCode: 'PUN-EAST-001', city: 'Pune', state: 'Maharashtra', beds: 100, consultationRooms: 10, operatingTheatres: 3, icuBeds: 15, laboratory: 'AVAILABLE', radiology: 'AVAILABLE', emergencyDepartment: 'AVAILABLE', preferredPlan: 'enterprise', status: 'PENDING_SCHEDULING', siteVisitRequired: true, siteVisitStatus: 'PENDING', submittedAt: '2026-11-01T10:00:00.000Z', timeline: [{ at: '2026-11-01T10:00:00.000Z', label: 'SUPER_ADMIN created branch request' }],
    },
    {
      id: 'BR-ADMIN-002', source: 'SUPER_ADMIN', hospitalId: 'HMS-DEMO-001', hospital: 'Sunrise Multispeciality Hospital', owner: 'Amit Sharma', branch: 'Pune West Branch', branchCode: 'PUN-WEST-001', city: 'Pune', state: 'Maharashtra', beds: 25, consultationRooms: 4, operatingTheatres: 0, icuBeds: 0, laboratory: 'AVAILABLE', radiology: 'NOT_AVAILABLE', emergencyDepartment: 'NOT_AVAILABLE', preferredPlan: 'basic', status: 'PENDING_REVIEW', siteVisitRequired: false, siteVisitStatus: 'NOT_REQUIRED', siteVisitWaiverReason: 'The branch information has been verified through the approved documentation and existing organizational records. An authorized site visit waiver is granted for this branch.', submittedAt: '2026-11-01T11:00:00.000Z', timeline: [{ at: '2026-11-01T11:00:00.000Z', label: 'SUPER_ADMIN created branch request with authorized site visit waiver' }],
    },
  ];
  requests.splice(0, demoRequests.length, ...demoRequests);
  const visits = requests.slice(0, 12).map((request, index) => ({
    id: `SV-${2001 + index}`,
    requestId: request.id,
    hospital: request.hospital,
    branch: request.branch,
    inspector: ['Dr. Meera Shah', 'Rahul Patil', 'Anita Deshmukh'][index % 3],
    scheduledAt: `2026-11-${String((index % 20) + 1).padStart(2, '0')}T10:30:00.000Z`,
    status: index < 4 ? 'COMPLETED' : index < 9 ? 'SCHEDULED' : 'PENDING',
    result: index < 4 ? (index === 3 ? 'BLOCKED' : 'ELIGIBLE') : 'PENDING',
    inspectionReport: index < 4 ? createDemoInspectionReport(index === 3 ? 'BLOCKED' : 'ELIGIBLE') : null,
  }));
  const recommendations = requests.slice(0, 12).map((request, index) => ({
    id: `REC-${3001 + index}`,
    requestId: request.id,
    hospital: request.hospital,
    branch: request.branch,
    plan: ['Basic', 'Professional', 'Enterprise'][index % 3],
    duration: '12 Months',
    status: index < 2 ? 'ACCEPTED' : index === 2 ? 'DECLINED' : index < 6 ? 'SENT' : 'PENDING',
  }));
  const approved = requests.slice(0, 10).map((request, index) => ({
    id: `APR-${4001 + index}`,
    requestId: request.id,
    hospital: request.hospital,
    branch: request.branch,
    plan: ['Basic', 'Professional', 'Enterprise'][index % 3],
    inspection: index === 2 ? 'NOT_REQUIRED' : 'ELIGIBLE',
    ownerAcceptance: index === 2 ? 'DECLINED' : 'ACCEPTED',
    authorization: index < 5 ? 'AUTHORIZED' : 'PENDING',
    payment: index < 3 ? 'VERIFIED' : 'PENDING',
    invitation: index < 2 ? 'SENT' : index < 3 ? 'READY' : 'PENDING',
    subscription:
      index < 1 ? 'ACTIVE' : index < 3 ? 'ACTIVE_PENDING_START' : 'PENDING_CONFIRMATION',
  }));
  return {
    requests,
    visits,
    recommendations,
    approved,
    notifications: [
      {
        id: 'NTF-1001',
        recipient: 'SUPER_ADMIN',
        title: 'New branch request received',
        message: 'CityCare Hospital requested North Branch setup.',
        requestId: 'BRQ-1001',
        createdAt: '2026-10-30T09:00:00.000Z',
        read: false,
      },
    ],
  };
}
const emptyDemoState = (value) => Array.isArray(value) ? [] : value && typeof value === 'object' ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)])) : value;

function readState() {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    if (!stored) return isDemoDataReset() ? emptyDemoState(createSeed()) : createSeed();
    const state = JSON.parse(stored);
    return {
      ...state,
      requests: state.requests.map((request) => ({
        ...request,
        timeline: (request.timeline || []).map((event, index) => ({
          ...event,
          id: event.id || `TML-${request.id}-${event.at || index}-${index}`,
          requestId: event.requestId || request.id,
          type: event.type || 'WORKFLOW_UPDATED',
          actor: event.actor || 'SYSTEM',
          description: event.description || event.label,
          referenceId: event.referenceId || null,
          metadata: event.metadata || {},
        })),
      })),
      visits: state.visits.map((visit) =>
        visit.status === 'COMPLETED' && !visit.inspectionReport
          ? { ...visit, inspectionReport: createDemoInspectionReport(visit.result) }
          : visit
      ),
    };
  } catch {
    return isDemoDataReset() ? emptyDemoState(createSeed()) : createSeed();
  }
}

function writeState(next) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  window.dispatchEvent(new Event(EVENT_NAME));
  return next;
}

function updateDemoState(updater) {
  const next = updater(readState());
  return writeState(next);
}

function resetDemoState() {
  return writeState(emptyDemoState(createSeed()));
}

function addNotification(state, title, message, requestId, recipient = 'SUPER_ADMIN') {
  return {
    ...state,
    notifications: [
      {
        id: `NTF-${Date.now()}`,
        recipient,
        title,
        message,
        requestId,
        createdAt: new Date().toISOString(),
        read: false,
      },
      ...state.notifications,
    ],
  };
}

function markDemoNotificationsRead() {
  updateDemoState((state) => ({
    ...state,
    notifications: state.notifications.map((notification) => ({ ...notification, read: true })),
  }));
}

function useBranchDemoState() {
  const [state, setState] = useState(readState);
  useEffect(() => {
    const refresh = () => setState(readState());
    window.addEventListener(EVENT_NAME, refresh);
    window.addEventListener('storage', refresh);
    return () => {
      window.removeEventListener(EVENT_NAME, refresh);
      window.removeEventListener('storage', refresh);
    };
  }, []);
  return state;
}

export {
  timelineEvent,
  resetDemoState,
  addNotification,
  updateDemoState,
  useBranchDemoState,
  markDemoNotificationsRead,
};
