'use client'

import './medicine-form.css'

import { useState } from 'react'
import { Pill, Plus, Pencil, Trash2, ShieldCheck } from 'lucide-react'

import SearchSuggestions from './search-suggestions'
import { doses, durations, foodTimings, frequencies, medicineSuggestions } from './medicine-options'

const emptyDraft = {
  name: '',
  dose: '',
  frequency: '',
  duration: '',
  unit: 'Days',
  foodTiming: '',
  quantity: '',
}
export default function MedicineForm({ medicines, onChange }) {
  const [draft, setDraft] = useState(emptyDraft)
  const [editingId, setEditingId] = useState(null)
  const update = (key, value) => setDraft((current) => ({ ...current, [key]: value }))
  const reset = () => {
    setDraft(emptyDraft)
    setEditingId(null)
  }
  const submit = (event) => {
    event.preventDefault()
    if (
      !draft.name.trim() ||
      !draft.dose.trim() ||
      !draft.frequency.trim() ||
      !draft.foodTiming ||
      !Number.isFinite(Number(draft.quantity)) ||
      Number(draft.quantity) <= 0 ||
      !Number.isInteger(Number(draft.duration)) ||
      Number(draft.duration) < 1
    )
      return
    const medicine = {
      ...draft,
      name: draft.name.trim(),
      dose: draft.dose.trim(),
      frequency: draft.frequency.trim(),
      id: editingId ?? crypto.randomUUID(),
    }
    onChange(
      editingId
        ? medicines.map((item) => (item.id === editingId ? medicine : item))
        : [...medicines, medicine],
    )
    reset()
  }
  return (
    <div className="medicines-section">
      <form className="medicine-entry" onSubmit={submit}>
        <div className="medicine-entry-heading">
          <span className="medicine-heading-icon">
            <Pill size={18} />
          </span>
          <div>
            <h4>{editingId ? 'Edit medicine' : 'Add a medicine'}</h4>
            <p>Enter the prescription details below.</p>
          </div>
        </div>
        <div className="medicine-field">
          <label htmlFor="medicine-name">Medicine name</label>
          <SearchSuggestions
            id="medicine-name"
            label="Medicine name"
            value={draft.name}
            onChange={(value) => update('name', value)}
            suggestions={medicineSuggestions}
            placeholder="Type medicine name"
            required
            maxLength={120}
          />
          <small className="medicine-field-hint">
            Suggestions are examples; verify the medicine before prescribing.
          </small>
        </div>
        <div className="medicine-fields-grid">
          <div className="medicine-field-group">
            <label className="medicine-field" htmlFor="medicine-dose">
              <span>Dose</span>
              <input
                id="medicine-dose"
                value={draft.dose}
                onChange={(event) => update('dose', event.target.value)}
                placeholder="e.g. 1 tablet"
                required
                maxLength={80}
              />
            </label>
            <div className="medicine-presets" aria-label="Dose suggestions">
              {doses.map((dose) => (
                <button
                  type="button"
                  key={dose}
                  className={draft.dose === dose ? 'is-selected' : ''}
                  aria-pressed={draft.dose === dose}
                  onClick={() => update('dose', dose)}
                >
                  {dose}
                </button>
              ))}
            </div>
          </div>
          <div className="medicine-field-group">
            <label className="medicine-field" htmlFor="medicine-frequency">
              <span>Frequency</span>
              <input
                id="medicine-frequency"
                value={draft.frequency}
                onChange={(event) => update('frequency', event.target.value)}
                placeholder="e.g. 1-0-0"
                required
                maxLength={80}
                aria-describedby="frequency-hint"
              />
            </label>
            <div className="medicine-presets" aria-label="Frequency suggestions">
              {frequencies.map((frequency) => (
                <button
                  type="button"
                  key={frequency}
                  className={draft.frequency === frequency ? 'is-selected' : ''}
                  aria-pressed={draft.frequency === frequency}
                  onClick={() => update('frequency', frequency)}
                >
                  {frequency}
                </button>
              ))}
            </div>
            <small id="frequency-hint" className="medicine-field-hint">
              Morning · afternoon · night
            </small>
          </div>
          <div className="medicine-four-column-row">
            <label className="medicine-field" htmlFor="medicine-duration">
              <span>Duration</span>
              <input
                id="medicine-duration"
                type="number"
                min="1"
                max="999"
                step="1"
                value={draft.duration}
                onChange={(event) => update('duration', event.target.value)}
                placeholder="e.g. 3"
                required
              />
            </label>
            <label className="medicine-field" htmlFor="medicine-duration-unit">
              <span>Unit</span>
              <select
                id="medicine-duration-unit"
                aria-label="Duration unit"
                value={draft.unit}
                onChange={(event) => update('unit', event.target.value)}
              >
                <option>Days</option>
                <option>Weeks</option>
                <option>Months</option>
              </select>
            </label>
            <label className="medicine-field" htmlFor="medicine-quantity">
              <span>Qty</span>
              <input
                id="medicine-quantity"
                type="number"
                min="0.001"
                max="999999999.999"
                step="0.001"
                value={draft.quantity}
                onChange={(event) => update('quantity', event.target.value)}
                placeholder="e.g. 10"
                required
              />
            </label>
            <label className="medicine-field" htmlFor="medicine-food">
              <span>Food timing</span>
              <select
                id="medicine-food"
                value={draft.foodTiming}
                onChange={(event) => update('foodTiming', event.target.value)}
                required
              >
                <option value="">Select timing</option>
                {foodTimings.map((timing) => <option key={timing}>{timing}</option>)}
              </select>
            </label>
          </div>
          <div className="medicine-field-group">
            <div className="medicine-presets" aria-label="Duration suggestions">
              {durations.map((item) => (
                <button
                  type="button"
                  key={item.label}
                  className={
                    draft.duration === item.duration && draft.unit === item.unit
                      ? 'is-selected'
                      : ''
                  }
                  aria-pressed={draft.duration === item.duration && draft.unit === item.unit}
                  onClick={() =>
                    setDraft((current) => ({
                      ...current,
                      duration: item.duration,
                      unit: item.unit,
                    }))
                  }
                >
                  {item.label}
                </button>
              ))}
            </div>
          </div>
        </div>
        <div className="medicine-form-actions">
          {editingId && (
            <button type="button" className="medicine-cancel" onClick={reset}>
              Cancel edit
            </button>
          )}
          <button className="medicine-submit" type="submit">
            <Plus size={15} />
            {editingId ? 'Update medicine' : 'Add medicine'}
          </button>
        </div>
      </form>
      <div className="medicine-list-heading">
        <div>
          <h4>
            Added medicines <span>{medicines.length}</span>
          </h4>
          <p>Medicines for this visit</p>
        </div>
      </div>
      <div className="medicine-list" aria-live="polite">
        {medicines.map((medicine, index) => (
          <article className="medicine-card" key={medicine.id}>
            <span className="medicine-number">{index + 1}</span>
            <div className="medicine-card-info">
              <strong>{medicine.name}</strong>
              <small>
                {medicine.dose} · {medicine.frequency} · {medicine.duration} {medicine.unit} ·{' '}
                {medicine.foodTiming} · Qty {medicine.quantity || '—'}
              </small>
            </div>
            <button
              type="button"
              aria-label={`Edit ${medicine.name}`}
              onClick={() => {
                setDraft({
                  name: medicine.name,
                  dose: medicine.dose,
                  frequency: medicine.frequency,
                  duration: medicine.duration,
                  unit: medicine.unit,
                  foodTiming: medicine.foodTiming,
                  quantity: medicine.quantity == null ? '' : String(medicine.quantity),
                })
                setEditingId(medicine.id)
              }}
            >
              <Pencil size={16} />
            </button>
            <button
              type="button"
              className="medicine-delete"
              aria-label={`Remove ${medicine.name}`}
              onClick={() => {
                onChange(medicines.filter((item) => item.id !== medicine.id))
                if (editingId === medicine.id) reset()
              }}
            >
              <Trash2 size={16} />
            </button>
          </article>
        ))}
        {!medicines.length && (
          <div className="medicine-empty">
            <span>
              <Pill size={17} />
            </span>
            <div>
              <strong>No medicines added yet</strong>
              <p>Added medicines will appear here.</p>
            </div>
          </div>
        )}
      </div>
      <p className="medicine-safety">
        <ShieldCheck size={16} />{' '}
        <span>Review dose, frequency, allergies and food timing before prescribing.</span>
      </p>
    </div>
  )
}
