import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const start=html.indexOf('function captureMediaSession'),end=html.indexOf('let mirrorTimer=',start);
 const declarations=html.slice(html.indexOf('let pendingFileReview=null;'),html.indexOf('let mediaGeneration=0')+'let mediaGeneration=0,transferListSequence=0,transferListAbort=null;'.length);
 const nodes=[],requests=[];
 const node=()=>({style:{},children:[],textContent:'',replaceChildren(){this.children=[];this.textContent=''},append(...n){this.children.push(...n)},appendChild(n){this.children.push(n)}});
 const box=node();
 const c=vm.createContext({AbortController,shareParams:new URLSearchParams(),URLSearchParams,guestSession:null,approved:true,disconnecting:false,base:'https://tv.test',token:'old',connectionGeneration:0,grantedScopes:new Set(['media']),transferId:'',transferCancelRequested:false,document:{hidden:false,createElement:()=>node()},window:{confirm:()=>true},confirm:()=>true,console,status(){},$:(id)=>id==='fileList'?box:null,api:(path,opts)=>new Promise(resolve=>requests.push({path,opts,resolve})),setTimeout,clearTimeout});
 vm.runInContext(declarations+'\n'+html.slice(start,end)+';this.refresh=refreshFiles;this.upload=uploadFile;this.download=downloadTransfer;this.invalidate=typeof invalidateMediaTransfer==="function"?invalidateMediaTransfer:()=>{};this.capture=typeof captureMediaSession==="function"?captureMediaSession:()=>null;this.valid=typeof mediaSessionCurrent==="function"?mediaSessionCurrent:()=>false;',c);
 return {c,box,requests};
}
const tick=async()=>{for(let i=0;i<12;i++)await Promise.resolve()};
const reply=(files)=>({ok:true,json:async()=>({ok:true,active:[],completed:files.map(f=>({...f,id:f.id.padEnd(32,'a'),outgoing:false}))})});
test('old file-list response cannot repopulate after same-TV disconnect/reconnect',async()=>{
 const h=harness(),first=h.c.refresh();await tick();h.c.invalidate();h.c.approved=false;h.c.approved=true;
 h.requests.shift().resolve(reply([{id:'b',name:'old-private.txt',bytes:3}]));await first;assert.equal(h.box.children.length,0);
 const next=h.c.refresh();await tick();h.requests.shift().resolve(reply([{id:'c',name:'new.txt',bytes:3}]));await next;assert.equal(h.box.children.length,1);assert.match(h.box.children[0].children[0].textContent,/new.txt/);
});
test('old rendered delete action after TV/token change cannot mutate the new session',async()=>{
 const h=harness(),first=h.c.refresh();await tick();h.requests.shift().resolve(reply([{id:'b',name:'old.txt',bytes:3}]));await first;
 const remove=h.box.children[0].children[2];h.c.base='https://another.test';h.c.token='new';const action=remove.onclick();await tick();assert.equal(h.requests.length,0);await action;
});
test('media scope invalidation invalidates captured same TV session',()=>{
 const h=harness(),scope=h.c.capture();assert.equal(h.c.valid(scope),true);h.c.invalidate();assert.equal(h.c.valid(scope),false);
 assert.match(html,/function setDisconnected\(message,diagnostic=\x27connection\x27\)\{[^\n]*invalidateMediaTransfer\(/);
 assert.match(html,/function closeDialog\(\)\{[^}]*clearTransferList\(/);
});
test('late upload start response never assigns an old TV transfer ID or sends chunks',async()=>{
 const h=harness();const job=h.c.upload({name:'a.txt',type:'text/plain',size:1});
 await tick();assert.equal(h.requests[0].path,'/transfer/start');h.c.invalidate();h.c.approved=false;h.c.approved=true;
 h.requests.shift().resolve({ok:true,json:async()=>({id:'old-transfer',offset:0})});await job;
 assert.equal(h.c.transferId,'');assert.equal(h.requests.length,0);
});
test('download picker result that returns after scope loss cannot write the file',async()=>{
 const h=harness();let choose,created=false;
 h.c.window.showSaveFilePicker=()=>new Promise(resolve=>choose=resolve);
 const download=h.c.download({id:'file-a',name:'a.txt',bytes:1});await tick();
 h.c.invalidate();h.c.approved=false;h.c.approved=true;
 choose({createWritable:async()=>{created=true;throw Error('unexpected')}});
 await download;assert.equal(created,false);assert.equal(h.requests.length,0);
});
