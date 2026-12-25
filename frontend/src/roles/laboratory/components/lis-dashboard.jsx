import Tooltip from '@mui/material/Tooltip';
import { useState, useCallback } from 'react';
import {
  X,
  Bell,
  Menu,
  Check,
  Search,
  Activity,
  FileText,
  Settings2,
  ChevronDown,
  ChevronLeft,
  CalendarDays,
  ChevronRight,
  FlaskConical,
  ClipboardList,
  MoreHorizontal,
  LayoutDashboard,
} from 'lucide-react';

import { LabOverview } from './lab-overview';
import { initialTests } from '../services/testService';
import { TestMasterWorkflow } from './test-master-workflow';
import { patientRequests } from '../services/requestService';
import { ResultEntryWorkflow } from './result-entry-workflow';
import { PatientRequestsWorkflow } from './patient-requests-workflow';
import { SampleCollectionWorkflow } from './sample-collection-workflow';
import { ReportVerificationWorkflow } from './report-verification-workflow';

const navigation = [
  {
    label: 'Dashboard',
    icon: LayoutDashboard,
  },
  {
    label: 'Sample Collection',
    icon: FlaskConical,
  },
  {
    label: 'Patient Requests',
    icon: ClipboardList,
  },
  {
    label: 'Result Entry',
    icon: Activity,
    count: '8',
  },
  {
    label: 'Test Master',
    icon: Settings2,
  },
  {
    label: 'Reports',
    icon: FileText,
  },
];
export function LisDashboard() {
  const [active, setActive] = useState('Dashboard');
  const [collapsed, setCollapsed] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [navigationSearch, setNavigationSearch] = useState('');
  const [notice, setNotice] = useState('');
  const [rejectAccession, setRejectAccession] = useState(null);
  const [collectAccession, setCollectAccession] = useState(null);
  const [demoReports, setDemoReports] = useState([]);
  const [collectedSamples, setCollectedSamples] = useState([]);
  const [pendingSamples, setPendingSamples] = useState([]);
  const [testDefinitions, setTestDefinitions] = useState(initialTests);
  const [requestAccessions, setRequestAccessions] = useState({});
  const [accessionRequest, setAccessionRequest] = useState(null);
  const handleRequestAccessioned = useCallback((request, accession) => {
    setRequestAccessions((current) => ({
      ...current,
      [request.id]: accession,
    }));
  }, []);
  const syncSamples = useCallback((samples) => {
    setCollectedSamples(samples.filter((sample) => sample.status === 'Collected'));
    setPendingSamples(samples.filter((sample) => sample.status === 'Pending'));
  }, []);
  const syncTestDefinitions = useCallback((tests) => setTestDefinitions(tests), []);
  const saveDemoReport = (report) =>
    setDemoReports((current) => [
      report,
      ...current.filter((item) => item.accession !== report.accession),
    ]);
  const title = active === 'Dashboard' ? 'Good morning, Rachel' : active;
  const subtitle =
    active === 'Dashboard'
      ? 'Here&apos;s what&apos;s happening in your laboratory today.'
      : `Manage ${active.toLowerCase()} across your laboratory.`;
  const searchTerm = navigationSearch.trim().toLowerCase();
  const visibleNavigation = navigation.filter(
    (item) => !searchTerm || item.label.toLowerCase().includes(searchTerm)
  );
  const showAdministration = !searchTerm || 'administration'.includes(searchTerm);
  return (
    <div className={`lis-shell ${collapsed ? 'sidebar-collapsed' : ''}`}>
      <aside
        className={`sidebar ${collapsed ? 'collapsed' : ''} ${mobileNavOpen ? 'mobile-open' : ''}`}
      >
        <Tooltip
          title={collapsed ? 'Open sidebar' : 'Collapse sidebar'}
          placement="right"
          enterDelay={150}
          arrow
        >
          <button
            type="button"
            className="sidebar-edge-toggle"
            aria-label={collapsed ? 'Open sidebar' : 'Collapse sidebar'}
            aria-expanded={!collapsed}
            aria-controls="main-navigation"
            onClick={() => setCollapsed(!collapsed)}
          >
            {collapsed ? <ChevronRight size={16} /> : <ChevronLeft size={16} />}
          </button>
        </Tooltip>
        <div className="brand">
          <div className="brand-mark">
            <Activity size={20} strokeWidth={2.6} />
          </div>
          {!collapsed && (
            <span className="brand-name">
              clarity<span>lab</span>
            </span>
          )}
        </div>
        <div className="sidebar-search-wrap">
          <label className="sidebar-search">
            <Search size={16} />
            <input
              type="search"
              aria-label="Search navigation"
              placeholder="Search"
              value={navigationSearch}
              onChange={(event) => setNavigationSearch(event.target.value)}
            />
          </label>
          <Tooltip title="Search navigation" placement="right" enterDelay={150} arrow>
            <button
              type="button"
              className="sidebar-search-collapsed"
              aria-label="Search navigation"
              onClick={() => setCollapsed(false)}
            >
              <Search size={16} />
            </button>
          </Tooltip>
        </div>
        <div className="site-label">MAIN</div>
        <nav className="side-nav" id="main-navigation" aria-label="Main navigation">
          {visibleNavigation.length === 0 && !showAdministration && (
            <span className="nav-empty">No matching pages</span>
          )}
          {visibleNavigation.map(({ label, icon: Icon, count }) => (
            <Tooltip
              key={label}
              title={label}
              placement="right"
              enterDelay={150}
              arrow
              disableHoverListener={!collapsed}
              disableFocusListener={!collapsed}
              disableTouchListener={!collapsed}
            >
              <button
                type="button"
                className={`nav-item ${active === label ? 'active' : ''}`}
                onClick={() => {
                  setActive(label);
                  setMobileNavOpen(false);
                }}
              >
                <Icon size={18} />
                <span>{label}</span>
                {count && <span className="nav-count">{count}</span>}
              </button>
            </Tooltip>
          ))}
        </nav>
        <div className="sidebar-bottom">
          {showAdministration && (
            <>
              <Tooltip
                title="Administration"
                placement="right"
                enterDelay={150}
                arrow
                disableHoverListener={!collapsed}
                disableFocusListener={!collapsed}
                disableTouchListener={!collapsed}
              >
                <button type="button" className="nav-item">
                  <Settings2 size={18} />
                  <span>Administration</span>
                </button>
              </Tooltip>
              <div className="side-divider" />
            </>
          )}
          <div className="profile">
            <div className="avatar avatar-profile">RA</div>
            <div className="profile-text">
              <strong>Rachel Adams</strong>
              <span>Lab Administrator</span>
            </div>
            <MoreHorizontal size={19} />
          </div>
        </div>
      </aside>
      {mobileNavOpen && (
        <button
          className="mobile-nav-backdrop"
          aria-label="Close navigation"
          onClick={() => setMobileNavOpen(false)}
        />
      )}
      <main className="main-area">
        <header className="topbar">
          <button
            className="mobile-nav-toggle"
            aria-label={mobileNavOpen ? 'Close navigation' : 'Open navigation'}
            aria-expanded={mobileNavOpen}
            aria-controls="main-navigation"
            onClick={() => setMobileNavOpen(!mobileNavOpen)}
          >
            <Menu size={19} />
          </button>
          <div className="mobile-brand">
            <div className="brand-mark">
              <Activity size={18} />
            </div>
            <span className="brand-name">
              clarity<span>lab</span>
            </span>
          </div>
          <div className="top-actions">
            <button
              className="icon-button notification"
              aria-label="Notifications"
              onClick={() => setNotice('You’re all caught up on notifications.')}
            >
              <Bell size={19} />
              <i />
            </button>
            <div className="top-separator" />
            <button className="user-menu">
              <div className="avatar avatar-small">RA</div>
              <span>Rachel Adams</span>
              <ChevronDown size={14} />
            </button>
          </div>
        </header>
        <div className="content-wrap">
          <div className="breadcrumbs">
            <span>Workspace</span>
            <ChevronRight size={13} />
            <span>{active}</span>
          </div>
          <section
            className={`page-heading ${active === 'Dashboard' ? 'dashboard-parent-heading' : ''} ${active === 'Sample Collection' || active === 'Patient Requests' || active === 'Result Entry' || active === 'Test Master' || active === 'Reports' ? 'workflow-parent-heading' : ''}`}
          >
            <div>
              <div className="eyebrow">
                TUESDAY, OCTOBER 21, 2025 <span className="eyebrow-dot" /> CENTRAL LAB
              </div>
              <h1>{title}</h1>
              <p>{subtitle.replace('&apos;', "'").replace('&apos;', "'")}</p>
            </div>
            <div className="heading-actions">
              <button
                className="button button-primary"
                onClick={() => setActive('Sample Collection')}
              >
                <FlaskConical size={16} />
                Sample Collection
              </button>
              <button
                className="button button-secondary"
                onClick={() => setNotice('Report export is being prepared.')}
              >
                <CalendarDays size={16} />
                Today <ChevronDown size={13} />
              </button>
            </div>
          </section>
          {notice && (
            <div className="notice" role="status">
              <Check size={15} />
              {notice}
              <button aria-label="Dismiss notification" onClick={() => setNotice('')}>
                <X size={15} />
              </button>
            </div>
          )}
          {active === 'Dashboard' ? (
            <LabOverview
              onNavigate={setActive}
              onRejectSample={setRejectAccession}
              onCollectSample={setCollectAccession}
              onNotice={setNotice}
              pendingSamples={pendingSamples}
            />
          ) : active === 'Patient Requests' ? (
            <PatientRequestsWorkflow
              requests={patientRequests}
              accessions={requestAccessions}
              onCreateSample={setAccessionRequest}
              onNotice={setNotice}
            />
          ) : active === 'Result Entry' ? (
            <ResultEntryWorkflow
              onNotice={setNotice}
              onComplete={(report) => {
                saveDemoReport(report);
                setActive('Reports');
              }}
              collectedSamples={collectedSamples}
            />
          ) : active === 'Test Master' ? (
            <TestMasterWorkflow
              onNotice={setNotice}
              onSaveResult={saveDemoReport}
              onTestsChange={syncTestDefinitions}
            />
          ) : active === 'Reports' ? (
            <ReportVerificationWorkflow onNotice={setNotice} demoReports={demoReports} />
          ) : null}
          <SampleCollectionWorkflow
            onNotice={setNotice}
            showWorkflow={active === 'Sample Collection'}
            rejectAccession={rejectAccession}
            onRejectAccessionHandled={setRejectAccession}
            collectAccession={collectAccession}
            onCollectAccessionHandled={setCollectAccession}
            accessionRequest={accessionRequest}
            onAccessionRequestHandled={setAccessionRequest}
            onRequestAccessioned={handleRequestAccessioned}
            onSamplesChange={syncSamples}
            testConfiguration={testDefinitions}
          />
        </div>
      </main>
    </div>
  );
}
