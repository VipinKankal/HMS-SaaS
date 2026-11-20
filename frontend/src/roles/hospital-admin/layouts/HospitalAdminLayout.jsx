'use client';

import { X } from 'lucide-react';
import { useMemo, useState } from 'react';

import HospitalAdminTopbar from './components/Header';
import HospitalAdminSidebar from '../navigation/Sidebar';
import BedForm from '../features/ward-room-bed/components/BedForm';
import WardForm from '../features/ward-room-bed/components/WardForm';
import RoomForm from '../features/ward-room-bed/components/RoomForm';
import { HospitalAdminProfile } from '../features/profile/ProfilePage';
import BedDetails from '../features/ward-room-bed/components/BedDetails';
import WardDetails from '../features/ward-room-bed/components/WardDetails';
import RoomDetails from '../features/ward-room-bed/components/RoomDetails';
import { HospitalAdminDashboard } from '../features/dashboard/DashboardPage';
import { HospitalAdminAuxiliaryScreen } from '../features/shared/AuxiliaryPage';
import { StaffManagement } from '../features/staff-management/StaffManagementPage';
import WardRoomBedManagement from '../features/ward-room-bed/WardRoomBedManagement';
import ChangeStatusDialog from '../features/ward-room-bed/components/ChangeStatusDialog';
import { HospitalAdminNotifications } from '../features/notifications/NotificationsPage';
import { ClinicalConfigManagement } from '../features/clinical-config/ClinicalConfigPage';
import { HospitalAdminNotificationsDrawer } from '../features/notifications/NotificationsDrawer';
import RemoveConfirmationDialog from '../features/ward-room-bed/components/RemoveConfirmationDialog';
import { hospitalAdminProfileSeed, profileCompletionPreview, initialAdminNotifications } from '../lib/hospital-admin-demo-data';
import { initialBeds, initialRooms, initialWards, bedTypeOptions, roomTypeOptions, wardTypeOptions, occupancyOptions, } from '../lib/ward-room-bed-data';

