'use client';

<<<<<<< HEAD
import { useMemo, useState, useEffect } from 'react';
import {
  X,
  Tags,
  Check,
  Beaker,
  Filter,
  Search,
  Layers3,
  Package,
  ScanLine,
  FilePlus2,
  Microscope,
  ShieldCheck,
  ChevronRight,
  FlaskConical,
} from 'lucide-react';

import { IpdPackageForm } from './components/IpdPackageForm';
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
import { ClinicalManagementForm } from './components/ClinicalManagementForm';
import { ClinicalWorkflowDialog } from './components/ClinicalWorkflowDialog';
import { ClinicalManagementDetails } from './components/ClinicalManagementDetails';
import {
  initialTabs,
  recordPrefixes,
  moduleDefinitions,
  initialClinicalRecords,
} from '../../lib/clinical-config-data';
import {
  saveClinicalRecord,
  loadClinicalCatalog,
  changeClinicalRecordStatus,
  permanentlyDeleteClinicalRecord,
} from './services/clinicalCatalogApi';
import {
  listIpdPackages,
  createIpdPackage,
  archiveIpdPackage,
  changeIpdPackageStatus,
  createIpdPackageVersion,
  permanentlyDeleteIpdPackage,
} from './services/ipdPackageApi';
import {
  createIpdPackageCategory,
  listIpdPackageCategories,
  updateIpdPackageCategory,
  archiveIpdPackageCategory,
  changeIpdPackageCategoryStatus,
  permanentlyDeleteIpdPackageCategory,
} from './services/ipdPackageCategoryApi';

const moduleIcon = { laboratory: FlaskConical, radiology: ScanLine, 'ipd-packages': Package };
const emptyRecords = [];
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
  const [records, setRecords] = useState(() =>
    module === 'ipd-packages'
      ? { ...initialClinicalRecords, 'ipd-categories': [], 'ipd-packages': [] }
      : {
          ...initialClinicalRecords,
          ...Object.fromEntries(definition.tabs.map((tab) => [tab.id, []])),
        }
  );
  const [categoryLoading, setCategoryLoading] = useState(module === 'ipd-packages');
  const [categoryError, setCategoryError] = useState('');
  const [categoryReloadToken, setCategoryReloadToken] = useState(0);
  const [packageLoading, setPackageLoading] = useState(module === 'ipd-packages');
  const [packageError, setPackageError] = useState('');
  const [packageReloadToken, setPackageReloadToken] = useState(0);
  const [catalogOptions, setCatalogOptions] = useState({});
  const [catalogLoading, setCatalogLoading] = useState(module !== 'ipd-packages');
  const [catalogError, setCatalogError] = useState('');
  const [catalogReloadToken, setCatalogReloadToken] = useState(0);
  const [activeTabs, setActiveTabs] = useState(initialTabs);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('Active');
=======
import { useMemo, useState } from 'react';
import { X, Tags, Check, Beaker, Filter, Search, Layers3, Package, ScanLine, FilePlus2, Microscope, ShieldCheck, ChevronRight, FlaskConical, } from 'lucide-react';

import { ClinicalManagementForm } from './components/ClinicalManagementForm';
import { ClinicalWorkflowDialog } from './components/ClinicalWorkflowDialog';
import { ClinicalManagementDetails } from './components/ClinicalManagementDetails';
import { initialTabs, recordPrefixes, moduleDefinitions, initialClinicalRecords, } from '../../lib/clinical-config-data';

