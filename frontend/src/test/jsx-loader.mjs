import path from 'node:path';
import fs from 'node:fs/promises';
import { transform } from 'esbuild';
import { fileURLToPath, pathToFileURL } from 'node:url';

export async function resolve(specifier, context, nextResolve) {
  try { return await nextResolve(specifier, context); } catch (error) {
    if (!specifier.startsWith('.') && !specifier.startsWith('/')) throw error;
    const base = path.dirname(fileURLToPath(context.parentURL));
    for (const extension of ['.js', '.jsx']) { const candidate = path.resolve(base, `${specifier}${extension}`); try { await fs.access(candidate); return { url: pathToFileURL(candidate).href, shortCircuit: true }; } catch { /* try next extension */ } }
    throw error;
  }
}

export async function load(url, context, nextLoad) {
  if (!url.endsWith('.jsx')) return nextLoad(url, context);
  const source = await fs.readFile(fileURLToPath(url), 'utf8');
  const result = await transform(source, { loader: 'jsx', jsx: 'automatic', format: 'esm', sourcefile: fileURLToPath(url), sourcemap: 'inline' });
  return { format: 'module', source: result.code, shortCircuit: true };
}
