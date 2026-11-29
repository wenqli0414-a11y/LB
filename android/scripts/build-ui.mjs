import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import fs from 'node:fs/promises';
const android=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const dependencyRoot=path.resolve(android,'..');
const require=createRequire(path.join(dependencyRoot,'package.json'));
const {build}=require('esbuild');
const out=path.join(android,'app/src/main/assets');
await build({entryPoints:[path.join(android,'ui/main.tsx')],bundle:true,minify:true,format:'iife',platform:'browser',target:['chrome100'],jsx:'automatic',define:{'process.env.NODE_ENV':'"production"'},nodePaths:[path.join(dependencyRoot,'node_modules')],outfile:path.join(out,'app.js'),metafile:true}).then(async result=>{
 await fs.mkdir(path.join(android,'build'),{recursive:true});await fs.writeFile(path.join(android,'build/ui-metafile.json'),JSON.stringify(result.metafile));
});
await fs.copyFile(path.join(android,'ui/index.html'),path.join(out,'index.html'));
console.log('Bundled Android UI, curriculum and local styles. No remote assets.');

