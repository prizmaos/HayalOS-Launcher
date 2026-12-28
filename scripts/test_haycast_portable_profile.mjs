import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const prefs=html.slice(html.indexOf("const prefsKey="),html.indexOf("let savedPrefs="));
 const custom=html.match(/\/\* CUSTOM_REMOTE_START \*\/([\s\S]*?)\/\* CUSTOM_REMOTE_END \*\//)?.[1];
 const portable=html.match(/\/\* PORTABLE_REMOTE_PROFILE_BEGIN \*\/([\s\S]*?)\/\* PORTABLE_REMOTE_PROFILE_END \*\//)?.[1];
 assert.ok(portable,'portable profile policy is missing');
 const storage=new Map();
 const c=vm.createContext({localStorage:{getItem:k=>storage.has(k)?storage.get(k):null,setItem:(k,v)=>storage.set(k,v),removeItem:k=>storage.delete(k)}});
 vm.runInContext(prefs+custom+"const customRemoteKey='haycast_custom_remote_v1';"+portable+";this.defaults=prefDefaults;this.buttons=customRemoteDefaults;this.encode=encodePortableRemote;this.decode=decodePortableRemote;this.capture=portableRawSnapshot;this.write=writePortableRemote;this.prefsKey=prefsKey;this.customKey=customRemoteKey;",c);
 return {c,storage};
}
const plain=x=>JSON.parse(JSON.stringify(x));
test('exports strict portable appearance and buttons, never connection/security preferences or identifiers',()=>{
 const {c}=harness();const text=c.encode({...c.defaults,deviceShortcutSets:true,token:'secret',base:'private',physicalKeys:true},c.buttons);
 const doc=JSON.parse(text);assert.equal(doc.kind,'haycast-remote-profile');assert.equal(doc.version,1);
 for(const key of ['deviceShortcutSets','token','base','reconnect','autoUpdate','physicalKeys','clientId'])assert.equal(key in doc.preferences,false);
 assert.equal(doc.buttons.length,c.buttons.length);assert.deepEqual(plain(c.decode(text)),doc);
});
test('rejects extra fields, bad numeric ranges, unknown actions, script objects and unbounded profiles rather than silently repairing',()=>{
 const {c}=harness();const doc=JSON.parse(c.encode(c.defaults,c.buttons));
 for(const changed of [{...doc,token:'secret'},{...doc,version:2},{...doc,preferences:{...doc.preferences,deviceShortcutSets:true}},{...doc,preferences:{...doc.preferences,size:999}},{...doc,preferences:{...doc.preferences,theme:1.1}},{...doc,buttons:[{...doc.buttons[0],action:'shell'}]},{...doc,buttons:[{...doc.buttons[0],action:['home']}]},{...doc,buttons:[{...doc.buttons[0],group:['navigation']}]},{...doc,buttons:[{...doc.buttons[0],icon:['home']}]},{...doc,buttons:[{...doc.buttons[0],color:['default']}]},{...doc,buttons:[{...doc.buttons[0],url:'https://example.com'}]},{...doc,buttons:Array(13).fill(doc.buttons[0])},{...doc,buttons:[{...doc.buttons[0],label:'bad\nlabel'}]}])assert.equal(c.decode(JSON.stringify(changed)),null);
 assert.equal(c.decode('x'.repeat(16385)),null);
 assert.equal(c.decode('{"__proto__":{}}'),null);
 assert.equal(c.decode('[]'),null);
});
test('reviewed import changes only two own settings keys, preserves connection options, refuses stale storage',()=>{
 const {c,storage}=harness();storage.set('haycast_token_secret','do-not-touch');
 const old={...c.defaults,reconnect:false,deviceShortcutSets:true,physicalKeys:false};storage.set(c.prefsKey,JSON.stringify(old));
 const doc=c.decode(c.encode({...old,size:130},[c.buttons[0]]));const baseline=c.capture();
 storage.set(c.customKey,'[]');assert.equal(c.write(baseline,old,doc),'stale');assert.equal(JSON.parse(storage.get(c.prefsKey)).size,100);
 const fresh=c.capture();assert.equal(c.write(fresh,old,doc),'ok');
 const actual=JSON.parse(storage.get(c.prefsKey));assert.equal(actual.size,130);assert.equal(actual.deviceShortcutSets,true);assert.equal(actual.physicalKeys,false);assert.equal(actual.reconnect,false);
 assert.equal(storage.get('haycast_token_secret'),'do-not-touch');assert.equal(JSON.parse(storage.get(c.customKey)).length,1);
});
test('newly opened but stale in-memory preferences cannot overwrite newer stored connection options',()=>{
 const {c,storage}=harness();const stale={...c.defaults,deviceShortcutSets:true};const latest={...stale,deviceShortcutSets:false,reconnect:false};
 storage.set(c.prefsKey,JSON.stringify(latest));
 const doc=c.decode(c.encode({...stale,size:130},c.buttons));
 assert.equal(c.write(c.capture(),stale,doc),'stale');
 assert.equal(JSON.parse(storage.get(c.prefsKey)).deviceShortcutSets,false);
});
test('failed second preference write is rolled back, without pretending the import succeeded',()=>{
 const {c,storage}=harness();storage.set(c.prefsKey,JSON.stringify(c.defaults));
 const before=c.capture(),doc=c.decode(c.encode({...c.defaults,size:120},c.buttons));
 let fail=true;const original=c.localStorage.setItem;c.localStorage.setItem=(k,v)=>{if(fail&&k===c.customKey){fail=false;throw Error('quota')}original(k,v)};
 assert.equal(c.write(before,c.defaults,doc),'failed');
 assert.equal(storage.get(c.prefsKey),before.prefs);assert.equal(storage.has(c.customKey),false);
});
test('real UI requires explicit review and confirmation, exports local JSON without network or command execution',()=>{
 assert.match(html,/id="pwaPortableProfile"/);assert.match(html,/id="portableProfileFile"/);assert.match(html,/id="confirmPortableProfile" disabled/);
 const ui=html.slice(html.indexOf('function showPortableProfile(){'),html.indexOf('/* PORTABLE_REMOTE_UI_END */'));
 assert.match(ui,/file\.size/);assert.match(ui,/file\.text\(\)/);assert.match(ui,/writePortableRemote\(/);assert.match(ui,/textContent/);assert.match(ui,/URL\.createObjectURL/);
 assert.doesNotMatch(ui,/\b(?:api|command|fetch)\s*\(/);
});
