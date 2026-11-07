import { readFileSync, readdirSync } from 'node:fs';

const sourceDirectory = new URL('../src/', import.meta.url);
const files = readdirSync(sourceDirectory, { recursive: true })
  .filter((file) => /\.(test|spec)\.[cm]?[jt]sx?$/.test(file))
  .map((file) => file.replaceAll('\\', '/'))
  .sort();

export const nodeTests = files
  .filter((file) => /from\s+['"]node:test['"]/.test(readFileSync(new URL(file, sourceDirectory), 'utf8')))
  .map((file) => `src/${file}`);
export const vitestTests = files.map((file) => `src/${file}`).filter((file) => !nodeTests.includes(file));
