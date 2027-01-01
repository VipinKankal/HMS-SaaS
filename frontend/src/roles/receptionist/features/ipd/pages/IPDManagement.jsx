import '../styles/IPDManagement.css';

import { useMemo, useState, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  Plus,
  LogOut,
  Search,
  BedDouble,
  Building2,
  ShieldCheck,
  ChevronDown,
  ArrowLeftRight,
} from 'lucide-react';

import IPDTransferForm from '../forms/IPDTransferForm';
import IPDAdmissionForm from '../forms/IPDAdmissionForm';
import IPDDischargeForm from '../forms/IPDDischargeForm';
import { getSessionManager } from '../../../../../services/sessionManager';
import { ipdPricingApi } from '../../../../hospital-owner/services/api/services-pricing/ipdPricingApi';
import { listIpdPackages } from '../../../../hospital-admin/features/clinical-config/services/ipdPackageApi';
import {
  listRooms,
  listWards,
} from '../../../../hospital-admin/features/ward-room-bed/services/wardRoomBedApi';
import {
  fetchAllBeds,
  fetchPatient,
  fetchAllAdmissions,
  fetchBedTransferHistory,
  fetchActiveBedAssignment,
} from '../services/ipdApi';

const INITIAL_BEDS = [
  { id: '101-A', room: '101', ward: 'North Medical', type: 'Private', status: 'Occupied' },
  { id: '101-B', room: '101', ward: 'North Medical', type: 'Semi-private', status: 'Occupied' },
  { id: '102-A', room: '102', ward: 'North Medical', type: 'General', status: 'Available' },
  { id: '102-B', room: '102', ward: 'North Medical', type: 'General', status: 'Available' },
  { id: '201-A', room: '201', ward: 'South Surgical', type: 'Private', status: 'Occupied' },
  { id: '201-B', room: '201', ward: 'South Surgical', type: 'Semi-private', status: 'Available' },
  { id: '202-A', room: '202', ward: 'South Surgical', type: 'General', status: 'Occupied' },
  { id: '202-B', room: '202', ward: 'South Surgical', type: 'General', status: 'Available' },
  { id: '301-A', room: '301', ward: 'Critical Care', type: 'ICU', status: 'Occupied' },
  { id: '301-B', room: '301', ward: 'Critical Care', type: 'ICU', status: 'Occupied' },
  { id: '302-A', room: '302', ward: 'Critical Care', type: 'Step-down', status: 'Available' },
  { id: '302-B', room: '302', ward: 'Critical Care', type: 'Step-down', status: 'Available' },
];

const INITIAL_ADMISSIONS = [
  {
    id: 'IPD-260142',
    uhid: 'CP-10482',
    patientName: 'Aarav Sharma',
    initials: 'AS',
    age: 34,
    sex: 'Male',
    diagnosis: 'Acute appendicitis',
    ward: 'South Surgical',
    room: '201',
    bedId: '201-A',
    admittedAt: 'Today, 08:42 AM',
    balance: 16400,
    status: 'Admitted',
  },
  {
    id: 'IPD-260141',
    uhid: 'CP-10375',
    patientName: 'Meera Patel',
    initials: 'MP',
    age: 29,
    sex: 'Female',
    diagnosis: 'Post-operative observation',
    ward: 'South Surgical',
    room: '202',
    bedId: '202-A',
    admittedAt: 'Today, 07:18 AM',
    balance: 0,
    status: 'Admitted',
  },
  {
    id: 'IPD-260138',
    uhid: 'CP-10129',
    patientName: 'Kabir Reddy',
    initials: 'KR',
    age: 52,
    sex: 'Male',
    diagnosis: 'Community-acquired pneumonia',
    ward: 'North Medical',
    room: '101',
    bedId: '101-A',
    admittedAt: 'Yesterday, 05:25 PM',
    balance: 21800,
    status: 'Admitted',
  },
  {
    id: 'IPD-260135',
    uhid: 'CP-09841',
    patientName: 'Diya Nair',
    initials: 'DN',
    age: 41,
    sex: 'Female',
    diagnosis: 'Dehydration',
    ward: 'North Medical',
    room: '101',
    bedId: '101-B',
    admittedAt: 'Yesterday, 03:06 PM',
    balance: 0,
    status: 'Admitted',
  },
  {
    id: 'IPD-260131',
    uhid: 'CP-09604',
    patientName: 'Ishaan Gupta',
    initials: 'IG',
    age: 61,
    sex: 'Male',
    diagnosis: 'Acute coronary syndrome',
    ward: 'Critical Care',
    room: '301',
    bedId: '301-A',
    admittedAt: '12 Dec, 11:34 PM',
    balance: 29500,
    status: 'Admitted',
  },
  {
    id: 'IPD-260127',
    uhid: 'CP-09112',
    patientName: 'Ananya Iyer',
    initials: 'AI',
    age: 47,
    sex: 'Female',
    diagnosis: 'Sepsis - monitoring',
    ward: 'Critical Care',
    room: '301',
    bedId: '301-B',
    admittedAt: '12 Dec, 08:17 PM',
    balance: 0,
    status: 'Admitted',
  },
];

const DEMO_STORAGE_KEY = 'hms-ipd-demo-v1';
const EMPTY_DEMO_STATE = {
  beds: INITIAL_BEDS,
  admissions: INITIAL_ADMISSIONS,
  discharges: [],
};

function BedTransferIndicator({ hasTransfers }) {
  if (!hasTransfers) return null;
  return (
    <span
      className="ipd-transfer-indicator"
      role="img"
      aria-label="Bed transfer recorded"
      title="Bed transfer recorded"
    >
      <ArrowLeftRight size={13} aria-hidden="true" />
    </span>
  );
}

function isNonEmptyString(value) {
  return typeof value === 'string' && value.length > 0;
}

function isAdmissionRecord(record, statuses) {
  return (
    record &&
    isNonEmptyString(record.id) &&
    isNonEmptyString(record.uhid) &&
    isNonEmptyString(record.patientName) &&
    isNonEmptyString(record.initials) &&
    Number.isFinite(record.age) &&
    record.age >= 0 &&
    record.age <= 120 &&
    isNonEmptyString(record.sex) &&
    isNonEmptyString(record.diagnosis) &&
    isNonEmptyString(record.ward) &&
    isNonEmptyString(record.room) &&
    isNonEmptyString(record.bedId) &&
    isNonEmptyString(record.admittedAt) &&
    Number.isFinite(record.balance) &&
    record.balance >= 0 &&
    statuses.includes(record.status) &&
    (record.dischargeNote === undefined || typeof record.dischargeNote === 'string')
  );
}

