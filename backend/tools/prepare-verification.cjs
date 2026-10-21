const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const repo = path.resolve(__dirname, '../..');
const destination = path.join(repo, '.verification-current');
if (fs.existsSync(destination)) throw new Error('Verification copy already exists; preserve it until its processes stop.');
const hashes = {};
function copy(from, to) {
  fs.mkdirSync(to, { recursive: true });
  for (const entry of fs.readdirSync(from, { withFileTypes: true })) {
    const source = path.join(from, entry.name), target = path.join(to, entry.name);
    if (entry.isDirectory()) copy(source, target);
    else { fs.copyFileSync(source, target); hashes[path.relative(repo, source)] = crypto.createHash('sha256').update(fs.readFileSync(source)).digest('hex'); }
  }
}
for (const folder of ['src', 'scripts', 'docs']) copy(path.join(repo, 'backend', folder), path.join(destination, 'backend', folder));
fs.copyFileSync(path.join(repo, 'backend/pom.xml'), path.join(destination, 'backend/pom.xml'));
copy(path.join(repo, 'docs/HMS_SaaS_backend_5_Documents/02-Database-Specification-103-Tables'), path.join(destination, 'docs/HMS_SaaS_backend_5_Documents/02-Database-Specification-103-Tables'));
fs.writeFileSync(path.join(destination, 'source-hashes.json'), JSON.stringify(hashes, null, 2));
console.log('Prepared isolated verification sources.');
