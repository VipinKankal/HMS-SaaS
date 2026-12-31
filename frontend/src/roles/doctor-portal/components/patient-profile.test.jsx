import { it, vi, expect, describe, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent } from '@testing-library/react'

import PatientProfile from './patient-profile'

afterEach(cleanup)

const patient = {
  id: 'UID-2025-0012',
  name: 'Priya Sharma',
  age: 34,
  gender: 'Female',
  status: 'Active',
  department: 'General Medicine',
  lastVisit: '26 Apr 2025',
  phone: '555-0100',
}

describe('PatientProfile', () => {
  it('renders an empty state when no patient is available', () => {
    render(<PatientProfile onStartConsultation={vi.fn()} />)

    expect(screen.getByText('No patient history is available yet.')).toBeTruthy()
  })

  it('keeps visit history and removes the patient files section', () => {
    render(
      <PatientProfile patient={patient} onStartConsultation={vi.fn()} />
    )

    const patientRecord = screen.getByRole('region', { name: 'Patient identity' })
    const careJourney = screen.getByRole('region', { name: 'Visit history' })

    expect(patientRecord.parentElement).toBe(careJourney.parentElement)
    expect(screen.queryByRole('heading', { name: 'Patient files' })).toBeNull()
    expect(screen.queryByText('DEPARTMENT')).toBeNull()
    expect(screen.queryByText('LAST VISIT')).toBeNull()
    expect(screen.queryByText('CONTACT')).toBeNull()
  })

  it('shows three visits per page and updates the range during navigation', () => {
    render(<PatientProfile patient={patient} onStartConsultation={vi.fn()} />)

    expect(screen.getByText('Page 1 of 5')).toBeTruthy()
    expect(screen.getByText('Showing 1–3 of 15 visits')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Previous' }).disabled).toBe(true)
    expect(screen.queryByText('Blood pressure follow-up')).toBeNull()

    fireEvent.click(screen.getByRole('button', { name: 'Next' }))

    expect(screen.getByText('Page 2 of 5')).toBeTruthy()
    expect(screen.getByText('Showing 4–6 of 15 visits')).toBeTruthy()
    expect(screen.getByText('Blood pressure follow-up')).toBeTruthy()
    expect(screen.queryByText('Follow-up · Fever & cold')).toBeNull()

    fireEvent.click(screen.getByRole('button', { name: 'Previous' }))

    expect(screen.getByText('Page 1 of 5')).toBeTruthy()
  })
})
