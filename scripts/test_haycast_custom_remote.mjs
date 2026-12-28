import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function policy(){
 const code=html.match(/\/\* CUSTOM_REMOTE_START \*\/([\s\S]*?)\/\* CUSTOM_REMOTE_END \*\//)?.[1];
 assert.ok(code,'custom remote policy is missing');
 const c=vm.createContext({});vm.runInContext(code+';this.defaults=customRemoteDefaults;this.normalize=normalizeCustomRemote;this.move=moveCustomRemote;this.valid=customRemoteContextCurrent;',c);return c;
}
const slot=(action='home',group='navigation',label='Ana',color='gold',icon='home')=>({action,group,label,color,icon});
test('custom remote permits only bounded existing harmless actions and styles',()=>{
 const c=policy(),r=c.normalize([slot(),slot('power'),slot('delete'),slot('home','bad'),slot('back','navigation','<bad>'),slot('back','navigation','Geri','evil','unknown')]);
 assert.equal(r.length,3);assert.equal(r[0].action,'home');assert.equal(r[1].label,'<bad>');assert.equal(r[2].color,'default');assert.equal(r[2].icon,'dot');
 assert.equal(c.normalize(Array.from({length:50},(_,i)=>slot(i%2?'back':'home','navigation','Tuş '+i))).length,12);
 assert.equal(c.normalize([]).length,0);assert.ok(c.defaults.length>0);
 assert.equal(c.normalize([slot(['home']),slot('home',['navigation'])]).length,0);
 assert.equal(c.normalize([slot('home','navigation','x\u202e','gold','home')])[0].label,'x');
});
test('reorder changes only within the current group and preserves other positions',()=>{
 const c=policy(),r=c.normalize([slot('home'),slot('play_pause','media','Oynat'),slot('back')]);
 const next=c.move(r,0,1);assert.equal(next[0].action,'back');assert.equal(next[1].action,'play_pause');assert.equal(next[2].action,'home');
 assert.equal(c.move(r,1,1)[1].action,'play_pause');
});
test('stale connection, token, generation or hidden session fails closed',()=>{
 const c=policy(),a={base:'https://tv.test',token:'one',generation:1,allowed:true};
 assert.equal(c.valid(a,{...a}),true);for(const b of [{...a,allowed:false},{...a,token:'two'},{...a,base:'https://other.tv'},{...a,generation:2}])assert.equal(c.valid(a,b),false);
});
test('custom panel and editor are accessible and exact command checks are present',()=>{
 assert.ok(/id="pwaCustomRemote"/.test(html));
 assert.ok(/id="editCustomRemote"/.test(html));
 assert.ok(/id="saveCustomRemote"/.test(html));
 assert.ok(/customRemoteContextCurrent\(captured,captureCustomRemoteContext\(\)\)/.test(html));
 assert.ok(/readCustomRemote\(\).*customRemoteContextCurrent|customRemoteContextCurrent.*readCustomRemote\(\)/s.test(html));
});
function ui(){
 const source=html.slice(html.indexOf('/* CUSTOM_REMOTE_START */'),html.indexOf('function showOther()'));
 const nodes=new Map(),store=new Map(),sent=[],status=[];
 const el=()=>({children:[],dataset:{},textContent:'',value:'',disabled:false,append(...x){this.children.push(...x)},appendChild(x){this.children.push(x)},replaceChildren(){this.children=[];this.textContent=''}});
 const ctx=vm.createContext({document:{hidden:false,createElement:el},localStorage:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)},readStored:k=>store.get(k)||'',approved:true,disconnecting:false,base:'https://tv.test',token:'one',remoteInputGeneration:1,voiceActionAllowed:a=>a!=='epg',command:async a=>{sent.push(a);return true},status:s=>status.push(s),$:(id)=>nodes.get(id)||null});
 ctx.openDialog=(title)=>{nodes.clear();for(const id of ['customRemotePanel','openCustomRemoteEditor','refreshCustomRemote','customRemoteEditor','addCustomRemote','resetCustomRemote','saveCustomRemote','cancelCustomRemote'])nodes.set(id,el());nodes.set('overlay',{classList:{contains:()=>true}})};
 vm.runInContext(source,ctx);
 return {ctx,nodes,store,sent,status};
}
test('real panel emits only the exact permitted action and refuses old TV or stale config',async()=>{
 const h=ui();h.ctx.showCustomRemote();const panel=h.nodes.get('customRemotePanel'),home=panel.children[1].children[0],epg=panel.children[3].children[2];
 assert.equal(epg.disabled,true);assert.equal(h.sent.length,0);
 await home.onclick();assert.deepEqual(h.sent,['home']);
 h.ctx.token='two';await home.onclick();assert.deepEqual(h.sent,['home']);
 h.ctx.showCustomRemote();const fresh=h.nodes.get('customRemotePanel').children[1].children[0];
 h.ctx.storeCustomRemote([]);await fresh.onclick();assert.deepEqual(h.sent,['home']);
});
test('real editor persists only on save, can delete, and stale editor cannot overwrite changed configuration',()=>{
 const h=ui();h.ctx.showCustomRemoteEditor();const editor=h.nodes.get('customRemoteEditor'),first=editor.children[0];
 first.children[1].children[1].value='Salon ana';first.children[1].children[1].oninput();assert.equal(h.ctx.readCustomRemote()[0].label,'Ana sayfa');
 h.nodes.get('saveCustomRemote').onclick();assert.equal(h.ctx.readCustomRemote()[0].label,'Salon ana');assert.equal(h.sent.length,0);
 h.ctx.showCustomRemoteEditor();const save=h.nodes.get('saveCustomRemote');h.ctx.storeCustomRemote([]);save.onclick();assert.equal(h.ctx.readCustomRemote().length,0);
});
test('busy custom button blocks duplicate activation until acknowledgement',async()=>{
 const h=ui();let ack;h.ctx.command=a=>{h.sent.push(a);return new Promise(resolve=>ack=resolve)};
 h.ctx.showCustomRemote();const home=h.nodes.get('customRemotePanel').children[1].children[0];
 const first=home.onclick();home.onclick();assert.deepEqual(h.sent,['home']);ack(true);await first;assert.equal(home.disabled,false);
});
