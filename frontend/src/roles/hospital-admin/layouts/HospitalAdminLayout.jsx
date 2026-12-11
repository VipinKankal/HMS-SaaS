'use client';

import { X } from 'lucide-react';
import { useMemo, useState, useEffect } from 'react';

import HospitalAdminTopbar from './components/Header';
import HospitalAdminSidebar from '../navigation/Sidebar';
import BedForm from '../features/ward-room-bed/components/BedForm';
import WardForm from '../features/ward-room-bed/components/WardForm';
import RoomForm from '../features/ward-room-bed/components/RoomForm';
import { HospitalAdminProfile } from '../features/profile/ProfilePage';
import { hasSessionPermission } from '../../../services/sessionManager';
import BedDetails from '../features/ward-room-bed/components/BedDetails';
import WardDetails from '../features/ward-room-bed/components/WardDetails';
import RoomDetails from '../features/ward-room-bed/components/RoomDetails';
import { HospitalAdminDashboard } from '../features/dashboard/DashboardPage';
import { HospitalAdminAuxiliaryScreen } from '../features/shared/AuxiliaryPage';
import {
  initialAdminNotifications,
} from '../lib/hospital-admin-demo-data';
import { StaffManagement } from '../features/staff-management/StaffManagementPage';
import { IPDManagement } from '../../receptionist/features/ipd/pages/IPDManagement';
import WardRoomBedManagement from '../features/ward-room-bed/WardRoomBedManagement';
import ChangeStatusDialog from '../features/ward-room-bed/components/ChangeStatusDialog';
import { HospitalAdminNotifications } from '../features/notifications/NotificationsPage';
import { ClinicalConfigManagement } from '../features/clinical-config/ClinicalConfigPage';
import { HospitalAdminNotificationsDrawer } from '../features/notifications/NotificationsDrawer';
import RemoveConfirmationDialog from '../features/ward-room-bed/components/RemoveConfirmationDialog';
import {
  getHospitalAdminDashboard,
} from '../features/dashboard/services/hospitalAdminDashboardApi';
import HardDeleteConfirmationDialog from '../features/ward-room-bed/components/HardDeleteConfirmationDialog';
import {
  bedTypeOptions,
  roomTypeOptions,
  wardTypeOptions,
  occupancyOptions,
  summarizeActiveBedOccupancy,
} from '../lib/ward-room-bed-data';
import {
  getHospitalAdminProfile,
  updateHospitalAdminProfile,
  changeHospitalAdminPassword,
  removeHospitalAdminProfilePhoto,
  uploadHospitalAdminProfilePhoto,
} from '../features/profile/services/hospitalAdminProfileApi';
import {
  saveBed,
  listBeds,
  saveRoom,
  saveWard,
  listRooms,
  listWards,
  completeBedCleaning,
  changeFacilityStatus,
  removeFacilityRecord,
  changeBedReservation,
  changeBedMaintenance,
  getBedInventoryOptions,
  permanentlyDeleteFacilityRecord,
} from '../features/ward-room-bed/services/wardRoomBedApi';

