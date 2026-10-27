import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Bell, HeartPulse, Hospital, Info, ShieldCheck } from 'lucide-react';
import { login as loginApi } from './auth.api';
import { apiClient, unwrapApiResponse } from '../api/client';
import { setAuthenticatedSession } from './session';
import { useToast } from '../shared/hooks/useToast';

const initialTenant = {
  loading: true,
  tenantHost: false,
  valid: true,
  slug: null,
  hospitalName: null,
};

export default function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [tenant, setTenant] = useState(initialTenant);
  const navigate = useNavigate();
  const { showToast } = useToast();
  useEffect(() => {
    let mounted = true;
    apiClient
      .get('/auth/tenant-context', { skipAuthorization: true, skipAuthRefresh: true })
      .then((response) => {
        if (mounted) setTenant({ loading: false, ...unwrapApiResponse(response) });
      })
      .catch(() => {
        if (mounted) setTenant({ ...initialTenant, loading: false });
      });
    return () => {
      mounted = false;
    };
  }, []);
  const submit = async (event) => {
    event.preventDefault();
    setLoading(true);
    setError('');
    try {
      const auth = await loginApi({ email, password, rememberMe });
      // Tenant context is resolved by the backend from the request host. The login DTO omits
      // the routing slug, so retain this verified host identity with the client session.
      const sessionAuth =
        tenant.tenantHost && tenant.valid && auth.organization
          ? { ...auth, organization: { ...auth.organization, slug: tenant.slug } }
          : auth;
      setAuthenticatedSession(sessionAuth);
      const roles = sessionAuth.roles || [];
      const permissions = sessionAuth.permissions || [];
      const landing =
        roles.includes('SUPER_ADMIN') || permissions.includes('SAAS_ADMIN')
          ? '/super-admin/overview'
          : roles.includes('HOSPITAL_OWNER')
            ? '/hospital-owner/dashboard'
            : roles.includes('HOSPITAL_ADMIN')
              ? '/hospital-admin/overview'
              : roles.includes('DOCTOR')
                ? '/doctor/dashboard'
                : roles.includes('RECEPTIONIST')
                  ? '/receptionist/dashboard'
                : roles.length > 0
                  ? '/staff/home'
                  : '/access-denied';
      navigate(landing, { replace: true });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to sign in.';
      setError(message);
      showToast({ title: 'Login failed', description: message, type: 'destructive' });
    } finally {
      setLoading(false);
    }
  };
  if (!tenant.loading && tenant.tenantHost && !tenant.valid)
    return (
      <div className="login-page">
        <div className="login-form-area">
          <section className="login-card">
            <div className="login-welcome">
              <span className="badge badge-red">HOSPITAL URL UNAVAILABLE</span>
              <h2>Hospital not found</h2>
              <p>
                The hospital slug in this local URL is not active. Check the URL or obtain the login
                link from a platform administrator.
              </p>
            </div>
            <a className="btn btn-outline" href="http://admin.lvh.me:5173/login">
              Go to platform login
            </a>
          </section>
        </div>
      </div>
    );
  const hospitalLogin = tenant.tenantHost && tenant.valid;
  return (
    <div className="login-page">
      <aside className="login-aside">
        <div className="login-brand">
          <span className="brand-symbol">
            <HeartPulse size={27} />
          </span>
          <div>
            <strong>HMS SaaS</strong>
            <small>Enterprise Health Platform</small>
          </div>
        </div>
        <div className="login-copy">
          <span className="login-kicker">
            {hospitalLogin ? 'HOSPITAL ACCESS' : 'PLATFORM ADMINISTRATION'}
          </span>
          <h1>
            {hospitalLogin ? (
              <>
                {tenant.hospitalName}
                <br />
                <em>Secure hospital access.</em>
              </>
            ) : (
              <>
                One command center.
                <br />
                <em>Complete control.</em>
              </>
            )}
          </h1>
          <p>
            {hospitalLogin
              ? 'Sign in to the hospital workspace assigned to this secure local URL.'
              : 'Manage hospitals, subscriptions, storage and platform operations from one powerful workspace.'}
          </p>
          <div className="login-highlights">
            <div>
              <Hospital size={20} />
              {hospitalLogin ? `Tenant: ${tenant.slug}` : 'Multi-hospital management'}
            </div>
            <div>
              <ShieldCheck size={20} />
              Role-aware workflows
            </div>
            <div>
              <Bell size={20} />
              Proactive operational alerts
            </div>
          </div>
        </div>
        <div className="login-aside-foot">
          HMS SaaS <span>·</span> Secure platform access
        </div>
      </aside>
      <div className="login-form-area">
        <form className="login-card" onSubmit={submit}>
          <div className="login-mobile-brand">
            <HeartPulse size={26} />
            HMS SaaS
          </div>
          <div className="login-welcome">
            <span className="badge badge-blue">
              {hospitalLogin ? 'HOSPITAL LOGIN' : 'SECURE ACCESS'}
            </span>
            <h2>{hospitalLogin ? tenant.hospitalName : 'Welcome back'}</h2>
            <p>
              {hospitalLogin
                ? `Sign in to ${tenant.hospitalName}`
                : 'Sign in to continue to your authorized workspace'}
            </p>
          </div>
          <label className="field">
            Email address
            <input
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
              autoComplete="username"
              placeholder="you@example.com"
            />
          </label>
          <label className="field">
            Password
            <input
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
              autoComplete="current-password"
              placeholder="Your password"
            />
          </label>
          <label className="remember-line">
            <input
              type="checkbox"
              checked={rememberMe}
              onChange={(event) => setRememberMe(event.target.checked)}
            />
            Remember me
          </label>
          {error && (
            <p className="login-error" role="alert">
              {error}
            </p>
          )}
          <div className="login-notice">
            <Info size={17} />
            Your permissions determine the dashboard and data you can access.
          </div>
          <button
            className="btn btn-primary login-submit"
            type="submit"
            disabled={loading || tenant.loading}
          >
            {loading ? 'Signing in…' : 'Sign in securely'}
            <ArrowRight size={17} />
          </button>
          <p className="login-domain">
            <a href="/forgot-password">Forgot password?</a>
          </p>
        </form>
      </div>
    </div>
  );
}
