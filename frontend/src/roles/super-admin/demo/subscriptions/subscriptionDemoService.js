import { notify, updateSubscriptionDemo } from './subscriptionDemoStore';

function appendTimeline(item, action) {
  return { ...item, timeline: [...item.timeline, { at: new Date().toISOString(), action }] };
}
function createPlan(form) {
  updateSubscriptionDemo((state) => {
    if (state.plans.some((item) => item.code === form.code)) return state;
    return { ...state, plans: [...state.plans, { ...form, id: `PLAN-${Date.now()}`, version: 1 }] };
  });
}
function createAddOn(form) {
  updateSubscriptionDemo((state) => {
    if (state.addOns.some((item) => item.code === form.code)) return state;
    return { ...state, addOns: [...state.addOns, { ...form, id: `ADD-${Date.now()}` }] };
  });
}
function activateCatalog(id, type) {
  updateSubscriptionDemo((state) => ({
    ...state,
    [type]: state[type].map((item) =>
      item.id === id ? { ...item, status: item.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' } : item
    ),
  }));
}
function upgrade(subscriptionId, plan) {
  updateSubscriptionDemo((state) => {
    const subscription = state.subscriptions.find((item) => item.id === subscriptionId);
    if (!subscription || subscription.status !== 'ACTIVE') return state;
    let next = {
      ...state,
      subscriptions: state.subscriptions.map((item) =>
        item.id === subscriptionId
          ? appendTimeline(
              { ...item, plan },
              `Upgraded immediately to ${plan}; existing expiry preserved`
            )
          : item
      ),
    };
    return notify(
      next,
      'Subscription upgraded',
      `${subscription.branch} is now on ${plan}.`,
      subscriptionId
    );
  });
}
function scheduleDowngrade(subscriptionId, plan) {
  updateSubscriptionDemo((state) => {
    const subscription = state.subscriptions.find((item) => item.id === subscriptionId);
    if (!subscription || subscription.status !== 'ACTIVE' || subscription.scheduledDowngrade)
      return state;
    let next = {
      ...state,
      subscriptions: state.subscriptions.map((item) =>
        item.id === subscriptionId
          ? appendTimeline(
              { ...item, scheduledDowngrade: plan },
              `Downgrade to ${plan} scheduled for next renewal`
            )
          : item
      ),
    };
    return notify(
      next,
      'Downgrade scheduled',
      `${subscription.branch} downgrade is scheduled at renewal.`,
      subscriptionId
    );
  });
}
function assignAddOn(subscriptionId, addOnName, quantity) {
  updateSubscriptionDemo((state) => {
    const subscription = state.subscriptions.find((item) => item.id === subscriptionId);
    if (
      !subscription ||
      subscription.status !== 'ACTIVE' ||
      subscription.assignedAddOns.some((item) => item.name === addOnName)
    )
      return state;
    const assigned = { name: addOnName, quantity, status: 'ACTIVE' };
    let next = {
      ...state,
      subscriptions: state.subscriptions.map((item) =>
        item.id === subscriptionId
          ? appendTimeline(
              { ...item, assignedAddOns: [...item.assignedAddOns, assigned] },
              `${addOnName} assigned`
            )
          : item
      ),
    };
    return notify(
      next,
      'Add-on assigned',
      `${addOnName} was assigned to ${subscription.branch}.`,
      subscriptionId
    );
  });
}
function renew(subscriptionId, plan, duration) {
  updateSubscriptionDemo((state) => {
    const subscription = state.subscriptions.find((item) => item.id === subscriptionId);
    if (!subscription || subscription.status !== 'EXPIRED') return state;
    const end = duration === '12 Months' ? '2027-10-31' : '2027-04-30';
    let next = {
      ...state,
      subscriptions: state.subscriptions.map((item) =>
        item.id === subscriptionId
          ? appendTimeline(
              { ...item, plan, status: 'ACTIVE', start: '2026-10-31', expiry: end },
              `Renewed with ${plan} for ${duration}`
            )
          : item
      ),
    };
    return notify(
      next,
      'Expired subscription renewed',
      `${subscription.branch} is active through ${end}.`,
      subscriptionId
    );
  });
}
export { renew, upgrade, createPlan, assignAddOn, createAddOn, activateCatalog, scheduleDowngrade };
