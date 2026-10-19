import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { ArrowRight, Bell, HeartPulse, Hospital, Info, ShieldCheck } from 'lucide-react';
import { Badge, Field } from '../../components/ui';
import { useStore } from '../../context/DemoStore';

export default function Login() {
  const { signedIn, login } = useStore();
  const navigate = useNavigate();
  const [email, setEmail] = useState('admin@vishukankal.com');
  const [password, setPassword] = useState('demo-password');
  if (signedIn) return <Navigate to="/admin/overview" replace />;
  const submit = (e) => {
    e.preventDefault();
    if (!email.trim() || !password) return;
    login();
    navigate('/admin/overview', { replace: true });
  };
  return (
    <div className="login-page">
      <div className="login-aside">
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
          <span className="login-kicker">PLATFORM ADMINISTRATION</span>
          <h1>
            One command center.
            <br />
            <em>Complete control.</em>
          </h1>
          <p>
            Manage hospitals, subscriptions, storage and platform operations from one powerful
            workspace.
          </p>
          <div className="login-highlights">
            <div>
              <Hospital size={20} /> Multi-hospital management
            </div>
            <div>
              <ShieldCheck size={20} /> Role-aware workflows
            </div>
            <div>
              <Bell size={20} /> Proactive operational alerts
            </div>
          </div>
        </div>
        <div className="login-aside-foot">
          vishukankal.com <span>·</span> Static UI Preview
        </div>
      </div>
      <div className="login-form-area">
        <form className="login-card" onSubmit={submit}>
          <div className="login-mobile-brand">
            <HeartPulse size={26} /> HMS SaaS
          </div>
          <div className="login-welcome">
            <Badge tone="blue">DEMO ENVIRONMENT</Badge>
            <h2>Welcome back</h2>
            <p>Sign in to the SUPER_ADMIN Command Center</p>
          </div>
          <Field label="Email address">
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              autoComplete="username"
            />
          </Field>
          <Field label="Password">
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              autoComplete="current-password"
            />
          </Field>
          <div className="login-notice">
            <Info size={17} /> This is a local demo login. No backend authentication or real account
            access.
          </div>
          <button className="btn btn-primary login-submit" type="submit">
            Enter Command Center <ArrowRight size={17} />
          </button>
          <p className="login-domain">admin.vishukankal.com/login</p>
        </form>
      </div>
    </div>
  );
}
