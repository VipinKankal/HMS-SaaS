import { useState } from 'react';

export default function App() {
  const [count, setCount] = useState(0);

  return (
    <div className="min-h-screen bg-brand-50 text-slate-900">
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white/80 backdrop-blur">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="flex items-center justify-between h-16">
            <div className="flex items-center gap-2 font-bold text-brand-600 text-lg">
              <span className="rounded-full bg-brand-100 px-2 py-0.5 text-xs">HMS</span>
              <span>SaaS</span>
            </div>
            <nav className="hidden md:flex gap-6 text-sm font-medium text-slate-600">
              <a
                href="#"
                className="px-3 py-2 rounded-md text-brand-600 hover:bg-brand-50 transition-colors"
              >
                Dashboard
              </a>
              <a href="#" className="px-3 py-2 rounded-md hover:bg-slate-100 transition-colors">
                Patients
              </a>
              <a href="#" className="px-3 py-2 rounded-md hover:bg-slate-100 transition-colors">
                Appointments
              </a>
            </nav>
          </div>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <h1 className="text-3xl font-bold tracking-tight">Clinical Operations</h1>
        <p className="mt-2 text-slate-500">Workspace placeholder.</p>

        <div className="mt-8 flex items-center gap-2">
          <button
            onClick={() => setCount((c) => c - 1)}
            className="px-4 py-2 rounded-md bg-slate-200 hover:bg-slate-300 text-sm font-medium transition-colors"
          >
            Decrement
          </button>
          <span className="font-mono font-bold">{count}</span>
          <button
            onClick={() => setCount((c) => c + 1)}
            className="px-4 py-2 rounded-md bg-brand-600 hover:bg-brand-700 text-white text-sm font-medium transition-colors"
          >
            Increment
          </button>
        </div>
      </main>
    </div>
  );
}
