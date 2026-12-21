import './ServicesPricingLayout.css';

import MuiMenu from '@mui/material/Menu';
import MenuItem from '@mui/material/MenuItem';
import { useMemo, useState, useEffect } from 'react';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  X,
  Bell,
  Menu,
  Check,
  Users,
  Clock3,
  Search,
  FileClock,
  UserRound,
  Building2,
  Settings2,
  HeartPulse,
  CircleHelp,
  UsersRound,
  ChevronDown,
  ChevronLeft,
  ShieldCheck,
  ChevronRight,
  FlaskConical,
  ClipboardList,
  LayoutDashboard,
} from 'lucide-react';

import { useIpdPricing } from '../../hooks/services-pricing/useIpdPricing';
import { useDoctorFees } from '../../hooks/services-pricing/useDoctorFees';
import { ownerManagementApi } from '../../services/api/ownerManagementApi';
import { doctorFeeApi } from '../../services/api/services-pricing/doctorFeeApi';
import PricingStats from '../../components/services-pricing/common/PricingStats';
import PricingSearch from '../../components/services-pricing/common/PricingSearch';
import PricingStatus from '../../components/services-pricing/common/PricingStatus';
import { HospitalLogoutControl } from '../../../../components/HospitalLogoutDialog';
import PricingFilters from '../../components/services-pricing/common/PricingFilters';
import PricingHistory from '../../components/services-pricing/common/PricingHistory';
import { useRadiologyPricing } from '../../hooks/services-pricing/useRadiologyPricing';
import { useDoctorManagement } from '../../hooks/doctor-management/useDoctorManagement';
import { useLaboratoryPricing } from '../../hooks/services-pricing/useLaboratoryPricing';
import OwnerStaffManagement from '../../components/staff-management/OwnerStaffManagement';
import { useWardRoomBedPricing } from '../../hooks/services-pricing/useWardRoomBedPricing';
import OwnerAdminInvitations from '../../components/admin-invitations/OwnerAdminInvitations';
import HospitalSettingsPanel from '../../components/hospital-settings/HospitalSettingsPanel';
import { pricingComponentsByModule } from '../../components/services-pricing/moduleComponents';
import PricingConfirmDialog from '../../components/services-pricing/common/PricingConfirmDialog';
import { getAuth, SESSION_KEYS, hasSessionPermission } from '../../../../services/sessionManager';
import DoctorMonitoring from '../../components/doctor-management/doctor-overview/DoctorMonitoring';
import CarePointIpdPricing from '../../components/services-pricing/ipd-pricing/CarePointIpdPricing';
import OwnerPlanRecommendations from '../../components/plan-recommendations/OwnerPlanRecommendations';
import CarePointWardPricing from '../../components/services-pricing/ward-room-bed/CarePointWardPricing';
import {
  titles,
  modules,
  currency,
  recordsByModule,
} from '../../models/services-pricing/pricingData';
import {
  HOSPITAL_OWNER_BASE_PATH,
  HOSPITAL_OWNER_ROUTE_PATHS,
  HOSPITAL_OWNER_MODULE_PATHS,
} from '../../routes/paths';