const moduleIcon = { laboratory: FlaskConical, radiology: ScanLine, 'ipd-packages': Package };
const typeIcon = {
  'lab-tests': Beaker, 'lab-categories': Tags, 'lab-samples': FlaskConical, 'lab-equipment': Microscope,
  'radiology-services': ScanLine, 'radiology-categories': Tags, 'radiology-modalities': Layers3, 'radiology-equipment': Microscope,
  'ipd-packages': Package, 'ipd-categories': Tags,
};
export function ClinicalConfigManagement({ module }) {
  const definition = moduleDefinitions[module];
  const [records, setRecords] = useState(initialClinicalRecords);
  const [activeTabs, setActiveTabs] = useState(initialTabs);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('All statuses');
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const [selected, setSelected] = useState(null);
  const [formState, setFormState] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const activeType = activeTabs[module];
<<<<<<< HEAD
  const currentRows = records[activeType] ?? emptyRecords;
  const isLiveCategoryTab = module === 'ipd-packages' && activeType === 'ipd-categories';
  const isLivePackageTab = module === 'ipd-packages' && activeType === 'ipd-packages';
  const isLiveClinicalTab = module !== 'ipd-packages';
  const isLegacyEquipmentStatusError = catalogError.includes(
    'Clinical equipment status must be ACTIVE or INACTIVE'
  );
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
  const primaryRows = records[definition.primaryType] ?? [];
  const activeCount = primaryRows.filter((record) => record.status === 'Active').length;
  const inactiveCount = primaryRows.filter((record) => record.status === 'Inactive').length;
  const draftCount = primaryRows.filter((record) => record.status === 'Draft').length;
  const categoryType = definition.tabs.find((tab) => tab.id.includes('categories'))?.id;
  const totalCategories = categoryType ? (records[categoryType] ?? []).length : 0;
  const selectedRecord =
    selected && definition.tabs.some((tab) => tab.id === selected.type)
      ? ((records[selected.type] ?? []).find((record) => record.id === selected.id) ?? null)
      : null;
  const Icon = moduleIcon[module];
  const optionsByField =
    module === 'laboratory'
      ? {
          category: [...(catalogOptions.labCategories ?? []).map((item) => item.name), 'Other'],
          sampleType: [...(catalogOptions.labSamples ?? []).map((item) => item.name), 'Other'],
        }
      : module === 'radiology'
        ? {
            category: [...(catalogOptions.radiologyCategories ?? []).map((item) => item.name), 'Other'],
            modality: [...(catalogOptions.radiologyModalities ?? []).map((item) => item.name), 'Other'],
          }
        : {};
=======
  const currentRows = records[activeType];
  const currentTab = definition.tabs.find((tab) => tab.id === activeType) ?? definition.tabs[0];
  const filteredRows = useMemo(() => currentRows.filter((record) => {
    const matchesStatus = statusFilter === 'All statuses' || record.status === statusFilter;
    const matchesQuery = !search.trim() || Object.entries(record)
      .filter(([key]) => key !== 'id')
      .map(([, value]) => Array.isArray(value) ? value.join(' ') : String(value ?? ''))
      .join(' ')
      .toLowerCase()
      .includes(search.trim().toLowerCase());
    return matchesStatus && matchesQuery;
  }), [currentRows, search, statusFilter]);
  const primaryRows = records[definition.primaryType];
  const activeCount = primaryRows.filter((record) => record.status === 'Active').length;
  const inactiveCount = primaryRows.length - activeCount;
  const categoryType = definition.tabs.find((tab) => tab.id.includes('categories'))?.id;
  const totalCategories = categoryType ? records[categoryType].length : 0;
  const selectedRecord = selected && definition.tabs.some((tab) => tab.id === selected.type)
    ? records[selected.type].find((record) => record.id === selected.id) ?? null
    : null;
  const Icon = moduleIcon[module];
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const showNotice = (message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 3200);
  };
<<<<<<< HEAD
  const retryClinicalCatalog = () => {
    setCatalogLoading(true);
    setCatalogError('');
    setCatalogReloadToken((current) => current + 1);
  };
  useEffect(() => {
    if (module !== 'ipd-packages') return undefined;
    let active = true;
    setCategoryLoading(true);
    setCategoryError('');
    listIpdPackageCategories()
      .then((categories) => {
        if (active) {
          setRecords((current) => ({ ...current, 'ipd-categories': categories }));
        }
      })
      .catch((error) => {
        if (active) {
          setRecords((current) => ({ ...current, 'ipd-categories': [] }));
          setCategoryError(
            error instanceof Error ? error.message : 'Unable to load IPD package categories.'
          );
        }
      })
      .finally(() => {
        if (active) setCategoryLoading(false);
      });
    return () => {
      active = false;
    };
  }, [module, categoryReloadToken]);
  useEffect(() => {
    if (module !== 'ipd-packages') return undefined;
    let active = true;
    setPackageLoading(true);
    setPackageError('');
    listIpdPackages()
      .then((packages) => {
        if (active) {
          setRecords((current) => ({ ...current, 'ipd-packages': packages }));
        }
      })
      .catch((error) => {
        if (active) {
          setRecords((current) => ({ ...current, 'ipd-packages': [] }));
          setPackageError(error instanceof Error ? error.message : 'Unable to load IPD packages.');
        }
      })
      .finally(() => {
        if (active) setPackageLoading(false);
      });
    return () => {
      active = false;
    };
  }, [module, packageReloadToken]);
  useEffect(() => {
    if (module === 'ipd-packages') return undefined;
    let active = true;
    setCatalogLoading(true);
    setCatalogError('');
    setCatalogOptions({});
    setRecords((current) => ({
      ...current,
      ...Object.fromEntries(definition.tabs.map((tab) => [tab.id, []])),
    }));
    loadClinicalCatalog(module)
      .then(({ records: loadedRecords, options }) => {
        if (!active) return;
        setRecords((current) => ({ ...current, ...loadedRecords }));
        setCatalogOptions(options);
      })
      .catch((error) => {
        if (!active) return;
        setRecords((current) => ({
          ...current,
          ...Object.fromEntries(definition.tabs.map((tab) => [tab.id, []])),
        }));
        setCatalogError(
          error instanceof Error ? error.message : `Unable to load ${definition.title.toLowerCase()}.`
        );
      })
      .finally(() => {
        if (active) setCatalogLoading(false);
      });
    return () => {
      active = false;
    };
  }, [module, catalogReloadToken, definition]);
  const setTab = (type) => {
    setActiveTabs((current) => ({ ...current, [module]: type }));
    setSearch('');
    setStatusFilter('Active');
=======
  const setTab = (type) => {
    setActiveTabs((current) => ({ ...current, [module]: type }));
    setSearch('');
    setStatusFilter('All statuses');
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    setSelected(null);
  };
  const getDependencyMessage = (type, record, action) => {
    const dependencyMap = {
      'lab-categories': { type: 'lab-tests', key: 'category', label: 'laboratory test' },
      'lab-samples': { type: 'lab-tests', key: 'sampleType', label: 'laboratory test' },
<<<<<<< HEAD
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
      'ipd-categories': { type: 'ipd-packages', key: 'category', label: 'IPD package' },
    };
    const dependency = dependencyMap[type];
    if (!dependency || (action === 'status' && record.status === 'Inactive')) return '';
    const isHardDelete = action === 'hard-delete';
    const archiveKeepsHistory =
      action === 'remove' && record.isLive && (type === 'lab-categories' || type === 'lab-samples');
    const references = records[dependency.type].filter(
      (item) =>
        item[dependency.key] === record.name &&
        (isHardDelete
          ? true
          : archiveKeepsHistory
            ? item.status === 'Active'
            : action === 'remove' || item.status === 'Active')
    );
    if (!references.length) return '';
=======
      'radiology-categories': { type: 'radiology-services', key: 'category', label: 'radiology service' },
      'radiology-modalities': { type: 'radiology-services', key: 'modality', label: 'radiology service' },
      'ipd-categories': { type: 'ipd-packages', key: 'category', label: 'IPD package' },
    };
    const dependency = dependencyMap[type];
    if (!dependency || (action === 'status' && record.status === 'Inactive'))
      return '';
    const references = records[dependency.type].filter((item) => item[dependency.key] === record.name && (action === 'remove' || item.status === 'Active'));
    if (!references.length)
      return '';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    return action === 'remove'
      ? `${references.length} ${dependency.label}${references.length === 1 ? '' : 's'} reference this configuration. Reassign those references before removing it.`
      : `This configuration is used by ${references.length} active ${dependency.label}${references.length === 1 ? '' : 's'}. Deactivate or reassign them first.`;
  };
