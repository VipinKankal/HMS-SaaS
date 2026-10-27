import { Component } from 'react'

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { hasError: false }
  }

  static getDerivedStateFromError() {
    return { hasError: true }
  }

  render() {
    if (this.state.hasError) {
      return (
        <main className="grid min-h-screen place-items-center bg-canvas p-6">
          <section className="w-full max-w-lg rounded-2xl border border-border bg-white p-8 shadow-sm">
            <p className="text-sm font-semibold text-danger">Workspace unavailable</p>
            <h1 className="mt-2 text-2xl font-semibold text-ink">Something went wrong</h1>
            <p className="mt-3 text-sm leading-6 text-muted">
              The workspace could not render this view. Reload to try again; no server-side patient action was confirmed.
            </p>
            <button
              className="mt-6 inline-flex min-h-10 items-center justify-center rounded-lg bg-primary px-4 text-sm font-semibold text-white transition hover:bg-primary-hover"
              onClick={() => window.location.reload()}
              type="button"
            >
              Reload workspace
            </button>
          </section>
        </main>
      )
    }

    return this.props.children
  }
}
