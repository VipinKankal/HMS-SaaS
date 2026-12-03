import { useEffect, useState } from 'react';

import { AccountProfileLayout } from '../layouts/AccountProfileLayout';
import { getProfileFieldPermissions } from '../utils/profileFieldPermissions';
import { getProfileRoleConfig } from '../permissions/profileRoleConfig';
import {
  getAccountProfile,
  updateAccountProfile,
  changeAccountPassword,
  removeAccountProfilePhoto,
  uploadAccountProfilePhoto,
} from '../services/profileService';

export function MyProfilePage({
  role = 'HOSPITAL_OWNER',
  roleName = '',
  embedded = false,
  initialSection = 'personal',
  profileApi = null,
}) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [reload, setReload] = useState(0);
  const permissions = getProfileFieldPermissions(role);
  const roleConfig = getProfileRoleConfig(role);
  const effectiveRoleName = roleName || roleConfig.roleName;

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError('');
    const getProfile = profileApi?.getProfile ?? getAccountProfile;
    getProfile()
      .then((value) => {
        if (active) setProfile(value);
      })
      .catch((error) => {
        if (active) setLoadError(error instanceof Error ? error.message : 'Unable to load your profile.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [reload, profileApi]);

  useEffect(
    () => () => {
      if (profile?.photoUrl?.startsWith('blob:')) URL.revokeObjectURL(profile.photoUrl);
    },
    [profile?.photoUrl]
  );

  const saveProfile = async (value) => {
    const updates = role === 'HOSPITAL_ADMIN'
      ? value
      : { ...value, designation: null, employmentType: null, joiningDate: null };
    const updateProfile = profileApi?.updateProfile ?? updateAccountProfile;
    const saved = await updateProfile(updates);
    setProfile((current) => ({ ...saved, photoUrl: current?.photoUrl ?? '' }));
    return saved;
  };

  const savePhoto = async (file) => {
    const uploadPhoto = profileApi?.uploadPhoto ?? uploadAccountProfilePhoto;
    const saved = await uploadPhoto(file);
    setProfile(saved);
    return saved;
  };

  const removePhoto = async () => {
    const removePhoto = profileApi?.removePhoto ?? removeAccountProfilePhoto;
    const saved = await removePhoto();
    setProfile(saved);
    return saved;
  };

  const completion = {
    isComplete: Boolean(profile?.residentialAddress?.trim() && profile?.emergencyContact?.trim()),
    percentage: profile
      ? Math.round((Number(Boolean(profile.residentialAddress?.trim())) + Number(Boolean(profile.emergencyContact?.trim()))) * 50)
      : 0,
    missingFields: [
      !profile?.residentialAddress?.trim() && 'Residential address',
      !profile?.emergencyContact?.trim() && 'Emergency contact',
    ].filter(Boolean),
  };
  const changePassword = profileApi?.changePassword ?? changeAccountPassword;

  return (
    <AccountProfileLayout
      role={role}
      profile={profile}
      onSave={saveProfile}
      onPhotoUpload={savePhoto}
      onPhotoRemove={removePhoto}
      onChangePassword={changePassword}
      loading={loading}
      loadError={loadError}
      onRetry={() => setReload((value) => value + 1)}
      completion={completion}
      initialSection={initialSection}
      roleName={effectiveRoleName}
      editableFieldsBySection={permissions.editableFieldsBySection}
      allowedSections={roleConfig.allowedSections}
      showPhotoActions
      embedded={embedded}
    />
  );
}