const getInitialRecord = (kind, code) => {
  if (kind === 'ward')
    return { id: crypto.randomUUID(), code, name: '', type: wardTypeOptions[0], customType: '', description: '', status: 'Active' };
  if (kind === 'room')
    return { id: crypto.randomUUID(), code, name: '', wardId: '', type: roomTypeOptions[0], customType: '', capacity: 1, description: '', status: 'Active' };
  return { id: crypto.randomUUID(), code, name: '', wardId: '', roomId: '', type: bedTypeOptions[0], customType: '', status: 'Active', occupancy: 'Available' };
};
export default function HospitalAdminLayout() {
  const [wards, setWards] = useState(initialWards);
  const [rooms, setRooms] = useState(initialRooms);
  const [beds, setBeds] = useState(initialBeds);
  const [activeTab, setActiveTab] = useState('ward');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('All statuses');
  const [occupancyFilter, setOccupancyFilter] = useState('All occupancy');
  const [selected, setSelected] = useState(null);
  const [formState, setFormState] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [notice, setNotice] = useState('');
  const [notifications, setNotifications] = useState(() => initialAdminNotifications.map((notification) => ({ ...notification, archived: Boolean(notification.archived) })));
  const unreadNotificationCount = notifications.filter((notification) => !notification.read && !notification.archived).length;
  const [adminProfile, setAdminProfile] = useState(() => ({ ...hospitalAdminProfileSeed }));
  const [profileInitialSection, setProfileInitialSection] = useState('personal');
  const missingProfileFields = [
    !adminProfile.residentialAddress?.trim() && 'Residential address',
    !adminProfile.emergencyContact?.trim() && 'Emergency contact',
  ].filter(Boolean);
  const profileCompletion = {
    isComplete: missingProfileFields.length === 0,
    percentage: missingProfileFields.length === 0 ? 100 : missingProfileFields.length === 1 ? 88 : profileCompletionPreview.percentage,
    missingFields: missingProfileFields,
  };
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [activeModule, setActiveModule] = useState('dashboard');
  const [clinicalOpen, setClinicalOpen] = useState(true);
  const [facilitiesOpen, setFacilitiesOpen] = useState(true);
  const selectedRecord = useMemo(() => {
    if (!selected)
      return null;
    const rows = selected.kind === 'ward' ? wards : selected.kind === 'room' ? rooms : beds;
    return rows.find((row) => row.id === selected.id) ?? null;
  }, [selected, wards, rooms, beds]);
  const occupancyCounts = useMemo(() => occupancyOptions.reduce((counts, status) => {
    counts[status] = beds.filter((bed) => bed.occupancy === status).length;
    return counts;
  }, {}), [beds]);
  const totalBeds = beds.length;
  const percentages = occupancyOptions.reduce((counts, status) => {
    counts[status] = totalBeds ? Number(((occupancyCounts[status] / totalBeds) * 100).toFixed(1)) : 0;
    return counts;
  }, {});
  const currentRows = useMemo(() => {
    if (activeTab === 'ward')
      return wards;
    if (activeTab === 'room')
      return rooms;
    return beds;
  }, [activeTab, wards, rooms, beds]);
  const filteredRows = currentRows.filter((record) => {
    const term = search.trim().toLowerCase();
    const configMatches = statusFilter === 'All statuses' || record.status === statusFilter;
    const occupancyMatches = activeTab !== 'bed' || occupancyFilter === 'All occupancy' || record.occupancy === occupancyFilter;
    let contentMatches = true;
    if (term) {
      const common = [record.code, record.name, record.type, record.customType];
      if (activeTab === 'ward')
        contentMatches = common.join(' ').toLowerCase().includes(term);
      if (activeTab === 'room') {
        const room = record;
        const wardName = wards.find((ward) => ward.id === room.wardId)?.name ?? '';
        contentMatches = [...common, wardName].join(' ').toLowerCase().includes(term);
      }
      if (activeTab === 'bed') {
        const bed = record;
        const wardName = wards.find((ward) => ward.id === bed.wardId)?.name ?? '';
        const roomName = rooms.find((room) => room.id === bed.roomId)?.name ?? '';
        contentMatches = [...common, wardName, roomName, bed.occupancy].join(' ').toLowerCase().includes(term);
      }
    }
    return contentMatches && configMatches && occupancyMatches;
  });
  const openCreate = () => setFormState({ kind: activeTab });
  const openEdit = (kind, record) => setFormState({ kind, record });
  const selectModule = (module) => {
    setNotificationsOpen(false);
    setActiveModule(module);
    setSidebarOpen(false);
    setSelected(null);
    setFormState(null);
    setWorkflow(null);
  };
  const openProfile = (section = 'personal') => {
    setProfileInitialSection(section);
    selectModule('profile');
  };
  const saveRecord = (kind, record, isEdit) => {
    const prefix = kind === 'ward' ? 'WRD' : kind === 'room' ? 'ROM' : 'BED';
    const allCodes = [...wards, ...rooms, ...beds].map((item) => item.code);
    const sequence = Math.max(0, ...allCodes.filter((code) => code.startsWith(`${prefix}-`)).map((code) => Number(code.split('-')[1]) || 0)) + 1;
    const savedRecord = { ...record, code: isEdit ? record.code : `${prefix}-${String(sequence).padStart(3, '0')}` };
    if (kind === 'ward') {
      const ward = savedRecord;
      setWards((current) => isEdit ? current.map((item) => item.id === ward.id ? ward : item) : [...current, ward]);
    }
    else if (kind === 'room') {
      const room = savedRecord;
      setRooms((current) => isEdit ? current.map((item) => item.id === room.id ? room : item) : [...current, room]);
    }
    else {
      const bed = savedRecord;
      setBeds((current) => isEdit ? current.map((item) => item.id === bed.id ? bed : item) : [...current, bed]);
    }
    setFormState(null);
    setNotice(`${kind[0].toUpperCase()}${kind.slice(1)} ${isEdit ? 'updated' : 'added'} in this preview.`);
    window.setTimeout(() => setNotice(''), 3200);
  };
  const createRecord = (kind) => getInitialRecord(kind, '');
  const getDependencyMessage = (kind, record, operation) => {
    if (kind === 'ward') {
      const ward = record;
      const wardRooms = rooms.filter((room) => room.wardId === ward.id);
      const wardBeds = beds.filter((bed) => bed.wardId === ward.id);
      if (operation === 'remove' && wardRooms.length)
        return `This ward contains ${wardRooms.length} room${wardRooms.length === 1 ? '' : 's'}. Remove or reassign those rooms first.`;
      if (operation === 'status' && wardRooms.some((room) => room.status === 'Active'))
        return 'This ward has active rooms. Deactivate its rooms before changing the ward status.';
      if (operation === 'remove' && wardBeds.length)
        return 'Beds are still linked to this ward. Historical links are preserved; this record cannot be removed.';
    }
    if (kind === 'room') {
      const room = record;
      const roomBeds = beds.filter((bed) => bed.roomId === room.id);
      if (operation === 'remove' && roomBeds.length)
        return `This room has ${roomBeds.length} configured bed${roomBeds.length === 1 ? '' : 's'}. Reassign or remove them first.`;
      if (operation === 'status' && roomBeds.some((bed) => bed.status === 'Active'))
        return 'This room has active beds. Deactivate its beds before changing the room status.';
    }
    if (kind === 'bed') {
      const bed = record;
      if (operation === 'remove' && bed.occupancy !== 'Available')
        return `Bed is ${bed.occupancy.toLowerCase()}; operationally linked beds cannot be removed.`;
      if (operation === 'status' && bed.occupancy !== 'Available')
        return `Bed is ${bed.occupancy.toLowerCase()}; resolve the operational status before deactivation.`;
    }
    return '';
  };
  const applyWorkflow = (action, kind, record) => {
    if (action === 'status') {
      const updated = { ...record, status: record.status === 'Active' ? 'Inactive' : 'Active' };
      if (kind === 'ward')
        setWards((current) => current.map((item) => item.id === record.id ? updated : item));
      if (kind === 'room')
        setRooms((current) => current.map((item) => item.id === record.id ? updated : item));
      if (kind === 'bed')
        setBeds((current) => current.map((item) => item.id === record.id ? updated : item));
      setNotice(`${record.code} status changed in this preview.`);
      setSelected({ kind, id: record.id });
    }
    else {
      if (kind === 'ward')
        setWards((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'room')
        setRooms((current) => current.filter((item) => item.id !== record.id));
      if (kind === 'bed')
        setBeds((current) => current.filter((item) => item.id !== record.id));
      setSelected(null);
      setNotice(`${record.code} removed from this preview.`);
    }
    window.setTimeout(() => setNotice(''), 3200);
    setWorkflow(null);
  };
  const wardCounts = wards.map((ward) => ({
    ...ward,
    roomCount: rooms.filter((room) => room.wardId === ward.id).length,
    bedCount: beds.filter((bed) => bed.wardId === ward.id).length,
  }));
  return (<div className="hms-shell"><HospitalAdminSidebar sidebarOpen={sidebarOpen} setSidebarOpen={setSidebarOpen} activeModule={activeModule} selectModule={selectModule} clinicalOpen={clinicalOpen} setClinicalOpen={setClinicalOpen} facilitiesOpen={facilitiesOpen} setFacilitiesOpen={setFacilitiesOpen} /><main className="hms-main"><HospitalAdminTopbar setSidebarOpen={setSidebarOpen} unreadNotificationCount={unreadNotificationCount} notificationsOpen={notificationsOpen} setNotificationsOpen={setNotificationsOpen} />{activeModule === 'dashboard' ? <HospitalAdminDashboard onNavigate={(module) => module === 'profile' ? openProfile(profileCompletion.isComplete ? 'personal' : 'contact') : selectModule(module)} onCompleteProfile={() => openProfile('contact')} profile={adminProfile} profileCompletion={profileCompletion} /> : activeModule === 'profile' ? <HospitalAdminProfile profile={adminProfile} onSave={setAdminProfile} completion={profileCompletion} initialSection={profileInitialSection} /> : activeModule === 'notifications' ? <HospitalAdminNotifications onNavigate={selectModule} notifications={notifications} setNotifications={setNotifications} /> : activeModule === 'branches' || activeModule === 'departments' || activeModule === 'price-management' ? <HospitalAdminAuxiliaryScreen module={activeModule} /> : activeModule === 'staff' ? <StaffManagement /> : activeModule === 'facilities' ? <WardRoomBedManagement activeTab={activeTab} setActiveTab={setActiveTab} openCreate={openCreate} wards={wards} rooms={rooms} beds={beds} totalBeds={totalBeds} occupancyCounts={occupancyCounts} occupancyOptions={occupancyOptions} percentages={percentages} filteredRows={filteredRows} wardCounts={wardCounts} currentRows={currentRows} search={search} setSearch={setSearch} statusFilter={statusFilter} setStatusFilter={setStatusFilter} occupancyFilter={occupancyFilter} setOccupancyFilter={setOccupancyFilter} onSelectRecord={(record) => setSelected({ kind: activeTab, id: record.id })} /> : <ClinicalConfigManagement module={activeModule} />}</main><HospitalAdminNotificationsDrawer open={notificationsOpen} onClose={() => setNotificationsOpen(false)} onNavigate={selectModule} onViewAll={() => selectModule('notifications')} notifications={notifications} setNotifications={setNotifications} />{sidebarOpen && <button className="sidebar-scrim" onClick={() => setSidebarOpen(false)} aria-label="Close navigation overlay" />}{notice && <div className="toast-message" role="status"><span className="toast-check">{"\u2713"}</span>{notice}<button onClick={() => setNotice('')} aria-label="Dismiss notification"><X size={15} /></button></div>}{selectedRecord && selected && (selected.kind === 'ward' ? <WardDetails record={selectedRecord} wards={wards} rooms={rooms} beds={beds} onClose={() => setSelected(null)} onEdit={() => openEdit(selected.kind, selectedRecord)} onStatus={() => setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })} onRemove={() => setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })} /> : selected.kind === 'room' ? <RoomDetails record={selectedRecord} wards={wards} rooms={rooms} beds={beds} onClose={() => setSelected(null)} onEdit={() => openEdit(selected.kind, selectedRecord)} onStatus={() => setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })} onRemove={() => setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })} /> : <BedDetails record={selectedRecord} wards={wards} rooms={rooms} beds={beds} onClose={() => setSelected(null)} onEdit={() => openEdit(selected.kind, selectedRecord)} onStatus={() => setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord })} onRemove={() => setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord })} />)}{formState && (formState.kind === 'ward' ? <WardForm existing={formState.record} wards={wards} rooms={rooms} beds={beds} initialRecord={() => createRecord('ward')} onCancel={() => setFormState(null)} onSave={(record, isEdit) => saveRecord('ward', record, isEdit)} /> : formState.kind === 'room' ? <RoomForm existing={formState.record} wards={wards} rooms={rooms} beds={beds} initialRecord={() => createRecord('room')} onCancel={() => setFormState(null)} onSave={(record, isEdit) => saveRecord('room', record, isEdit)} /> : <BedForm existing={formState.record} wards={wards} rooms={rooms} beds={beds} initialRecord={() => createRecord('bed')} onCancel={() => setFormState(null)} onSave={(record, isEdit) => saveRecord('bed', record, isEdit)} />)}{workflow && (workflow.action === 'status' ? <ChangeStatusDialog kind={workflow.kind} record={workflow.record} blocker={getDependencyMessage(workflow.kind, workflow.record, 'status')} onCancel={() => setWorkflow(null)} onConfirm={() => applyWorkflow('status', workflow.kind, workflow.record)} /> : <RemoveConfirmationDialog kind={workflow.kind} record={workflow.record} blocker={getDependencyMessage(workflow.kind, workflow.record, 'remove')} onCancel={() => setWorkflow(null)} onConfirm={() => applyWorkflow('remove', workflow.kind, workflow.record)} />)}</div>);
}
