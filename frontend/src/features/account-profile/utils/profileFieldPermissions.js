export function getProfileFieldPermissions(role) {
  const commonSections = ['personal', 'contact', 'hospital', 'account', 'security', 'preferences'];

  if (role === 'HOSPITAL_ADMIN') {
    return {
      allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
      editableFieldsBySection: {
        personal: ['fullName', 'gender', 'dateOfBirth'],
        contact: ['email', 'mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
        employment: ['designation', 'employmentType', 'joiningDate'],
        preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
      },
    };
  }

  if (role === 'HOSPITAL_OWNER') {
    return {
      allowedSections: ['personal', 'contact', 'hospital', 'ownership', 'account', 'security', 'preferences'],
      editableFieldsBySection: {
        personal: ['fullName', 'gender', 'dateOfBirth'],
        contact: ['email', 'mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
        preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
      },
    };
  }

  if (role === 'RECEPTIONIST' || role === 'DOCTOR' || role === 'LABORATORY_STAFF' || role === 'RADIOLOGY_STAFF') {
    return {
      allowedSections: ['personal', 'contact', 'employment', 'hospital', 'account', 'security', 'preferences'],
      editableFieldsBySection: {
        personal: ['fullName', 'gender', 'dateOfBirth'],
        contact: ['email', 'mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
        preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
      },
    };
  }

  return {
    allowedSections: commonSections,
    editableFieldsBySection: {
      personal: ['fullName', 'gender', 'dateOfBirth'],
      contact: ['email', 'mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
      preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
    },
  };
}
