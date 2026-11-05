export function attachForegroundReminderListeners(run, targetWindow = window, targetDocument = document) {
  if (typeof run !== 'function') throw new Error('Reminder callback required.');
  const onFocus = () => run();
  const onVisible = () => { if (targetDocument.visibilityState === 'visible') run(); };
  targetWindow.addEventListener('focus', onFocus);
  targetDocument.addEventListener('visibilitychange', onVisible);
  return () => {
    targetWindow.removeEventListener('focus', onFocus);
    targetDocument.removeEventListener('visibilitychange', onVisible);
  };
}
