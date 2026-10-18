import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Bell, HeartPulse, Hospital, Info, ShieldCheck } from 'lucide-react';
import { login as loginApi } from '../../services/auth';
import { setAuthenticatedSession } from '../../lib/session';
import { useToast } from '../../hooks/useToast';

export default function Login() {
  const [email, setEmail] = useState(''); const [password, setPassword] = useState(''); const [rememberMe, setRememberMe] = useState(false); const [loading, setLoading] = useState(false); const [error, setError] = useState('');
  const navigate = useNavigate(); const { showToast } = useToast();
  const submit = async (event) => { event.preventDefault(); setLoading(true); setError(''); try { const auth = await loginApi({ email, password, rememberMe }); setAuthenticatedSession(auth); const roles = auth.roles || []; const permissions = auth.permissions || []; const landing = roles.includes('SUPER_ADMIN') || permissions.includes('SAAS_ADMIN') ? '/super-admin/overview'
    : roles.includes('HOSPITAL_OWNER') ? '/internal/owner/dashboard'
    : roles.includes('HOSPITAL_ADMIN') || permissions.includes('HOSPITAL_ADMIN_DASHBOARD') ? '/workspace/admin'
    : roles.includes('RECEPTIONIST') ? '/workspace/receptionist'
    : roles.includes('DOCTOR') ? '/workspace/doctor'
    : roles.includes('LAB_TECHNICIAN') ? '/workspace/laboratory'
    : roles.includes('RADIOLOGIST') ? '/workspace/radiology'
    : roles.includes('ACCOUNTANT') ? '/workspace/accountant'
    : '/internal/dashboard'; navigate(landing, { replace: true }); } catch (err) { const message = err instanceof Error ? err.message : 'Unable to sign in.'; setError(message); showToast({ title: 'Login failed', description: message, type: 'destructive' }); } finally { setLoading(false); } };
  return <div className="login-page"><aside className="login-aside"><div className="login-brand"><span className="brand-symbol"><HeartPulse size={27}/></span><div><strong>HMS SaaS</strong><small>Enterprise Health Platform</small></div></div><div className="login-copy"><span className="login-kicker">PLATFORM ADMINISTRATION</span><h1>One command center.<br/><em>Complete control.</em></h1><p>Manage hospitals, subscriptions, storage and platform operations from one powerful workspace.</p><div className="login-highlights"><div><Hospital size={20}/>Multi-hospital management</div><div><ShieldCheck size={20}/>Role-aware workflows</div><div><Bell size={20}/>Proactive operational alerts</div></div></div><div className="login-aside-foot">HMS SaaS <span>·</span> Secure platform access</div></aside><div className="login-form-area"><form className="login-card" onSubmit={submit}><div className="login-mobile-brand"><HeartPulse size={26}/>HMS SaaS</div><div className="login-welcome"><span className="badge badge-blue">SECURE ACCESS</span><h2>Welcome back</h2><p>Sign in to continue to your authorized workspace</p></div><label className="field">Email address<input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="username" placeholder="you@example.com"/></label><label className="field">Password<input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required autoComplete="current-password" placeholder="Your password"/></label><label className="remember-line"><input type="checkbox" checked={rememberMe} onChange={(e) => setRememberMe(e.target.checked)}/>Remember me</label>{error && <p className="login-error" role="alert">{error}</p>}<div className="login-notice"><Info size={17}/>Your permissions determine the dashboard and data you can access.</div><button className="btn btn-primary login-submit" type="submit" disabled={loading}>{loading ? 'Signing in…' : 'Sign in securely'}<ArrowRight size={17}/></button><p className="login-domain"><a href="/forgot-password">Forgot password?</a></p></form></div></div>;
}
