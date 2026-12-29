import {build} from 'esbuild';
import fs from 'fs';
const r = await build({entryPoints:['src/main.js'],bundle:true,minify:true,format:'iife',write:false,target:'es2019'});
const js = r.outputFiles[0].text.replace(/<\/script/g,'<\\/script');
const html = fs.readFileSync('src/index.html','utf8').replace('/*JS*/',()=>js);
fs.mkdirSync('docs',{recursive:true});
fs.writeFileSync('docs/index.html',html);
console.log('docs/index.html', (html.length/1024|0)+'KB');
