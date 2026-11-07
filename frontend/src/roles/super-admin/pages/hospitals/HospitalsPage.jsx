import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';

import { apiFetch } from 'src/services/apiClient';

import { UserView } from 'src/sections/user/view';

const hospitalHeadLabel = [
  { id: 'name', label: 'Hospital Name' },
  { id: 'company', label: 'City' },
  { id: 'role', label: 'Hospital Type' },
  { id: 'status', label: 'Status' },
  { id: '' },
];

function HospitalsPage() {
  const navigate = useNavigate();
  const [registered, setRegistered] = useState([]);
  const [removedIds, setRemovedIds] = useState([]);
  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/organizations?size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to load hospitals.');
        if (active) setRegistered((body.data?.content || []).map((item) => ({
          id: item.id,
          name: item.name,
          company: item.city,
          role: item.hospitalType || item.type || '—',
          isVerified: false,
          status: item.status?.toLowerCase() || 'pending',
        })));
      })
      .catch(() => { if (active) setRegistered([]); });
    return () => { active = false; };
  }, []);
  const data = registered.filter((item) => !removedIds.includes(item.id));

  return (
    <UserView
      title="Hospitals"
      createLabel="New hospital"
      searchPlaceholder="Search hospital..."
      headLabel={hospitalHeadLabel}
      showVerified={false}
      data={data}
      onCreate={() => navigate('/super-admin/hospitals/create')}
      onView={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}`)}
      onEdit={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}/edit`)}
      onRemove={async (hospital) => {
        if (!window.confirm(`Delete hospital "${hospital.name}"? This cannot be undone.`)) return;
        try {
          const response = await apiFetch(`/api/v1/organizations/${hospital.id}`, {
            method: 'DELETE',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ organizationName: hospital.name }),
          });
          if (!response.ok) {
            const body = await response.json().catch(() => ({}));
            throw new Error(body.message || 'Unable to delete hospital.');
          }
          setRemovedIds((ids) => [...ids, hospital.id]);
        } catch (error) {
          alert(error.message || 'Delete failed. Please try again.');
        }
      }}
    />
  );
}

export { HospitalsPage };
