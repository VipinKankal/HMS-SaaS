import './HospitalSettingsPanel.css';

import { useState, useEffect } from 'react';
import { Check, Settings2 } from 'lucide-react';

import { apiFetch } from '../../../../services/apiClient';

export default function HospitalSettingsPanel({ organizationId }) {
  const [settings, setSettings] = useState(null);
  const [graceMinutes, setGraceMinutes] = useState('120');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    let active = true;
    if (!organizationId) {
      setLoading(false);
      setError('Organization context is unavailable.');
      return undefined;
    }

    apiFetch(`/api/v1/organizations/${encodeURIComponent(organizationId)}/settings`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
          if (response.status === 404) {
            if (active) {
              setSettings({
                hospitalName: '',
                legalName: '',
                logoUrl: '',
                defaultLanguage: 'en',
                timezone: 'Asia/Kolkata',
                currencyCode: 'INR',
                dateFormat: 'dd-MM-yyyy',
                timeFormat: 'HH:mm',
                ipdPartialGraceMinutes: 120,
              });
              setGraceMinutes('120');
            }
            return;
          }
          throw new Error(body.error?.message || body.message || 'Settings could not be loaded.');
        }
        if (active) {
          const data = body.data;
          setSettings(data);
          setGraceMinutes(String(data?.ipdPartialGraceMinutes ?? 120));
        }
      })
      .catch((requestError) => {
        if (active) setError(requestError.message || 'Settings could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [organizationId]);

  async function save(event) {
    event.preventDefault();
    setSaved(false);
    const minutes = Number(graceMinutes);
    if (!Number.isInteger(minutes) || minutes < 0 || minutes > 1440) {
      setError('IPD partial grace must be a whole number from 0 to 1440 minutes.');
      return;
    }
    if (!settings) return;

    setSaving(true);
    setError('');
    try {
      const response = await apiFetch(
        `/api/v1/organizations/${encodeURIComponent(organizationId)}/settings`,
        {
          method: 'PUT',
          body: JSON.stringify({
            ...settings,
            ipdPartialGraceMinutes: minutes,
          }),
        }
      );
      const body = await response.json().catch(() => ({}));
      if (!response.ok)
        throw new Error(body.error?.message || body.message || 'Settings could not be saved.');
      setSettings(body.data);
      setGraceMinutes(String(body.data.ipdPartialGraceMinutes ?? minutes));
      setSaved(true);
    } catch (requestError) {
      setError(requestError.message || 'Settings could not be saved.');
    } finally {
      setSaving(false);
    }
  }

  if (loading)
    return (
      <section className="panel">
        <div className="empty-state" role="status">
          Loading hospital settings...
        </div>
      </section>
    );

  return (
    <section className="panel hospital-settings-panel">
      <div className="panel-header">
        <div>
          <h2>IPD billing settings</h2>
          <p>Configure the partial-period grace applied to future IPD admissions.</p>
        </div>
      </div>
      <form onSubmit={save} noValidate className="hospital-settings-form">
        <div className="hospital-setting-icon">
          <Settings2 size={18} />
        </div>
        <div className="hospital-setting-main">
          <label htmlFor="ipd-partial-grace">IPD partial billing grace</label>
          <div className="hospital-settings-input-row">
            <input
              id="ipd-partial-grace"
              type="number"
              min="0"
              max="1440"
              step="1"
              value={graceMinutes}
              onChange={(event) => {
                setGraceMinutes(event.target.value);
                setSaved(false);
              }}
            />
            <span>minutes</span>
          </div>
          <small>
            Partial-period bed charges up to {graceMinutes || '120'} minutes are waived. Existing
            admissions keep their saved policy.
          </small>
        </div>
        <div className="hospital-settings-actions">
          {error && (
            <div className="hospital-settings-error" role="alert">
              {error}
            </div>
          )}
          {saved && (
            <div className="hospital-settings-success" role="status">
              <Check size={15} /> Saved
            </div>
          )}
          <button type="submit" className="primary-button" disabled={saving || !settings}>
            {saving ? 'Saving...' : 'Save settings'}
          </button>
        </div>
      </form>
    </section>
  );
}
