import { useSearchParams } from 'react-router-dom';
import { useRef, useState, useEffect, useCallback, useLayoutEffect } from 'react';
import { X, Bell, Menu, Check, Activity, FileText, Settings2, ChevronDown, CalendarDays, ChevronRight, FlaskConical, ClipboardList, MoreHorizontal, LayoutDashboard } from 'lucide-react';

import { LabOverview } from './lab-overview';
import { initialTests } from '../services/testService';
import { TestMasterWorkflow } from './test-master-workflow';
import { patientRequests } from '../services/requestService';
import { ResultEntryWorkflow } from './result-entry-workflow';
import { PatientRequestsWorkflow } from './patient-requests-workflow';
import { SampleCollectionWorkflow } from './sample-collection-workflow';
import { ReportVerificationWorkflow } from './report-verification-workflow';
import { HospitalLogoutControl } from '../../../components/HospitalLogoutDialog';

const navigation = [{
  label: 'Dashboard',
  icon: LayoutDashboard
}, {
  label: 'Sample Collection',
  icon: FlaskConical
}, {
  label: 'Patient Requests',
  icon: ClipboardList
}, {
  label: 'Result Entry',
  icon: Activity
}, {
  label: 'Test Master',
  icon: Settings2
}, {
  label: 'Reports',
  icon: FileText
}];
export function LisDashboard() {
  const [searchParams, setSearchParams] = useSearchParams();
  const active = navigation.find(({ label }) =>
    label.toLowerCase().replaceAll(' ', '-') === searchParams.get('tab')
  )?.label || 'Dashboard';
  const setActive = useCallback((tab) => {
    setSearchParams(current => {
      const next = new URLSearchParams(current);
      next.set('tab', tab.toLowerCase().replaceAll(' ', '-'));
      return next;
    });
  }, [setSearchParams]);
  const [collapsed, setCollapsed] = useState(() => window.innerWidth <= 800);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const contentWrapRef = useRef(null);
  useEffect(() => {
    const closeOnEscape = event => {
      if (event.key === 'Escape') setMobileMenuOpen(false);
    };
    if (mobileMenuOpen) window.addEventListener('keydown', closeOnEscape);
    return () => window.removeEventListener('keydown', closeOnEscape);
  }, [mobileMenuOpen]);
  useLayoutEffect(() => {
    if (window.innerWidth > 800) contentWrapRef.current.scrollTop = 0;
  }, [active]);
  const [profileOpen, setProfileOpen] = useState(false);
  const [notice, setNotice] = useState('');
  const [rejectAccession, setRejectAccession] = useState(null);
  const [collectAccession, setCollectAccession] = useState(null);
  const [demoReports, setDemoReports] = useState([]);
  const [templateResultHandoff, setTemplateResultHandoff] = useState(null);
  const [collectedSamples, setCollectedSamples] = useState([]);
  const [pendingSamples, setPendingSamples] = useState([]);
  const [testDefinitions, setTestDefinitions] = useState(initialTests);
  const [requestAccessions, setRequestAccessions] = useState({});
  const [accessionRequest, setAccessionRequest] = useState(null);
  const handleRequestAccessioned = useCallback((request, accession) => {
    setRequestAccessions(current => ({
      ...current,
      [request.id]: accession
    }));
  }, []);
  const syncSamples = useCallback(samples => {
    setCollectedSamples(samples.filter(sample => sample.status === 'Collected'));
    setPendingSamples(samples.filter(sample => sample.status === 'Pending'));
  }, []);
  const saveDemoReport = report => setDemoReports(current => [report, ...current.filter(item => item.accession !== report.accession)]);
  const openTemplateResultEntry = handoff => {
    setTemplateResultHandoff(handoff);
    setActive('Result Entry');
  };
  const title = active === 'Dashboard' ? 'Good morning, Rachel' : active;
  const subtitle = active === 'Dashboard' ? 'Here&apos;s what&apos;s happening in your laboratory today.' : `Manage ${active.toLowerCase()} across your laboratory.`;
  return <div className="lis-shell">
    <aside
      id="laboratory-sidebar"
      aria-label="Laboratory workspace navigation"
      className={`sidebar ${collapsed ? 'collapsed' : ''} ${mobileMenuOpen ? 'mobile-open' : ''}`}
    >
      <div className="brand">
        <div className="brand-mark"><Activity size={20} strokeWidth={2.6} /></div>
        <span className="brand-name">clarity<span>lab</span></span>
        <button
          type="button"
          className="mobile-sidebar-close icon-button"
          aria-label="Close navigation"
          onClick={() => setMobileMenuOpen(false)}
        >
          <X size={18} />
        </button>
      </div>
      <div className="site-label">WORKSPACE</div>
      <nav className="side-nav" aria-label="Main navigation">
        {navigation.map(({ label, icon: Icon }) => (
          <button
            type="button"
            key={label}
            className={`nav-item ${active === label ? 'active' : ''}`}
            aria-label={label}
            onClick={() => {
              setActive(label);
              setMobileMenuOpen(false);
            }}
            title={collapsed ? label : undefined}
          >
            <Icon size={18} />
            <span>{label}</span>
            {label === 'Result Entry' && <span className="nav-count">8</span>}
          </button>
        ))}
      </nav>
      <div className="side-divider" /><button className="nav-item"><Settings2 size={18} /><span>Administration</span></button>
      <div className="sidebar-bottom"><div className="profile"><div className="avatar avatar-profile">RA</div><div className="profile-text"><strong>Rachel Adams</strong><span>Lab Administrator</span></div><MoreHorizontal size={19} /></div></div>
    </aside>
    {mobileMenuOpen && (
      <button
        type="button"
        className="sidebar-backdrop"
        aria-label="Dismiss navigation backdrop"
        onClick={() => setMobileMenuOpen(false)}
      />
    )}
    <main className="main-area">
      <header className="topbar">
        <button
          type="button"
          className="icon-button sidebar-toggle desktop-sidebar-toggle"
          aria-label={collapsed ? 'Expand navigation' : 'Collapse navigation'}
          aria-controls="laboratory-sidebar"
          aria-expanded={!collapsed}
          onClick={() => setCollapsed((current) => !current)}
        >
          <Menu size={18} />
        </button>
        <button
          type="button"
          className="icon-button sidebar-toggle mobile-sidebar-toggle"
          aria-label="Open navigation"
          aria-controls="laboratory-sidebar"
          aria-expanded={mobileMenuOpen}
          onClick={() => setMobileMenuOpen(true)}
        >
          <Menu size={18} />
        </button>
        <div className="mobile-brand"><div className="brand-mark"><Activity size={18} /></div><span className="brand-name">clarity<span>lab</span></span></div>
        <div className="top-actions">
          <button className="icon-button notification" aria-label="Notifications" onClick={() => setNotice('You’re all caught up on notifications.')}><Bell size={19} /><i /></button>
          <div className="top-separator" />
          <div className="user-menu-wrap">
            <button
              type="button"
              className="user-menu"
              aria-label="Profile menu"
              aria-haspopup="dialog"
              aria-expanded={profileOpen}
              aria-controls="laboratory-profile-menu"
              onClick={() => setProfileOpen((current) => !current)}
            >
              <div className="avatar avatar-small">RA</div>
              <span>Rachel Adams</span>
              <ChevronDown size={14} />
            </button>
            {profileOpen && (
              <div
                id="laboratory-profile-menu"
                className="user-menu-dropdown"
                role="region"
                aria-label="Profile details"
              >
                <strong>Rachel Adams</strong>
                <span>Lab Administrator</span>
                <HospitalLogoutControl role="LABORATORY" />
              </div>
            )}
          </div>
        </div>
      </header>
      <div className="content-wrap" ref={contentWrapRef}><div className="breadcrumbs"><span>Workspace</span><ChevronRight size={13} /><span>{active}</span></div><section className={`page-heading ${active === 'Dashboard' ? 'dashboard-parent-heading' : ''} ${active === 'Sample Collection' || active === 'Patient Requests' || active === 'Result Entry' || active === 'Test Master' || active === 'Reports' ? 'workflow-parent-heading' : ''}`}><div><div className="eyebrow">TUESDAY, OCTOBER 21, 2025 <span className="eyebrow-dot" /> CENTRAL LAB</div><h1>{title}</h1><p>{subtitle.replace('&apos;', "'").replace('&apos;', "'")}</p></div><div className="heading-actions"><button className="button button-primary" onClick={() => setActive('Sample Collection')}><FlaskConical size={16} />Sample Collection</button><button className="button button-secondary" onClick={() => setNotice('Report export is being prepared.')}><CalendarDays size={16} />Today <ChevronDown size={13} /></button></div></section>
      {notice && <div className="notice" role="status"><Check size={15} />{notice}<button aria-label="Dismiss notification" onClick={() => setNotice('')}><X size={15} /></button></div>}
      {active === 'Dashboard' ? <LabOverview onNavigate={setActive} onRejectSample={setRejectAccession} onCollectSample={setCollectAccession} onNotice={setNotice} pendingSamples={pendingSamples} /> : active === 'Patient Requests' ? <PatientRequestsWorkflow requests={patientRequests} accessions={requestAccessions} onCreateSample={setAccessionRequest} onNotice={setNotice} /> : active === 'Result Entry' ? <ResultEntryWorkflow templateHandoff={templateResultHandoff} onNotice={setNotice} onComplete={report => {
          saveDemoReport(report);
          setActive('Reports');
        }} collectedSamples={collectedSamples} /> : active === 'Test Master' ? <TestMasterWorkflow onNotice={setNotice} onOpenResultEntry={openTemplateResultEntry} /> : active === 'Reports' ? <ReportVerificationWorkflow onNotice={setNotice} demoReports={demoReports} /> : null}
      <SampleCollectionWorkflow onNotice={setNotice} showWorkflow={active === 'Sample Collection'} rejectAccession={rejectAccession} onRejectAccessionHandled={setRejectAccession} collectAccession={collectAccession} onCollectAccessionHandled={setCollectAccession} accessionRequest={accessionRequest} onAccessionRequestHandled={setAccessionRequest} onRequestAccessioned={handleRequestAccessioned} onSamplesChange={syncSamples} testConfiguration={testDefinitions} />
      </div>
    </main>
  </div>;
}