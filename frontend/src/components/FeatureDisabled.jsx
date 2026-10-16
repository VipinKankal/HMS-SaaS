import { Link } from 'react-router-dom';

export default function FeatureDisabled() {
  return (
    <div className="min-h-screen flex items-center justify-center p-4 bg-background">
      <div className="max-w-md w-full text-center p-8 bg-white rounded-xl shadow-xl">
        <div className="w-12 h-12 bg-amber-100 rounded-full flex items-center justify-center mx-auto mb-4">
          <svg className="w-6 h-6 text-amber-600" fill="currentColor" viewBox="0 0 24 24">
            <path d="M13 16h-1v-4h-1v1H5v-2h2V6h2v6h1v4h1v-4h2zM13 8V6h-2V8h-2v2h2v4h2V8z" />
          </svg>
        </div>
        <h1 className="text-2xl font-bold text-slate-900 mb-2">Feature Not Available</h1>
        <p className="text-slate-600 mb-6">
          This feature is not enabled for your current subscription or branch.
        </p>
        <Link to="/" className="px-6 py-3 bg-brand-600 text-white rounded-md hover:bg-brand-700 transition-colors">
          Return Home
        </Link>
      </div>
    </div>
  );
}