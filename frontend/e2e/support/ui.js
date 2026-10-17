export function inputByLabel(page, label) {
  return page.locator(
    `xpath=//label[normalize-space(.)="${label}"]/following-sibling::input[1]`,
  );
}

export function selectByLabel(page, label) {
  return page.locator(
    `xpath=//label[normalize-space(.)="${label}"]/following-sibling::select[1]`,
  );
}

export async function fillByLabel(page, label, value) {
  await inputByLabel(page, label).fill(value);
}

export async function selectByLabelValue(page, label, value) {
  await selectByLabel(page, label).selectOption(value);
}

export async function login(page, email, password) {
  await page.goto('/login');
  await page.getByPlaceholder('Email').fill(email);
  await page.getByPlaceholder('Password').fill(password);
  await page.getByRole('button', { name: 'Sign In' }).click();
}
