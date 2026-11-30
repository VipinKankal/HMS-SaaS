export const staffRoles = ['Doctor', 'Receptionist', 'Lab staff', 'Radiology staff'];
export const initialStaff = [
    {
        id: 'staff-1', staffId: 'STF-001', role: 'Doctor', firstName: 'Maya', middleName: 'Lin', lastName: 'Chen',
        email: 'maya.chen@example.test', mobile: '+1 (202) 555-0148', gender: 'Female', dateOfBirth: '1983-04-18',
        streetAddress: '18 Willow Lane', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Full-time', joiningDate: '2020-06-15', professionalQualification: 'MD', specialization: 'Internal Medicine',
        registrationNumber: 'SAMPLE-MC-2048', registrationAuthority: 'City Medical Board', registrationJurisdiction: 'North District',
        designation: 'Consultant', deskAssignment: '', labSection: '', modalityExpertise: '', status: 'Active', invitationRequested: false,
    },
    {
        id: 'staff-2', staffId: 'STF-002', role: 'Doctor', firstName: 'Aaron', middleName: '', lastName: 'Patel',
        email: 'aaron.patel@example.test', mobile: '+1 (202) 555-0113', gender: 'Male', dateOfBirth: '1979-09-02',
        streetAddress: '402 Harbor Street', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Part-time', joiningDate: '2022-02-07', professionalQualification: 'MBBS, MD', specialization: 'Pediatrics',
        registrationNumber: 'SAMPLE-MC-3197', registrationAuthority: 'City Medical Board', registrationJurisdiction: 'North District',
        designation: 'Attending Physician', deskAssignment: '', labSection: '', modalityExpertise: '', status: 'Active', invitationRequested: false,
    },
    {
        id: 'staff-3', staffId: 'STF-003', role: 'Receptionist', firstName: 'Daniel', middleName: '', lastName: 'Brooks',
        email: 'daniel.brooks@example.test', mobile: '+1 (202) 555-0171', gender: 'Male', dateOfBirth: '1991-01-22',
        streetAddress: '76 Cedar Avenue', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Full-time', joiningDate: '2023-11-01', professionalQualification: '', specialization: '',
        registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '', designation: 'Front Desk Associate',
        deskAssignment: 'Main lobby · Desk 02', labSection: '', modalityExpertise: '', status: 'Active', invitationRequested: false,
    },
    {
        id: 'staff-4', staffId: 'STF-004', role: 'Lab staff', firstName: 'Sofia', middleName: 'Jin', lastName: 'Kim',
        email: 'sofia.kim@example.test', mobile: '+1 (202) 555-0194', gender: 'Female', dateOfBirth: '1987-07-14',
        streetAddress: '9 Meadow Court', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Full-time', joiningDate: '2021-08-23', professionalQualification: 'BSc Medical Laboratory Science', specialization: 'Clinical Chemistry',
        registrationNumber: 'SAMPLE-ALB-5812', registrationAuthority: 'Allied Health Board', registrationJurisdiction: 'North District',
        designation: 'Senior Technologist', deskAssignment: '', labSection: 'Clinical Chemistry', modalityExpertise: '', status: 'Active', invitationRequested: false,
    },
    {
        id: 'staff-5', staffId: 'STF-005', role: 'Radiology staff', firstName: 'Olivia', middleName: 'Mae', lastName: 'Reyes',
        email: 'olivia.reyes@example.test', mobile: '+1 (202) 555-0127', gender: 'Female', dateOfBirth: '1985-11-09',
        streetAddress: '215 Alder Road', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Contract', joiningDate: '2024-03-18', professionalQualification: 'BSc Radiologic Technology', specialization: 'Diagnostic Imaging',
        registrationNumber: 'SAMPLE-RT-7406', registrationAuthority: 'Allied Health Board', registrationJurisdiction: 'North District',
        designation: 'Senior Imaging Technologist', deskAssignment: '', labSection: '', modalityExpertise: 'CT · MRI', status: 'Inactive', invitationRequested: false,
    },
    {
        id: 'staff-6', staffId: 'STF-006', role: 'Receptionist', firstName: 'Nora', middleName: '', lastName: 'Ellis',
        email: 'nora.ellis@example.test', mobile: '+1 (202) 555-0189', gender: 'Prefer not to say', dateOfBirth: '1994-05-30',
        streetAddress: '63 Birch Way', city: 'Northfield', state: 'CA', postalCode: '94016', country: 'United States',
        employmentType: 'Part-time', joiningDate: '2022-10-10', professionalQualification: '', specialization: '',
        registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '', designation: 'Patient Services Associate',
        deskAssignment: 'Outpatient · Desk 04', labSection: '', modalityExpertise: '', status: 'Removed', invitationRequested: false,
    },
];
export function roleDescription(role) {
    switch (role) {
        case 'Doctor': return 'Medical practitioner';
        case 'Receptionist': return 'Front desk and patient services';
        case 'Lab staff': return 'Laboratory operations';
        case 'Radiology staff': return 'Imaging services';
        default: return '';
    }
}
export function rolePosition(member) {
    switch (member.role) {
<<<<<<< HEAD
        case 'Doctor': return member.specialization || member.designation || member.departmentNames || '';
        case 'Receptionist': return member.deskAssignment || member.designation || member.departmentNames || '';
        case 'Lab staff': return member.labSection || member.designation || member.departmentNames || '';
        case 'Radiology staff': return member.modalityExpertise || member.designation || member.departmentNames || '';
        default: return member.designation || member.departmentNames || '';
=======
        case 'Doctor': return member.specialization || member.designation;
        case 'Receptionist': return member.deskAssignment || member.designation;
        case 'Lab staff': return member.labSection || member.designation;
        case 'Radiology staff': return member.modalityExpertise || member.designation;
        default: return member.designation || '';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    }
}
export function fullName(member) {
    return [member.firstName, member.middleName, member.lastName].filter(Boolean).join(' ');
}
export function formatStaffDate(value) {
    if (!value) return '—';
    if (typeof value !== 'string') return 'Invalid date';

    const dateOnly = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
    let date;
    if (dateOnly) {
        const year = Number(dateOnly[1]);
        const month = Number(dateOnly[2]);
        const day = Number(dateOnly[3]);
        date = new Date(Date.UTC(year, month - 1, day));
        if (
            date.getUTCFullYear() !== year ||
            date.getUTCMonth() !== month - 1 ||
            date.getUTCDate() !== day
        ) {
            return 'Invalid date';
        }
    } else {
        date = new Date(value);
    }

    if (Number.isNaN(date.getTime())) return 'Invalid date';
    return new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeZone: 'UTC' }).format(date);
}
