const fs = require('fs');
const code = fs.readFileSync('D:\\HMS-SaaS-update\\frontend\\src\\components\\common\\table\\HmsDataTable.jsx', 'utf8');
let depth = 0;
let inString = false;
let stringChar = null;
let inComment = false;
for (let i = 0; i < code.length; i++) {
  if (inComment) {
    if (code[i] === '*' && code[i+1] === '/') { inComment = false; i++; }
    continue;
  }
  if (code[i] === '/' && code[i+1] === '*') { inComment = true; i++; continue; }
  if (inString) {
    if (code[i] === stringChar && code[i-1] !== '\\') inString = false;
    continue;
  }
  if (code[i] === '"' || code[i] === "'" || code[i] === '`') { inString = true; stringChar = code[i]; continue; }
  if ('({['.includes(code[i])) depth++;
  if (')}]'.includes(code[i])) depth--;
}
console.log('Final brace/paren depth:', depth);
if (depth !== 0) console.log('UNBALANCED!');
