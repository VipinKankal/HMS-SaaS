import { expect, test } from '@playwright/test';

const appointmentId = 'appointment-quantity-e2e';
const consultation = {
  id: 'consultation-quantity-e2e',
  status: 'DRAFT',
  chiefComplaint: '',
  assessment: '',
  advice: '',
  medicines: [],
  investigations: [],
  followUp: { required: false },
};
const appointment = {
  id: appointmentId,
  appointmentNumber: 'APT-QTY-E2E',
  patientId: 'patient-quantity-e2e',
  patientMrn: 'MRN-QTY-E2E',
  patientName: 'Quantity E2E Patient',
  patientAge: 35,
  patientGender: 'Female',
  consultationType: 'NEW',
};

test('doctor-private template quantity reaches and survives a consultation draft', async ({ page }) => {
  let templates = [];
  let savedMedicines = [];
  let draftPayload;

  await page.addInitScript(() => {
    const auth = {
      accessToken: 'e2e-doctor-token',
      issuedAt: Date.now(),
      accessTokenLifetimeSeconds: 3600,
    };
    localStorage.setItem('hms-doctor-auth', JSON.stringify(auth));
    sessionStorage.setItem('hms-doctor-auth:access-token', auth.accessToken);
  });

  await page.route('**/api/v1/**', async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    let status = 200;
    let data = [];

    if (path === '/api/v1/me') {
      data = {
        id: 'doctor-quantity-e2e',
        roles: ['DOCTOR'],
        permissions: ['CONSULTATION_CREATE', 'CONSULTATION_VIEW'],
      };
    } else if (path === '/api/v1/doctor/care-templates' && method === 'GET') {
      data = templates;
    } else if (path === '/api/v1/doctor/care-templates' && method === 'POST') {
      const body = request.postDataJSON();
      const created = {
        id: 'care-template-quantity-e2e',
        templateName: body.templateName,
        category: body.category,
        customCategoryName: body.customCategoryName,
        instructions: body.instructions,
        medicines: body.medicines,
        isFavorite: false,
      };
      templates = [...templates, created];
      status = 201;
      data = created;
    } else if (path === `/api/v1/doctor/appointments/${appointmentId}/consultation`) {
      if (method === 'PUT') {
        draftPayload = request.postDataJSON();
        savedMedicines = draftPayload.medicines;
      }
      data = {
        appointment,
        opdVisitId: 'visit-quantity-e2e',
        consultation: { ...consultation, medicines: savedMedicines },
      };
    }

    await route.fulfill({
      status,
      contentType: 'application/json',
      body: JSON.stringify({ success: true, data }),
    });
  });

  await page.goto('/doctor/templates');
  await page.getByRole('button', { name: 'Create template' }).click();
  await page.getByLabel('Template name').fill('E2E quantity plan');
  await page.getByLabel('Instructions').fill('Follow the prescribed course.');
  await page.getByLabel('Medicine name').fill('Cetirizine');
  await page.getByRole('textbox', { name: 'Dose' }).fill('1 tablet');
  await page.getByRole('textbox', { name: 'Frequency' }).fill('1-0-0');
  await page.getByRole('spinbutton', { name: 'Duration' }).fill('5');
  await page.getByLabel('Unit').selectOption('DAYS');
  await page.getByLabel('Qty').fill('12');
  await page.getByLabel('Food timing').selectOption('After food');
  await page.getByRole('button', { name: 'Add medicine to template' }).click();
  await page.getByRole('button', { name: 'Save template' }).click();
  await expect(page.getByText('E2E quantity plan')).toBeVisible();
  expect(templates[0].medicines[0].quantity).toBe(12);

  await page.goto(`/doctor/consultations?appointmentId=${appointmentId}`);
  await expect(page.getByText('Consultation draft')).toBeVisible();
  await page.getByRole('button', { name: 'Preview E2E quantity plan' }).click();
  await page.getByRole('button', { name: 'Apply to consultation' }).click();
  await expect(page.getByText(/Qty 12/)).toBeVisible();
  await page.getByRole('button', { name: 'Save draft' }).click();
  await expect(page.getByText('Clinical draft saved.')).toBeVisible();
  expect(draftPayload.medicines[0].quantity).toBe(12);

  await page.reload();
  await expect(page.getByText('Consultation draft')).toBeVisible();
  await page.getByRole('button', { name: '2 Medicines' }).click();
  await expect(page.getByText(/Qty 12/)).toBeVisible();
});
