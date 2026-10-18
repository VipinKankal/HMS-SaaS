import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync, existsSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const project = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const src = path.join(project, 'src');
const requiredPages = [
  'Overview', 'Hospitals', 'CreateHospital', 'HospitalDetails', 'Subscriptions',
  'Storage', 'Alerts', 'Backups', 'UsersAndInvitations', 'Analytics',
  'Security', 'Settings', 'Profile',
];
function walk(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const full = path.join(dir, entry.name);
    return entry.isDirectory() ? walk(full) : [full];
  });
}

test('all 13 SUPER_ADMIN pages are separate React modules', () => {
  for (const page of requiredPages) {
    assert.ok(existsSync(path.join(src, 'pages', 'super-admin', `${page}.jsx`)), `Missing page ${page}`);
  }
  const app = readFileSync(path.join(src, 'App.jsx'), 'utf8');
  assert.ok(!app.includes('function Overview('), 'App.jsx must not embed page implementations');
  assert.ok(app.includes('StoreProvider'));
});

test('navigation routes cover all 13 pages', () => {
  const router = readFileSync(path.join(src, 'app', 'DashboardRouter.jsx'), 'utf8');
  const nav = readFileSync(path.join(src, 'config', 'navigation.jsx'), 'utf8');
  const paths = ['overview', 'hospitals', 'create-hospital', 'hospital-details',
    'subscriptions', 'storage', 'alerts', 'backups', 'users', 'analytics',
    'security', 'settings', 'profile'];
  for (const route of paths) {
    assert.ok(router.includes(`case '${route}'`), `Missing route ${route}`);
    assert.ok(nav.includes(`'${route}'`), `Missing navigation ${route}`);
  }
});

test('local JS and JSX imports resolve to actual source files', () => {
  for (const file of walk(src).filter((f) => /\.(js|jsx)$/.test(f))) {
    const content = readFileSync(file, 'utf8');
    for (const match of content.matchAll(/(?:from\s*|import\s*)['"](\.[^'"]+)['"]/g)) {
      const target = path.resolve(path.dirname(file), match[1]);
      assert.ok(['', '.js', '.jsx', '/index.js', '/index.jsx'].some((ext) => existsSync(target + ext)),
        `Broken import ${match[1]} in ${path.relative(src, file)}`);
    }
  }
});

test('static demo remains explicitly separated from backend APIs', () => {
  const context = readFileSync(path.join(src, 'context', 'DemoStore.jsx'), 'utf8');
  const login = readFileSync(path.join(src, 'pages', 'auth', 'Login.jsx'), 'utf8');
  assert.ok(context.includes('hms-static-hospitals-v2'));
  assert.ok(login.includes('No backend authentication'));
  assert.ok(existsSync(path.join(src, 'lib', 'axios.js')), 'Preserve original API infrastructure');
});

test('entry point imports App and CSS, and UI components avoid self-imports', () => {
  const main = readFileSync(path.join(src, 'main.jsx'), 'utf8');
  assert.match(main, /import App from ['"]\.\/App['"]/);
  assert.match(main, /import ['"]\.\/index\.css['"]/);
  for (const file of walk(path.join(src, 'components')).filter((f) => f.endsWith('.jsx') && !f.endsWith('ui.jsx'))) {
    const source = readFileSync(file, 'utf8');
    const component = path.basename(file, '.jsx');
    assert.ok(!source.includes(`import { ${component} } from './ui'`), `Self-import in ${component}`);
  }
});
