import { createContext, useContext, useState } from 'react';
import { inventory } from '../data/seed';

const Context = createContext(null);

export function PricingProvider({ children }) {
  const [items, setItems] = useState(inventory);
  const [history, setHistory] = useState([{ id: 1, name: 'General Ward', branch: 'Main Branch', rate: 1500, version: 1, date: '2026-08-01', reason: 'Initial tariff' }]);
  const [scheduled, setScheduled] = useState([]);
  const [audit, setAudit] = useState([]);
  const [admission, setAdmission] = useState({ rate: 1200, version: 1, effective: '2026-10-01' });

  const updateTariff = (item, rate, date, reason) => {
    const today = new Date().toISOString().slice(0, 10);
    const record = { id: crypto.randomUUID(), name: item.name, branch: item.branch, rate, version: item.version + 1, date, reason };
    if (date > today) setScheduled((current) => [record, ...current]);
    else {
      if (item.rate !== null) setHistory((current) => [{ id: crypto.randomUUID(), name: item.name, branch: item.branch, rate: item.rate, version: item.version, date: item.effective, reason: 'Superseded' }, ...current]);
      setItems((current) => current.map((entry) => entry.id === item.id ? { ...entry, rate, version: entry.version + 1, effective: date } : entry));
    }
    setAudit((current) => [{ id: crypto.randomUUID(), action: date > today ? 'Tariff scheduled' : 'Tariff revised', target: item.name, detail: `₹${rate} · ${reason}`, date: today }, ...current]);
  };

  const updateAdmission = (rate, date, reason) => {
    const today = new Date().toISOString().slice(0, 10);
    if (date > today) setScheduled((current) => [{ id: crypto.randomUUID(), name: 'Admission Fee', branch: 'Organization', rate, version: admission.version + 1, date, reason }, ...current]);
    else { setHistory((current) => [{ id: crypto.randomUUID(), name: 'Admission Fee', branch: 'Organization', rate: admission.rate, version: admission.version, date: admission.effective, reason: 'Superseded' }, ...current]); setAdmission((current) => ({ rate, version: current.version + 1, effective: date })); }
    setAudit((current) => [{ id: crypto.randomUUID(), action: 'Admission fee revision', target: 'Admission Fee', detail: reason, date: today }, ...current]);
  };

  return <Context.Provider value={{ items, history, scheduled, audit, admission, updateTariff, updateAdmission }}>{children}</Context.Provider>;
}

export const usePricing = () => useContext(Context);