function isValidDemoState(value) {
  if (
    !value ||
    value.version !== 1 ||
    !Array.isArray(value.beds) ||
    value.beds.length === 0 ||
    !Array.isArray(value.admissions) ||
    !Array.isArray(value.discharges)
  ) {
    return false;
  }

  const bedIds = new Set();
  for (const bed of value.beds) {
    if (
      !bed ||
      !isNonEmptyString(bed.id) ||
      !isNonEmptyString(bed.room) ||
      !isNonEmptyString(bed.ward) ||
      !isNonEmptyString(bed.type) ||
      !['Available', 'Occupied'].includes(bed.status) ||
      bedIds.has(bed.id)
    ) {
      return false;
    }
    bedIds.add(bed.id);
  }

  const occupiedBedIds = new Set();
  const admissionIds = new Set();
  for (const admission of value.admissions) {
    if (
      !isAdmissionRecord(admission, ['Admitted', 'Discharge Draft']) ||
      admissionIds.has(admission.id)
    ) {
      return false;
    }
    const bed = value.beds.find((candidate) => candidate.id === admission.bedId);
    if (
      !bed ||
      bed.status !== 'Occupied' ||
      bed.ward !== admission.ward ||
      bed.room !== admission.room ||
      occupiedBedIds.has(admission.bedId)
    ) {
      return false;
    }
    admissionIds.add(admission.id);
    occupiedBedIds.add(admission.bedId);
  }

  if (value.beds.some((bed) => (bed.status === 'Occupied') !== occupiedBedIds.has(bed.id))) {
    return false;
  }

  const dischargeIds = new Set();
  for (const discharge of value.discharges) {
    if (
      !isAdmissionRecord(discharge, ['Discharged']) ||
      !isNonEmptyString(discharge.dischargedAt) ||
      !bedIds.has(discharge.bedId) ||
      admissionIds.has(discharge.id) ||
      dischargeIds.has(discharge.id)
    ) {
      return false;
    }
    dischargeIds.add(discharge.id);
  }
  return true;
}

function loadDemoState() {
  try {
    const stored = sessionStorage.getItem(DEMO_STORAGE_KEY);
    if (!stored) return EMPTY_DEMO_STATE;

    const parsed = JSON.parse(stored);
    if (isValidDemoState(parsed)) {
      return {
        beds: parsed.beds,
        admissions: parsed.admissions,
        discharges: parsed.discharges,
      };
    }
    console.warn('Ignoring invalid IPD demo data in session storage.');
  } catch (error) {
    console.warn('Unable to restore IPD demo data from session storage.', error);
  }
  return EMPTY_DEMO_STATE;
}

function patientDisplayName(patient) {
  return [patient.firstName, patient.middleName, patient.lastName]
    .filter((part) => typeof part === 'string' && part.trim())
    .join(' ');
}

function formatCensusDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? '—'
    : date.toLocaleString('en-IN', {
        timeZone: 'Asia/Kolkata',
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hour12: true,
      });
}

