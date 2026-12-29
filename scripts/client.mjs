import { execFileSync } from 'node:child_process';
import { writeFileSync, cpSync, existsSync, mkdtempSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { resolve } from 'node:path';
import { strict as assert } from 'node:assert';

const contract = resolve('../backend/target/openapi.json');
if (!existsSync(contract)) throw Error('Run backend Maven verification first');
const output = mkdtempSync(resolve('../backend/target/client-'));
const client = resolve('src/app/api');
execFileSync('docker', [
  'run', '--rm', '-v', contract + ':/spec.json:ro', '-v', output + ':/generated',
  'openapitools/openapi-generator-cli@sha256:868b97eb4e5080d2cdfd5b3eeaa4d52e4bbb7c56f14e234b08b0b0bc4f38a78f',
  'generate', '-g', 'typescript-angular', '-i', '/spec.json', '-o', '/generated',
  '--additional-properties=ngVersion=22.3.0,providedInRoot=true,hideGenerationTimestamp=true',
], { stdio: 'inherit' });

function sources(root) {
  return readdirSync(root, { recursive: true }).filter(name => name.endsWith('.ts')).sort();
}
const names = sources(output);
assert(names.length, 'Expected TypeScript output');
for (const name of names) {
  const file = resolve(output, name);
  writeFileSync(file, readFileSync(file, 'utf8').replace(/[ \t]+$/gm, '').trimEnd() + '\n');
}
if (!process.argv.includes('--check')) {
  cpSync(output, client, { recursive: true, filter: path => statSync(path).isDirectory() || path.endsWith('.ts') });
}
assert.deepEqual(readdirSync(client, {recursive: true}).filter(name => statSync(resolve(client, name)).isFile()).sort(), names);
for (const name of names) {
  const read = root => readFileSync(resolve(root, name), 'utf8').replaceAll('\r\n', '\n');
  assert.equal(read(client), read(output), 'Generated client drift in ' + name);
}
