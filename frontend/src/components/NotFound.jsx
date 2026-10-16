import { Link } from 'react-router-dom';

export default function NotFound() {
  return (
    <div className="min-h-screen flex items-center justify-center p-4 bg-background">
      <div className="max-w-md w-full text-center p-8 bg-white rounded-xl shadow-xl">
        <h1 className="text-6xl font-bold text-slate-900">404</h1>
        <p className="mt-4 text-slate-600">Page not found.</p>
        <Link to="/" className="mt-8 inline-block px-6 py-3 bg-brand-600 text-white rounded-md hover:bg-brand-700 transition-colors">
          Go Home
        </Link>
      </div>
    </div>
  );
}