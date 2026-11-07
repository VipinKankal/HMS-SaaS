const fs = require('fs');
const code = fs.readFileSync('./src/components/common/table/HmsDataTable.jsx', 'utf8');
const lines = code.split('\n');
let found = false;
for (let i = 0; i < lines.length; i++) {
  const line = lines[i];
  for (let j = 0; j < line.length; j++) {
    if (line[j] === '/') {
      // Check context: is this inside a string?
      const before = line.substring(0, j);
      const sq = (before.match(/'/g) || []).length;
      const dq = (before.match(/"/g) || []).length;
      const inStr = sq % 2 === 1 || dq % 2 === 1;
      // Check if inside JSX tag
      const lt = (before.match(/</g) || []).length;
      const gt = (before.match(/>/g) || []).length;
      const inTag = lt > gt;
      console.log('L' + (i+1) + ':' + j + ' inStr=' + inStr + ' inTag=' + inTag + ' context=...' + line.substring(Math.max(0,j-15), j+15) + '...');
      found = true;
    }
  }
}
if (!found) console.log('No slashes found');
console.log('Done');
