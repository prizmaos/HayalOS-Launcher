import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const start=html.indexOf('function captureMediaSession'),end=html.indexOf('async function sendShareLink',start);
 const nodes={fileInput:{files:[],value:''},fileReview:{textContent:''},sendFileBtn:{disabled:false},deviceLabel:{textContent:'Salon TV'},overlay:{classList:{contains:()=>true}}};
 const sent=[],ctx=vm.createContext({pendingFileReview:null,approved:true,disconnecting:false,base:'https://tv.test',token:'one',connectionGeneration:0,mediaGeneration:0,transferListSequence:0,transferListAbort:null,uploadBusy:false,downloadAbort:null,transferId:'',grantedScopes:new Set(['media']),document:{hidden:false},$:(id)=>nodes[id]||null,status:()=>{},uploadFile:(f)=>sent.push(f)});
 const protectedPolicy=html.split('/* HAYCAST_PROTECTED_BOOK_FILE_BEGIN */')[1].split('/* HAYCAST_PROTECTED_BOOK_FILE_END */')[0];
 vm.runInContext(protectedPolicy+'\n'+html.slice(start,end),ctx);
 assert.equal(typeof ctx.bindFileReview,'function','file review handler is not implemented');
 ctx.bindFileReview();
 return {ctx,nodes,sent,select(f){nodes.fileInput.files=[f];nodes.fileInput.onchange()}};
}
const file=(name='test.mp4',size=1024,type='video/mp4')=>({name,size,type});
test('selection shows actual filename, bytes, target and uncertainty without uploading',()=>{
 const h=harness(),f=file('<img onerror=evil>.mp4'); h.select(f);
 assert.equal(h.sent.length,0);assert.equal(h.nodes.sendFileBtn.disabled,false);
 for(const value of [f.name,'1024','video/mp4','Salon TV','bilinmiyor'])assert.match(h.nodes.fileReview.textContent,new RegExp(value.replace(/[.*+?^${}()|[\]\\]/g,'\\$&'),'i'));
 h.nodes.sendFileBtn.onclick();assert.deepEqual(h.sent,[f]);assert.equal(h.nodes.sendFileBtn.disabled,true);
 h.nodes.sendFileBtn.onclick();assert.equal(h.sent.length,1);
});
test('unsupported size is rejected and APK never claims automatic installation',()=>{
 const h=harness();
 for(const size of [0,512*1024*1024+1,NaN]){h.select(file('a.mp4',size));assert.equal(h.nodes.sendFileBtn.disabled,true);h.nodes.sendFileBtn.onclick()}
 assert.equal(h.sent.length,0);h.select(file('a.apk',100,'video/mp4'));assert.match(h.nodes.fileReview.textContent,/otomatik kurulmaz/i);
});
test('file replacement without a new review fails closed',()=>{
 const h=harness();h.select(file('a.mp4'));h.nodes.fileInput.files=[file('b.mp4')];h.nodes.sendFileBtn.onclick();assert.equal(h.sent.length,0);
 assert.equal(h.nodes.sendFileBtn.disabled,true);
});
test('permission loss, TV switch, hidden tab and replaced dialog refuse stale send',()=>{
 for(const change of [h=>h.ctx.grantedScopes.clear(),h=>h.ctx.token='two',h=>h.ctx.document.hidden=true,h=>h.ctx.mediaGeneration++,h=>h.nodes.fileInput={files:[]}]){const h=harness();h.select(file());change(h);h.nodes.sendFileBtn.onclick();assert.equal(h.sent.length,0)}
});
test('actual UI binds review and clears it on dialog and transfer session invalidation',()=>{
 assert.ok(/function bindDialog\(\)\{[^\n]*bindFileReview\(\)/.test(html));
 assert.ok(/function closeDialog\(\)\{[^\n]*clearFileReview\(/.test(html));
 assert.ok(/function openDialog\(title,html\)\{[^\n]*clearFileReview\(/.test(html));
 assert.ok(/function invalidateMediaTransfer\(\)\{[^\n]*clearFileReview\(/.test(html));
 assert.ok(/id="fileReview"/.test(html));
});
test('busy transfer does not consume reviewed file; user may retry after completion',()=>{
 const h=harness(),f=file();h.select(f);h.ctx.uploadBusy=true;h.nodes.sendFileBtn.onclick();assert.equal(h.sent.length,0);
 h.ctx.uploadBusy=false;h.nodes.sendFileBtn.onclick();assert.deepEqual(h.sent,[f]);
});
test('review state initializes before initial permission rendering invokes invalidation',()=>{
 assert.ok(html.indexOf('let pendingFileReview=null;')<html.indexOf('\napplyGrantedScopes();'));
});
