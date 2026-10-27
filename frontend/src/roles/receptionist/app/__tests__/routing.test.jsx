import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryRouter, RouterProvider } from 'react-router-dom'
import { routeConfig } from '../router.jsx'

afterEach(() => cleanup())

function renderAt(path) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false, gcTime: 0 },
      mutations: { retry: false },
    },
  })
  const router = createMemoryRouter(routeConfig, { initialEntries: [path] })

  return render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
}

describe('receptionist routing', () => {
  it('opens the patient directory and navigates to registration', async () => {
    const user = userEvent.setup()

    renderAt('/receptionist/patients')

    expect(await screen.findByRole('heading', { name: 'Patients' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /new registration/i }))
    expect(await screen.findByRole('heading', { name: 'New patient registration' })).toBeInTheDocument()
  })

  it('opens appointment booking from the appointments header', async () => {
    const user = userEvent.setup()

    renderAt('/receptionist/appointments')

    expect(await screen.findByRole('heading', { name: 'Appointments' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'New appointment' }))
    expect(await screen.findByRole('heading', { name: 'New appointment' })).toBeInTheDocument()
  })
})
