const fs = require('fs');
const code = fs.readFileSync('./src/components/common/table/HmsDataTable.jsx', 'utf8');
const lines = code.split('\n');
for (let i = 0; i < lines.length; i++) {
  const line = lines[i];
  for (let j = 0; j < line.length; j++) {
    if (line[j] === '/') {
      const before = line.substring(0, j);
      const openTags = (before.match(/</g) || []).length;
      const closeTags = (before.match(/>/g) || []).length;
      const inJsxTag = openTags > closeTags;
      const singleQuotes = (before.match(/'/g) || []).length;
      const doubleQuotes = (before.match(/"/g) || []).length;
      const inString = singleQuotes % 2 === 1 || doubleQuotes % 2 === 1;
      if (!inJsxTag && !inString) {
        console.log('Line ' + (i+1) + ': / at pos ' + j + ': ' + line.substring(Math.max(0,j-30), j+30));
      }
    }
  }
}
console.log('Done checking slashes');
