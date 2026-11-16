import { spawnSync } from 'node:child_process';

import { nodeTests } from './test-files.mjs';

if (nodeTests.length === 0) throw new Error('No Node unit tests discovered under src.');
const result = spawnSync(process.execPath, ['--test', ...nodeTests], { stdio: 'inherit' });
if (result.error) throw result.error;
process.exitCode = result.status ?? 1;
