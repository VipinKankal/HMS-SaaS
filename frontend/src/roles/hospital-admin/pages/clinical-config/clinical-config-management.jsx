'use client';

import { useMemo, useState } from 'react';
import {
  Beaker,
  Check,
  ChevronRight,
  FilePlus2,
  Filter,
  FlaskConical,
  Layers3,
  Microscope,
  Package,
  ScanLine,
  Search,
  ShieldCheck,
  Tags,
  X,
} from 'lucide-react';
import {
  initialClinicalRecords,
  initialTabs,
  moduleDefinitions,
  recordPrefixes,
} from '../../services/clinical-config-data';
import { ClinicalManagementForm } from './clinical-management-form';
import { ClinicalManagementDetails } from './clinical-management-details';
import { ClinicalWorkflowDialog } from './clinical-workflow-dialog';
const moduleIcon = {
  laboratory: FlaskConical,
  radiology: ScanLine,
  'ipd-packages': Package,
};
const typeIcon = {
  'lab-tests': Beaker,
  'lab-categories': Tags,
  'lab-samples': FlaskConical,
  'lab-equipment': Microscope,
  'radiology-services': ScanLine,
  'radiology-categories': Tags,
  'radiology-modalities': Layers3,
  'radiology-equipment': Microscope,
  'ipd-packages': Package,
  'ipd-categories': Tags,
};
export function ClinicalConfigManagement({ module }) {
  const definition = moduleDefinitions[module];
  const [records, setRecords] = useState(initialClinicalRecords);
  const [activeTabs, setActiveTabs] = useState(initialTabs);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [selected, setSelected] = useState(null);
  const [formState, setFormState] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const activeType = activeTabs[module];
  const currentRows = records[activeType];
  const currentTab = definition.tabs.find((tab) => tab.id === activeType) ?? definition.tabs[0];
  const filteredRows = useMemo(
    () =>
      currentRows.filter((record) => {
        const matchesStatus = statusFilter === 'All statuses' || record.status === statusFilter;
        const matchesQuery =
          !search.trim() ||
          Object.entries(record)
            .filter(([key]) => key !== 'id')
            .map(([, value]) => (Array.isArray(value) ? value.join(' ') : String(value ?? '')))
            .join(' ')
            .toLowerCase()
            .includes(search.trim().toLowerCase());
        return matchesStatus && matchesQuery;
      }),
    [currentRows, search, statusFilter]
  );
  const primaryRows = records[definition.primaryType];
  const activeCount = primaryRows.filter((record) => record.status === 'Active').length;
  const inactiveCount = primaryRows.length - activeCount;
  const categoryType = definition.tabs.find((tab) => tab.id.includes('categories'))?.id;
  const totalCategories = categoryType ? records[categoryType].length : 0;
  const selectedRecord =
    selected && definition.tabs.some((tab) => tab.id === selected.type)
      ? (records[selected.type].find((record) => record.id === selected.id) ?? null)
      : null;
  const Icon = moduleIcon[module];
  const showNotice = (message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 3200);
  };
  const setTab = (type) => {
    setActiveTabs((current) => ({
      ...current,
      [module]: type,
    }));
    setSearch('');
    setStatusFilter('All statuses');
    setSelected(null);
  };
  const getDependencyMessage = (type, record, action) => {
    const dependencyMap = {
      'lab-categories': {
        type: 'lab-tests',
        key: 'category',
        label: 'laboratory test',
      },
      'lab-samples': {
        type: 'lab-tests',
        key: 'sampleType',
        label: 'laboratory test',
      },
      'radiology-categories': {
        type: 'radiology-services',
        key: 'category',
        label: 'radiology service',
      },
      'radiology-modalities': {
        type: 'radiology-services',
        key: 'modality',
        label: 'radiology service',
      },
      'ipd-categories': {
        type: 'ipd-packages',
        key: 'category',
        label: 'IPD package',
      },
    };
    const dependency = dependencyMap[type];
    if (!dependency || (action === 'status' && record.status === 'Inactive')) return '';
    const references = records[dependency.type].filter(
      (item) =>
        item[dependency.key] === record.name && (action === 'remove' || item.status === 'Active')
    );
    if (!references.length) return '';
    return action === 'remove'
      ? `${references.length} ${dependency.label}${references.length === 1 ? '' : 's'} reference this configuration. Reassign those references before removing it.`
      : `This configuration is used by ${references.length} active ${dependency.label}${references.length === 1 ? '' : 's'}. Deactivate or reassign them first.`;
  };
  const saveRecord = (record, isEdit) => {
    const type = formState.type;
    const prefix = recordPrefixes[type];
    const maxNumber = Math.max(
      0,
      ...records[type].map((item) => Number(item.code.split('-').at(-1)) || 0)
    );
    const saved = {
      ...record,
      id: isEdit ? record.id : crypto.randomUUID(),
      code: isEdit ? record.code : `${prefix}-${String(maxNumber + 1).padStart(3, '0')}`,
    };
    setRecords((current) => ({
      ...current,
      [type]: isEdit
        ? current[type].map((item) => (item.id === saved.id ? saved : item))
        : [...current[type], saved],
    }));
    setFormState(null);
    showNotice(`${saved.code} ${isEdit ? 'updated' : 'added'} in this preview.`);
  };
  const applyWorkflow = () => {
    if (!workflow) return;
    const { action, selected: target } = workflow;
    if (action === 'status') {
      setRecords((current) => ({
        ...current,
        [target.type]: current[target.type].map((record) =>
          record.id === target.id
            ? {
                ...record,
                status: record.status === 'Active' ? 'Inactive' : 'Active',
              }
            : record
        ),
      }));
      showNotice(`${workflow.record.code} status changed in this preview.`);
      setSelected(target);
    } else {
      setRecords((current) => ({
        ...current,
        [target.type]: current[target.type].filter((record) => record.id !== target.id),
      }));
      setSelected(null);
      showNotice(`${workflow.record.code} removed from this preview.`);
    }
    setWorkflow(null);
  };
  const openWorkflow = (action, target, record) => {
    setWorkflow({
      action,
      selected: target,
      record,
      blocker: getDependencyMessage(target.type, record, action),
    });
  };
  return (
    <div className="page-content clinical-page">
      {
        <div className="breadcrumbs">
          {<span>Hospital Admin</span>}
          {<ChevronRight size={13} />}
          {<span>{definition.breadcrumb}</span>}
          {<ChevronRight size={13} />}
          {<strong>{definition.title}</strong>}
        </div>
      }
      {
        <section className="page-heading">
          {
            <div>
              {
                <div className="title-line">
                  {<h1>{definition.title}</h1>}
                  {<span className="management-badge">{<ShieldCheck size={12} />} Management</span>}
                </div>
              }
              {<p>{definition.description}</p>}
            </div>
          }
          {
            <button
              className="primary-button"
              onClick={() =>
                setFormState({
                  type: activeType,
                })
              }
            >
              {<FilePlus2 size={16} />} Add {singularLabel(currentTab.label)}
            </button>
          }
        </section>
      }
      {
        <div className="prototype-note">
          {<Icon size={14} />}
          {
            <span>
              {<strong>Static-data prototype</strong>}
              {<span className="note-divider">·</span>} Sample records only; edits stay in this
              preview and reset when you leave.
            </span>
          }
        </div>
      }
      {
        <section className="summary-grid" aria-label={`${definition.title} summary`}>
          {
            <SummaryCard
              icon={<Icon size={17} />}
              label={definition.summaryLabels[0]}
              value={primaryRows.length}
              supporting="Configured records"
              tint="blue"
            />
          }
          {
            <SummaryCard
              icon={<Tags size={17} />}
              label={definition.summaryLabels[1]}
              value={totalCategories}
              supporting="Configuration options"
              tint="violet"
            />
          }
          {
            <SummaryCard
              icon={<Check size={17} />}
              label={definition.summaryLabels[2]}
              value={activeCount}
              supporting={`${inactiveCount} inactive`}
              tint="teal"
            />
          }
        </section>
      }
      {
        <section className="occupancy-panel clinical-overview">
          {
            <div className="occupancy-head">
              {
                <div>
                  {<span className="eyebrow">CONFIGURATION SNAPSHOT</span>}
                  {<h2>{definition.overviewTitle}</h2>}
                </div>
              }
              {
                <span className="updated-label">
                  {<span className="live-dot" />} Static preview data
                </span>
              }
            </div>
          }
          {
            <div className="occupancy-content">
              {
                <div
                  className="clinical-status-bar"
                  role="img"
                  aria-label={`${activeCount} active and ${inactiveCount} inactive ${module === 'laboratory' ? 'tests' : module === 'radiology' ? 'services' : 'packages'}`}
                >
                  {
                    <span
                      className="clinical-status-active"
                      style={{
                        width: `${primaryRows.length ? (activeCount / primaryRows.length) * 100 : 0}%`,
                      }}
                    />
                  }
                  {
                    <span
                      className="clinical-status-inactive"
                      style={{
                        width: `${primaryRows.length ? (inactiveCount / primaryRows.length) * 100 : 0}%`,
                      }}
                    />
                  }
                </div>
              }
              {
                <div className="clinical-status-legend">
                  {
                    <span>
                      {<i className="clinical-legend-active" />}Active{' '}
                      {<strong>{activeCount}</strong>}
                    </span>
                  }
                  {
                    <span>
                      {<i className="clinical-legend-inactive" />}Inactive{' '}
                      {<strong>{inactiveCount}</strong>}
                    </span>
                  }
                </div>
              }
            </div>
          }
        </section>
      }
      {
        <section className="records-panel">
          {
            <div className="records-topline">
              {
                <div>
                  {<span className="eyebrow">CONFIGURATION DIRECTORY</span>}
                  {
                    <h2>
                      Manage{' '}
                      {module === 'laboratory'
                        ? 'laboratory settings'
                        : module === 'radiology'
                          ? 'radiology settings'
                          : 'IPD packages'}
                    </h2>
                  }
                </div>
              }
              {
                <span className="record-total">
                  {filteredRows.length} {filteredRows.length === 1 ? 'record' : 'records'}
                </span>
              }
            </div>
          }
          {
            <div
              className="tabs-row clinical-tabs"
              role="tablist"
              aria-label={`${definition.title} configuration type`}
            >
              {definition.tabs.map((tab) => {
                const TabIcon = typeIcon[tab.id];
                return (
                  <button
                    id={`${tab.id}-tab`}
                    role="tab"
                    aria-selected={activeType === tab.id}
                    aria-controls={`${tab.id}-panel`}
                    className={`tab-button ${activeType === tab.id ? 'tab-active' : ''}`}
                    onClick={() => setTab(tab.id)}
                  >
                    {<TabIcon size={15} />}
                    {tab.label}
                    {<span className="tab-count">{records[tab.id].length}</span>}
                  </button>
                );
              })}
            </div>
          }
          {
            <div className="filters-row">
              {
                <label className="search-field">
                  {<Search size={16} />}
                  {<span className="sr-only">Search {currentTab.label.toLowerCase()}</span>}
                  {
                    <input
                      value={search}
                      onChange={(event) => setSearch(event.target.value)}
                      placeholder={`Search ${currentTab.label.toLowerCase()} by name or code...`}
                    />
                  }
                </label>
              }
              {
                <label className="filter-select">
                  {<Filter size={15} />}
                  {<span className="sr-only">Configuration status</span>}
                  {
                    <select
                      value={statusFilter}
                      onChange={(event) => setStatusFilter(event.target.value)}
                    >
                      {<option>All statuses</option>}
                      {<option>Active</option>}
                      {<option>Inactive</option>}
                    </select>
                  }
                </label>
              }
              {
                <button
                  className="filter-reset"
                  onClick={() => {
                    setSearch('');
                    setStatusFilter('All statuses');
                  }}
                >
                  Reset
                </button>
              }
            </div>
          }
          {
            <div role="tabpanel" id={`${activeType}-panel`} aria-labelledby={`${activeType}-tab`}>
              {filteredRows.length ? (
                <div className="table-scroll">
                  {
                    <table className="record-table clinical-table">
                      {
                        <thead>
                          {
                            <tr>
                              {<th>{singularLabel(currentTab.label)}</th>}
                              {currentTab.columns.map((column) => (
                                <th>{column.label}</th>
                              ))}
                              {<th>Status</th>}
                              {<th>{<span className="sr-only">Actions</span>}</th>}
                            </tr>
                          }
                        </thead>
                      }
                      {
                        <tbody>
                          {filteredRows.map((record) => {
                            const RowIcon = typeIcon[activeType];
                            return (
                              <tr>
                                {
                                  <td>
                                    {
                                      <div className="record-primary">
                                        {
                                          <span className="row-icon clinical-row-icon">
                                            {<RowIcon size={16} />}
                                          </span>
                                        }
                                        {
                                          <span>
                                            {<strong>{record.name}</strong>}
                                            {<small>{record.code}</small>}
                                          </span>
                                        }
                                      </div>
                                    }
                                  </td>
                                }
                                {currentTab.columns.map((column) => (
                                  <td>
                                    {
                                      <span
                                        className="clinical-cell"
                                        title={displayValue(record[column.key])}
                                      >
                                        {formatColumn(record, column.key)}
                                      </span>
                                    }
                                  </td>
                                ))}
                                {<td>{<StatusPill status={record.status} />}</td>}
                                {
                                  <td>
                                    {
                                      <button
                                        className="view-action"
                                        onClick={() =>
                                          setSelected({
                                            type: activeType,
                                            id: record.id,
                                          })
                                        }
                                      >
                                        {<span>View details</span>}
                                        {<ChevronRight size={14} />}
                                      </button>
                                    }
                                  </td>
                                }
                              </tr>
                            );
                          })}
                        </tbody>
                      }
                    </table>
                  }
                </div>
              ) : (
                <div className="empty-state">
                  {<div className="empty-icon">{<Search size={20} />}</div>}
                  {<strong>No {currentTab.label.toLowerCase()} found</strong>}
                  {
                    <span>
                      {search || statusFilter !== 'All statuses'
                        ? 'Try a different search or clear your filters.'
                        : `Add a ${singularLabel(currentTab.label).toLowerCase()} to get started.`}
                    </span>
                  }
                </div>
              )}
            </div>
          }
          {
            <div className="table-footer">
              {
                <span>
                  Showing {<strong>{filteredRows.length}</strong>} of{' '}
                  {<strong>{currentRows.length}</strong>} {currentTab.label.toLowerCase()}
                </span>
              }
              {<span className="static-caption">Static data · not connected to a live system</span>}
            </div>
          }
        </section>
      }
      {
        <footer className="page-footer">
          {<span>Careflow Hospital Administration</span>}
          {
            <span>
              {definition.title} {<i>·</i>} Static prototype
            </span>
          }
        </footer>
      }
      {notice && (
        <div className="toast-message" role="status">
          {<span className="toast-check">✓</span>}
          {notice}
          {
            <button onClick={() => setNotice('')} aria-label="Dismiss notification">
              {<X size={15} />}
            </button>
          }
        </div>
      )}
      {selectedRecord && selected && (
        <ClinicalManagementDetails
          type={selected.type}
          record={selectedRecord}
          onClose={() => setSelected(null)}
          onEdit={() =>
            setFormState({
              type: selected.type,
              record: selectedRecord,
            })
          }
          onStatus={() => openWorkflow('status', selected, selectedRecord)}
          onRemove={() => openWorkflow('remove', selected, selectedRecord)}
        />
      )}
      {formState && (
        <ClinicalManagementForm
          type={formState.type}
          existing={formState.record}
          existingRecords={records[formState.type]}
          onCancel={() => setFormState(null)}
          onSave={saveRecord}
        />
      )}
      {workflow && (
        <ClinicalWorkflowDialog
          action={workflow.action}
          record={workflow.record}
          blocker={workflow.blocker}
          onCancel={() => setWorkflow(null)}
          onConfirm={applyWorkflow}
        />
      )}
    </div>
  );
}
function SummaryCard({ icon, label, value, supporting, tint }) {
  return (
    <article className="summary-card">
      {<div className={`summary-icon tint-${tint}`}>{icon}</div>}
      {
        <div className="summary-copy">
          {<span>{label}</span>}
          {<strong>{value}</strong>}
          {<small>{supporting}</small>}
        </div>
      }
      {
        <div className="summary-spark" aria-hidden="true">
          {<span />}
          {<span />}
          {<span />}
          {<span />}
          {<span />}
        </div>
      }
    </article>
  );
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      {<span className="status-dot" />}
      {status}
    </span>
  );
}
function singularLabel(label) {
  if (label === 'Categories') return 'Category';
  if (label === 'Sample Types') return 'Sample type';
  if (label === 'Equipment') return 'Equipment';
  return label.endsWith('s') ? label.slice(0, -1) : label;
}
function formatColumn(record, key) {
  const customValueKeys = {
    category: 'customCategory',
    sampleType: 'customSampleType',
    modality: 'customModality',
    region: 'customRegion',
  };
  const customKey = customValueKeys[key];
  const value =
    record[key] === 'Other' && customKey && record[customKey] ? record[customKey] : record[key];
  if (key === 'turnaround' && typeof value === 'number') return `${value} h`;
  if (key === 'duration' && typeof value === 'number') return `${value} days`;
  return displayValue(value);
}
function displayValue(value) {
  if (Array.isArray(value)) return value.length ? value.join(', ') : '—';
  if (value === undefined || value === null || value === '') return '—';
  return String(value);
}
