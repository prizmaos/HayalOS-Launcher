import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const s=html.match(/\/\* HAYCAST_DEVICE_SHORTCUTS_START \*\/([\s\S]*?)\/\* HAYCAST_DEVICE_SHORTCUTS_END \*\//)?.[1];
 assert.ok(s,'device shortcut policy missing');
 const c=vm.createContext({});
 vm.runInContext(s+';this.scope=shortcutScopeIdentity;this.current=shortcutContextCurrent;this.read=parseDeviceShortcutSets;this.write=storeDeviceShortcutSet;this.remove=removeDeviceShortcutSet;',c);
 return c;
}
const id='a'.repeat(32),other='b'.repeat(32),slot={label:'Aile videosu',packageName:'com.example.player'};
test('per-device data uses only stable bounded pairing IDs, not tokens or endpoints',()=>{
 const p=harness(),a=p.write({},id,[slot]);
 assert.equal(a[id][0].label,slot.label);
 assert.equal(p.write(a,'https://example.invalid/secret',[slot]),null);
 const b=p.write(a,other,[{label:'Film',packageName:'com.example.film'}]);
 assert.equal(b[id][0].label,slot.label);
 assert.equal(Object.keys(b).length,2);
 assert.equal(p.remove(b,id)[other][0].label,'Film');
});
test('invalid records and oversized stores cannot be overwritten',()=>{
 const p=harness();
 assert.equal(p.read('broken'),null);
 assert.equal(p.read(JSON.stringify({[id]:[{label:'x',packageName:'http://bad'}]})),null);
 let data={};for(let i=0;i<8;i++){data=p.write(data,String(i).repeat(32),[slot]);assert.ok(data)}
 assert.equal(p.write(data,other,[slot]),null);
 assert.ok(p.write(data,'0'.repeat(32),[slot]));
});
test('stale device editor context or permissions cannot write another profile',()=>{
 const p=harness();const a=p.scope({enabled:true,approved:true,apps:true,client:id,base:'https://tv',token:'x',epoch:1});
 assert.equal(a.mode,'device');assert.equal(p.current(a,{...a}),true);
 assert.equal(p.current(a,{...a,token:'y'}),false);assert.equal(p.current(a,{...a,epoch:2}),false);
 assert.equal(p.current(a,{...a,apps:false}),false);
 assert.equal(p.scope({enabled:true,approved:false,apps:false,client:id}).mode,'unavailable');
});
test('actual editor and shortcut launch require a fresh session snapshot',()=>{
 assert.match(html,/field\(look,'deviceShortcutSets'/);
 assert.match(html,/function showShortcutSettings\(\)[\s\S]*?const captured=currentShortcutScope\(\)/);
 assert.match(html,/shortcutContextCurrent\(captured,currentShortcutScope\(\)\)/);
 assert.match(html,/function renderShortcuts\(\)[\s\S]*?shortcutContextCurrent\(renderedScope,currentShortcutScope\(\)\)/);
 assert.match(html,/function setDisconnected\(message,diagnostic=\x27connection\x27\)\{[^\n]*cancelRemoteInput\(\);shortcutEpoch\+\+/);
});
