import { createPortal } from 'react-dom';
import { useSearchParams } from 'react-router-dom';
import { useRef, useState, useEffect, useCallback, useLayoutEffect } from 'react';
import {
  X,
  Plus,
  Siren,
  Users,
  Filter,
  Search,
  FileText,
  AlertCircle,
  ChevronLeft,
  ShieldCheck,
  ChevronRight,
} from 'lucide-react';

import { pad2 } from '../../lib/format';
import { PatientAvatar } from '../patient-bits';
import { PatientProfileDrawer } from './patient-profile-drawer';
import { isRecentlyCreatedPatient } from '../../../services/patientMappers';
import { toUiPatient, toPatientDirectoryCounts } from '../../lib/patients/mappers';
import {
  fetchGenderMasters,
  fetchPatientDirectory,
  fetchPatientRegistrationContext,
} from '../../lib/patients/service';

const PAGE_SIZE = 8;
function pageItems(current, total) {
  if (total <= 7) return Array.from({ length: total }, (_, index) => index);
  const items = [0];
  const start = Math.max(1, current - 1);
  const end = Math.min(total - 2, current + 1);
  if (start > 1) items.push('gap');
  for (let page = start; page <= end; page += 1) items.push(page);
  if (end < total - 2) items.push('gap');
  items.push(total - 1);
  return items;
}
export function RecordsWorkspace({
  initialProfilePatientId,
  onProfileOpened,
  onProfileClosed,
  onBookAppointment,
  onNewPatient,
  onEmergencyRegistration,
  refreshKey = 0,
  newlyCreatedIds = [],
}) {
  const [records, setRecords] = useState([]);
  const [totalRecords, setTotalRecords] = useState(0);
  const [filteredTotalRecords, setFilteredTotalRecords] = useState(0);
  const [registrationModeTotals, setRegistrationModeTotals] = useState({ total: 0, STANDARD: 0, EMERGENCY: 0 });
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [genderMasters, setGenderMasters] = useState([]);
  const [timeZone, setTimeZone] = useState(null);
  const [timeZoneError, setTimeZoneError] = useState('');
  const [genderMastersError, setGenderMastersError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [query, setQuery] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [searchParams, setSearchParams] = useSearchParams();
  const requestedRegistrationMode = searchParams.get('registrationMode') || '';
  const registrationMode = ['STANDARD', 'EMERGENCY'].includes(requestedRegistrationMode)
    ? requestedRegistrationMode
    : '';
  const [isFilterOpen, setIsFilterOpen] = useState(false);
  const [filterPosition, setFilterPosition] = useState(null);
  const [page, setPage] = useState(0);
  const [profileId, setProfileId] = useState(initialProfilePatientId || null);
  const searchRef = useRef(null);
  const toolbarControlsRef = useRef(null);
  const filterButtonRef = useRef(null);
  const filterPopoverRef = useRef(null);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    fetchGenderMasters({ signal: controller.signal })
      .then((masters) => {
        if (active) {
          setGenderMasters(masters);
          setGenderMastersError('');
        }
      })
      .catch((failure) => {
        if (active && failure?.name !== 'AbortError') {
          setGenderMastersError(failure?.message || 'Gender details could not be loaded.');
        }
      });
    fetchPatientRegistrationContext({ signal: controller.signal })
      .then((context) => {
        new Intl.DateTimeFormat('en', { timeZone: context.timezone });
        if (active) {
          setTimeZone(context.timezone);
          setTimeZoneError('');
        }
      })
      .catch((failure) => {
        if (active) {
          setTimeZone(null);
          setTimeZoneError(
            failure?.message || 'Hospital timezone is unavailable; patient ages are hidden.'
          );
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, []);
  useEffect(() => {
    const trimmed = query.trim();
    const timer = setTimeout(
      () => {
        setAppliedQuery(trimmed);
        setPage(0);
      },
      trimmed ? 300 : 0
    );
    return () => clearTimeout(timer);
  }, [query]);
  const updateRegistrationMode = useCallback((mode) => {
    const nextParams = new URLSearchParams(searchParams);
    if (mode) nextParams.set('registrationMode', mode);
    else nextParams.delete('registrationMode');
    setSearchParams(nextParams, { replace: true });
    setPage(0);
    setIsFilterOpen(false);
    filterButtonRef.current?.focus();
  }, [searchParams, setSearchParams]);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setLoading(true);
    setError('');
    fetchPatientDirectory({
      query: appliedQuery,
      registrationMode,
      page,
      size: PAGE_SIZE,
      sort: ['createdAt,desc', 'id,desc'],
      signal: controller.signal,
    })
      .then((result) => {
        if (!active) return;
        setRecords(result?.content ?? []);
        const counts = toPatientDirectoryCounts(result);
        setTotalRecords(counts.total);
        setFilteredTotalRecords(counts.filtered);
        setRegistrationModeTotals(counts);
        setTotalPages(Math.max(1, result?.totalPages ?? 1));
      })
      .catch((failure) => {
        if (!active || failure?.name === 'AbortError') return;
        setRecords([]);
        setTotalRecords(0);
        setFilteredTotalRecords(0);
        setRegistrationModeTotals({ total: 0, STANDARD: 0, EMERGENCY: 0 });
        setTotalPages(1);
        setError(failure?.message || 'The patient directory could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [appliedQuery, registrationMode, page, reloadKey, refreshKey]);
  useEffect(() => {
    setPage(0);
  }, [registrationMode]);
  useEffect(() => {
    const handleKey = (event) => {
      if (event.key !== '/' || event.metaKey || event.ctrlKey || event.altKey) return;
      const target = event.target;
      if (
        target instanceof HTMLElement &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable)
      ) {
        return;
      }
      event.preventDefault();
      searchRef.current?.focus();
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, []);
  useEffect(() => {
    if (!isFilterOpen) return undefined;
    const handlePointerDown = (event) => {
      if (
        filterButtonRef.current?.contains(event.target) ||
        filterPopoverRef.current?.contains(event.target)
      ) {
        return;
      }
      setIsFilterOpen(false);
    };
    const handleEscape = (event) => {
      if (event.key !== 'Escape') return;
      setIsFilterOpen(false);
      filterButtonRef.current?.focus();
    };
    document.addEventListener('pointerdown', handlePointerDown);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [isFilterOpen]);
  useLayoutEffect(() => {
    if (!isFilterOpen) return undefined;
    const updatePosition = () => {
      const bounds = toolbarControlsRef.current?.getBoundingClientRect();
      if (!bounds) return;
      const width = Math.min(280, window.innerWidth - 16);
      setFilterPosition({
        top: bounds.bottom + 8,
        left: Math.max(8, Math.min(bounds.right - width, window.innerWidth - width - 8)),
      });
    };
    updatePosition();
    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);
    return () => {
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
    };
  }, [isFilterOpen]);
  useEffect(() => {
    setProfileId(initialProfilePatientId || null);
  }, [initialProfilePatientId]);
  useEffect(() => {
    setPage(0);
  }, [refreshKey]);
  const openProfile = useCallback(
    (patientId) => {
      setProfileId(patientId);
      onProfileOpened?.(patientId);
    },
    [onProfileOpened]
  );
  const closeProfile = useCallback(() => {
    setProfileId(null);
    onProfileClosed?.();
  }, [onProfileClosed]);
  const from = filteredTotalRecords === 0 ? 0 : page * PAGE_SIZE + 1;
  const to = Math.min((page + 1) * PAGE_SIZE, filteredTotalRecords);
  const pageCount = Math.max(totalPages, 1);
  const pages = pageItems(page, pageCount);
  const patients = records.map((row) => ({
    ...toUiPatient(row, { genderMasters, timeZone }),
    isRecent: isRecentlyCreatedPatient(row, newlyCreatedIds),
  }));
  const hasPagination = !loading && !error && patients.length > 0;
  return (
    <div className="patient-registry">
      <main className="mx-auto">
        <div className="flex items-end justify-between gap-8">
          <div>
            <p className="eyebrow">Front desk · Patient records</p>
            <h1 className="mt-3 text-[38px] font-semibold leading-[1.05] tracking-[-0.035em] text-ink">
              Patient registry
            </h1>
            <p className="mt-3 max-w-[600px] text-[14.5px] leading-relaxed text-ink-soft">
              Find an existing patient, review their record, or start a new registration. Every view
              is logged against your staff account.
            </p>
            {timeZoneError && (
              <p role="status" className="mt-2 text-[12px] text-signal-strong">
                Patient ages are hidden: {timeZoneError}
              </p>
            )}
          </div>
          <div className="patient-record-actions flex shrink-0 items-center gap-3 pb-1.5">
            <button type="button" onClick={onEmergencyRegistration} className="btn btn-signal">
              <Siren size={15} aria-hidden="true" />
              Emergency registration
            </button>
            <button type="button" onClick={onNewPatient} className="btn btn-primary">
              <Plus size={16} aria-hidden="true" />
              New patient
            </button>
          </div>
        </div>

        <section
          aria-label="Record summary"
          className="panel mt-8 grid grid-cols-[1.05fr_0.9fr_1.35fr] overflow-hidden"
        >
          <div className="flex items-center gap-4 px-6 py-5">
            <span className="grid size-10 shrink-0 place-items-center rounded-[10px] bg-brand-tint text-brand">
              <Users size={18} aria-hidden="true" />
            </span>
            <div>
              <p className="eyebrow">Total records</p>
              <p className="mt-1.5 font-mono text-[26px] font-medium leading-none tracking-[-0.02em] text-ink">
                {pad2(totalRecords)}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-4 border-l border-line-soft px-6 py-5">
            <span className="grid size-10 shrink-0 place-items-center rounded-[10px] bg-mist text-ink-soft">
              <FileText size={18} aria-hidden="true" />
            </span>
            <div>
              <p className="eyebrow">On this page</p>
              <p className="mt-1.5 font-mono text-[26px] font-medium leading-none tracking-[-0.02em] text-ink">
                {pad2(patients.length)}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-4 border-l border-line-soft px-6 py-5">
            <span className="grid size-10 shrink-0 place-items-center rounded-[10px] bg-brand-tint text-brand">
              <ShieldCheck size={18} aria-hidden="true" />
            </span>
            <div>
              <p className="eyebrow">Privacy status</p>
              <p className="mt-1.5 flex items-baseline gap-2 text-[14px] font-semibold text-brand">
                Protected
                <span className="text-[12px] font-normal text-ink-soft">
                  · Confidential records, audited access
                </span>
              </p>
            </div>
          </div>
        </section>
        {genderMastersError && (
          <p
            role="alert"
            className="mt-4 rounded-lg border border-signal-line bg-signal-tint px-4 py-3 text-[13px] text-signal-strong"
          >
            {genderMastersError}
          </p>
        )}

        <section
          aria-label="Patient records"
          className="panel mt-6 min-w-0 max-w-full overflow-hidden"
        >
          <div className="flex flex-wrap items-center justify-between gap-4 px-6 py-4">
            <div>
              <div className="flex items-center gap-2.5">
                <h2 className="text-[16px] font-semibold tracking-[-0.01em] text-ink">
                  Patient records
                </h2>
                <span className="rounded-full border border-line bg-mist px-2.5 py-0.5 font-mono text-[11px] text-ink-soft">
                  {filteredTotalRecords} {filteredTotalRecords === 1 ? 'record' : 'records'}
                </span>
              </div>
              <p className="mt-1 text-[12.5px] text-ink-soft">
                Search by name, UHID or mobile number.
              </p>
            </div>
            <div className="patient-record-filters">
              <div ref={toolbarControlsRef} className="records-toolbar-controls">
                <div className="patient-search" role="search">
                  <Search
                    size={15}
                    aria-hidden="true"
                    className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-faint"
                  />
                  <input
                    ref={searchRef}
                    type="text"
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === 'Escape' && !isFilterOpen) setQuery('');
                    }}
                    aria-label="Search patient records"
                    placeholder="Search by name, UHID or mobile number"
                    className="input patient-search-input"
                  />
                  {query && (
                    <button
                      type="button"
                      aria-label="Clear search"
                      onClick={() => {
                        setQuery('');
                        setPage(0);
                        searchRef.current?.focus();
                      }}
                      className="absolute right-1.5 top-1/2 grid size-7 -translate-y-1/2 cursor-pointer place-items-center rounded-md text-ink-faint transition-colors hover:bg-mist-strong hover:text-ink"
                    >
                      <X size={15} aria-hidden="true" />
                    </button>
                  )}
                </div>
                <button
                  ref={filterButtonRef}
                  type="button"
                  aria-label="Filter patients"
                  aria-expanded={isFilterOpen}
                  aria-haspopup="dialog"
                  onClick={() => setIsFilterOpen((open) => !open)}
                  className="records-filter-btn"
                >
                  <Filter size={16} aria-hidden="true" />
                  {registrationMode && (
                    <span className="patient-filter-active-indicator" aria-hidden="true" />
                  )}
                </button>
              </div>
            </div>
          </div>

          <div className="patient-records-table-scroll border-t border-line-soft">
            <table className="ledger-table patient-records-table">
              <thead>
                <tr>
                  <th scope="col">Patient</th>
                  <th scope="col">Patient ID</th>
                  <th scope="col">Mobile</th>
                  <th scope="col">Age / Gender</th>
                  <th scope="col">Registration</th>
                  <th scope="col">Last visit</th>
                  <th scope="col">
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {loading &&
                  Array.from({ length: 6 }, (_, index) => (
                    <tr key={`skeleton-${index}`} aria-hidden="true">
                      <td colSpan={7}>
                        <div className="flex animate-pulse items-center gap-4">
                          <span className="skeleton size-9 rounded-full" />
                          <span className="skeleton h-4 w-40" />
                          <span className="skeleton ml-auto h-4 w-28" />
                          <span className="skeleton h-4 w-28" />
                          <span className="skeleton h-4 w-10" />
                          <span className="skeleton h-6 w-16 rounded-full" />
                          <span className="skeleton h-8 w-20 rounded-lg" />
                        </div>
                      </td>
                    </tr>
                  ))}

                {!loading &&
                  patients.map((patient) => (
                    <tr key={patient.backendId} className={patient.isRecent ? 'patient-row--recent' : undefined}>
                      <td>
                        <div className="flex items-center gap-3">
                          <PatientAvatar initials={patient.initials} />
                          <p className="max-w-[220px] truncate text-[14px] font-semibold tracking-[-0.005em] text-ink">
                            {patient.name}
                          </p>
                          {patient.isRecent && (
                            <span className="patient-recent-pill">New</span>
                          )}
                        </div>
                      </td>
                      <td>
                        <span className="font-mono text-[12px] tracking-[0.01em] text-ink-soft">
                          {patient.id}
                        </span>
                      </td>
                      <td>
                        <span className="font-mono text-[12.5px] text-ink-soft">
                          {patient.mobile}
                        </span>
                      </td>
                      <td className="text-ink-soft">{patient.age} · {patient.gender}</td>
                      <td>
                        <span
                          className={`patient-mode-pill ${patient.registrationMode === 'EMERGENCY' ? 'is-emergency' : 'is-standard'}`}
                        >
                          {patient.registrationMode === 'EMERGENCY' ? 'Emergency' : 'Standard'}
                          <span
                            className={`patient-status-dot ${patient.status === 'Active' ? 'is-active' : 'is-inactive'}`}
                            role="img"
                            aria-label={`${patient.status} status`}
                          />
                        </span>
                      </td>
                      <td className="patient-last-visit text-ink-soft" title={patient.lastVisitTitle}>
                        {patient.lastVisit}
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          onClick={() => openProfile(patient.backendId)}
                          aria-label={`View record for ${patient.name}`}
                        >
                          <FileText size={14} aria-hidden="true" />
                          View
                        </button>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>

            {!loading && error && (
              <div className="flex flex-col items-center gap-2 px-6 py-14 text-center">
                <span className="grid size-11 place-items-center rounded-full bg-signal-tint text-signal-strong">
                  <AlertCircle size={20} aria-hidden="true" />
                </span>
                <p className="mt-1 text-[14px] font-semibold text-ink">
                  Patient records could not be loaded
                </p>
                <p className="max-w-[440px] text-[13px] leading-relaxed text-ink-soft">{error}</p>
                <button
                  type="button"
                  className="btn btn-outline btn-sm mt-2"
                  onClick={() => setReloadKey((key) => key + 1)}
                >
                  Try again
                </button>
              </div>
            )}

            {!loading && !error && patients.length === 0 && (
              <div className="flex flex-col items-center gap-2 px-6 py-14 text-center">
                <span className="grid size-11 place-items-center rounded-full bg-mist text-ink-soft">
                  <Search size={19} aria-hidden="true" />
                </span>
                <p className="mt-1 text-[14px] font-semibold text-ink">
                  {appliedQuery ? 'No matching patients found' : 'No patient records yet'}
                </p>
                <p className="max-w-[460px] text-[13px] leading-relaxed text-ink-soft">
                  {appliedQuery
                    ? `Nothing matched \u201C${appliedQuery}\u201D. Try another name, UHID or mobile number.`
                    : 'Register the first patient to start building the registry.'}
                </p>
                {appliedQuery ? (
                  <button
                    type="button"
                    className="btn btn-outline btn-sm mt-2"
                    onClick={() => setQuery('')}
                  >
                    Clear search
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={onNewPatient}
                    className="btn btn-primary btn-sm mt-2"
                  >
                    <Plus size={14} aria-hidden="true" />
                    New patient
                  </button>
                )}
              </div>
            )}
          </div>

          {hasPagination && (
            <div className="patient-records-pagination flex items-center justify-between gap-4 border-t border-line-soft px-6 py-3.5">
              <p className="text-[12.5px] text-ink-soft">
                Showing{' '}
                <span className="font-mono text-ink">
                  {from}–{to}
                </span>{' '}
                of <span className="font-mono text-ink">{filteredTotalRecords}</span> records
              </p>
              <nav
                aria-label="Patient records pagination"
                className="patient-records-pagination-controls flex items-center gap-1.5"
              >
                <button
                  type="button"
                  className="page-btn"
                  disabled={page === 0}
                  onClick={() => setPage((current) => Math.max(current - 1, 0))}
                >
                  <ChevronLeft size={15} aria-hidden="true" />
                  Prev
                </button>
                {pages.map((item, index) =>
                  item === 'gap' ? (
                    <span key={`gap-${index}`} className="px-1 text-[12px] text-ink-faint">
                      …
                    </span>
                  ) : (
                    <button
                      key={item}
                      type="button"
                      className="page-btn"
                      aria-label={`Page ${item + 1}`}
                      aria-current={page === item ? 'page' : void 0}
                      onClick={() => setPage(item)}
                    >
                      {item + 1}
                    </button>
                  )
                )}
                <button
                  type="button"
                  className="page-btn"
                  disabled={page + 1 >= pageCount}
                  onClick={() => setPage((current) => Math.min(current + 1, pageCount - 1))}
                >
                  Next
                  <ChevronRight size={15} aria-hidden="true" />
                </button>
              </nav>
            </div>
          )}

          <div className="flex items-center gap-2 border-t border-line-soft bg-mist px-6 py-3 text-[12px] text-ink-soft">
            <ShieldCheck size={14} className="shrink-0 text-brand" aria-hidden="true" />
            Patient information is confidential. Access to records and documents is restricted and
            audited.
          </div>
        </section>
      </main>

      <PatientProfileDrawer
        patientId={profileId}
        onClose={closeProfile}
        onBookAppointment={onBookAppointment}
        onUpdated={() => {
          setPage(0);
          setReloadKey((key) => key + 1);
        }}
        timeZone={timeZone}
      />
      {isFilterOpen && filterPosition && createPortal(
        <div
          ref={filterPopoverRef}
          className="patient-registry patient-filter-popover"
          role="dialog"
          aria-label="Patient filters"
          style={{ top: filterPosition.top, left: filterPosition.left }}
        >
          <fieldset className="patient-filter-group">
            <legend className="flex items-center justify-between gap-3">
              Registration mode
              <span className="rounded-full border border-line bg-mist px-2 py-0.5 font-mono tabular-nums text-[11px] text-ink-soft">
                {pad2(registrationModeTotals[registrationMode || 'total'])} records
              </span>
            </legend>
            {[
              ['', 'All'],
              ['STANDARD', 'Standard'],
              ['EMERGENCY', 'Emergency'],
            ].map(([value, label]) => (
              <label className="patient-filter-option" key={value || 'all'}>
                <input
                  type="radio"
                  name="patient-registration-mode"
                  value={value}
                  checked={registrationMode === value}
                  onChange={() => updateRegistrationMode(value)}
                />
                  <span>{label}</span>
                  <span className="ml-auto font-mono tabular-nums text-[11px] text-ink-soft">
                    {pad2(registrationModeTotals[value || 'total'])}
                  </span>
              </label>
            ))}
          </fieldset>
          <button
            type="button"
            className="patient-filter-reset"
            disabled={!registrationMode}
            onClick={() => updateRegistrationMode('')}
          >
            Clear filters
          </button>
        </div>,
        document.body
      )}
    </div>
  );
}
