import { RESERVED_SLUGS } from '../data/demoData';

export const currency = (n) => `₹${Number(n).toLocaleString('en-IN')}`;
export const displayDate = (s) => new Date(`${s}T00:00:00Z`).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric', timeZone: 'UTC' });
export const makeSlug = (s) => s.toLowerCase().trim().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
export const isSlugValid = (s, hospitals, ignoreId) => /^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(s) && s.length <= 63 && !RESERVED_SLUGS.includes(s) && !hospitals.some((h) => h.slug === s && h.id !== ignoreId);
export const demoRead = (key, fallback) => { try { const v = localStorage.getItem(key); return v ? JSON.parse(v) : fallback; } catch { return fallback; } };
