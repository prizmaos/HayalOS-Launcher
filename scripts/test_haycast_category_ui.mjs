import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const html=fs.readFileSync('haycast-pwa/index.html','utf8');
const policy=()=>{const m=html.match(/\/\* HAYCAST_FILE_CATEGORY_BEGIN \*\/([\s\S]*?)\/\* HAYCAST_FILE_CATEGORY_END \*\//);assert.ok(m);const c=vm.createContext({});vm.runInContext(m[1]+';this.group=sortedTransferFiles;this.label=transferCategoryLabel;',c);return c};
test('categories keep existing file IDs and stable ordering',()=>{
 const p=policy(),rows=[{id:'a',name:'p.pdf'},{id:'b',name:'x.mp4'},{id:'c',name:'a.apk'},{id:'d',name:'y.mp4'}];
 assert.deepEqual(Array.from(p.group(rows),x=>x.id),['b','d','a','c']);
 assert.equal(p.label(rows[2]),'APK dosyaları');
});
test('legacy or malformed category metadata does not alter allowed actions',()=>{
 const p=policy();
 assert.equal(p.label({name:'x.apk',category:'images'}),'APK dosyaları');
 assert.equal(p.label({name:'clip.webm'}),'Videolar');
 assert.equal(p.label({name:'unknown.exe',category:'packages'}),'Diğer');
 assert.equal(p.group([null,{name:'a.mp4'}]).length,0);
});