export default function ServicesPricingLayout() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const active =
    pathname === HOSPITAL_OWNER_BASE_PATH
      ? 'Doctor monitoring'
      : Object.keys(HOSPITAL_OWNER_MODULE_PATHS).find(
          (key) => HOSPITAL_OWNER_MODULE_PATHS[key] === pathname
        ) || 'Doctor monitoring';
  const isWardRoomBed = active === 'Ward / room / bed';
  const wardPricing = useWardRoomBedPricing(isWardRoomBed);
  const selectedWardBranch = wardPricing.branches.find((item) => item.id === wardPricing.branchId);
  const [branch, setBranch] = useState('Main Branch');
  const [pricingBranchId, setPricingBranchId] = useState('');
  const [pricingBranches, setPricingBranches] = useState([]);
  const [pricingBranchesLoading, setPricingBranchesLoading] = useState(false);
  const [managementBranchId, setManagementBranchId] = useState('');
  const [managementBranches, setManagementBranches] = useState([]);
  const ownerOrganizationId = getAuth(SESSION_KEYS.HOSPITAL_OWNER)?.organization?.id || '';
  const mainBranch =
    managementBranches.find((item) => item.mainBranch) || managementBranches[0] || null;
  const [managementLoading, setManagementLoading] = useState(false);
  const [staffRows, setStaffRows] = useState([]);
  const [staffError, setStaffError] = useState('');
  const isIpdPricing = active === 'IPD pricing';
  const isHospitalSettings = active === 'Hospital settings';
  const isRadiologyPricing = active === 'Radiology pricing';
  const isLaboratoryPricing = active === 'Laboratory pricing';
  const isDoctorFees = active === 'Doctor fees';
  const isLiveServicePricing =
    isIpdPricing || isRadiologyPricing || isLaboratoryPricing || isDoctorFees;
  const ipdPricing = useIpdPricing(isIpdPricing ? pricingBranchId : '');
  const radiologyPricing = useRadiologyPricing(isRadiologyPricing ? pricingBranchId : '');
  const laboratoryPricing = useLaboratoryPricing(isLaboratoryPricing ? pricingBranchId : '');
  const doctorFees = useDoctorFees(isDoctorFees ? pricingBranchId : '');
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('All');
  const [selected, setSelected] = useState(null);
  const [modal, setModal] = useState(null);
  const [price, setPrice] = useState('');
  const [followUpPrice, setFollowUpPrice] = useState('');
  const [followUpValidityDays, setFollowUpValidityDays] = useState('7');
  const [effective, setEffective] = useState('2026-11-20');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [followUpEffective, setFollowUpEffective] = useState('2026-11-20');
  const [followUpEffectiveTo, setFollowUpEffectiveTo] = useState('');
  const [reason, setReason] = useState('');
  const [categoryPricing, setCategoryPricing] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [savedMessage, setSavedMessage] = useState('');
  const [requestError, setRequestError] = useState('');
  const [requestLoading, setRequestLoading] = useState(false);
  const [previewOperationId, setPreviewOperationId] = useState('');
  const [draftOperationId, setDraftOperationId] = useState('');
  const [savedDraftsOpen, setSavedDraftsOpen] = useState(false);
  const [savedDraftsLoading, setSavedDraftsLoading] = useState(false);
  const [historyEntries, setHistoryEntries] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [mobileNav, setMobileNav] = useState(false);
  const [profileTab, setProfileTab] = useState('Professional Information');
  const [localRecords, setLocalRecords] = useState(recordsByModule);
  const [rowMenuAnchor, setRowMenuAnchor] = useState(null);
  const [rowMenuRecord, setRowMenuRecord] = useState(null);
  const selectedPricingBranch = pricingBranches.find((item) => item.id === pricingBranchId);
  const branchLabel = isWardRoomBed
    ? selectedWardBranch?.name || 'Select a branch'
    : isLiveServicePricing
      ? selectedPricingBranch?.name || 'Select a branch'
      : branch;
  const wardCatalogLoading = wardPricing.branchesLoading || wardPricing.loading;

  useEffect(() => {
    if (!isLiveServicePricing) return undefined;
    let activeRequest = true;
    setPricingBranchesLoading(true);
    doctorFeeApi
      .branches()
      .then((branches) => {
        if (!activeRequest) return;
        setPricingBranches(branches);
        setPricingBranchId((current) =>
          branches.some((item) => item.id === current) ? current : (branches[0]?.id ?? '')
        );
      })
      .catch((error) => setRequestError(error.message || 'Branches could not be loaded.'))
      .finally(() => {
        if (activeRequest) setPricingBranchesLoading(false);
      });
    return () => {
      activeRequest = false;
    };
  }, [isLiveServicePricing]);

  const isDoctor = active === 'Doctor monitoring';
  const isStaff = active === 'Staff management';
  const doctorManagement = useDoctorManagement(isDoctor ? managementBranchId : '');

  useEffect(() => {
    if (!isDoctor && !isStaff) return undefined;
    let activeRequest = true;
    setManagementLoading(true);
    ownerManagementApi
      .branches()
      .then((branches) => {
        if (!activeRequest) return;
        setManagementBranches(branches);
        setManagementBranchId((current) =>
          branches.some((item) => item.id === current) ? current : (branches[0]?.id ?? '')
        );
        if (branches[0]) setBranch(branches[0].name);
      })
      .catch((error) => setRequestError(error.message || 'Branches could not be loaded.'))
      .finally(() => {
        if (activeRequest) setManagementLoading(false);
      });
    return () => {
      activeRequest = false;
    };
  }, [isDoctor, isStaff]);

  useEffect(() => {
    if (!isStaff || !managementBranchId) {
      if (!isStaff) {
        setStaffRows([]);
        setStaffError('');
      }
      return undefined;
    }
    let activeRequest = true;
    setManagementLoading(true);
    setStaffError('');
    ownerManagementApi
      .staff(managementBranchId)
      .then((data) => {
        if (!activeRequest) return;
        setStaffRows(Array.isArray(data?.content) ? data.content : Array.isArray(data) ? data : []);
      })
      .catch((error) => {
        if (!activeRequest) return;
        setStaffRows([]);
        setStaffError(error.message || 'Staff directory could not be loaded.');
      })
      .finally(() => {
        if (activeRequest) setManagementLoading(false);
      });
    return () => {
      activeRequest = false;
    };
  }, [isStaff, managementBranchId]);
  const records = useMemo(
    () =>
      isDoctor || isStaff
        ? []
        : isWardRoomBed
          ? wardPricing.data
          : isIpdPricing
            ? ipdPricing.data
            : isRadiologyPricing
              ? radiologyPricing.data
              : isLaboratoryPricing
                ? laboratoryPricing.data
                : isDoctorFees
                  ? doctorFees.data
                  : localRecords[active] || [],
    [
      isDoctor,
      isStaff,
      isWardRoomBed,
      wardPricing.data,
      isIpdPricing,
      ipdPricing.data,
      isRadiologyPricing,
      radiologyPricing.data,
      isLaboratoryPricing,
      laboratoryPricing.data,
      isDoctorFees,
      doctorFees.data,
      localRecords,
      active,
    ]
  );
  const moduleComponents = pricingComponentsByModule[active];
  const filtered = useMemo(() => {
    const matches = records.filter((item) => {
      const matchesText = `${item.name} ${item.code} ${item.category}`
        .toLowerCase()
        .includes(query.toLowerCase());
      return matchesText && (filter === 'All' || item.status === filter);
    });
    if (!isWardRoomBed) return matches;

    const matchedWardIds = new Set(
      matches
        .map((item) => (item.kind === 'IPD_WARD' ? item.serviceId : item.wardId))
        .filter(Boolean)
    );
    const matchedRoomIds = new Set(
      matches.filter((item) => item.kind === 'IPD_ROOM').map((item) => item.serviceId)
    );
    const ancestorRoomIds = new Set(
      matches
        .filter((item) => item.kind === 'IPD_BED')
        .map((item) => item.roomId)
        .filter(Boolean)
    );
    const directlyMatchedWardIds = new Set(
      matches.filter((item) => item.kind === 'IPD_WARD').map((item) => item.serviceId)
    );
    return records.filter((item) => {
      if (item.kind === 'IPD_WARD') return matchedWardIds.has(item.serviceId);
      if (item.kind === 'IPD_ROOM') {
        return (
          matches.includes(item) ||
          ancestorRoomIds.has(item.serviceId) ||
          (directlyMatchedWardIds.has(item.wardId) && (filter === 'All' || item.status === filter))
        );
      }
      if (item.kind === 'IPD_BED') {
        return (
          matches.includes(item) ||
          (matchedRoomIds.has(item.roomId) && (filter === 'All' || item.status === filter)) ||
          (directlyMatchedWardIds.has(item.wardId) && (filter === 'All' || item.status === filter))
        );
      }
      return matches.includes(item);
    });
  }, [records, query, filter, isWardRoomBed]);
  const priced = isWardRoomBed
    ? records.filter((item) => item.kind === 'IPD_BED' && item.pricingReadiness === 'PRICE_READY')
        .length
    : records.filter((item) => item.status === 'Priced').length;
  const unpriced = isWardRoomBed
    ? records.filter((item) => item.kind === 'IPD_BED' && item.pricingReadiness === 'PRICE_PENDING')
        .length
    : records.filter((item) => item.status === 'Unpriced').length;
  const filterCounts = {
    All: records.length,
    Priced: records.filter((item) => item.status === 'Priced').length,
    Unpriced: records.filter((item) => item.status === 'Unpriced').length,
    Inactive: records.filter((item) => item.status === 'Inactive').length,
  };
  const wardRoomBedCounts = isWardRoomBed
    ? {
        wards: records.filter((item) => item.kind === 'IPD_WARD').length,
        rooms: records.filter((item) => item.kind === 'IPD_ROOM').length,
        beds: records.filter((item) => item.kind === 'IPD_BED').length,
      }
    : null;
  const pageIcon = modules.find((item) => item.key === active)?.icon ?? FlaskConical;
  const Icon = pageIcon;
  const PricingTable = moduleComponents?.Table;
  const PricingForm = moduleComponents?.Form;
  const PricingDetails = moduleComponents?.Details;
  const validPrice =
    price !== '' &&
    Number.isFinite(Number(price)) &&
    (isWardRoomBed ? Number(price) >= 0 : Number(price) > 0) &&
    (!isDoctorFees ||
      (followUpPrice !== '' &&
        Number.isFinite(Number(followUpPrice)) &&
        Number(followUpPrice) > 0 &&
        followUpValidityDays !== '' &&
        Number.isInteger(Number(followUpValidityDays)) &&
        Number(followUpValidityDays) >= 0 &&
        Number(followUpValidityDays) <= 3650 &&
        followUpEffective !== ''));
  const formatPrice = (value, record) => {
    if (isWardRoomBed && record?.currencyCode && value != null) {
      return new Intl.NumberFormat('en-IN', {
        style: 'currency',
        currency: record.currencyCode,
      }).format(value);
    }
    return currency(value);
  };

  const openManage = (record) => {
    setSelected(record);
    setPrice(record.price?.toString() ?? '');
    setFollowUpPrice(record.followUpFee?.toString() ?? '');
    setFollowUpValidityDays(String(record.followUpValidityDays ?? 7));
    setCategoryPricing(Boolean(record.categoryPricing));
    const nowPlusBuffer = Date.now() + 5 * 60 * 1000;
    const afterScheduledPrice = record.scheduledFrom
      ? new Date(record.scheduledFrom).getTime() + 5 * 60 * 1000
      : nowPlusBuffer;
    setEffective(
      isWardRoomBed
        ? getLocalDateTimeValue(Math.max(nowPlusBuffer, afterScheduledPrice))
        : isLiveServicePricing
          ? getLocalDateTimeValue(nowPlusBuffer)
          : '2026-11-20'
    );
    setFollowUpEffective(
      isLiveServicePricing
        ? getLocalDateTimeValue(
            Math.max(
              nowPlusBuffer,
              record.followUpEffectiveFrom
                ? new Date(record.followUpEffectiveFrom).getTime() + 5 * 60 * 1000
                : nowPlusBuffer
            )
          )
        : getLocalDateTimeValue(nowPlusBuffer)
    );
    setEffectiveTo(
      record.newEffectiveTo ? getLocalDateTimeValue(new Date(record.newEffectiveTo).getTime()) : ''
    );
    setFollowUpEffectiveTo(
      record.followUpEffectiveTo
        ? getLocalDateTimeValue(new Date(record.followUpEffectiveTo).getTime())
        : ''
    );
    setReason('');
    setConfirmed(false);
    setRequestError('');
    setPreviewOperationId('');
    setDraftOperationId('');
    setModal('manage');
  };
  const closeDialog = () => {
    setModal(null);
    setSelected(null);
    setDraftOperationId('');
  };
  const closeRecordMenu = () => {
    setRowMenuAnchor(null);
    setRowMenuRecord(null);
  };
  const openRecordMenu = (event, record) => {
    setRowMenuAnchor(event.currentTarget);
    setRowMenuRecord(record);
  };
  const openSavedDrafts = async () => {
    setSavedDraftsOpen(true);
    setSavedDraftsLoading(true);
    setRequestError('');
    try {
      await doctorFees.loadDrafts();
    } catch (draftError) {
      setRequestError(draftError.message || 'Saved drafts could not be loaded.');
    } finally {
      setSavedDraftsLoading(false);
    }
  };
  const resumeDraft = async (operationId) => {
    setRequestError('');
    try {
      const draft = await doctorFees.getDraft(operationId);
      if (draft.rows?.length !== 1) {
        throw new Error('This draft contains multiple doctors and cannot be edited in this form.');
      }
      const row = draft.rows[0];
      const doctor = doctorFees.data.find(
        (item) => item.doctorId === row.doctorId && item.branchId === row.branchId
      );
      if (!doctor) throw new Error('The draft doctor is not assigned to the selected branch.');
      setSelected({ ...doctor, baseVersionId: row.baseVersionId });
      setPrice(String(row.newFee));
      setFollowUpPrice(String(row.followUpFee));
      setFollowUpValidityDays(String(row.followUpValidityDays));
      setEffective(getLocalDateTimeValue(new Date(row.effectiveFrom).getTime()));
      setEffectiveTo(
        row.newEffectiveTo ? getLocalDateTimeValue(new Date(row.newEffectiveTo).getTime()) : ''
      );
      setFollowUpEffective(getLocalDateTimeValue(new Date(row.followUpEffectiveFrom).getTime()));
      setFollowUpEffectiveTo(
        row.followUpEffectiveTo
          ? getLocalDateTimeValue(new Date(row.followUpEffectiveTo).getTime())
          : ''
      );
      setReason(row.reason || '');
      setPreviewOperationId('');
      setDraftOperationId(draft.operationId);
      setConfirmed(false);
      setSavedDraftsOpen(false);
      setModal('manage');
    } catch (draftError) {
      setRequestError(draftError.message || 'The draft could not be reopened.');
    }
  };
  const saveAsDraft = async () => {
    if (!previewOperationId) return;
    setRequestLoading(true);
    setRequestError('');
    try {
      await doctorFees.getDraft(previewOperationId);
      await doctorFees.loadDrafts();
      setSavedDraftsOpen(true);
      setModal(null);
      setSelected(null);
      setDraftOperationId('');
      setSavedMessage(`${selected?.name || 'Doctor fee'} draft saved.`);
      setTimeout(() => setSavedMessage(''), 4000);
    } catch (draftError) {
      setRequestError(draftError.message || 'The draft could not be saved.');
    } finally {
      setRequestLoading(false);
    }
  };
  const deactivateFuturePrice = async (versionId) => {
    setRequestLoading(true);
    setRequestError('');
    try {
      await doctorFees.deactivate(versionId);
      await doctorFees.refresh();
      if (selected) await openHistory(selected);
      setSavedMessage('Future consultation pricing deactivated.');
      setTimeout(() => setSavedMessage(''), 4000);
    } catch (deactivationError) {
      setRequestError(deactivationError.message || 'Future pricing could not be deactivated.');
    } finally {
      setRequestLoading(false);
    }
  };
  const savePrice = async () => {
    if (!selected || !validPrice || !confirmed) return;
    if (isLiveServicePricing) {
      if (!previewOperationId) {
        setRequestError('Review the price with the server before publishing it.');
        return;
      }
      setRequestLoading(true);
      setRequestError('');
      try {
        const livePricing = isIpdPricing
          ? ipdPricing
          : isRadiologyPricing
            ? radiologyPricing
            : isLaboratoryPricing
              ? laboratoryPricing
              : doctorFees;
        await livePricing.publish(previewOperationId);
        setModal(null);
        setSelected(null);
        setDraftOperationId('');
        setSavedMessage(`${selected.name} pricing published successfully.`);
        setTimeout(() => setSavedMessage(''), 4000);
        await livePricing.refresh();
        if (isDoctorFees) await doctorFees.loadDrafts();
      } catch (saveError) {
        setRequestError(saveError.message || 'Price publication failed.');
      } finally {
        setRequestLoading(false);
      }
      return;
    }
    if (isWardRoomBed) {
      if (!previewOperationId) {
        setRequestError('Review the price with the server before publishing it.');
        return;
      }
      setRequestLoading(true);
      setRequestError('');
      try {
        await wardPricing.publish(previewOperationId);
        setModal(null);
        setSelected(null);
        setSavedMessage(`${selected.name} pricing published successfully.`);
        setTimeout(() => setSavedMessage(''), 4000);
        try {
          await wardPricing.refresh();
        } catch (refreshError) {
          setRequestError(
            `Price was published, but the catalog could not be refreshed: ${refreshError.message}`
          );
        }
      } catch (saveError) {
        setRequestError(saveError.message || 'Price publication failed.');
      } finally {
        setRequestLoading(false);
      }
      return;
    }
    setLocalRecords((current) => ({
      ...current,
      [active]: current[active].map((item) =>
        item.code === selected.code
          ? {
              ...item,
              price: Number(price),
              status: 'Priced',
              version: `V${Number((item.version || 'V0').slice(1)) + 1}`,
            }
          : item
      ),
    }));
    setSavedMessage(`${selected.name} pricing updated in this prototype.`);
    setModal(null);
    setSelected(null);
    setTimeout(() => setSavedMessage(''), 4000);
  };
  const reviewPrice = async () => {
    if (!selected || !validPrice || !effective || (isDoctorFees && !followUpEffective)) return;
    if (isLiveServicePricing) {
      if (!reason.trim()) {
        setRequestError('Enter a reason for this price change.');
        return;
      }
      setRequestLoading(true);
      setRequestError('');
      try {
        const effectiveFrom = new Date(effective).toISOString();
        let preview;
        if (isIpdPricing) {
          preview = await ipdPricing.preview({
            mode: selected.baseVersionId ? 'REVISION' : 'INITIAL',
            rows: [
              {
                kind: 'IPD_PACKAGE',
                serviceId: selected.serviceId,
                branchId: pricingBranchId,
                price: Number(price),
                effectiveFrom,
                reason: reason.trim(),
                baseVersionId: selected.baseVersionId,
                definitionVersionId: selected.definitionVersionId,
              },
            ],
          });
        } else if (isRadiologyPricing) {
          preview = await radiologyPricing.preview({
            mode: selected.baseVersionId ? 'REVISION' : 'INITIAL',
            adjustment: 'EXACT',
            rows: [
              {
                procedureId: selected.procedureId,
                branchId: pricingBranchId,
                amount: Number(price),
                overridePrice: Number(price),
                effectiveFrom,
                reason: reason.trim(),
                baseVersionId: selected.baseVersionId,
              },
            ],
          });
        } else if (isLaboratoryPricing) {
          preview = await laboratoryPricing.preview([
            {
              testId: selected.testId,
              branchId: pricingBranchId,
              price: Number(price),
              sellingPrice: Number(price),
              mrp: null,
              effectiveFrom,
              reason: reason.trim(),
              baseVersionId: selected.baseVersionId,
            },
          ]);
        } else {
          const batch = {
            mode: selected.baseVersionId ? 'REVISION' : 'INITIAL',
            rows: [
              {
                doctorId: selected.doctorId,
                branchId: pricingBranchId,
                newFee: Number(price),
                followUpFee: Number(followUpPrice),
                followUpValidityDays: Number(followUpValidityDays),
                followUpEffectiveFrom: new Date(followUpEffective).toISOString(),
                followUpEffectiveTo: followUpEffectiveTo
                  ? new Date(followUpEffectiveTo).toISOString()
                  : null,
                effectiveFrom,
                newEffectiveTo: effectiveTo ? new Date(effectiveTo).toISOString() : null,
                reason: reason.trim(),
                baseVersionId: selected.baseVersionId,
              },
            ],
          };
          preview = draftOperationId
            ? await doctorFees.updateDraft(draftOperationId, batch)
            : await doctorFees.preview(batch);
          if (!preview.valid) {
            throw new Error(
              preview.rows?.flatMap((row) => row.errors || []).join(' ') ||
                'The doctor fee draft was not valid.'
            );
          }
        }
        setPreviewOperationId(preview.operationId);
        setModal('review');
      } catch (previewError) {
        setRequestError(previewError.message || 'Price preview failed.');
      } finally {
        setRequestLoading(false);
      }
      return;
    }
    if (!isWardRoomBed) {
      setModal('review');
      return;
    }
    if (!reason.trim()) {
      setRequestError('Enter a reason for this price change.');
      return;
    }
    setRequestLoading(true);
    setRequestError('');
    try {
      const baseVersionId = categoryPricing
        ? selected.categoryBaseVersionId
        : selected.baseVersionId;
      const preview = await wardPricing.preview({
        mode: baseVersionId ? 'REVISION' : 'INITIAL',
        rows: [
          {
            kind: selected.kind,
            serviceId: selected.serviceId,
            branchId: wardPricing.branchId,
            price: Number(price),
            effectiveFrom: new Date(effective).toISOString(),
            reason: reason.trim(),
            baseVersionId,
            definitionVersionId: selected.definitionVersionId,
            applyToCategory: categoryPricing,
            categoryKey: categoryPricing ? selected.categoryKey : null,
          },
        ],
      });
      setPreviewOperationId(preview.operationId);
      setModal('review');
    } catch (previewError) {
      setRequestError(previewError.message || 'Price preview failed.');
    } finally {
      setRequestLoading(false);
    }
  };
  const openHistory = async (record) => {
    setSelected(record);
    setModal('history');
    setRequestError('');
    setHistoryEntries([]);
    if (isLiveServicePricing) {
      setHistoryLoading(true);
      try {
        const livePricing = isIpdPricing
          ? ipdPricing
          : isRadiologyPricing
            ? radiologyPricing
            : isLaboratoryPricing
              ? laboratoryPricing
              : doctorFees;
        const entries = await livePricing.history(record);
        setHistoryEntries(
          entries.map((entry) => ({
            id: entry.id,
            version: entry.version_number == null ? null : `V${entry.version_number}`,
            status:
              (entry.derived_status || entry.temporal_status) === 'SCHEDULED'
                ? 'Scheduled'
                : (entry.derived_status || entry.temporal_status) === 'ACTIVE'
                  ? 'Current'
                  : (entry.derived_status || entry.temporal_status) === 'INACTIVE'
                    ? 'Inactive'
                    : 'Published',
            consultationType: entry.consultation_type,
            newEffectiveFrom: entry.new_effective_from || entry.effective_from,
            followUpEffectiveFrom: entry.follow_up_effective_from || entry.effective_from,
            newEffectiveTo: entry.new_effective_to,
            followUpEffectiveTo: entry.follow_up_effective_to,
            price: formatPrice(Number(entry.price ?? entry.selling_price ?? entry.amount), {
              currencyCode: entry.currency_code,
            }),
            effectiveDate: entry.effective_from
              ? `New: ${entry.new_effective_from ? new Date(entry.new_effective_from).toLocaleString('en-IN') : new Date(entry.effective_from).toLocaleString('en-IN')} · Follow-up: ${entry.follow_up_effective_from ? new Date(entry.follow_up_effective_from).toLocaleString('en-IN') : new Date(entry.effective_from).toLocaleString('en-IN')}`
              : 'Effective date unavailable',
            reason: `${entry.change_reason || 'No reason provided.'}${
              entry.follow_up_validity_days == null
                ? ''
                : ` · Follow-up validity: ${entry.follow_up_validity_days} calendar days`
            }`,
            current: (entry.derived_status || entry.temporal_status) === 'ACTIVE',
          }))
        );
      } catch (historyError) {
        setRequestError(historyError.message || 'Price history could not be loaded.');
      } finally {
        setHistoryLoading(false);
      }
      return;
    }
    if (!isWardRoomBed) return;

    setHistoryLoading(true);
    try {
      const entries = await wardPricing.history(record);
      setHistoryEntries(
        entries.map((entry) => {
          const current =
            entry.id === record.currentVersionId ||
            record.historyTargets?.some((target) => target.currentVersionId === entry.id);
          const scheduled = entry.temporal_status === 'SCHEDULED';
          return {
            id: entry.id,
            version: `V${entry.version_number}`,
            status: scheduled ? 'Scheduled' : current ? 'Current' : 'Historical',
            price: formatPrice(Number(entry.price), { currencyCode: entry.currency_code }),
            effectiveDate: `Effective ${new Date(entry.effective_from).toLocaleString('en-IN')}`,
            reason: [entry.sourceName, entry.change_reason || 'No reason provided.']
              .filter(Boolean)
              .join(' · '),
            current,
          };
        })
      );
    } catch (historyError) {
      setRequestError(historyError.message || 'Price history could not be loaded.');
    } finally {
      setHistoryLoading(false);
    }
  };
  const selectModule = (key) => {
    closeRecordMenu();
    setQuery('');
    setFilter('All');
    setSelected(null);
    setModal(null);
    setRequestError('');
    setPreviewOperationId('');
    setMobileNav(false);
    navigate(HOSPITAL_OWNER_MODULE_PATHS[key]);
  };
  const renderRecordRow = (
    item,
    {
      isWardSummary = false,
      isChild = false,
      depth = 0,
      unassigned = false,
      expanded = false,
      onToggle,
    } = {}
  ) => (
    <tr
      key={item.code}
      className={isChild ? `record-child-row record-depth-row-${depth}` : undefined}
    >
      <td>
        <div className={`record-name${isChild ? ` record-name-child record-depth-${depth}` : ''}`}>
          {isWardSummary && (item.roomCount > 0 || item.bedCount > 0) && (
            <button
              type="button"
              className="record-expand"
              aria-label={`${expanded ? 'Collapse' : 'Expand'} rooms and beds for ${item.name}`}
              aria-expanded={expanded}
              onClick={onToggle}
            >
              <ChevronRight size={14} />
            </button>
          )}
          <div className="record-avatar">
            {active === 'Doctor fees' ? <UserRound size={17} /> : <Icon size={17} />}
          </div>
          <div>
            <b>{item.name}</b>
            {!isWardRoomBed && <span>{item.code}</span>}
            {isWardRoomBed && item.kind === 'IPD_BED' && <span>{item.code}</span>}
            {unassigned && <span className="record-warning">Room association unavailable</span>}
            {item.kind === 'IPD_WARD' && (
              <span className="record-counts">
                Rooms - {item.roomCount ?? 0} · Beds - {item.bedCount ?? 0}
              </span>
            )}
            {item.kind === 'IPD_ROOM' && item.bedCount > 0 && (
              <span className="record-counts">Beds - {item.bedCount}</span>
            )}
          </div>
        </div>
      </td>
      <td>{item.category}</td>
      <td>
        <span className="unit-label">{item.unit}</span>
      </td>
      <td>
        <strong
          className={
            item.priceLabel ? 'price-coverage-label' : item.price == null ? 'no-price' : ''
          }
        >
          {item.priceLabel || formatPrice(item.price, item)}
        </strong>
        {item.pricingRuleLabel && (
          <small className="pricing-rule-label">{item.pricingRuleLabel}</small>
        )}
      </td>
      <td>
        <div className="record-status-stack">
          {isWardRoomBed && item.operationalStatus && (
            <span className="operational-status">{item.operationalStatus}</span>
          )}
          <PricingStatus
            status={
              isWardRoomBed && item.kind === 'IPD_BED' && item.pricingReadiness
                ? item.pricingReadiness
                : item.status
            }
          />
        </div>
      </td>
      <td>
        {item.version ? (
          <span className="version-tag">{item.version}</span>
        ) : (
          <span className="muted-dash">—</span>
        )}
      </td>
      <td>
        <div className="row-actions">
          <button
            className="more-action"
            onClick={(event) => openRecordMenu(event, item)}
            aria-haspopup="menu"
            aria-expanded={rowMenuRecord?.code === item.code}
            aria-label={`Actions for ${item.name}`}
          >
            <MoreVertIcon fontSize="small" />
          </button>
        </div>
      </td>
    </tr>
  );

  return (
    <main className="hms-shell">
      <aside className={`sidebar ${mobileNav ? 'sidebar-open' : ''}`}>
        <div className="brand">
          <div className="brand-mark">
            <HeartPulse size={20} />
          </div>
          <div>
            <b>
              Care<span>point</span>
            </b>
            <small>HOSPITAL MANAGEMENT</small>
          </div>
          <button
            className="mobile-close"
            onClick={() => setMobileNav(false)}
            aria-label="Close menu"
          >
            <X size={18} />
          </button>
        </div>
        <div className="hospital-switch">
          <div className="hospital-symbol">
            <Building2 size={17} />
          </div>
          <div>
            <strong>Northstar Medical</strong>
            <span>Owner workspace</span>
          </div>
          <ChevronDown size={15} />
        </div>
        <nav className="sidebar-navigation" aria-label="Hospital owner navigation">
          <div className="nav-label">WORKSPACE</div>
          <button className="nav-item" onClick={() => selectModule('Doctor monitoring')}>
            <LayoutDashboard size={17} />
            Dashboard
          </button>
          <button
            className={`nav-item ${active === 'Doctor monitoring' ? 'nav-active' : ''}`}
            onClick={() => selectModule('Doctor monitoring')}
            aria-current={active === 'Doctor monitoring' ? 'page' : undefined}
          >
            <Users size={17} />
            Doctor Management
          </button>
          <button
            className={`nav-item ${active === 'Staff management' ? 'nav-active' : ''}`}
            onClick={() => selectModule('Staff management')}
            aria-current={active === 'Staff management' ? 'page' : undefined}
          >
            <UsersRound size={17} />
            Staff Management
          </button>
          {hasSessionPermission('HOSPITAL_OWNER', 'PATIENT_REFUND_VIEW') && (
            <button
              className="nav-item"
              onClick={() => {
                setMobileNav(false);
                navigate(`${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.refundHistory}`);
              }}
            >
              <ClipboardList size={17} />
              <span>Refund History</span>
            </button>
          )}
          <div className="nav-label nav-label-spaced">SERVICES & PRICING</div>
          {modules
            .filter((item) => item.group === 'SERVICES & PRICING')
            .map(({ key, icon: ItemIcon }) => (
              <button
                key={key}
                className={`nav-item ${active === key ? 'nav-active' : ''}`}
                onClick={() => selectModule(key)}
                aria-current={active === key ? 'page' : undefined}
              >
                <ItemIcon size={17} />
                <span>{key}</span>
              </button>
            ))}
          <div className="nav-label nav-label-spaced">ACCOUNT</div>
          <button
            className={`nav-item ${active === 'Hospital settings' ? 'nav-active' : ''}`}
            onClick={() => selectModule('Hospital settings')}
            aria-current={active === 'Hospital settings' ? 'page' : undefined}
          >
            <Settings2 size={17} />
            Hospital Settings
          </button>
        </nav>
        <div className="sidebar-help">
          <div className="help-icon">
            <CircleHelp size={17} />
          </div>
          <div>
            <b>Need a hand?</b>
            <span>Visit the help center</span>
          </div>
          <ChevronRight size={15} />
        </div>
      </aside>
      {mobileNav && (
        <button
          className="nav-backdrop"
          onClick={() => setMobileNav(false)}
          aria-label="Close navigation"
        />
      )}
      <section className="main-area">
        <header className="topbar">
          <button
            className="menu-button"
            onClick={() => setMobileNav(true)}
            aria-label="Open navigation"
          >
            <Menu size={19} />
          </button>
          <div className="top-search">
            <Search size={16} />
            <input aria-label="Search workspace" placeholder="Search anything..." />
            <kbd>⌘ K</kbd>
          </div>
          <div className="topbar-right">
            <span className="environment-pill">
              <span />
              Production environment
            </span>
            <button className="icon-button" aria-label="Notifications">
              <Bell size={18} />
              <i />
            </button>
            <HospitalLogoutControl role="HOSPITAL_OWNER" />
            <div className="avatar avatar-owner top-avatar">AK</div>
          </div>
        </header>
        <div className="page-content">
          <div className="page-heading">
            <div>
              <div className="breadcrumb">
                <span>Hospital Owner</span>
                <ChevronRight />
                <span>
                  {active === 'Doctor monitoring'
                    ? 'Doctor Management'
                    : isStaff
                      ? 'Staff & teams'
                      : 'Services Price Management'}
                </span>
                <ChevronRight />
                <b>{titles[active]}</b>
              </div>
              <div className="title-line">
                <div className="title-icon">
                  <Icon size={21} />
                </div>
                <div>
                  <h1>{titles[active]}</h1>
                  <p>
                    {isHospitalSettings
                      ? 'Configure hospital-wide billing policies and IPD settings.'
                      : isDoctor
                        ? 'Read-only overview of your clinical team and daily operations.'
                        : isStaff
                          ? 'Read-only directory of staff profiles and branch assignments.'
                          : `Manage branch-specific ${titles[active].toLowerCase()} and review price history.`}
                  </p>
                </div>
              </div>
            </div>
            {!isHospitalSettings && (
              <div className="heading-actions">
                <label className="branch-picker">
                  <Building2 size={15} />
                  {isWardRoomBed ? (
                    <select
                      value={wardPricing.branchId}
                      disabled={wardPricing.branchesLoading || !wardPricing.branches.length}
                      onChange={(event) => {
                        wardPricing.setBranchId(event.target.value);
                        setSelected(null);
                        setModal(null);
                      }}
                      aria-label="Select branch"
                    >
                      {wardPricing.branches.length ? (
                        wardPricing.branches.map((item) => (
                          <option key={item.id} value={item.id}>
                            {item.name}
                          </option>
                        ))
                      ) : (
                        <option value="">
                          {wardPricing.branchesLoading
                            ? 'Loading branches…'
                            : 'No branches available'}
                        </option>
                      )}
                    </select>
                  ) : isLiveServicePricing ? (
                    <select
                      value={pricingBranchId}
                      disabled={pricingBranchesLoading || !pricingBranches.length}
                      onChange={(event) => {
                        setPricingBranchId(event.target.value);
                        setSelected(null);
                        setModal(null);
                      }}
                      aria-label="Select branch"
                    >
                      {pricingBranches.length ? (
                        pricingBranches.map((item) => (
                          <option key={item.id} value={item.id}>
                            {item.name}
                          </option>
                        ))
                      ) : (
                        <option value="">
                          {pricingBranchesLoading ? 'Loading branches…' : 'No branches available'}
                        </option>
                      )}
                    </select>
                  ) : isDoctor || isStaff ? (
                    <select
                      value={managementBranchId}
                      disabled={managementLoading || !managementBranches.length}
                      onChange={(event) => {
                        const selectedBranch = managementBranches.find(
                          (item) => item.id === event.target.value
                        );
                        setManagementBranchId(event.target.value);
                        setBranch(selectedBranch?.name || 'Main Branch');
                      }}
                      aria-label="Select branch"
                    >
                      {managementBranches.length ? (
                        managementBranches.map((item) => (
                          <option key={item.id} value={item.id}>
                            {item.name}
                          </option>
                        ))
                      ) : (
                        <option value="">
                          {managementLoading ? 'Loading branches…' : 'No branches available'}
                        </option>
                      )}
                    </select>
                  ) : (
                    <select
                      value={branch}
                      onChange={(event) => setBranch(event.target.value)}
                      aria-label="Select branch"
                    >
                      <option>Main Branch</option>
                      <option>Westside Branch</option>
                      <option>City Center Branch</option>
                    </select>
                  )}
                  <ChevronDown size={14} />
                </label>
              </div>
            )}
          </div>

          {isHospitalSettings ? (
            <HospitalSettingsPanel organizationId={ownerOrganizationId} />
          ) : isDoctor ? (
            <>
              <OwnerPlanRecommendations />
              <OwnerAdminInvitations organizationId={ownerOrganizationId} branch={mainBranch} />
              <DoctorMonitoring
                branch={branch}
                liveDoctors={doctorManagement.data?.doctors || []}
                liveLoading={doctorManagement.loading}
                profileTab={profileTab}
                setProfileTab={setProfileTab}
              />
            </>
          ) : isStaff ? (
            <OwnerStaffManagement
              branch={branch}
              branches={managementBranches}
              liveStaff={staffRows}
              liveLoading={managementLoading}
              error={staffError}
            />
          ) : (
            <>
              {(requestError ||
                (isWardRoomBed && wardPricing.error) ||
                (isIpdPricing && ipdPricing.error)) && (
                <div className="warning-callout" role="alert">
                  {requestError || wardPricing.error?.message || ipdPricing.error?.message}
                  {(isWardRoomBed || isIpdPricing) && (
                    <button
                      className="secondary-button"
                      onClick={async () => {
                        try {
                          if (isWardRoomBed) {
                            if (wardPricing.branches.length) await wardPricing.refresh();
                            else await wardPricing.refreshBranches();
                          } else {
                            await ipdPricing.refresh();
                          }
                          setRequestError('');
                        } catch (refreshError) {
                          setRequestError(refreshError.message);
                        }
                      }}
                    >
                      Retry
                    </button>
                  )}
                </div>
              )}
              {savedMessage && (
                <div className="toast-success">
                  <Check size={16} />
                  {savedMessage}
                  <button onClick={() => setSavedMessage('')} aria-label="Dismiss">
                    <X size={15} />
                  </button>
                </div>
              )}
              {!isWardRoomBed && !isIpdPricing && (
                <PricingStats
                  cards={[
                    {
                      icon: Icon,
                      label:
                        active === 'Doctor fees'
                          ? 'Total Doctors'
                          : active === 'IPD pricing'
                            ? 'Total Packages'
                            : active === 'Radiology pricing'
                              ? 'Total Procedures'
                              : 'Total Tests',
                      value: String(records.length).padStart(2, '0'),
                      note: `Across ${branchLabel}`,
                      tone: 'blue',
                    },
                    {
                      icon: Check,
                      label: 'Priced',
                      value: String(priced).padStart(2, '0'),
                      note: `${Math.round((priced / Math.max(records.length, 1)) * 100)}% of active records`,
                      tone: 'green',
                      trend: true,
                    },
                    {
                      icon: Clock3,
                      label: 'Unpriced',
                      value: String(unpriced).padStart(2, '0'),
                      note: 'Needs price configuration',
                      tone: 'orange',
                    },
                  ]}
                />
              )}
              {!isWardRoomBed && !isIpdPricing && (
                <>
                  <section className="panel records-panel">
                    <div className="panel-header">
                      <div>
                        <h2>
                          {active === 'Doctor fees'
                            ? 'Assigned doctors'
                            : active === 'IPD pricing'
                              ? 'IPD packages'
                              : active === 'Ward / room / bed'
                                ? 'Wards, rooms & beds'
                                : active === 'Radiology pricing'
                                  ? 'Radiology procedures'
                                  : 'Laboratory tests'}
                        </h2>
                        <p>Records and current prices for {branchLabel}</p>
                      </div>
                      <div className="panel-tools">
                        {isDoctorFees && (
                          <button
                            type="button"
                            className="secondary-button"
                            onClick={openSavedDrafts}
                          >
                            Saved drafts
                          </button>
                        )}
                        <div className="table-search">
                          <Search size={16} />
                          <PricingSearch
                            value={query}
                            onChange={setQuery}
                            placeholder="Search name, code, category..."
                          />
                          <kbd>/</kbd>
                        </div>
                      </div>
                    </div>
                    <div className="filter-row">
                      <PricingFilters value={filter} onChange={setFilter} counts={filterCounts} />
                      <div className="view-toggle">
                        <button className="view-selected" aria-label="List view">
                          <ClipboardList size={15} />
                        </button>
                        <button aria-label="Grid view">
                          <LayoutDashboard size={15} />
                        </button>
                      </div>
                    </div>
                    <div className="table-scroll">
                      {isWardRoomBed && wardCatalogLoading && (
                        <div className="empty-state" role="status">
                          Loading live ward, room, and bed pricing…
                        </div>
                      )}
                      {isWardRoomBed && !wardCatalogLoading && !wardPricing.branches.length && (
                        <div className="empty-state" role="status">
                          No branches are available for this hospital.
                        </div>
                      )}
                      {isLiveServicePricing &&
                        (pricingBranchesLoading ||
                          (isIpdPricing && ipdPricing.loading) ||
                          (isRadiologyPricing && radiologyPricing.loading) ||
                          (isLaboratoryPricing && laboratoryPricing.loading) ||
                          (isDoctorFees && doctorFees.loading)) && (
                          <div className="empty-state" role="status">
                            Loading live service pricing…
                          </div>
                        )}
                      <table>
                        <thead>
                          <tr>
                            <th>
                              {isWardRoomBed ? 'WARD / ROOM / BED' : moduleComponents.recordLabel}
                            </th>
                            <th>CATEGORY</th>
                            <th>{isWardRoomBed ? 'BILLING UNIT' : 'UNIT'}</th>
                            <th>{isWardRoomBed ? 'APPLICABLE PRICE / RULE' : 'CURRENT PRICE'}</th>
                            <th>{isWardRoomBed ? 'OPERATION / PRICE READINESS' : 'STATUS'}</th>
                            <th>VERSION</th>
                            <th />
                          </tr>
                        </thead>
                        <PricingTable records={filtered} renderRow={renderRecordRow} />
                      </table>
                      {!wardCatalogLoading && filtered.length === 0 && (
                        <div className="empty-state">
                          <Search size={24} />
                          <b>No records found</b>
                          <span>Try a different search or status filter.</span>
                        </div>
                      )}
                    </div>
                    <div className="table-footer">
                      {isWardRoomBed ? (
                        <span>
                          {filtered.length} inventory records ·{' '}
                          {filtered.filter((item) => item.kind === 'IPD_WARD').length} Wards ·{' '}
                          {filtered.filter((item) => item.kind === 'IPD_ROOM').length} Rooms ·{' '}
                          {filtered.filter((item) => item.kind === 'IPD_BED').length} Beds · expand
                          a Ward to view (one tariff applies: Bed, then Room, then Ward)
                        </span>
                      ) : (
                        <span>
                          Showing{' '}
                          <b>
                            {filtered.length ? 1 : 0}–{filtered.length}
                          </b>{' '}
                          of <b>{records.length}</b> records
                        </span>
                      )}
                      <div className="pagination">
                        <button disabled aria-label="Previous page">
                          <ChevronLeft size={16} />
                        </button>
                        <button className="page-current">1</button>
                        <button disabled aria-label="Next page">
                          <ChevronRight size={16} />
                        </button>
                      </div>
                    </div>
                  </section>
                  <div className="bottom-note">
                    <ShieldCheck size={15} />
                    <span>
                      Pricing changes create a new version. Previous history and historical bills
                      remain unchanged.
                    </span>
                    <button>
                      Learn more <ChevronRight size={14} />
                    </button>
                  </div>
                </>
              )}
              {isWardRoomBed && (
                <>
                  {!wardPricing.branches.length && !wardCatalogLoading ? (
                    <div className="empty-state" role="status">
                      No branches are available for this hospital.
                    </div>
                  ) : (
                    <CarePointWardPricing
                      data={wardPricing.data}
                      loading={wardCatalogLoading}
                      branchName={branchLabel}
                      onDetails={(record) => {
                        setSelected(record);
                        setModal('details');
                      }}
                      onHistory={openHistory}
                      onManage={openManage}
                    />
                  )}
                </>
              )}
              {isIpdPricing && (
                <CarePointIpdPricing
                  data={ipdPricing.data}
                  loading={pricingBranchesLoading || ipdPricing.loading}
                  branchName={branchLabel}
                  onHistory={openHistory}
                  onManage={openManage}
                />
              )}
            </>
          )}
        </div>
      </section>

      {modal === 'details' && selected && (
        <div className="modal-backdrop" onClick={closeDialog}>
          <section className="dialog details-dialog" onClick={(event) => event.stopPropagation()}>
            <div className="dialog-head">
              <div>
                <span className="eyebrow">RECORD DETAILS</span>
                <h2>{selected.name}</h2>
                <p>
                  {isWardRoomBed ? selected.category : `${selected.code} · ${selected.category}`}
                </p>
              </div>
              <button className="icon-button" onClick={closeDialog} aria-label="Close details">
                <X size={18} />
              </button>
            </div>
            <PricingDetails record={selected} branch={branchLabel} formatPrice={formatPrice} />
            {selected.details && (
              <div className="detail-callout">
                <FileClock size={16} />
                {selected.details}
              </div>
            )}
            {selected.status === 'Inactive' && (
              <div className="warning-callout">
                This record is inactive. Contact Hospital Admin before configuring new pricing.
              </div>
            )}
            <div className="dialog-actions">
              <button className="secondary-button" onClick={() => openHistory(selected)}>
                View price history
              </button>
              {selected.status !== 'Inactive' && (
                <button className="primary-button" onClick={() => openManage(selected)}>
                  Manage price
                </button>
              )}
            </div>
          </section>
        </div>
      )}
      {modal && modal !== 'review' && modal !== 'details' && selected && (
        <div className="modal-backdrop" onClick={closeDialog}>
          <section
            className={`dialog${(isWardRoomBed || isIpdPricing) && modal === 'history' ? ' pricing-history-dialog' : ''}`}
            onClick={(event) => event.stopPropagation()}
          >
            <div className="dialog-head">
              <div>
                <span className="eyebrow">
                  {modal === 'history'
                    ? isWardRoomBed || isIpdPricing
                      ? 'PRICING HISTORY'
                      : 'VERSION TIMELINE'
                    : 'PRICE CONFIGURATION'}
                </span>
                <h2>{modal === 'history' ? 'Price history' : 'Manage price'}</h2>
                <p>
                  {selected.name} · {selected.code} · {branchLabel}
                </p>
              </div>
              <button className="icon-button" onClick={closeDialog} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            {modal === 'history' && (isWardRoomBed || isIpdPricing) && (
              <div className="pricing-history-content">
                <h3>RECORD DETAILS</h3>
                <div className="pricing-history-record">
                  <div>
                    <span>
                      {isIpdPricing
                        ? 'IPD package'
                        : selected.kind === 'IPD_BED'
                          ? 'Bed'
                          : selected.kind === 'IPD_ROOM'
                            ? 'Room'
                            : 'Ward'}
                    </span>
                    <b>
                      {selected.name} · {selected.code}
                    </b>
                  </div>
                  <div>
                    <span>{isIpdPricing ? 'Category' : 'Ward / room'}</span>
                    <b>
                      {isIpdPricing
                        ? selected.category || '—'
                        : [
                            selected.wardName,
                            selected.roomNumber ? `Room ${selected.roomNumber}` : null,
                          ]
                            .filter(Boolean)
                            .join(' / ') || '—'}
                    </b>
                  </div>
                  <div>
                    <span>Status</span>
                    <b>
                      {(selected.operationalStatus || selected.status || '—')
                        .toLowerCase()
                        .replace(/(^|[\s_])\S/g, (letter) => letter.toUpperCase())
                        .replace(/_/g, ' ')}
                    </b>
                  </div>
                  <div>
                    <span>Current price</span>
                    <b>{formatPrice(selected.price, selected)}</b>
                  </div>
                </div>
                <h3 className="pricing-history-timeline-title">VERSION TIMELINE</h3>
              </div>
            )}
            {modal === 'history' ? (
              isWardRoomBed || isLiveServicePricing ? (
                <>
                  {requestError && (
                    <div className="warning-callout" role="alert">
                      {requestError}
                    </div>
                  )}
                  {historyLoading ? (
                    <div role="status">Loading price history…</div>
                  ) : historyEntries.length ? (
                    isWardRoomBed || isIpdPricing ? (
                      <div className="pricing-history-timeline">
                        {historyEntries.map((entry, index) => (
                          <article className="pricing-history-entry" key={entry.id}>
                            <span
                              className={entry.current ? 'timeline-dot current' : 'timeline-dot'}
                            />
                            <div>
                              <div className="pricing-history-entry-heading">
                                <b>
                                  Version {entry.version?.replace(/^V/, '') || index + 1}
                                  {entry.current ? ' · Latest' : ''}
                                  {entry.status === 'Scheduled' ? ' · Scheduled' : ''}
                                </b>
                                <strong>{entry.price}</strong>
                              </div>
                              <span>{entry.effectiveDate}</span>
                              <p>Reason: {entry.reason}</p>
                            </div>
                          </article>
                        ))}
                      </div>
                    ) : isDoctorFees ? (
                      <div className="pricing-history-timeline">
                        {historyEntries.map((entry, index) => {
                          const hasFuturePrice = [
                            entry.newEffectiveFrom,
                            entry.followUpEffectiveFrom,
                          ].some((value) => value && new Date(value).getTime() > Date.now());
                          return (
                            <article className="pricing-history-entry" key={entry.id}>
                              <span
                                className={entry.current ? 'timeline-dot current' : 'timeline-dot'}
                              />
                              <div>
                                <div className="pricing-history-entry-heading">
                                  <b>
                                    Version {entry.version?.replace(/^V/, '') || index + 1} ·{' '}
                                    {entry.status}
                                  </b>
                                  <strong>{entry.price}</strong>
                                </div>
                                <span>{entry.effectiveDate}</span>
                                <p>Reason: {entry.reason}</p>
                                {hasFuturePrice && entry.status !== 'Inactive' && (
                                  <button
                                    type="button"
                                    className="secondary-button"
                                    disabled={requestLoading}
                                    onClick={() => deactivateFuturePrice(entry.id)}
                                  >
                                    Deactivate future pricing
                                  </button>
                                )}
                              </div>
                            </article>
                          );
                        })}
                      </div>
                    ) : (
                      <PricingHistory entries={historyEntries} />
                    )
                  ) : (
                    !requestError && (
                      <div
                        className={
                          isWardRoomBed || isIpdPricing ? 'pricing-history-empty' : 'empty-state'
                        }
                      >
                        No published prices yet.
                      </div>
                    )
                  )}
                </>
              ) : (
                <PricingHistory
                  entries={[
                    {
                      id: 'current',
                      version: selected.version || 'Current version',
                      status: selected.status,
                      price: currency(selected.price),
                      effectiveDate: `Effective ${effectiveDate()}`,
                      reason: reason || 'Price configuration',
                      current: true,
                    },
                    {
                      id: 'previous',
                      version: selected.version
                        ? `V${Math.max(Number(selected.version.slice(1)) - 1, 1)}`
                        : 'No previous version',
                      status: 'Historical',
                      variant: 'muted',
                      price: selected.price ? currency(Math.round(selected.price * 0.92)) : '—',
                      effectiveDate: 'Previous period',
                      reason: 'Earlier configuration retained for audit.',
                    },
                  ]}
                  disclaimer="Prototype timeline: example historical entry, not connected to saved backend records."
                />
              )
            ) : (
              <>
                <div className="price-summary">
                  <span>Current price</span>
                  <b>{formatPrice(selected.price, selected)}</b>
                  <span>New price</span>
                  <b className="new-price">
                    {formatPrice(price !== '' ? Number(price) : null, selected)}
                  </b>
                </div>
                <PricingForm
                  price={price}
                  followUpPrice={isDoctorFees ? followUpPrice : undefined}
                  followUpValidityDays={isDoctorFees ? followUpValidityDays : undefined}
                  effective={effective}
                  effectiveTo={isDoctorFees ? effectiveTo : undefined}
                  followUpEffective={isDoctorFees ? followUpEffective : undefined}
                  followUpEffectiveTo={isDoctorFees ? followUpEffectiveTo : undefined}
                  reason={reason}
                  unit={selected.unit}
                  requiredReason={isWardRoomBed || isLiveServicePricing}
                  effectiveType={isWardRoomBed || isLiveServicePricing ? 'datetime-local' : 'date'}
                  minPrice={isWardRoomBed || isLiveServicePricing ? 0 : 1}
                  onPriceChange={(value) => {
                    setPrice(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onFollowUpPriceChange={(value) => {
                    setFollowUpPrice(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onFollowUpValidityDaysChange={(value) => {
                    setFollowUpValidityDays(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onEffectiveChange={(value) => {
                    setEffective(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onEffectiveToChange={(value) => {
                    setEffectiveTo(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onFollowUpEffectiveChange={(value) => {
                    setFollowUpEffective(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onFollowUpEffectiveToChange={(value) => {
                    setFollowUpEffectiveTo(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                  onReasonChange={(value) => {
                    setReason(value);
                    setPreviewOperationId('');
                    setRequestError('');
                  }}
                />
                {isWardRoomBed &&
                  ['IPD_BED', 'IPD_ROOM'].includes(selected.kind) &&
                  selected.categoryKey && (
                    <label className="category-pricing-option">
                      <input
                        type="checkbox"
                        checked={categoryPricing}
                        onChange={(event) => {
                          setCategoryPricing(event.target.checked);
                          setPreviewOperationId('');
                          setRequestError('');
                        }}
                      />
                      <span>
                        {selected.kind === 'IPD_BED'
                          ? `Apply to matching ${selected.category} beds in ${selected.roomCategory || 'the selected'} Room Category in ${selected.wardName || 'this ward'}, including future beds`
                          : `Apply to matching ${selected.category} rooms in ${selected.wardName || 'this ward'}`}
                      </span>
                    </label>
                  )}
                {requestError && (
                  <div className="warning-callout" role="alert">
                    {requestError}
                  </div>
                )}
                <div className="dialog-actions">
                  <button className="secondary-button" onClick={closeDialog}>
                    Cancel
                  </button>
                  <button
                    className="primary-button"
                    disabled={!validPrice || !effective || requestLoading}
                    onClick={reviewPrice}
                  >
                    {requestLoading ? 'Reviewing…' : 'Review price'} <ChevronRight size={15} />
                  </button>
                </div>
              </>
            )}
            {modal === 'history' && (isWardRoomBed || isIpdPricing) && (
              <div className="pricing-history-footer">
                <button className="secondary-button" onClick={closeDialog}>
                  Close
                </button>
              </div>
            )}
          </section>
        </div>
      )}
      {modal === 'review' && selected && (
        <PricingConfirmDialog
          open
          eyebrow="REVIEW PRICE CHANGE"
          title="Review new price"
          subtitle={`${selected.name} · ${selected.code} · ${branchLabel}`}
          onCancel={() => setModal('manage')}
          onConfirm={savePrice}
          onSaveDraft={isDoctorFees ? saveAsDraft : undefined}
          confirmIcon={<Check size={15} />}
          confirmLabel="Confirm & save"
          cancelLabel="Back to edit"
          confirmDisabled={
            !confirmed ||
            !validPrice ||
            requestLoading ||
            ((isWardRoomBed || isLiveServicePricing) && !previewOperationId)
          }
        >
          <div className="price-summary">
            <span>Current price</span>
            <b>{formatPrice(selected.price, selected)}</b>
            <span>New price</span>
            <b className="new-price">
              {formatPrice(price !== '' ? Number(price) : null, selected)}
            </b>
          </div>
          <div className="review-block">
            <Detail
              label="Effective from"
              value={new Date(isWardRoomBed ? effective : `${effective}T12:00:00`).toLocaleString(
                'en-IN',
                {
                  day: '2-digit',
                  month: 'short',
                  year: 'numeric',
                  ...(isWardRoomBed ? { hour: '2-digit', minute: '2-digit' } : {}),
                }
              )}
            />
            {isDoctorFees && (
              <Detail
                label="Follow-up effective from"
                value={new Date(followUpEffective).toLocaleString('en-IN')}
              />
            )}
            {isDoctorFees && effectiveTo && (
              <Detail
                label="New consultation effective to"
                value={new Date(effectiveTo).toLocaleString('en-IN')}
              />
            )}
            {isDoctorFees && followUpEffectiveTo && (
              <Detail
                label="Follow-up effective to"
                value={new Date(followUpEffectiveTo).toLocaleString('en-IN')}
              />
            )}
            <Detail
              label="Price difference"
              value={
                selected.price == null
                  ? 'Initial price'
                  : formatPrice(Number(price) - selected.price, selected)
              }
            />
            <Detail label="Reason" value={reason || 'Not provided'} />
            {isDoctorFees && (
              <Detail label="Follow-up validity" value={`${followUpValidityDays} calendar days`} />
            )}
            {categoryPricing && (
              <Detail
                label="Pricing scope"
                value={
                  selected.kind === 'IPD_BED'
                    ? `Branch: ${branchLabel} · Ward: ${selected.wardName || 'this ward'} · Room Category: ${selected.roomCategory || 'Unknown'} · Bed Type: ${selected.category}`
                    : `All ${selected.category} rooms in ${selected.wardName || 'this ward'}`
                }
              />
            )}
            <label className="confirmation">
              <input
                type="checkbox"
                checked={confirmed}
                onChange={(event) => setConfirmed(event.target.checked)}
              />
              I have reviewed and confirm these pricing details.
            </label>
          </div>
          {requestError && (
            <div className="warning-callout" role="alert">
              {requestError}
            </div>
          )}
        </PricingConfirmDialog>
      )}
      {savedDraftsOpen && (
        <div className="modal-backdrop" onClick={() => setSavedDraftsOpen(false)}>
          <section
            className="dialog saved-drafts-dialog"
            role="dialog"
            aria-modal="true"
            aria-label="Saved doctor fee drafts"
            onClick={(event) => event.stopPropagation()}
          >
            <div className="dialog-head">
              <div>
                <span className="eyebrow">DOCTOR CONSULTATION FEES</span>
                <h2>Saved drafts</h2>
                <p>Resume an unpublished pricing change for an authorized branch.</p>
              </div>
              <button
                type="button"
                className="icon-button"
                aria-label="Close saved drafts"
                onClick={() => setSavedDraftsOpen(false)}
              >
                <X size={18} />
              </button>
            </div>
            {requestError && (
              <div className="warning-callout" role="alert">
                {requestError}
              </div>
            )}
            {savedDraftsLoading ? (
              <div role="status">Loading saved drafts…</div>
            ) : doctorFees.drafts.length ? (
              <div className="saved-draft-list">
                {doctorFees.drafts.map((draft) => {
                  const row = draft.rows?.[0];
                  const doctor = doctorFees.data.find(
                    (item) => item.doctorId === row?.doctorId && item.branchId === row?.branchId
                  );
                  const draftBranch = pricingBranches.find((item) => item.id === row?.branchId);
                  return (
                    <article className="saved-draft-row" key={draft.operationId}>
                      <div>
                        <b>{doctor?.name || 'Doctor pricing'}</b>
                        <span>
                          {draftBranch?.name || 'Branch'} · {draft.rows?.length || 0} doctor(s)
                        </span>
                        <small>Saved {new Date(draft.createdAt).toLocaleString('en-IN')}</small>
                      </div>
                      <button
                        type="button"
                        className="primary-button"
                        onClick={() => resumeDraft(draft.operationId)}
                      >
                        Resume
                      </button>
                    </article>
                  );
                })}
              </div>
            ) : (
              <div className="empty-state">No unpublished doctor pricing drafts.</div>
            )}
          </section>
        </div>
      )}
      <MuiMenu
        anchorEl={rowMenuAnchor}
        open={Boolean(rowMenuAnchor)}
        onClose={closeRecordMenu}
        slotProps={{
          paper: {
            sx: {
              maxHeight: 'calc(100vh - 32px)',
              overflowY: 'auto',
              bgcolor: '#141d2a',
              color: '#e6eaf1',
              border: '1px solid #344256',
            },
          },
          list: { sx: { py: 0.5 } },
        }}
      >
        {rowMenuRecord &&
          [
            !isIpdPricing ? (
              <MenuItem
                key="details"
                onClick={() => {
                  const record = rowMenuRecord;
                  closeRecordMenu();
                  setSelected(record);
                  setModal('details');
                }}
              >
                Details
              </MenuItem>
            ) : null,
            rowMenuRecord.status !== 'Inactive' ? (
              <MenuItem
                key="manage"
                onClick={() => {
                  const record = rowMenuRecord;
                  closeRecordMenu();
                  openManage(record);
                }}
              >
                {rowMenuRecord.status === 'Unpriced' ? 'Set price' : 'Manage'}
              </MenuItem>
            ) : null,
            <MenuItem
              key="history"
              onClick={() => {
                const record = rowMenuRecord;
                closeRecordMenu();
                openHistory(record);
              }}
            >
              View price history
            </MenuItem>,
          ].filter(Boolean)}
      </MuiMenu>
    </main>
  );
}

function effectiveDate() {
  return '20 Nov 2026';
}
function getLocalDateTimeValue(timestamp) {
  const date = new Date(timestamp);
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset());
  return date.toISOString().slice(0, 16);
}
function Detail({ label, value }) {
  return (
    <div className="detail-item">
      <span>{label}</span>
      <b>{value}</b>
    </div>
  );
}