const getInitialRecord = (kind, code) => {
  if (kind === 'ward')
    return {
      id: crypto.randomUUID(),
      code,
      name: '',
      type: wardTypeOptions[0],
      customType: '',
      description: '',
      status: 'Active',
      building: '',
      floor: 0,
      genderPolicy: 'ANY',
      internalNotes: '',
    };
  if (kind === 'room')
    return {
      id: crypto.randomUUID(),
      code,
      name: '',
      wardId: '',
      type: roomTypeOptions[0],
      customType: '',
      capacity: 1,
      description: '',
      status: 'Active',
      roomNumber: '',
      location: '',
      eligibility: 'ANY',
      facilities: '',
      notes: '',
    };
  return {
    id: crypto.randomUUID(),
    code,
    name: '',
    wardId: '',
    roomId: '',
    type: bedTypeOptions[0],
    customType: '',
    status: 'Active',
    occupancy: 'Available',
    eligibility: 'ANY',
    equipment: [],
    notes: '',
  };
};
export default function HospitalAdminLayout() {
  const [wards, setWards] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [beds, setBeds] = useState([]);
  const [bedInventoryOptions, setBedInventoryOptions] = useState(null);
  const [inventoryLoading, setInventoryLoading] = useState(true);
  const [inventoryError, setInventoryError] = useState('');
  const [inventoryReload, setInventoryReload] = useState(0);
  const [activeTab, setActiveTab] = useState('ward');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('Active');
  const [occupancyFilter, setOccupancyFilter] = useState('All occupancy');
  const [selected, setSelected] = useState(null);
  const [formState, setFormState] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const [notifications, setNotifications] = useState(() =>
    initialAdminNotifications.map((notification) => ({
      ...notification,
      archived: Boolean(notification.archived),
    }))
  );
  const unreadNotificationCount = notifications.filter(
    (notification) => !notification.read && !notification.archived
  ).length;
  const [adminProfile, setAdminProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(true);
  const [profileError, setProfileError] = useState('');
  const [profileReload, setProfileReload] = useState(0);
  const [dashboardData, setDashboardData] = useState(null);
  const [dashboardLoading, setDashboardLoading] = useState(true);
  const [dashboardError, setDashboardError] = useState('');
  const [dashboardReload, setDashboardReload] = useState(0);
  const [profileInitialSection, setProfileInitialSection] = useState('personal');
  const missingProfileFields = [
    !adminProfile?.residentialAddress?.trim() && 'Residential address',
    !adminProfile?.emergencyContact?.trim() && 'Emergency contact',
  ].filter(Boolean);
  const profileCompletion = {
    isComplete: Boolean(adminProfile) && missingProfileFields.length === 0,
    percentage: adminProfile ? Math.round(((2 - missingProfileFields.length) / 2) * 100) : 0,
    missingFields: missingProfileFields,
  };
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [activeModule, setActiveModule] = useState('dashboard');
  const [ipdSection, setIpdSection] = useState('admissions');
  const [clinicalOpen, setClinicalOpen] = useState(true);
  const [facilitiesOpen, setFacilitiesOpen] = useState(true);
  const canTransfer = hasSessionPermission('HOSPITAL_ADMIN', 'IPD_BED_TRANSFER');
  const canAdmit = hasSessionPermission('HOSPITAL_ADMIN', 'IPD_ADMISSION_CREATE');
  const canDischarge = hasSessionPermission('HOSPITAL_ADMIN', 'IPD_DISCHARGE');
  const canViewDischarges = canDischarge
    || hasSessionPermission('HOSPITAL_ADMIN', 'RECEP_ADMISSION_VIEW')
    || hasSessionPermission('HOSPITAL_ADMIN', 'IPD_ADMISSION_VIEW');
  const canViewPatientIdentifiers = hasSessionPermission('HOSPITAL_ADMIN', 'PATIENT_IDENTIFIER_VIEW')
    || hasSessionPermission('HOSPITAL_ADMIN', 'RECEP_ADMISSION_VIEW')
    || hasSessionPermission('HOSPITAL_ADMIN', 'IPD_ADMISSION_VIEW');
  useEffect(() => {
    let active = true;
    setProfileLoading(true);
    setProfileError('');
    getHospitalAdminProfile()
      .then((profile) => {
        if (active) setAdminProfile(profile);
      })
      .catch((error) => {
        if (active) setProfileError(error instanceof Error ? error.message : 'Unable to load your profile.');
      })
      .finally(() => {
        if (active) setProfileLoading(false);
      });
    return () => {
      active = false;
    };
  }, [profileReload]);
  useEffect(() => {
    if (activeModule !== 'dashboard') return undefined;
    let active = true;
    setDashboardLoading(true);
    setDashboardError('');
    getHospitalAdminDashboard()
      .then((data) => {
        if (active) setDashboardData(data);
      })
      .catch((error) => {
        if (active) setDashboardError(error instanceof Error ? error.message : 'Unable to load the dashboard.');
      })
      .finally(() => {
        if (active) setDashboardLoading(false);
      });
    return () => {
      active = false;
    };
  }, [activeModule, dashboardReload]);
  useEffect(
    () => () => {
      if (adminProfile?.photoUrl?.startsWith('blob:')) URL.revokeObjectURL(adminProfile.photoUrl);
    },
    [adminProfile?.photoUrl]
  );
  const saveAdminProfile = async (profile) => {
    const savedProfile = await updateHospitalAdminProfile(profile);
    setAdminProfile((current) => ({ ...savedProfile, photoUrl: current?.photoUrl ?? '' }));
    return savedProfile;
  };
  const saveAdminPhoto = async (file) => {
    const savedProfile = await uploadHospitalAdminProfilePhoto(file);
    setAdminProfile(savedProfile);
    return savedProfile;
  };
  const removeAdminPhoto = async () => {
    const savedProfile = await removeHospitalAdminProfilePhoto();
    setAdminProfile(savedProfile);
    return savedProfile;
  };
  useEffect(() => {
    let active = true;
    const loadInventory = async () => {
      setInventoryLoading(true);
      setInventoryError('');
      try {
        const [wardRecords, roomRecords, options] = await Promise.all([
          listWards(),
          listRooms(),
          getBedInventoryOptions(),
        ]);
        const bedRecords = await listBeds(options.bedTypes);
        if (!active) return;
        setWards(wardRecords);
        setRooms(roomRecords);
        setBeds(bedRecords);
        setBedInventoryOptions(options);
      } catch (loadError) {
        if (active) {
          setInventoryError(
            loadError instanceof Error ? loadError.message : 'Unable to load facility inventory.'
          );
        }
      } finally {
        if (active) setInventoryLoading(false);
      }
    };
    loadInventory();
    return () => {
      active = false;
    };
  }, [inventoryReload]);
  const selectedRecord = useMemo(() => {
    if (!selected) return null;
    const rows = selected.kind === 'ward' ? wards : selected.kind === 'room' ? rooms : beds;
    return rows.find((row) => row.id === selected.id) ?? null;
  }, [selected, wards, rooms, beds]);
  const { occupancyCounts, totalBeds } = useMemo(
    () => summarizeActiveBedOccupancy(beds, occupancyOptions),
    [beds]
  );
  const currentRows = useMemo(() => {
    if (activeTab === 'ward') return wards;
    if (activeTab === 'room') return rooms;
    return beds;
  }, [activeTab, wards, rooms, beds]);
  const filteredRows = currentRows.filter((record) => {
    const term = search.trim().toLowerCase();
    const configMatches = statusFilter === 'All statuses' || record.status === statusFilter;
    const occupancyMatches =
      activeTab !== 'bed' ||
      occupancyFilter === 'All occupancy' ||
      record.occupancy === occupancyFilter;
    let contentMatches = true;
    if (term) {
      const common = [record.code, record.name, record.type, record.typeLabel, record.customType];
      if (activeTab === 'ward') contentMatches = common.join(' ').toLowerCase().includes(term);
      if (activeTab === 'room') {
        const room = record;
        const wardName = wards.find((ward) => ward.id === room.wardId)?.name ?? '';
        contentMatches = [...common, wardName].join(' ').toLowerCase().includes(term);
      }
      if (activeTab === 'bed') {
        const bed = record;
        const wardName = wards.find((ward) => ward.id === bed.wardId)?.name ?? '';
        const roomName = rooms.find((room) => room.id === bed.roomId)?.name ?? '';
        contentMatches = [...common, wardName, roomName, bed.occupancy]
          .join(' ')
          .toLowerCase()
          .includes(term);
      }
    }
    return contentMatches && configMatches && occupancyMatches;
  });
  const openCreate = () => {
    if (inventoryLoading || inventoryError) return;
    setFormState({ kind: activeTab });
  };
  const openEdit = (kind, record) => setFormState({ kind, record });
  const selectModule = (module) => {
    setNotificationsOpen(false);
    setActiveModule(module);
    if (module === 'facilities') setInventoryReload((current) => current + 1);
    setSidebarOpen(false);
    setSelected(null);
    setFormState(null);
    setWorkflow(null);
  };
  const openProfile = (section = 'personal') => {
    setProfileInitialSection(section);
    selectModule('profile');
  };
  const saveRecord = async (kind, record, isEdit) => {
    const savedRecord =
      kind === 'ward'
        ? await saveWard(record, isEdit)
        : kind === 'room'
          ? await saveRoom(record, isEdit)
          : await saveBed(record, isEdit, bedInventoryOptions?.bedTypes ?? []);
    if (kind === 'ward') {
      setWards((current) =>
        isEdit
          ? current.map((item) => (item.id === savedRecord.id ? savedRecord : item))
          : [...current, savedRecord]
      );
    } else if (kind === 'room') {
      setRooms((current) =>
        isEdit
          ? current.map((item) => (item.id === savedRecord.id ? savedRecord : item))
          : [...current, savedRecord]
      );
    } else {
      setBeds((current) =>
        isEdit
          ? current.map((item) => (item.id === savedRecord.id ? savedRecord : item))
          : [...current, savedRecord]
      );
    }
    setFormState(null);
    setNotice(`${savedRecord.code} ${isEdit ? 'updated' : 'created'} in this branch.`);
    window.setTimeout(() => setNotice(''), 3200);
  };
  const createRecord = (kind) => getInitialRecord(kind, '');
  const getDependencyMessage = () => '';
  const applyWorkflow = async (action, kind, record, reason) => {
    if (kind === 'bed' && ['reserve', 'release-reservation', 'maintenance', 'release-maintenance', 'complete-cleaning'].includes(action)) {
      let updated;
      if (action === 'reserve') updated = await changeBedReservation(record.id, 'RESERVED', reason, bedInventoryOptions?.bedTypes ?? []);
      if (action === 'release-reservation') updated = await changeBedReservation(record.id, 'AVAILABLE', reason, bedInventoryOptions?.bedTypes ?? []);
      if (action === 'maintenance') updated = await changeBedMaintenance(record.id, 'MAINTENANCE', reason, bedInventoryOptions?.bedTypes ?? []);
      if (action === 'release-maintenance') updated = await changeBedMaintenance(record.id, 'AVAILABLE', reason, bedInventoryOptions?.bedTypes ?? []);
      if (action === 'complete-cleaning') updated = await completeBedCleaning(record.id, bedInventoryOptions?.bedTypes ?? []);
      setBeds((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      setSelected({ kind: 'bed', id: updated.id });
      setNotice(`${updated.code} occupancy changed to ${updated.occupancy}.`);
      window.setTimeout(() => setNotice(''), 3200);
      setWorkflow(null);
      return;
    }
    if (action === 'status') {
      const status = record.status === 'Active' ? 'INACTIVE' : 'ACTIVE';
      const updated = await changeFacilityStatus(
        kind,
        record.id,
        status,
        reason,
        bedInventoryOptions?.bedTypes ?? []
      );
      if (kind === 'ward')
        setWards((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      if (kind === 'room')
        setRooms((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      if (kind === 'bed')
        setBeds((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      setNotice(`${record.code} status updated in this branch.`);
      setSelected({ kind, id: record.id });
    } else if (action === 'remove') {
      const archived = await removeFacilityRecord(kind, record.id, reason, bedInventoryOptions?.bedTypes ?? []);
      if (kind === 'ward') setWards((current) => current.map((item) => item.id === archived.id ? archived : item));
      if (kind === 'room') setRooms((current) => current.map((item) => item.id === archived.id ? archived : item));
      if (kind === 'bed') setBeds((current) => current.map((item) => item.id === archived.id ? archived : item));
      setSelected({ kind, id: record.id });
      setNotice(`${record.code} archived from this branch.`);
    } else {
      await permanentlyDeleteFacilityRecord(kind, record.id);
      if (kind === 'ward') setWards((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'room') setRooms((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'bed') setBeds((current) => current.filter((item) => item.id !== record.id));
      setSelected(null);
      setNotice(`${record.code} permanently deleted from this branch.`);
    }
    window.setTimeout(() => setNotice(''), 3200);
    setWorkflow(null);
  };
  const wardCounts = wards.map((ward) => ({
    ...ward,
    roomCount: rooms.filter((room) => room.wardId === ward.id).length,
    bedCount: beds.filter((bed) => bed.wardId === ward.id).length,
  }));
  return (
    <div className="hms-shell">
      <HospitalAdminSidebar
        sidebarOpen={sidebarOpen}
        setSidebarOpen={setSidebarOpen}
        activeModule={activeModule}
        selectModule={selectModule}
        clinicalOpen={clinicalOpen}
        setClinicalOpen={setClinicalOpen}
        facilitiesOpen={facilitiesOpen}
        setFacilitiesOpen={setFacilitiesOpen}
        canTransfer={canTransfer}
      />
      <main className="hms-main">
        <HospitalAdminTopbar
          setSidebarOpen={setSidebarOpen}
          unreadNotificationCount={unreadNotificationCount}
          notificationsOpen={notificationsOpen}
          setNotificationsOpen={setNotificationsOpen}
        />
        {activeModule === 'dashboard' ? (
          <HospitalAdminDashboard
            onNavigate={(module) =>
              module === 'profile'
                ? openProfile(profileCompletion.isComplete ? 'personal' : 'contact')
                : selectModule(module)
            }
            profile={adminProfile}
            overview={dashboardData}
            loading={dashboardLoading}
            error={dashboardError}
            onRetry={() => setDashboardReload((current) => current + 1)}
          />
        ) : activeModule === 'profile' ? (
          <HospitalAdminProfile
            profile={adminProfile}
            onSave={saveAdminProfile}
            onPhotoUpload={saveAdminPhoto}
            onPhotoRemove={removeAdminPhoto}
            onChangePassword={changeHospitalAdminPassword}
            loading={profileLoading}
            loadError={profileError}
            onRetry={() => setProfileReload((current) => current + 1)}
            completion={profileCompletion}
            initialSection={profileInitialSection}
          />
        ) : activeModule === 'notifications' ? (
          <HospitalAdminNotifications
            onNavigate={selectModule}
            notifications={notifications}
            setNotifications={setNotifications}
          />
        ) : activeModule === 'branches' ||
          activeModule === 'departments' ||
          activeModule === 'price-management' ? (
          <HospitalAdminAuxiliaryScreen module={activeModule} />
        ) : activeModule === 'staff' ? (
          <StaffManagement />
        ) : activeModule === 'ipd-management' ? (
          <IPDManagement
            onToast={setNotice}
            section={ipdSection}
            onSectionChange={setIpdSection}
            sessionRole="HOSPITAL_ADMIN"
            canTransfer={canTransfer}
            canAdmit={canAdmit}
            canDischarge={canDischarge}
            canViewDischarges={canViewDischarges}
            canViewPatientIdentifiers={canViewPatientIdentifiers}
          />
        ) : activeModule === 'facilities' ? (
          <WardRoomBedManagement
            activeTab={activeTab}
            setActiveTab={setActiveTab}
            openCreate={openCreate}
            wards={wards}
            rooms={rooms}
            beds={beds}
            totalBeds={totalBeds}
            occupancyCounts={occupancyCounts}
            occupancyOptions={occupancyOptions}
            filteredRows={filteredRows}
            wardCounts={wardCounts}
            currentRows={currentRows}
            search={search}
            setSearch={setSearch}
            statusFilter={statusFilter}
            setStatusFilter={setStatusFilter}
            occupancyFilter={occupancyFilter}
            setOccupancyFilter={setOccupancyFilter}
            onSelectRecord={(record) => setSelected({ kind: activeTab, id: record.id })}
            loading={inventoryLoading}
            error={inventoryError}
            onRetry={() => setInventoryReload((current) => current + 1)}
          />
        ) : (
          <ClinicalConfigManagement module={activeModule} />
        )}
      </main>
      <HospitalAdminNotificationsDrawer
        open={notificationsOpen}
        onClose={() => setNotificationsOpen(false)}
        onNavigate={selectModule}
        onViewAll={() => selectModule('notifications')}
        notifications={notifications}
        setNotifications={setNotifications}
      />
      {sidebarOpen && (
        <button
          className="sidebar-scrim"
          onClick={() => setSidebarOpen(false)}
          aria-label="Close navigation overlay"
        />
      )}
      {notice && (
        <div className="toast-message" role="status">
          <span className="toast-check">{'\u2713'}</span>
          {notice}
          <button onClick={() => setNotice('')} aria-label="Dismiss notification">
            <X size={15} />
          </button>
        </div>
      )}
      {selectedRecord &&
        selected &&
        (selected.kind === 'ward' ? (
          <WardDetails
            record={selectedRecord}
            wards={wards}
            rooms={rooms}
            beds={beds}
            onClose={() => setSelected(null)}
            onEdit={() => openEdit(selected.kind, selectedRecord)}
            onStatus={() =>
              setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })
            }
            onRemove={() =>
              setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })
            }
            onHardDelete={() =>
              setWorkflow({ action: 'hard-delete', kind: selected.kind, record: selectedRecord })
            }
          />
        ) : selected.kind === 'room' ? (
          <RoomDetails
            record={selectedRecord}
            wards={wards}
            rooms={rooms}
            beds={beds}
            onClose={() => setSelected(null)}
            onEdit={() => openEdit(selected.kind, selectedRecord)}
            onStatus={() =>
              setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })
            }
            onRemove={() =>
              setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })
            }
            onHardDelete={() =>
              setWorkflow({ action: 'hard-delete', kind: selected.kind, record: selectedRecord })
            }
          />
        ) : (
          <BedDetails
            record={selectedRecord}
            wards={wards}
            rooms={rooms}
            beds={beds}
            onClose={() => setSelected(null)}
            onEdit={() => openEdit(selected.kind, selectedRecord)}
            onStatus={() =>
              setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })
            }
            onRemove={() =>
              setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })
            }
            onHardDelete={() =>
              setWorkflow({ action: 'hard-delete', kind: selected.kind, record: selectedRecord })
            }
            onOccupancyAction={(action) =>
              setWorkflow({ action, kind: 'bed', record: selectedRecord })
            }
          />
        ))}
      {formState &&
        (formState.kind === 'ward' ? (
          <WardForm
            existing={formState.record}
            wards={wards}
            rooms={rooms}
            beds={beds}
            initialRecord={() => createRecord('ward')}
            onCancel={() => setFormState(null)}
            onSave={(record, isEdit) => saveRecord('ward', record, isEdit)}
          />
        ) : formState.kind === 'room' ? (
          <RoomForm
            existing={formState.record}
            wards={wards}
            rooms={rooms}
            beds={beds}
            initialRecord={() => createRecord('room')}
            onCancel={() => setFormState(null)}
            onSave={(record, isEdit) => saveRecord('room', record, isEdit)}
          />
        ) : (
          <BedForm
            existing={formState.record}
            wards={wards}
            rooms={rooms}
            beds={beds}
            bedInventoryOptions={bedInventoryOptions}
            initialRecord={() => createRecord('bed')}
            onCancel={() => setFormState(null)}
            onSave={(record, isEdit) => saveRecord('bed', record, isEdit)}
          />
        ))}
      {workflow &&
        (['reserve', 'release-reservation', 'maintenance', 'release-maintenance', 'complete-cleaning'].includes(workflow.action) ? (
          <WorkflowDialog
            action={workflow.action}
            kind="bed"
            record={workflow.record}
            onCancel={() => setWorkflow(null)}
            onConfirm={(reason) => applyWorkflow(workflow.action, 'bed', workflow.record, reason)}
          />
        ) : workflow.action === 'status' ? (
          <ChangeStatusDialog
            kind={workflow.kind}
            record={workflow.record}
            blocker={getDependencyMessage(workflow.kind, workflow.record, 'status')}
            onCancel={() => setWorkflow(null)}
            onConfirm={(reason) => applyWorkflow('status', workflow.kind, workflow.record, reason)}
          />
        ) : workflow.action === 'remove' ? (
          <RemoveConfirmationDialog
            kind={workflow.kind}
            record={workflow.record}
            blocker={getDependencyMessage(workflow.kind, workflow.record, 'remove')}
            onCancel={() => setWorkflow(null)}
            onConfirm={(reason) => applyWorkflow('remove', workflow.kind, workflow.record, reason)}
          />
        ) : (
          <HardDeleteConfirmationDialog
            kind={workflow.kind}
            record={workflow.record}
            onCancel={() => setWorkflow(null)}
            onConfirm={(reason) => applyWorkflow('hard-delete', workflow.kind, workflow.record, reason)}
          />
        ))}
    </div>
  );
}
