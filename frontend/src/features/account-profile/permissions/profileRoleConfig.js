import { PROFILE_ROLE_CONFIG } from '../constants/profileSections';

export function getProfileRoleConfig(role) {
  return PROFILE_ROLE_CONFIG[role] ?? PROFILE_ROLE_CONFIG.HOSPITAL_ADMIN;
}
