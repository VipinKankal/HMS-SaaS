import { useState, useEffect } from 'react';

import { isDemoDataReset } from '../../../../services/demoDataReset.js';

const STORAGE_KEY = 'hms-super-admin-subscriptions-v1';
const EVENT_NAME = 'hms-super-admin-subscriptions-change';

const modules = ['OPD', 'IPD', 'Appointments', 'Billing', 'Laboratory', 'Reports'];

function createSeed() {
  const plans = [
    {
      id: 'PLAN-STARTER',
      name: 'Starter',
      code: 'STARTER',
      monthly: 999,
      yearly: 9990,
      visits: 1000,
      users: 20,
      modules: modules.slice(0, 4),
      status: 'ACTIVE',
      version: 1,
    },
    {
      id: 'PLAN-PRO',
      name: 'Professional',
      code: 'PROFESSIONAL',
      monthly: 2499,
      yearly: 24990,
      visits: 3000,
      users: 50,
      modules,
      status: 'ACTIVE',
      version: 1,
    },
    {
      id: 'PLAN-ENT',
      name: 'Enterprise',
      code: 'ENTERPRISE',
      monthly: 5999,
      yearly: 59990,
      visits: 10000,
      users: 150,
      modules,
      status: 'ACTIVE',
      version: 1,
    },
    {
      id: 'PLAN-CLINIC',
      name: 'Clinic',
      code: 'CLINIC',
      monthly: 1499,
      yearly: 14990,
      visits: 1500,
      users: 30,
      modules: modules.slice(0, 5),
      status: 'DRAFT',
      version: 1,
    },
  ];
  const addOns = [
    {
      id: 'ADD-500-VISITS',
      name: 'Extra 500 Visits',
      code: 'EXTRA_500_VISITS',
      category: 'Visits',
      entitlement: '500 visits',
      price: 299,
      billing: 'Recurring',
      plans: ['Starter', 'Professional', 'Enterprise'],
      status: 'ACTIVE',
    },
    {
      id: 'ADD-1000-VISITS',
      name: 'Extra 1,000 Visits',
      code: 'EXTRA_1000_VISITS',
      category: 'Visits',
      entitlement: '1,000 visits',
      price: 499,
      billing: 'Recurring',
      plans: ['Professional', 'Enterprise'],
      status: 'ACTIVE',
    },
    {
      id: 'ADD-10-USERS',
      name: 'Extra 10 Users',
      code: 'EXTRA_10_USERS',
      category: 'Users',
      entitlement: '10 users',
      price: 799,
      billing: 'Recurring',
      plans: ['Starter', 'Professional', 'Enterprise'],
      status: 'ACTIVE',
    },
    {
      id: 'ADD-STORAGE',
      name: 'Extra 50 GB Storage',
      code: 'EXTRA_50GB',
      category: 'Storage',
      entitlement: '50 GB',
      price: 299,
      billing: 'Recurring',
      plans: ['Professional', 'Enterprise'],
      status: 'ACTIVE',
    },
  ];
  const seedRows = [
    [
      'SUB-1001',
      'CityCare Hospital',
      'Main Branch',
      'Starter',
      'ACTIVE',
      '2026-01-01',
      '2026-12-31',
      '420 / 1,000',
      '8 / 20',
      [],
    ],
    [
      'SUB-1002',
      'CityCare Hospital',
      'East Branch',
      'Starter',
      'EXPIRED',
      '2025-01-01',
      '2025-12-31',
      '900 / 1,000',
      '17 / 20',
      [],
    ],
    [
      'SUB-1003',
      'Sunrise Multispeciality Hospital',
      'Main Branch',
      'Enterprise',
      'ACTIVE',
      '2026-03-01',
      '2027-02-28',
      '1,340 / 10,000',
      '40 / 150',
      [],
    ],
    [
      'SUB-1004',
      'MetroCare Hospital',
      'Central Branch',
      'Professional',
      'ACTIVE',
      '2026-04-01',
      '2027-03-31',
      '870 / 3,000',
      '28 / 50',
      [],
    ],
    [
      'SUB-1005',
      'LifeCare Hospital',
      'West Branch',
      'Professional',
      'ACTIVE_PENDING_START',
      '—',
      '—',
      '0 / 3,000',
      '0 / 50',
      [],
    ],
    [
      'SUB-1006',
      'Green Valley Hospital',
      'South Branch',
      'Starter',
      'EXPIRED',
      '2025-04-01',
      '2026-03-31',
      '980 / 1,000',
      '19 / 20',
      [],
    ],
  ];
  const subscriptions = seedRows.map(
    ([id, hospital, branch, plan, status, start, expiry, visits, users, assignedAddOns]) => ({
      id,
      hospital,
      branch,
      plan,
      status,
      start,
      expiry,
      visits,
      users,
      assignedAddOns,
      scheduledDowngrade: null,
      timeline: [
        { at: '2026-01-01T10:00:00.000Z', action: 'Subscription seeded for synthetic demo' },
      ],
    })
  );
  return { plans, addOns, subscriptions, notifications: [] };
}
const emptyDemoState = (value) => Array.isArray(value) ? [] : value && typeof value === 'object' ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)])) : value;

function readState() {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    return stored ? JSON.parse(stored) : isDemoDataReset() ? emptyDemoState(createSeed()) : createSeed();
  } catch {
    return isDemoDataReset() ? emptyDemoState(createSeed()) : createSeed();
  }
}
function writeState(next) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  window.dispatchEvent(new Event(EVENT_NAME));
  return next;
}
function updateSubscriptionDemo(updater) {
  return writeState(updater(readState()));
}
function resetSubscriptionDemo() {
  return writeState(emptyDemoState(createSeed()));
}
function notify(state, title, message, subscriptionId) {
  return {
    ...state,
    notifications: [
      {
        id: `SUB-N-${Date.now()}`,
        title,
        message,
        subscriptionId,
        createdAt: new Date().toISOString(),
        read: false,
      },
      ...state.notifications,
    ],
  };
}
function useSubscriptionDemoState() {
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

function markSubscriptionNotificationsRead() {
  updateSubscriptionDemo((state) => ({
    ...state,
    notifications: state.notifications.map((item) => ({ ...item, read: true })),
  }));
}

export {
  notify,
  modules,
  resetSubscriptionDemo,
  updateSubscriptionDemo,
  useSubscriptionDemoState,
  markSubscriptionNotificationsRead,
};
