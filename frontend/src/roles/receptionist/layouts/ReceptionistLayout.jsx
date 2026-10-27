import { useState, useEffect } from 'react'
import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import Header from '../components/common/Header.jsx'
import Sidebar from '../components/common/Sidebar.jsx'
import InfoBanner from '../components/ui/InfoBanner.jsx'
import { getSession } from '../../../auth/session'

function getDataModeConfigurationError() {
  const baseUrl = String(import.meta.env.VITE_API_BASE_URL || '').trim()
  if (!baseUrl) return 'API mode requires VITE_API_BASE_URL to be configured.'
  return ''
}

export default function ReceptionistLayout() {
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()
  const navigate = useNavigate()
  const session = getSession()
  const configurationError = getDataModeConfigurationError()

  useEffect(() => {
    if (!session.accessToken && location.pathname !== '/login') {
      navigate('/login', { replace: true })
    }
  }, [session.accessToken, location.pathname, navigate])

  return (
    <div className="min-h-screen bg-canvas">
      {menuOpen ? (
        <button
          aria-label="Close navigation"
          className="fixed inset-0 z-30 bg-slate-950/30 lg:hidden"
          onClick={() => setMenuOpen(false)}
          type="button"
        />
      ) : null}
      <Sidebar open={menuOpen} onNavigate={() => setMenuOpen(false)} />
      <div className="min-h-screen lg:pl-[264px]">
        <Header onMenuClick={() => setMenuOpen(true)} />
        <main className="mx-auto flex w-full max-w-[1600px] flex-col gap-5 px-4 py-5 sm:px-6 sm:py-6 lg:px-8">
          {configurationError ? (
            <InfoBanner title="API configuration required" variant="error">{configurationError}</InfoBanner>
          ) : null}
          <Outlet />
        </main>
      </div>
    </div>
  )
}