<<<<<<< HEAD
  const saveRecord = async (record, isEdit) => {
    const type = formState.type;
    if (module === 'ipd-packages' && type === 'ipd-packages') {
      const saved = isEdit
        ? await createIpdPackageVersion(formState.record.id, {
            ...record,
            code: formState.record.code,
          })
        : await createIpdPackage(record);
      setRecords((current) => ({
        ...current,
        [type]: isEdit
          ? (current[type] ?? []).map((item) => (item.id === saved.id ? saved : item))
          : [...(current[type] ?? []), saved],
      }));
      setFormState(null);
      showNotice(
        isEdit
          ? `${saved.code} updated to version ${saved.currentVersion}.`
          : `${saved.code} package created in this branch.`
      );
      return;
    }
    if (module !== 'ipd-packages') {
      const saved = await saveClinicalRecord(type, record, isEdit, catalogOptions);
      setRecords((current) => ({
        ...current,
        [type]: isEdit
          ? (current[type] ?? []).map((item) => (item.id === saved.id ? saved : item))
          : [...(current[type] ?? []), saved],
      }));
      setFormState(null);
      setCatalogReloadToken((current) => current + 1);
      showNotice(`${saved.code} ${isEdit ? 'updated' : 'added'} in this branch.`);
      return;
    }
    if (module === 'ipd-packages' && type === 'ipd-categories') {
      const saved = isEdit
        ? await updateIpdPackageCategory(record)
        : await createIpdPackageCategory(record);
      setRecords((current) => ({
        ...current,
        [type]: isEdit
          ? (current[type] ?? []).map((item) => (item.id === saved.id ? saved : item))
          : [...(current[type] ?? []), saved],
      }));
      setFormState(null);
      showNotice(`${saved.code} ${isEdit ? 'updated' : 'added'} in this branch.`);
      return;
    }
    const prefix = recordPrefixes[type];
    const maxNumber = Math.max(
      0,
      ...records[type].map((item) => Number(item.code.split('-').at(-1)) || 0)
    );
=======
  const saveRecord = (record, isEdit) => {
    const type = formState.type;
    const prefix = recordPrefixes[type];
    const maxNumber = Math.max(0, ...records[type].map((item) => Number(item.code.split('-').at(-1)) || 0));
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    const saved = {
      ...record,
      id: isEdit ? record.id : crypto.randomUUID(),
      code: isEdit ? record.code : `${prefix}-${String(maxNumber + 1).padStart(3, '0')}`,
    };
    setRecords((current) => ({
      ...current,
      [type]: isEdit
<<<<<<< HEAD
        ? current[type].map((item) => (item.id === saved.id ? saved : item))
=======
        ? current[type].map((item) => item.id === saved.id ? saved : item)
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
        : [...current[type], saved],
    }));
    setFormState(null);
    showNotice(`${saved.code} ${isEdit ? 'updated' : 'added'} in this preview.`);
  };
<<<<<<< HEAD
  const applyWorkflow = async (reason) => {
    if (!workflow) return;
    const { action, selected: target } = workflow;
    if (action === 'hard-delete') {
      if (module === 'ipd-packages' && target.type === 'ipd-packages') {
        await permanentlyDeleteIpdPackage(target.id);
      } else if (module === 'ipd-packages' && target.type === 'ipd-categories') {
        await permanentlyDeleteIpdPackageCategory(target.id);
      } else {
        await permanentlyDeleteClinicalRecord(target.type, workflow.record);
      }
      setRecords((current) => ({
        ...current,
        [target.type]: (current[target.type] ?? []).filter((record) => record.id !== target.id),
      }));
      setSelected(null);
      setWorkflow(null);
      showNotice(`${workflow.record.code} permanently deleted from this branch.`);
      return;
    }
    if (module === 'ipd-packages' && target.type === 'ipd-packages') {
      if (action === 'status') {
        const status = workflow.record.status === 'Active' ? 'INACTIVE' : 'ACTIVE';
        const saved = await changeIpdPackageStatus(target.id, status, reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === saved.id ? saved : record
          ),
        }));
        showNotice(`${saved.code} status updated.`);
        setSelected(target);
      } else {
        const saved = await archiveIpdPackage(target.id, reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === saved.id ? saved : record
          ),
        }));
        setSelected(target);
        showNotice(`${workflow.record.code} archived from this branch.`);
      }
      setWorkflow(null);
      return;
    }
    if (module === 'ipd-packages' && target.type === 'ipd-categories') {
      if (action === 'status') {
        const status = workflow.record.status === 'Active' ? 'INACTIVE' : 'ACTIVE';
        const saved = await changeIpdPackageCategoryStatus(target.id, status, reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === saved.id ? saved : record
          ),
        }));
        showNotice(`${saved.code} status updated.`);
        setSelected(target);
      } else {
        const saved = await archiveIpdPackageCategory(target.id, reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === saved.id ? saved : record
          ),
        }));
        setSelected(target);
        showNotice(`${workflow.record.code} archived from this branch.`);
      }
      setWorkflow(null);
      return;
    }
    if (module !== 'ipd-packages') {
      if (action === 'status') {
        const status = workflow.record.status === 'Active' ? 'Inactive' : 'Active';
        const saved = await changeClinicalRecordStatus(target.type, workflow.record, status, reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === saved.id ? { ...record, ...saved } : record
          ),
        }));
        showNotice(`${workflow.record.code} status updated.`);
        setSelected(target);
      } else {
        const saved = await changeClinicalRecordStatus(target.type, workflow.record, 'ARCHIVED', reason);
        setRecords((current) => ({
          ...current,
          [target.type]: (current[target.type] ?? []).map((record) =>
            record.id === target.id ? { ...record, ...saved } : record
          ),
        }));
        setSelected(target);
        showNotice(`${workflow.record.code} archived from this branch.`);
      }
      setWorkflow(null);
      return;
    }
    if (action === 'status') {
      setRecords((current) => ({
        ...current,
        [target.type]: current[target.type].map((record) =>
          record.id === target.id
            ? { ...record, status: record.status === 'Active' ? 'Inactive' : 'Active' }
            : record
        ),
      }));
      showNotice(`${workflow.record.code} status changed in this preview.`);
      setSelected(target);
    } else {
      setRecords((current) => ({
        ...current,
        [target.type]: current[target.type].map((record) =>
          record.id === target.id ? { ...record, status: 'Archived' } : record
        ),
      }));
      setSelected(target);
      showNotice(`${workflow.record.code} archived in this preview.`);
=======
  const applyWorkflow = () => {
    if (!workflow)
      return;
    const { action, selected: target } = workflow;
    if (action === 'status') {
      setRecords((current) => ({
        ...current,
        [target.type]: current[target.type].map((record) => record.id === target.id
          ? { ...record, status: record.status === 'Active' ? 'Inactive' : 'Active' }
          : record),
      }));
      showNotice(`${workflow.record.code} status changed in this preview.`);
      setSelected(target);
    }
    else {
      setRecords((current) => ({ ...current, [target.type]: current[target.type].filter((record) => record.id !== target.id) }));
      setSelected(null);
      showNotice(`${workflow.record.code} removed from this preview.`);
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    }
    setWorkflow(null);
  };
  const openWorkflow = (action, target, record) => {
<<<<<<< HEAD
    setWorkflow({
      action,
      selected: target,
      record,
      blocker: getDependencyMessage(target.type, record, action),
    });
  };
  return (
    <div className="page-content clinical-page">
      <div className="breadcrumbs">
        <span>Hospital Admin</span>
        <ChevronRight size={13} />
        <span>{definition.breadcrumb}</span>
        <ChevronRight size={13} />
        <strong>{definition.title}</strong>
      </div>
      <section className="page-heading">
        <div>
          <div className="title-line">
            <h1>{definition.title}</h1>
            <span className="management-badge">
              <ShieldCheck size={12} />
              {' Management'}
            </span>
          </div>
          <p>{definition.description}</p>
        </div>
        <button
          className="primary-button"
          onClick={() => setFormState({ type: activeType })}
          disabled={
            (isLiveCategoryTab && categoryLoading) ||
            (isLivePackageTab && (packageLoading || Boolean(packageError)))
          }
        >
          <FilePlus2 size={16} />
          {' Add '}
          {isLivePackageTab ? 'IPD Package' : singularLabel(currentTab.label)}
        </button>
      </section>
      <div className="prototype-note">
        <Icon size={14} />
        <span>
          <strong>
            {isLiveClinicalTab
              ? `Live ${definition.title.toLowerCase()}`
              : isLiveCategoryTab
              ? 'Live IPD package categories'
              : isLivePackageTab
                ? 'Live IPD packages'
                : 'Static-data prototype'}
          </strong>
          <span className="note-divider">{'\u00B7'}</span>
          {isLiveClinicalTab
            ? ' Records are loaded from and saved to the active hospital branch.'
            : isLiveCategoryTab
            ? ' Categories are saved to this branch; package records remain a preview.'
            : isLivePackageTab
              ? ' Package definitions are saved to this branch; pricing is configured separately.'
              : ' Sample records only; edits stay in this preview and reset when you leave.'}
        </span>
      </div>
      <section className="summary-grid" aria-label={`${definition.title} summary`}>
        <SummaryCard
          icon={<Icon size={17} />}
          label={definition.summaryLabels[0]}
          value={primaryRows.length}
          supporting="Configured records"
          tint="blue"
        />
        <SummaryCard
          icon={<Tags size={17} />}
          label={definition.summaryLabels[1]}
          value={totalCategories}
          supporting="Configuration options"
          tint="violet"
        />
        <SummaryCard
          icon={<Check size={17} />}
          label={definition.summaryLabels[2]}
          value={activeCount}
          supporting={
            module === 'ipd-packages'
              ? `${inactiveCount} inactive \u00B7 ${draftCount} draft`
              : `${inactiveCount} inactive`
          }
          tint="teal"
        />
      </section>
      <section className="records-panel">
        <div className="records-topline">
          <div>
            <span className="eyebrow">CONFIGURATION DIRECTORY</span>
            <h2>
              {'Manage '}
              {module === 'laboratory'
                ? 'laboratory settings'
                : module === 'radiology'
                  ? 'radiology settings'
                  : 'IPD packages'}
            </h2>
          </div>
          <span className="record-total">
            {filteredRows.length} {filteredRows.length === 1 ? 'record' : 'records'}
          </span>
        </div>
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
                key={tab.id}
              >
                <TabIcon size={15} />
                {tab.label}
                <span className="tab-count">{(records[tab.id] ?? []).length}</span>
              </button>
            );
          })}
        </div>
        <div className="filters-row">
          <label className="search-field">
            <Search size={16} />
            <span className="sr-only">
              {'Search '}
              {currentTab.label.toLowerCase()}
            </span>
            <input
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder={`Search ${currentTab.label.toLowerCase()} by name or code...`}
            />
          </label>
          <PopupFilterMenu
            ariaLabel="Configuration status"
            className="filter-menu-button"
            label="Status"
            onChange={setStatusFilter}
            options={['All statuses', 'Active', 'Inactive', 'Archived', ...(isLivePackageTab ? ['Draft'] : [])].map((status) => ({
              value: status,
              label: status,
            }))}
            startIcon={<Filter size={15} />}
            value={statusFilter}
          />
          <button
            className="filter-reset"
            onClick={() => {
              setSearch('');
              setStatusFilter('Active');
            }}
          >
            Reset
          </button>
        </div>
        <div role="tabpanel" id={`${activeType}-panel`} aria-labelledby={`${activeType}-tab`}>
          {isLiveClinicalTab && catalogLoading ? (
            <div className="empty-state" role="status">
              <strong>Loading {definition.title.toLowerCase()}</strong>
              <span>Retrieving configuration for this hospital branch.</span>
            </div>
          ) : isLiveClinicalTab && catalogError ? (
            <div className="empty-state" role="alert">
              <strong>{definition.title} could not be loaded</strong>
              <span>{catalogError}</span>
              {isLegacyEquipmentStatusError && (
                <span className="clinical-retry-hint">
                  Restart the backend to load the updated catalog API, then retry.
                </span>
              )}
              <button
                type="button"
                className="clinical-retry-button"
                onClick={retryClinicalCatalog}
              >
                Retry
              </button>
            </div>
          ) : isLiveCategoryTab && categoryLoading ? (
            <div className="empty-state" role="status">
              <strong>Loading package categories</strong>
              <span>Retrieving categories for this hospital branch.</span>
            </div>
          ) : isLiveCategoryTab && categoryError ? (
            <div className="empty-state" role="alert">
              <strong>Package categories could not be loaded</strong>
              <span>{categoryError}</span>
              <button
                className="filter-reset"
                onClick={() => setCategoryReloadToken((current) => current + 1)}
              >
                Retry
              </button>
            </div>
          ) : isLivePackageTab && packageLoading ? (
            <div className="empty-state" role="status">
              <strong>Loading IPD packages</strong>
              <span>Retrieving packages for this hospital branch.</span>
            </div>
          ) : isLivePackageTab && packageError ? (
            <div className="empty-state" role="alert">
              <strong>IPD packages could not be loaded</strong>
              <span>{packageError}</span>
              <button
                className="filter-reset"
                onClick={() => setPackageReloadToken((current) => current + 1)}
              >
                Retry
              </button>
            </div>
          ) : filteredRows.length ? (
            <div className="table-scroll">
              <table className="record-table clinical-table">
                <thead>
                  <tr>
                    <th>{singularLabel(currentTab.label)}</th>
                    {currentTab.columns.map((column) => (
                      <th key={column.key}>{column.label}</th>
                    ))}
                    <th>Status</th>
                    <th>
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {filteredRows.map((record) => {
                    const RowIcon = typeIcon[activeType];
                    return (
                      <tr key={record.id}>
                        <td>
                          <div className="record-primary">
                            <span className="row-icon clinical-row-icon">
                              <RowIcon size={16} />
                            </span>
                            <span>
                              <strong>{record.name}</strong>
                              <small>{record.code}</small>
                            </span>
                          </div>
                        </td>
                        {currentTab.columns.map((column) => (
                          <td key={column.key}>
                            <span
                              className="clinical-cell"
                              title={displayValue(record[column.key])}
                            >
                              {formatColumn(record, column.key)}
                            </span>
                          </td>
                        ))}
                        <td>
                          <StatusPill status={record.status} />
                        </td>
                        <td>
                          <button
                            className="view-action"
                            onClick={() => setSelected({ type: activeType, id: record.id })}
                          >
                            <span>View details</span>
                            <ChevronRight size={14} />
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="empty-state">
              <div className="empty-icon">
                <Search size={20} />
              </div>
              <strong>
                {'No '}
                {currentTab.label.toLowerCase()}
                {' found'}
              </strong>
              <span>
                {search || statusFilter !== 'All statuses'
                  ? 'Try a different search or clear your filters.'
                  : `Add a ${singularLabel(currentTab.label).toLowerCase()} to get started.`}
              </span>
            </div>
          )}
        </div>
        <div className="table-footer">
          <span>
            {'Showing '}
            <strong>{filteredRows.length}</strong>
            {' of '}
            <strong>{currentRows.length}</strong> {currentTab.label.toLowerCase()}
          </span>
          <span className="static-caption">
            {isLiveClinicalTab || isLiveCategoryTab || isLivePackageTab
              ? 'Live data \u00B7 scoped to the active branch'
              : 'Static data \u00B7 not connected to a live system'}
          </span>
        </div>
      </section>
      <footer className="page-footer">
        <span>Careflow Hospital Administration</span>
        <span>
          {definition.title} <i>{'\u00B7'}</i>
          {isLiveClinicalTab || isLiveCategoryTab || isLivePackageTab
            ? ' Live branch data'
            : ' Static prototype'}
        </span>
      </footer>
      {notice && (
        <div className="toast-message" role="status">
          <span className="toast-check">{'\u2713'}</span>
          {notice}
          <button onClick={() => setNotice('')} aria-label="Dismiss notification">
            <X size={15} />
          </button>
        </div>
      )}
      {selectedRecord && selected && (
        <ClinicalManagementDetails
          type={selected.type}
          record={selectedRecord}
          onClose={() => setSelected(null)}
          onEdit={() => setFormState({ type: selected.type, record: selectedRecord })}
          onStatus={() => openWorkflow('status', selected, selectedRecord)}
          onRemove={() => openWorkflow('remove', selected, selectedRecord)}
          onHardDelete={() => openWorkflow('hard-delete', selected, selectedRecord)}
        />
      )}
      {formState?.type === 'ipd-packages' && (
        <IpdPackageForm
          existing={formState.record}
          categories={records['ipd-categories'] ?? []}
          categoryLoading={categoryLoading}
          categoryError={categoryError}
          onRetryCategories={() => setCategoryReloadToken((current) => current + 1)}
          onCancel={() => setFormState(null)}
          onSave={saveRecord}
        />
      )}
      {formState && formState.type !== 'ipd-packages' && (
        <ClinicalManagementForm
          type={formState.type}
          existing={formState.record}
          existingRecords={records[formState.type]}
          optionsByField={optionsByField}
          isLive={isLiveClinicalTab || formState.type === 'ipd-categories'}
          onCancel={() => setFormState(null)}
          onSave={saveRecord}
          key={`${formState.type}-${formState.record?.id ?? 'new'}`}
        />
      )}
      {workflow && (
        <ClinicalWorkflowDialog
          action={workflow.action}
          record={workflow.record}
          recordType={workflow.selected.type}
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
      <div className={`summary-icon tint-${tint}`}>{icon}</div>
      <div className="summary-copy">
        <span>{label}</span>
        <strong>{value}</strong>
        <small>{supporting}</small>
      </div>
      <div className="summary-spark" aria-hidden="true">
        <span />
        <span />
        <span />
        <span />
        <span />
      </div>
    </article>
  );
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      <span className="status-dot" />
      {status}
    </span>
  );
}
function singularLabel(label) {
  if (label === 'Categories') return 'Category';
  if (label === 'Sample Types') return 'Sample type';
  if (label === 'Equipment') return 'Equipment';
=======
    setWorkflow({ action, selected: target, record, blocker: getDependencyMessage(target.type, record, action) });
  };
  return <div className="page-content clinical-page"><div className="breadcrumbs"><span>Hospital Admin</span><ChevronRight size={13} /><span>{definition.breadcrumb}</span><ChevronRight size={13} /><strong>{definition.title}</strong></div><section className="page-heading"><div><div className="title-line"><h1>{definition.title}</h1><span className="management-badge"><ShieldCheck size={12} />{" Management"}</span></div><p>{definition.description}</p></div><button className="primary-button" onClick={() => setFormState({ type: activeType })}><FilePlus2 size={16} />{" Add "}{singularLabel(currentTab.label)}</button></section><div className="prototype-note"><Icon size={14} /><span><strong>Static-data prototype</strong><span className="note-divider">{"\u00B7"}</span>{" Sample records only; edits stay in this preview and reset when you leave."}</span></div><section className="summary-grid" aria-label={`${definition.title} summary`}><SummaryCard icon={<Icon size={17} />} label={definition.summaryLabels[0]} value={primaryRows.length} supporting="Configured records" tint="blue" /><SummaryCard icon={<Tags size={17} />} label={definition.summaryLabels[1]} value={totalCategories} supporting="Configuration options" tint="violet" /><SummaryCard icon={<Check size={17} />} label={definition.summaryLabels[2]} value={activeCount} supporting={`${inactiveCount} inactive`} tint="teal" /></section><section className="occupancy-panel clinical-overview"><div className="occupancy-head"><div><span className="eyebrow">CONFIGURATION SNAPSHOT</span><h2>{definition.overviewTitle}</h2></div><span className="updated-label"><span className="live-dot" />{" Static preview data"}</span></div><div className="occupancy-content"><div className="clinical-status-bar" role="img" aria-label={`${activeCount} active and ${inactiveCount} inactive ${module === 'laboratory' ? 'tests' : module === 'radiology' ? 'services' : 'packages'}`}><span className="clinical-status-active" style={{ width: `${primaryRows.length ? activeCount / primaryRows.length * 100 : 0}%` }} /><span className="clinical-status-inactive" style={{ width: `${primaryRows.length ? inactiveCount / primaryRows.length * 100 : 0}%` }} /></div><div className="clinical-status-legend"><span><i className="clinical-legend-active" />{"Active "}<strong>{activeCount}</strong></span><span><i className="clinical-legend-inactive" />{"Inactive "}<strong>{inactiveCount}</strong></span></div></div></section><section className="records-panel"><div className="records-topline"><div><span className="eyebrow">CONFIGURATION DIRECTORY</span><h2>{"Manage "}{module === 'laboratory' ? 'laboratory settings' : module === 'radiology' ? 'radiology settings' : 'IPD packages'}</h2></div><span className="record-total">{filteredRows.length}{" "}{filteredRows.length === 1 ? 'record' : 'records'}</span></div><div className="tabs-row clinical-tabs" role="tablist" aria-label={`${definition.title} configuration type`}>{definition.tabs.map((tab) => {
    const TabIcon = typeIcon[tab.id];
    return <button id={`${tab.id}-tab`} role="tab" aria-selected={activeType === tab.id} aria-controls={`${tab.id}-panel`} className={`tab-button ${activeType === tab.id ? 'tab-active' : ''}`} onClick={() => setTab(tab.id)} key={tab.id}><TabIcon size={15} />{tab.label}<span className="tab-count">{records[tab.id].length}</span></button>;
  })}</div><div className="filters-row"><label className="search-field"><Search size={16} /><span className="sr-only">{"Search "}{currentTab.label.toLowerCase()}</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder={`Search ${currentTab.label.toLowerCase()} by name or code...`} /></label><label className="filter-select"><Filter size={15} /><span className="sr-only">Configuration status</span><select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}><option>All statuses</option><option>Active</option><option>Inactive</option></select></label><button className="filter-reset" onClick={() => { setSearch(''); setStatusFilter('All statuses'); }}>Reset</button></div><div role="tabpanel" id={`${activeType}-panel`} aria-labelledby={`${activeType}-tab`}>{filteredRows.length ? <div className="table-scroll"><table className="record-table clinical-table"><thead><tr><th>{singularLabel(currentTab.label)}</th>{currentTab.columns.map((column) => <th key={column.key}>{column.label}</th>)}<th>Status</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>{filteredRows.map((record) => {
    const RowIcon = typeIcon[activeType];
    return <tr key={record.id}><td><div className="record-primary"><span className="row-icon clinical-row-icon"><RowIcon size={16} /></span><span><strong>{record.name}</strong><small>{record.code}</small></span></div></td>{currentTab.columns.map((column) => <td key={column.key}><span className="clinical-cell" title={displayValue(record[column.key])}>{formatColumn(record, column.key)}</span></td>)}<td><StatusPill status={record.status} /></td><td><button className="view-action" onClick={() => setSelected({ type: activeType, id: record.id })}><span>View details</span><ChevronRight size={14} /></button></td></tr>;
  })}</tbody></table></div> : <div className="empty-state"><div className="empty-icon"><Search size={20} /></div><strong>{"No "}{currentTab.label.toLowerCase()}{" found"}</strong><span>{search || statusFilter !== 'All statuses' ? 'Try a different search or clear your filters.' : `Add a ${singularLabel(currentTab.label).toLowerCase()} to get started.`}</span></div>}</div><div className="table-footer"><span>{"Showing "}<strong>{filteredRows.length}</strong>{" of "}<strong>{currentRows.length}</strong>{" "}{currentTab.label.toLowerCase()}</span><span className="static-caption">{"Static data \u00B7 not connected to a live system"}</span></div></section><footer className="page-footer"><span>Careflow Hospital Administration</span><span>{definition.title}{" "}<i>{"\u00B7"}</i>{" Static prototype"}</span></footer>{notice && <div className="toast-message" role="status"><span className="toast-check">{"\u2713"}</span>{notice}<button onClick={() => setNotice('')} aria-label="Dismiss notification"><X size={15} /></button></div>}{selectedRecord && selected && <ClinicalManagementDetails type={selected.type} record={selectedRecord} onClose={() => setSelected(null)} onEdit={() => setFormState({ type: selected.type, record: selectedRecord })} onStatus={() => openWorkflow('status', selected, selectedRecord)} onRemove={() => openWorkflow('remove', selected, selectedRecord)} />}{formState && <ClinicalManagementForm type={formState.type} existing={formState.record} existingRecords={records[formState.type]} onCancel={() => setFormState(null)} onSave={saveRecord} key={`${formState.type}-${formState.record?.id ?? 'new'}`} />}{workflow && <ClinicalWorkflowDialog action={workflow.action} record={workflow.record} blocker={workflow.blocker} onCancel={() => setWorkflow(null)} onConfirm={applyWorkflow} />}</div>;
}
function SummaryCard({ icon, label, value, supporting, tint }) {
  return <article className="summary-card"><div className={`summary-icon tint-${tint}`}>{icon}</div><div className="summary-copy"><span>{label}</span><strong>{value}</strong><small>{supporting}</small></div><div className="summary-spark" aria-hidden="true"><span /><span /><span /><span /><span /></div></article>;
}
function StatusPill({ status }) {
  return <span className={`status-pill status-${status.toLowerCase()}`}><span className="status-dot" />{status}</span>;
}
function singularLabel(label) {
  if (label === 'Categories')
    return 'Category';
  if (label === 'Sample Types')
    return 'Sample type';
  if (label === 'Equipment')
    return 'Equipment';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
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
<<<<<<< HEAD
  const value =
    record[key] === 'Other' && customKey && record[customKey] ? record[customKey] : record[key];
  if (key === 'turnaround' && typeof value === 'number') return `${value} h`;
  if (key === 'duration' && typeof value === 'number') return `${value} days`;
  return displayValue(value);
}
function displayValue(value) {
  if (Array.isArray(value)) return value.length ? value.join(', ') : '—';
  if (value === undefined || value === null || value === '') return '—';
=======
  const value = record[key] === 'Other' && customKey && record[customKey] ? record[customKey] : record[key];
  if (key === 'turnaround' && typeof value === 'number')
    return `${value} h`;
  if (key === 'duration' && typeof value === 'number')
    return `${value} days`;
  return displayValue(value);
}
function displayValue(value) {
  if (Array.isArray(value))
    return value.length ? value.join(', ') : '—';
  if (value === undefined || value === null || value === '')
    return '—';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  return String(value);
}