export function IPDManagement({
  sessionRole,
  canAdmit = false,
  canAssignBed = false,
  canTransfer = false,
  canDischarge = false,
  canViewDischarges = false,
  canViewPatientIdentifiers = false,
  onToast = () => {},
  onOpenBilling,
} = {}) {
  const location = useLocation();
  const navigate = useNavigate();
  const [demoState, setDemoState] = useState(loadDemoState);
  const [censusData, setCensusData] = useState(null);
  const [censusLoading, setCensusLoading] = useState(true);
  const [censusError, setCensusError] = useState('');
  const [censusReloadKey, setCensusReloadKey] = useState(0);
  const [dischargedAdmissions, setDischargedAdmissions] = useState([]);
  const [dischargedTotalElements, setDischargedTotalElements] = useState(0);
  const [dischargesLoading, setDischargesLoading] = useState(false);
  const [dischargesError, setDischargesError] = useState('');
  const [packages, setPackages] = useState([]);
  const [packagesLoading, setPackagesLoading] = useState(false);
  const [packagesError, setPackagesError] = useState('');
  const [packagePrices, setPackagePrices] = useState(new Map());

  // Tabs & Filters
  const requestedTab = new URLSearchParams(location.search).get('ipdSection');
  const mayTransfer =
    canTransfer && (sessionRole === 'HOSPITAL_ADMIN' || sessionRole === 'RECEPTIONIST');
  const mayCreateAdmission =
    canAdmit &&
    canAssignBed &&
    (sessionRole === 'HOSPITAL_ADMIN' || sessionRole === 'RECEPTIONIST');
  const mayViewAdmissions = mayCreateAdmission || mayTransfer || canDischarge;
  const mayViewDischarges = canViewDischarges;
  const mainTab =
    requestedTab === 'admissions' && mayViewAdmissions
      ? 'admissions'
      : requestedTab === 'discharges' && mayViewDischarges
        ? 'discharges'
        : 'census';
  const [censusSubTab, setCensusSubTab] = useState(
    ['wards', 'rooms', 'beds', 'packages'].includes(
      new URLSearchParams(location.search).get('censusSubTab')
    )
      ? new URLSearchParams(location.search).get('censusSubTab')
      : 'beds'
  );
  const [searchQuery, setSearchQuery] = useState('');
  const [wardFilter, setWardFilter] = useState('all');
  const [roomCategoryFilter, setRoomCategoryFilter] = useState('all');
  const [bedStatusFilter, setBedStatusFilter] = useState('ALL');

  useEffect(() => {
    try {
      sessionStorage.setItem(DEMO_STORAGE_KEY, JSON.stringify({ version: 1, ...demoState }));
    } catch (error) {
      console.error('Unable to save IPD demo data to session storage.', error);
    }
  }, [demoState]);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setCensusData(null);
    setCensusLoading(true);
    setCensusError('');

    async function loadCensus() {
      try {
        const [bedPage, admissionPage, wards, rooms] = await Promise.all([
          fetchAllBeds(sessionRole, { signal: controller.signal }),
          fetchAllAdmissions(sessionRole, 'ADMITTED', { signal: controller.signal }),
          listWards(sessionRole),
          listRooms(sessionRole),
        ]);
        const patientIds = [
          ...new Set(
            admissionPage.content.map((admission) => {
              if (!admission.patientId) {
                throw new Error('An admitted patient record is missing its patient ID.');
              }
              return admission.patientId;
            })
          ),
        ];
        const [patientEntries, assignmentEntries, transferHistoryEntries] = await Promise.all([
          canViewPatientIdentifiers
            ? Promise.all(
                patientIds.map(async (patientId) => [
                  patientId,
                  await fetchPatient(patientId, sessionRole, { signal: controller.signal }),
                ])
              )
            : Promise.resolve([]),
          Promise.all(
            admissionPage.content.map(async (admission) => [
              admission.id,
              await fetchActiveBedAssignment(admission.id, sessionRole, {
                signal: controller.signal,
              }),
            ])
          ),
          Promise.all(
            admissionPage.content.map(async (admission) => [
              admission.id,
              await fetchBedTransferHistory(admission.id, sessionRole, {
                signal: controller.signal,
              }),
            ])
          ),
        ]);
        const patientsById = new Map(patientEntries);
        const assignmentsByAdmissionId = new Map(assignmentEntries);
        const transferHistoryByAdmissionId = new Map(transferHistoryEntries);
        const enrichedAdmissions = admissionPage.content.map((admission) => {
          const patient = patientsById.get(admission.patientId);
          return {
            ...admission,
            patientName: canViewPatientIdentifiers
              ? patientDisplayName(patient || {}) || 'Name unavailable'
              : 'Restricted',
            uhid: canViewPatientIdentifiers ? patient?.uhid : null,
            assignment: assignmentsByAdmissionId.get(admission.id) || null,
            hasBedTransfers: transferHistoryByAdmissionId.get(admission.id).length > 0,
          };
        });

        if (!active) return;
        setCensusData({
          beds: bedPage.content,
          bedTotalElements: bedPage.totalElements,
          admissions: enrichedAdmissions,
          admissionTotalElements: admissionPage.totalElements,
          wards,
          rooms,
        });
      } catch (error) {
        if (active) setCensusError(error.message || 'The IPD census could not be loaded.');
      } finally {
        if (active) setCensusLoading(false);
      }
    }

    loadCensus();
    return () => {
      active = false;
      controller.abort();
    };
  }, [sessionRole, canViewPatientIdentifiers, censusReloadKey]);

  useEffect(() => {
    if (mainTab !== 'census' || censusSubTab !== 'packages') return undefined;
    let active = true;
    setPackagesLoading(true);
    setPackagesError('');
    listIpdPackages({ status: 'ALL' })
      .then(async (rows) => {
        if (!active) return;
        const sessionAuth = getSessionManager('RECEPTIONIST').getAuth();
        const branchId = sessionAuth?.branches?.[0]?.id || sessionAuth?.user?.branchId;
        if (!branchId) {
          setPackages([]);
          setPackagePrices(new Map());
          return;
        }
        try {
          const pricedRows = await ipdPricingApi.list(branchId);
          const prices = new Map(
            pricedRows
              .filter((item) => item.price != null && Number.isFinite(Number(item.price)))
              .map((item) => [item.id, Number(item.price)])
          );
          setPackagePrices(prices);
          setPackages(rows.filter((item) => prices.has(item.id)));
        } catch {
          setPackages([]);
          setPackagePrices(new Map());
        }
      })
      .catch((failure) => {
        if (active) {
          setPackages([]);
          setPackagesError(
            failure instanceof Error ? failure.message : 'IPD packages could not be loaded.'
          );
        }
      })
      .finally(() => {
        if (active) setPackagesLoading(false);
      });
    return () => {
      active = false;
    };
  }, [mainTab, censusSubTab]);

  useEffect(() => {
    if (mainTab !== 'discharges') return undefined;
    let active = true;
    const controller = new AbortController();
    setDischargedAdmissions([]);
    setDischargedTotalElements(0);
    setDischargesLoading(true);
    setDischargesError('');

    async function loadDischargedAdmissions() {
      try {
        const page = await fetchAllAdmissions(sessionRole, 'DISCHARGED', {
          signal: controller.signal,
        });
        const patientIds = [
          ...new Set(
            page.content.map((admission) => {
              if (!admission.patientId) {
                throw new Error('A discharged admission is missing its patient ID.');
              }
              return admission.patientId;
            })
          ),
        ];
        const [patientEntries, transferHistoryEntries] = await Promise.all([
          canViewPatientIdentifiers
            ? Promise.all(
                patientIds.map(async (patientId) => [
                  patientId,
                  await fetchPatient(patientId, sessionRole, { signal: controller.signal }),
                ])
              )
            : Promise.resolve([]),
          Promise.all(
            page.content.map(async (admission) => [
              admission.id,
              await fetchBedTransferHistory(admission.id, sessionRole, {
                signal: controller.signal,
              }),
            ])
          ),
        ]);
        const patientsById = new Map(patientEntries);
        const transferHistoryByAdmissionId = new Map(transferHistoryEntries);
        const rows = page.content.map((admission) => {
          const patient = patientsById.get(admission.patientId);
          const name = canViewPatientIdentifiers
            ? patientDisplayName(patient || {}) || 'Name unavailable'
            : 'Restricted';
          return {
            ...admission,
            patientName: name,
            uhid: canViewPatientIdentifiers ? patient?.uhid : null,
            hasBedTransfers: transferHistoryByAdmissionId.get(admission.id).length > 0,
            initials:
              name === 'Restricted'
                ? '—'
                : name
                    .split(/\s+/)
                    .map((part) => part[0])
                    .join('')
                    .slice(0, 2)
                    .toUpperCase(),
          };
        });
        if (!active) return;
        setDischargedAdmissions(rows);
        setDischargedTotalElements(page.totalElements);
      } catch (error) {
        if (active)
          setDischargesError(error.message || 'Discharged admissions could not be loaded.');
      } finally {
        if (active) setDischargesLoading(false);
      }
    }

    loadDischargedAdmissions();
    return () => {
      active = false;
      controller.abort();
    };
  }, [mainTab, censusReloadKey, sessionRole, canViewPatientIdentifiers]);

  const selectMainTab = (tab) => {
    const params = new URLSearchParams(location.search);
    if (params.get('ipdSection') !== tab) {
      params.set('ipdSection', tab);
      navigate({
        pathname: location.pathname,
        search: `?${params.toString()}`,
        hash: location.hash,
      });
    }
    setSearchQuery('');
  };

  // Modal States
  const [showAdmissionModal, setShowAdmissionModal] = useState(false);
  const [transferTarget, setTransferTarget] = useState(null);
  const [dischargeTarget, setDischargeTarget] = useState(null);

  const handleAdmissionCreated = () => {
    setShowAdmissionModal(false);
    setCensusReloadKey((key) => key + 1);
  };

  const handleTransferCompleted = () => {
    setCensusReloadKey((key) => key + 1);
  };

  const handleDischargeCompleted = () => {
    setDischargeTarget(null);
    setCensusReloadKey((key) => key + 1);
  };

  const censusBeds = useMemo(() => {
    if (!censusData) return [];
    const wardsById = new Map(censusData.wards.map((ward) => [ward.id, ward]));
    const roomsById = new Map(censusData.rooms.map((room) => [room.id, room]));
    const admissionsByBedId = new Map(
      censusData.admissions
        .filter((admission) => admission.assignment?.bedId)
        .map((admission) => [admission.assignment.bedId, admission])
    );

    return censusData.beds.map((bed) => {
      const ward = wardsById.get(bed.wardId);
      const room = roomsById.get(bed.roomId);
      return {
        ...bed,
        bedNumber: bed.bedNumber || bed.id,
        wardName: ward?.name || bed.wardName || '—',
        roomNumber: room?.roomNumber || bed.roomNumber || '—',
        roomCategory: room?.roomType || room?.type || '—',
        admission: admissionsByBedId.get(bed.id) || null,
      };
    });
  }, [censusData]);

  const filteredBeds = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return censusBeds.filter((bed) => {
      if (wardFilter !== 'all' && bed.wardId !== wardFilter) return false;
      if (
        roomCategoryFilter !== 'all' &&
        bed.roomCategory.toLowerCase() !== roomCategoryFilter.toLowerCase()
      )
        return false;
      if (bedStatusFilter !== 'ALL' && String(bed.status).toUpperCase() !== bedStatusFilter)
        return false;
      if (!query) return true;
      const admission = bed.admission;
      return [
        bed.bedNumber,
        bed.status,
        bed.wardName,
        bed.roomNumber,
        bed.roomCategory,
        admission?.patientName,
        canViewPatientIdentifiers ? admission?.uhid : '',
        admission?.admissionNumber,
        admission?.id,
      ].some((value) =>
        String(value ?? '')
          .toLowerCase()
          .includes(query)
      );
    });
  }, [
    censusBeds,
    wardFilter,
    roomCategoryFilter,
    bedStatusFilter,
    searchQuery,
    canViewPatientIdentifiers,
  ]);

  const roomsData = useMemo(() => {
    if (!censusData) return [];
    const query = searchQuery.trim().toLowerCase();
    return censusData.rooms.flatMap((room) => {
      const ward = censusData.wards.find((item) => item.id === room.wardId);
      const wardName = ward?.name || '—';
      const roomCategory = room.roomType || room.type || '—';
      const roomBeds = filteredBeds.filter((bed) => bed.roomId === room.id);
      const matchesSearch =
        !query ||
        [room.roomNumber, roomCategory, wardName].some((value) =>
          String(value ?? '')
            .toLowerCase()
            .includes(query)
        ) ||
        roomBeds.length > 0;
      if (
        (wardFilter !== 'all' && room.wardId !== wardFilter) ||
        (roomCategoryFilter !== 'all' &&
          roomCategory.toLowerCase() !== roomCategoryFilter.toLowerCase()) ||
        (bedStatusFilter !== 'ALL' && roomBeds.length === 0) ||
        !matchesSearch
      )
        return [];
      return [
        {
          id: room.id,
          wardId: room.wardId,
          roomNumber: room.roomNumber,
          wardName,
          roomCategory,
          status: room.status,
          total: roomBeds.length,
          occupied: roomBeds.filter((bed) => String(bed.status).toUpperCase() === 'OCCUPIED')
            .length,
          available: roomBeds.filter((bed) => String(bed.status).toUpperCase() === 'AVAILABLE')
            .length,
        },
      ];
    });
  }, [censusData, filteredBeds, wardFilter, roomCategoryFilter, bedStatusFilter, searchQuery]);

  const wardsData = useMemo(() => {
    if (!censusData) return [];
    const query = searchQuery.trim().toLowerCase();
    return censusData.wards.flatMap((ward) => {
      const wardBeds = filteredBeds.filter((bed) => bed.wardId === ward.id);
      const wardRooms = roomsData.filter((room) => room.wardId === ward.id);
      const matchesSearch =
        !query ||
        ward.name.toLowerCase().includes(query) ||
        wardRooms.length > 0 ||
        wardBeds.length > 0;
      if (
        (wardFilter !== 'all' && ward.id !== wardFilter) ||
        (bedStatusFilter !== 'ALL' && wardBeds.length === 0) ||
        !matchesSearch
      )
        return [];
      const occupied = wardBeds.filter(
        (bed) => String(bed.status).toUpperCase() === 'OCCUPIED'
      ).length;
      const available = wardBeds.filter(
        (bed) => String(bed.status).toUpperCase() === 'AVAILABLE'
      ).length;
      return [
        {
          id: ward.id,
          ward: ward.name,
          type: ward.wardType || ward.type || '—',
          roomCount: wardRooms.length,
          total: wardBeds.length,
          occupied,
          available,
          occupancy: wardBeds.length ? Math.round((occupied / wardBeds.length) * 100) : 0,
        },
      ];
    });
  }, [censusData, filteredBeds, roomsData, wardFilter, bedStatusFilter, searchQuery]);

  const admissionRows = useMemo(() => {
    if (!censusData) return [];
    const bedsById = new Map(censusData.beds.map((bed) => [bed.id, bed]));
    const wardsById = new Map(censusData.wards.map((ward) => [ward.id, ward]));
    const roomsById = new Map(censusData.rooms.map((room) => [room.id, room]));
    return censusData.admissions.map((admission) => {
      const bed = bedsById.get(admission.assignment?.bedId);
      const room = bed ? roomsById.get(bed.roomId) : null;
      const ward = bed ? wardsById.get(bed.wardId) : null;
      return {
        ...admission,
        initials:
          admission.patientName === 'Restricted'
            ? '—'
            : admission.patientName
                .split(/\s+/)
                .map((part) => part[0])
                .join('')
                .slice(0, 2)
                .toUpperCase(),
        wardName: bed ? ward?.name || bed.wardName || '—' : '—',
        roomCategory: room?.roomType || room?.type || '—',
        roomNumber: bed ? room?.roomNumber || bed.roomNumber || '—' : '—',
        bedNumber: bed?.bedNumber || bed?.id || '—',
      };
    });
  }, [censusData]);

  const filteredAdmissions = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return admissionRows.filter(
      (admission) =>
        !query ||
        [
          admission.patientName,
          admission.uhid,
          admission.id,
          admission.admissionNumber,
          admission.reason,
          admission.wardName,
          admission.roomCategory,
          admission.roomNumber,
          admission.bedNumber,
        ].some((value) =>
          String(value ?? '')
            .toLowerCase()
            .includes(query)
        )
    );
  }, [admissionRows, searchQuery]);

  const filteredDischargedAdmissions = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return dischargedAdmissions.filter((admission) =>
      [
        admission.patientName,
        canViewPatientIdentifiers ? admission.uhid : '',
        admission.admissionNumber,
        admission.reason,
        admission.id,
      ].some((value) =>
        String(value ?? '')
          .toLowerCase()
          .includes(query)
      )
    );
  }, [dischargedAdmissions, searchQuery, canViewPatientIdentifiers]);

  const totalBeds = censusData?.bedTotalElements ?? 0;
  const occupiedBedsCount =
    censusData?.beds.filter((bed) => String(bed.status).toUpperCase() === 'OCCUPIED').length ?? 0;
  const availableBedsCount =
    censusData?.beds.filter((bed) => String(bed.status).toUpperCase() === 'AVAILABLE').length ?? 0;
  const activeAdmissionsCount = censusData?.admissionTotalElements ?? 0;
  const occupancyPercent = totalBeds ? Math.round((occupiedBedsCount / totalBeds) * 100) : 0;
  const roomCount = censusData?.rooms.length ?? 0;
  const censusStatuses = [
    ...new Set(censusData?.beds.map((bed) => String(bed.status).toUpperCase()) ?? []),
  ].sort();
  const censusCategories = [
    ...new Set(censusData?.rooms.map((room) => room.roomType || room.type).filter(Boolean) ?? []),
  ].sort();
  const unassignedAdmissions = (censusData?.admissions ?? []).filter((admission) => {
    const bedId = admission.assignment?.bedId;
    if (bedId && censusData.beds.some((bed) => bed.id === bedId)) return false;
    if (wardFilter !== 'all' || roomCategoryFilter !== 'all' || bedStatusFilter !== 'ALL')
      return false;
    const query = searchQuery.trim().toLowerCase();
    if (!query) return true;
    return [
      admission.patientName,
      canViewPatientIdentifiers ? admission.uhid : '',
      admission.admissionNumber,
      admission.id,
    ].some((value) =>
      String(value ?? '')
        .toLowerCase()
        .includes(query)
    );
  });
  const noCensusRecords =
    censusData &&
    censusData.beds.length === 0 &&
    censusData.admissions.length === 0 &&
    censusData.rooms.length === 0 &&
    censusData.wards.length === 0;

  return (
    <div className="ipd-page">
      {/* Top Page Header */}
      <div className="ipd-header">
        <div className="ipd-header-left">
          <div className="ipd-eyebrow">
            <span className="ipd-eyebrow-dot" />
            INPATIENT SERVICES
          </div>
          <h1 className="ipd-title">IPD management</h1>
          <p className="ipd-subtitle">
            {mainTab === 'census'
              ? 'Live ward, room, bed, and admitted-patient census.'
              : mainTab === 'admissions'
                ? 'Live admitted patients and their current bed assignments.'
                : 'Live records of discharged patients.'}
          </p>
        </div>

        <div className="ipd-header-actions ipd-header-actions--wrap">
          {mayCreateAdmission && (
            <button
              type="button"
              className="ipd-header-action-pill"
              onClick={() => setShowAdmissionModal(true)}
            >
              <Plus size={14} />
              <span>New admission</span>
            </button>
          )}
          <button
            type="button"
            className="ipd-header-action-pill"
            title={!canDischarge ? 'IPD discharge permission is required.' : undefined}
            onClick={() => setDischargeTarget({})}
          >
            <LogOut size={13} />
            <span>Discharge</span>
          </button>
          <button
            type="button"
            className="ipd-header-action-pill"
            title={!mayTransfer ? 'IPD bed transfer permission is required.' : undefined}
            onClick={() => setTransferTarget({})}
          >
            <ArrowLeftRight size={13} />
            <span>Transfer</span>
          </button>
        </div>
      </div>

      <div className="ipd-kpi-grid">
        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Occupied beds</span>
            <span className="ipd-kpi-icon ipd-icon-green">
              <BedDouble size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">
              {censusLoading || !censusData ? '—' : occupiedBedsCount}
            </span>
            <span className="ipd-kpi-total">
              / {censusLoading || !censusData ? '—' : totalBeds} beds
            </span>
          </div>
          <div className="ipd-kpi-foot ipd-foot-green">
            {censusLoading || !censusData ? '—' : `${occupancyPercent}% occupancy`}
          </div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Available beds</span>
            <span className="ipd-kpi-icon ipd-icon-slate">
              <BedDouble size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">
              {censusLoading || !censusData ? '—' : availableBedsCount}
            </span>
          </div>
          <div className="ipd-kpi-foot">
            {censusLoading || !censusData ? '—' : `Across ${censusData.wards.length} wards`}
          </div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Active admissions</span>
            <span className="ipd-kpi-icon ipd-icon-amber">
              <Building2 size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">
              {censusLoading || !censusData ? '—' : activeAdmissionsCount}
            </span>
          </div>
          <div className="ipd-kpi-foot">Backend-reported ADMITTED total</div>
        </div>

        <div className="ipd-kpi-card">
          <div className="ipd-kpi-top">
            <span className="ipd-kpi-label">Rooms configured</span>
            <span className="ipd-kpi-icon ipd-icon-rose">
              <Building2 size={16} />
            </span>
          </div>
          <div className="ipd-kpi-value-row">
            <span className="ipd-kpi-value">{censusLoading || !censusData ? '—' : roomCount}</span>
          </div>
          <div className="ipd-kpi-foot">Loaded across all pages</div>
        </div>
      </div>

      {/* Inpatient Workspace Main Container */}
      <div className="ipd-workspace-card">
        <div className="ipd-workspace-header">
          <div>
            <div className="ipd-workspace-title-row">
              <h2 className="ipd-workspace-title">Inpatient workspace</h2>
              <span className="ipd-pill-badge">
                {mainTab === 'census'
                  ? 'Live API census'
                  : mainTab === 'admissions'
                    ? 'Live API admissions'
                    : 'Live API discharges'}
              </span>
            </div>
            <p className="ipd-workspace-subtitle">
              {mainTab === 'census'
                ? 'Ward → room category → room → bed, from current backend records.'
                : mainTab === 'admissions'
                  ? 'Current admitted patients and assignments returned by the backend.'
                  : 'Finalized discharges returned by the backend.'}
            </p>
          </div>

          {/* Primary Right Segmented Control */}
          <div className="ipd-segmented-control">
            <button
              type="button"
              className={`ipd-seg-btn ${mainTab === 'census' ? 'active' : ''}`}
              onClick={() => selectMainTab('census')}
            >
              Census
            </button>
            {mayViewAdmissions && (
              <button
                type="button"
                className={`ipd-seg-btn ${mainTab === 'admissions' ? 'active' : ''}`}
                onClick={() => selectMainTab('admissions')}
              >
                Admissions
                <span className="ipd-seg-count">{censusData ? activeAdmissionsCount : '—'}</span>
              </button>
            )}
            <button
              type="button"
              className={`ipd-seg-btn ${mainTab === 'discharges' ? 'active' : ''}`}
              disabled={!mayViewDischarges}
              title={!mayViewDischarges ? 'IPD discharge permission is required.' : undefined}
              onClick={() => selectMainTab('discharges')}
            >
              Discharge
              <span className="ipd-seg-count">
                {dischargesLoading ? '—' : dischargedTotalElements}
              </span>
            </button>
          </div>
        </div>

        {/* Toolbar Row */}
        {mainTab === 'census' ? (
          <div className="ipd-toolbar">
            <div className="ipd-subtabs">
              {['wards', 'rooms', 'beds', 'packages'].map((tab) => (
                <button
                  key={tab}
                  type="button"
                  className={`ipd-subtab-btn ${censusSubTab === tab ? 'active' : ''}`}
                  onClick={() => {
                    setCensusSubTab(tab);
                    const params = new URLSearchParams(location.search);
                    params.set('censusSubTab', tab);
                    navigate({ pathname: location.pathname, search: `?${params.toString()}` });
                  }}
                >
                  {tab.charAt(0).toUpperCase() + tab.slice(1)}
                </button>
              ))}
            </div>

            {censusSubTab === 'packages' && (
              <div className="ipd-toolbar-filters">
                <div className="ipd-search-box">
                  <Search size={14} className="ipd-search-icon" />
                  <input
                    type="text"
                    placeholder="Search IPD package, code, or category"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                  />
                </div>
              </div>
            )}

            {censusSubTab !== 'packages' && (
              <div className="ipd-toolbar-filters">
                <div className="ipd-search-box">
                  <Search size={14} className="ipd-search-icon" />
                  <input
                    type="text"
                    placeholder={
                      censusSubTab === 'packages'
                        ? 'Search IPD package, code, or category'
                        : 'Search ward, category, room, bed, patient, or admission'
                    }
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                  />
                </div>

                <div className="ipd-select-wrap">
                  <select value={wardFilter} onChange={(e) => setWardFilter(e.target.value)}>
                    <option value="all">All wards</option>
                    {(censusData?.wards ?? []).map((ward) => (
                      <option key={ward.id} value={ward.id}>
                        {ward.name}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={14} className="ipd-select-chevron" />
                </div>

                <div className="ipd-select-wrap">
                  <select
                    aria-label="Filter by room category"
                    value={roomCategoryFilter}
                    onChange={(e) => setRoomCategoryFilter(e.target.value)}
                  >
                    <option value="all">All categories</option>
                    {censusCategories.map((category) => (
                      <option key={category} value={category}>
                        {category}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={14} className="ipd-select-chevron" />
                </div>

                <div className="ipd-select-wrap">
                  <select
                    aria-label="Filter by bed status"
                    value={bedStatusFilter}
                    onChange={(e) => setBedStatusFilter(e.target.value)}
                  >
                    <option value="ALL">All bed statuses</option>
                    {censusStatuses.map((status) => (
                      <option key={status} value={status}>
                        {status}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={14} className="ipd-select-chevron" />
                </div>
              </div>
            )}
          </div>
        ) : (
          <div className="ipd-toolbar ipd-toolbar-right-only">
            <div className="ipd-search-box ipd-search-wide">
              <Search size={14} className="ipd-search-icon" />
              <input
                type="text"
                placeholder="Search patient, UHID, or admission"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
            </div>
            <span className="ipd-record-count">
              {mainTab === 'admissions'
                ? `${
                    searchQuery
                      ? filteredAdmissions.length
                      : (censusData?.admissionTotalElements ?? '—')
                  } active records`
                : `${
                    dischargesLoading
                      ? '—'
                      : searchQuery
                        ? filteredDischargedAdmissions.length
                        : dischargedTotalElements
                  } discharged records`}
            </span>
          </div>
        )}

        {/* TAB 1: CENSUS VIEW */}
        {mainTab === 'census' && (
          <div className="ipd-census-content">
            {censusSubTab === 'packages' &&
              (() => {
                const term = searchQuery.trim().toLowerCase();
                const filteredPackages = packages
                  .filter((item) => packagePrices.get(item.id) != null)
                  .filter((item) =>
                    [item.code, item.name, item.category].some((value) =>
                      String(value || '')
                        .toLowerCase()
                        .includes(term)
                    )
                  );
                return (
                  <>
                    {packagesLoading && (
                      <div className="ipd-census-state" role="status">
                        Loading IPD packages…
                      </div>
                    )}
                    {!packagesLoading && packagesError && (
                      <div className="ipd-empty-state" role="alert">
                        {packagesError}
                      </div>
                    )}
                    {!packagesLoading && !packagesError && filteredPackages.length === 0 && (
                      <div className="ipd-empty-state" role="status">
                        {packages.length === 0
                          ? 'No priced IPD packages are available.'
                          : 'No IPD packages match the current search.'}
                      </div>
                    )}
                    {!packagesLoading && !packagesError && filteredPackages.length > 0 && (
                      <div className="ipd-grid-3">
                        {filteredPackages.map((item) => (
                          <div key={item.id} className="ipd-entity-card">
                            <div className="ipd-entity-card-top">
                              <div>
                                <span className="ipd-micro-label">IPD PACKAGE</span>
                                <h3 className="ipd-entity-title">{item.name}</h3>
                                <p className="ipd-entity-sub">{item.code}</p>
                              </div>
                              <span
                                className={`ipd-status-pill ${String(item.status).toLowerCase()}`}
                              >
                                <span className="ipd-status-dot" />
                                {item.status}
                              </span>
                            </div>
                            <div className="ipd-entity-divider" />
                            <div className="ipd-bed-meta-2">
                              <div>
                                <span className="ipd-meta-muted">Category</span>
                                <span className="ipd-meta-strong">{item.category || '—'}</span>
                              </div>
                              <div>
                                <span className="ipd-meta-muted">Duration</span>
                                <span className="ipd-meta-strong">
                                  {item.duration
                                    ? `${item.duration} day${Number(item.duration) === 1 ? '' : 's'}`
                                    : '—'}
                                </span>
                              </div>
                              <div>
                                <span className="ipd-meta-muted">Price</span>
                                <span className="ipd-meta-strong">
                                  {new Intl.NumberFormat('en-IN', {
                                    style: 'currency',
                                    currency: 'INR',
                                    maximumFractionDigits: 2,
                                  }).format(Number(packagePrices.get(item.id)))}
                                </span>
                              </div>
                              <div>
                                <span className="ipd-meta-muted">Inclusions</span>
                                <span className="ipd-meta-strong">
                                  {item.inclusions?.length
                                    ? item.inclusions.join(', ')
                                    : 'No inclusions listed'}
                                </span>
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </>
                );
              })()}
            {censusLoading && (
              <div className="ipd-census-state" role="status">
                Loading IPD census…
              </div>
            )}
            {!censusLoading && censusError && (
              <div className="ipd-empty-state" role="alert">
                <div>{censusError}</div>
                <button
                  type="button"
                  className="ipd-btn-secondary"
                  onClick={() => setCensusReloadKey((key) => key + 1)}
                >
                  Retry census
                </button>
              </div>
            )}

            {!censusLoading && !censusError && censusData && (
              <>
                {noCensusRecords ? (
                  <div className="ipd-empty-state" role="status">
                    No IPD census records were returned by the hospital.
                  </div>
                ) : null}

                {!noCensusRecords &&
                  censusSubTab === 'wards' &&
                  (wardsData.length > 0 ? (
                    <div className="ipd-grid-3">
                      {wardsData.map((ward) => (
                        <div key={ward.id} className="ipd-entity-card">
                          <div className="ipd-entity-card-top">
                            <div>
                              <span className="ipd-micro-label">WARD</span>
                              <h3 className="ipd-entity-title">{ward.ward}</h3>
                              <p className="ipd-entity-sub">
                                {ward.type} · {ward.roomCount} rooms
                              </p>
                            </div>
                            <span className="ipd-ward-tag">{ward.occupancy}% occupied</span>
                          </div>
                          <div className="ipd-entity-divider" />
                          <div className="ipd-entity-stats-3">
                            <div>
                              <span className="ipd-stat-num">{ward.total}</span>
                              <span className="ipd-stat-lbl">Beds</span>
                            </div>
                            <div>
                              <span className="ipd-stat-num">{ward.occupied}</span>
                              <span className="ipd-stat-lbl">Occupied</span>
                            </div>
                            <div>
                              <span className="ipd-stat-num">{ward.available}</span>
                              <span className="ipd-stat-lbl">Available</span>
                            </div>
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="ipd-empty-state" role="status">
                      No wards match the current filters.
                    </div>
                  ))}

                {!noCensusRecords &&
                  censusSubTab === 'rooms' &&
                  (roomsData.length > 0 ? (
                    <div className="ipd-grid-3">
                      {roomsData.map((room) => (
                        <div key={room.id} className="ipd-entity-card">
                          <div className="ipd-entity-card-top">
                            <div>
                              <span className="ipd-micro-label">ROOM</span>
                              <h3 className="ipd-entity-title">Room {room.roomNumber}</h3>
                              <p className="ipd-entity-sub">{room.wardName}</p>
                            </div>
                            <span className="ipd-ward-tag">{room.status || '—'}</span>
                          </div>
                          <div className="ipd-room-type-block">
                            <span className="ipd-meta-muted">Room category</span>
                            <span className="ipd-meta-strong">{room.roomCategory}</span>
                          </div>
                          <div className="ipd-entity-stats-3">
                            <div>
                              <span className="ipd-stat-num">{room.total}</span>
                              <span className="ipd-stat-lbl">Beds</span>
                            </div>
                            <div>
                              <span className="ipd-stat-num">{room.occupied}</span>
                              <span className="ipd-stat-lbl">Occupied</span>
                            </div>
                            <div>
                              <span className="ipd-stat-num">{room.available}</span>
                              <span className="ipd-stat-lbl">Available</span>
                            </div>
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="ipd-empty-state" role="status">
                      No rooms match the current filters.
                    </div>
                  ))}

                {!noCensusRecords && censusSubTab === 'beds' && (
                  <>
                    {filteredBeds.length > 0 && (
                      <div className="ipd-grid-3">
                        {filteredBeds.map((bed) => {
                          const status = String(bed.status || 'UNKNOWN')
                            .toLowerCase()
                            .replace(/_/g, '-');
                          const admission = bed.admission;
                          return (
                            <div key={bed.id} className="ipd-entity-card">
                              <div className="ipd-entity-card-top">
                                <div>
                                  <span className="ipd-micro-label">BED</span>
                                  <h3 className="ipd-entity-title">
                                    {bed.bedNumber}
                                    {bed.bedType && (
                                      <span className="ipd-bed-type-inline">{bed.bedType}</span>
                                    )}
                                  </h3>
                                </div>
                                <span className={`ipd-status-pill ${status}`}>
                                  <span className="ipd-status-dot" />
                                  {bed.status || 'UNKNOWN'}
                                </span>
                              </div>
                              <div className="ipd-entity-divider" />
                              <div className="ipd-bed-meta-2">
                                <div>
                                  <span className="ipd-meta-muted">Room category</span>
                                  <span className="ipd-meta-strong">{bed.roomCategory}</span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">Ward</span>
                                  <span className="ipd-meta-strong">{bed.wardName || '—'}</span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">Patient name</span>
                                  <span className="ipd-meta-strong">
                                    {admission?.patientName || 'No active admission'}
                                  </span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">UHID</span>
                                  <span className="ipd-meta-strong">
                                    {canViewPatientIdentifiers
                                      ? admission?.uhid || '—'
                                      : 'Restricted'}
                                  </span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">Admission number</span>
                                  <span className="ipd-meta-strong ipd-admission-number">
                                    {admission?.admissionNumber || '—'}
                                    <BedTransferIndicator
                                      hasTransfers={admission?.hasBedTransfers}
                                    />
                                  </span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">Admission date/time</span>
                                  <span className="ipd-meta-strong">
                                    {formatCensusDateTime(admission?.admittedAt)}
                                  </span>
                                </div>
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    )}
                    {unassignedAdmissions.length > 0 && (
                      <section
                        className="ipd-unassigned-section"
                        aria-label="Admissions without a bed assignment"
                      >
                        <h3>Admitted patients without a current bed assignment</h3>
                        <div className="ipd-grid-3">
                          {unassignedAdmissions.map((admission) => (
                            <article key={admission.id} className="ipd-entity-card">
                              <div className="ipd-entity-card-top">
                                <div>
                                  <span className="ipd-micro-label">ADMISSION</span>
                                  <h4 className="ipd-entity-title">{admission.patientName}</h4>
                                  <p className="ipd-entity-sub">
                                    {admission.admissionNumber || admission.id}
                                  </p>
                                  <BedTransferIndicator hasTransfers={admission.hasBedTransfers} />
                                </div>
                                <span className="ipd-status-pill neutral">No bed assignment</span>
                              </div>
                              <div className="ipd-bed-meta-2">
                                <div>
                                  <span className="ipd-meta-muted">UHID</span>
                                  <span className="ipd-meta-strong">
                                    {canViewPatientIdentifiers
                                      ? admission.uhid || '—'
                                      : 'Restricted'}
                                  </span>
                                </div>
                                <div>
                                  <span className="ipd-meta-muted">Admission date/time</span>
                                  <span className="ipd-meta-strong">
                                    {formatCensusDateTime(admission.admittedAt)}
                                  </span>
                                </div>
                              </div>
                            </article>
                          ))}
                        </div>
                      </section>
                    )}
                    {filteredBeds.length === 0 && unassignedAdmissions.length === 0 && (
                      <div className="ipd-empty-state" role="status">
                        {censusData.beds.length === 0
                          ? 'No beds are configured for this census.'
                          : 'No census beds match the current filters.'}
                      </div>
                    )}
                  </>
                )}
              </>
            )}
          </div>
        )}

        {/* TAB 2: ADMISSIONS TABLE */}
        {mainTab === 'admissions' && (
          <div className="ipd-table-wrap">
            {censusLoading && (
              <div className="ipd-census-state" role="status">
                Loading admissions…
              </div>
            )}
            {!censusLoading && censusError && (
              <div className="ipd-empty-state" role="alert">
                <div>{censusError}</div>
                <button
                  type="button"
                  className="ipd-btn-secondary"
                  onClick={() => setCensusReloadKey((key) => key + 1)}
                >
                  Retry admissions
                </button>
              </div>
            )}

            {!censusLoading && !censusError && filteredAdmissions.length === 0 && (
              <div className="ipd-empty-state" role="status">
                {admissionRows.length === 0
                  ? 'No active IPD admissions were returned by the hospital.'
                  : 'No admissions match the current search.'}
              </div>
            )}
            {!censusLoading && !censusError && filteredAdmissions.length > 0 && (
              <table className="ipd-table ipd-admissions-table has-actions">
                <thead>
                  <tr>
                    <th>ADMISSION / PATIENT</th>
                    <th>BED PLACEMENT</th>
                    <th>ADMITTED</th>
                    <th>CREATED BY / DATE</th>
                    <th>PAYMENT</th>
                    <th>STATUS</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredAdmissions.map((adm) => (
                    <tr key={adm.id}>
                      <td>
                        <div className="ipd-patient-cell">
                          <div className="ipd-avatar">{adm.initials}</div>
                          <div>
                            <div className="ipd-patient-name">{adm.patientName}</div>
                            <div className="ipd-patient-ids">
                              {adm.admissionNumber || adm.id}
                              {canViewPatientIdentifiers
                                ? ` · ${adm.uhid || 'UHID unavailable'}`
                                : ''}
                            </div>
                          </div>
                        </div>
                      </td>
                      <td className="ipd-cell-muted ipd-bed-placement-cell">
                        <span className="ipd-bed-placement-text">
                          {adm.assignment?.bedId
                            ? `${adm.wardName} · ${adm.roomNumber} · ${adm.bedNumber}`
                            : 'No active bed assignment'}
                        </span>
                        <BedTransferIndicator hasTransfers={adm.hasBedTransfers} />
                      </td>
                      <td className="ipd-cell-muted">{formatCensusDateTime(adm.admittedAt)}</td>
                      <td>
                        <div>
                          <div className="ipd-patient-name">{adm.createdByName || '—'}</div>
                        </div>
                      </td>
                      <td
                        className="ipd-cell-strong"
                        aria-label={
                          Number.isFinite(Number(adm.outstandingAmount ?? adm.balance))
                            ? `₹${Number(adm.outstandingAmount ?? adm.balance).toLocaleString('en-IN')}`
                            : '—'
                        }
                      >
                        {(() => {
                          const paid = Number(adm.paidAmount);
                          const outstanding = Number(adm.outstandingAmount ?? adm.balance);
                          if (!Number.isFinite(paid) && !Number.isFinite(outstanding)) return '—';
                          const paymentStatus = String(adm.paymentStatus || '').replace(/_/g, ' ');
                          return (
                            <>
                              <div>
                                ₹
                                {Number.isFinite(outstanding)
                                  ? outstanding.toLocaleString('en-IN')
                                  : '—'}{' '}
                                due
                              </div>
                              <div className="ipd-cell-muted">
                                Paid ₹{Number.isFinite(paid) ? paid.toLocaleString('en-IN') : '0'}
                                {paymentStatus ? ` · ${paymentStatus}` : ''}
                              </div>
                            </>
                          );
                        })()}
                      </td>
                      <td>
                        <span
                          className={`ipd-status-pill ${String(adm.status).toLowerCase().replace(/_/g, '-')}`}
                        >
                          <span className="ipd-status-dot" />
                          {String(adm.status || '')
                            .toLowerCase()
                            .replace(/_/g, ' ')}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}

        {/* TAB 4: DISCHARGES TABLE */}
        {mainTab === 'discharges' && (
          <div className="ipd-table-wrap">
            {dischargesLoading && (
              <div className="ipd-census-state" role="status">
                Loading discharged patients…
              </div>
            )}
            {!dischargesLoading && dischargesError && (
              <div className="ipd-empty-state" role="alert">
                <div>{dischargesError}</div>
                <button
                  type="button"
                  className="ipd-btn-secondary"
                  onClick={() => setCensusReloadKey((key) => key + 1)}
                >
                  Retry discharges
                </button>
              </div>
            )}
            {!dischargesLoading &&
              !dischargesError &&
              filteredDischargedAdmissions.length === 0 && (
                <div className="ipd-empty-state" role="status">
                  {dischargedTotalElements === 0
                    ? 'No discharged patient records were returned by the hospital.'
                    : 'No discharged patients match the current search.'}
                </div>
              )}
            {!dischargesLoading && !dischargesError && filteredDischargedAdmissions.length > 0 && (
              <table className="ipd-table">
                <thead>
                  <tr>
                    <th>ADMISSION / PATIENT</th>
                    <th>ADMISSION REASON</th>
                    <th>DISCHARGED</th>
                    <th>FINAL BALANCE</th>
                    <th>STATUS</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredDischargedAdmissions.map((admission) => (
                    <tr key={admission.id}>
                      <td>
                        <div className="ipd-patient-cell">
                          <div className="ipd-avatar">{admission.initials}</div>
                          <div>
                            <div className="ipd-patient-name">{admission.patientName}</div>
                            <div className="ipd-patient-ids">
                              {admission.admissionNumber || admission.id}
                              {canViewPatientIdentifiers && admission.uhid
                                ? ` · ${admission.uhid}`
                                : ''}
                            </div>
                            <BedTransferIndicator hasTransfers={admission.hasBedTransfers} />
                          </div>
                        </div>
                      </td>
                      <td className="ipd-cell-muted">{admission.reason || '—'}</td>
                      <td className="ipd-cell-muted">
                        {formatCensusDateTime(admission.dischargeAt)}
                      </td>
                      <td className="ipd-cell-strong">
                        {admission.balance == null || !Number.isFinite(Number(admission.balance))
                          ? '—'
                          : `₹${Number(admission.balance).toLocaleString('en-IN')}`}
                      </td>
                      <td>
                        <span className="ipd-status-pill neutral">
                          <span className="ipd-status-dot" />
                          {admission.status || 'DISCHARGED'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}

        {/* Workspace Footer */}
        <div className="ipd-workspace-footer">
          <div className="ipd-footer-left">
            <ShieldCheck size={14} />
            <span>
              Live census, admissions, and discharges from the hospital API. Patient identifiers
              follow current permissions.
            </span>
          </div>
          <div className="ipd-footer-right">
            {mainTab === 'discharges'
              ? `${dischargedTotalElements} discharged admissions`
              : `${censusData?.bedTotalElements ?? '—'} beds · ${censusData?.admissionTotalElements ?? '—'} admissions`}
          </div>
        </div>
      </div>

      {/* Modals */}
      {showAdmissionModal && mayCreateAdmission && (
        <IPDAdmissionForm
          sessionRole={sessionRole}
          showAvailableBedAlias
          onCancel={() => setShowAdmissionModal(false)}
          onSubmit={handleAdmissionCreated}
        />
      )}

      {transferTarget && (
        <IPDTransferForm
          admission={transferTarget}
          patient={transferTarget.patientId ? transferTarget : null}
          sessionRole={sessionRole}
          onCancel={() => setTransferTarget(null)}
          onSubmit={handleTransferCompleted}
        />
      )}
      {dischargeTarget && (
        <IPDDischargeForm
          sessionRole={sessionRole}
          initialAdmission={dischargeTarget}
          initialPatient={
            dischargeTarget.patientId
              ? {
                  id: dischargeTarget.patientId,
                  firstName: dischargeTarget.patientName,
                  uhid: dischargeTarget.uhid,
                }
              : null
          }
          onCancel={() => setDischargeTarget(null)}
          onSubmit={handleDischargeCompleted}
          onRefresh={() => setCensusReloadKey((key) => key + 1)}
          onToast={onToast}
          onOpenBilling={onOpenBilling}
        />
      )}
    </div>
  );
}

export default IPDManagement;
