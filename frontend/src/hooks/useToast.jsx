import { useCallback } from 'react';
import toast from 'react-hot-toast';

function renderToast({ title, description, type = 'info' }) {
  const message = [title, description].filter(Boolean).join(' — ');
  if (type === 'success') return toast.success(message);
  if (type === 'destructive' || type === 'error') return toast.error(message);
  return toast(message);
}

export function useToast() {
  const showToast = useCallback((options) => {
    const id = renderToast(options);
    return () => toast.dismiss(id);
  }, []);

  const removeToast = useCallback((id) => {
    toast.dismiss(id);
  }, []);

  return { showToast, removeToast, toasts: [] };
}
