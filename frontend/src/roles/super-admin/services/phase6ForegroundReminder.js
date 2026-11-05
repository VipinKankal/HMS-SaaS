import { reconcilePhase6Reminders } from './phase6ReminderDemoService.js';

// Foreground-only demo trigger. No timer, background job or authentication bypass.
// Caller must provide an authenticated SUPER_ADMIN context from its existing session.
export function runForegroundPhase6Reminders(context, storage, now = Date.now()) {
  if (!context?.authenticated || context.role !== 'SUPER_ADMIN')
    throw new Error('Authorized SUPER_ADMIN session required.');
  return reconcilePhase6Reminders(context, storage, now);
}

export { attachForegroundReminderListeners } from './phase6ForegroundReminderListeners.js';
