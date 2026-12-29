import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const source=html.slice(html.indexOf('let commandTail='),html.indexOf('async function sendGesture'));
 const sent=[],feedback=[],pending=[];
 const c=vm.createContext({Promise,Set,AbortController,performance:{now:()=>1000},setTimeout:(fn,ms)=>ms===90?(fn(),0):0,clearTimeout:()=>{},document:{hidden:false,addEventListener(){}},pwaPrefs:{},approved:true,guestSession:null,disconnecting:false,base:'https://tv.example',token:'test',grantedScopes:new Set(['remote']),commandScope:()=> 'remote',commandFeedback:(v)=>feedback.push(v),api:(_p,o)=>{sent.push(JSON.parse(o.body).action);return new Promise(resolve=>pending.push(()=>resolve({ok:true,json:async()=>({ok:true})})))},$(){return {classList:{contains:()=>true}}}});
 vm.runInContext(source+';this.send=command;this.invalidate=typeof invalidateRemoteInput==="function"?invalidateRemoteInput:()=>{};',c);
 return {c,sent,feedback,pending};
}
const tick=async()=>{for(let i=0;i<12;i++)await Promise.resolve()};
test('old queued command is never replayed after same TV reconnect',async()=>{
 const h=harness(),a=h.c.send('up'),b=h.c.send('right');
 await tick();assert.deepEqual(h.sent,['up']);h.c.invalidate();h.c.approved=false;h.c.approved=true;
 h.pending.shift()();await a;await tick();if(h.pending.length)h.pending.shift()();assert.equal(await b,false);assert.deepEqual(h.sent,['up']);
});
test('hidden or explicitly disconnecting page cannot queue remote commands',async()=>{
 const h=harness();h.c.document.hidden=true;const a=h.c.send('up');await tick();if(h.pending.length)h.pending.shift()();assert.equal(await a,false);assert.deepEqual(h.sent,[]);
 h.c.document.hidden=false;h.c.disconnecting=true;const b=h.c.send('down');await tick();if(h.pending.length)h.pending.shift()();assert.equal(await b,false);assert.deepEqual(h.sent,[]);
});
test('invalidation suppresses old responses; fresh input still works',async()=>{
 const h=harness(),a=h.c.send('up');await tick();h.c.invalidate();h.pending.shift()();assert.equal(await a,false);assert.doesNotMatch(h.feedback.at(-1)||'',/tarafından alındı/);
 const b=h.c.send('ok');await tick();if(h.pending.length)h.pending.shift()();assert.equal(await b,true);assert.deepEqual(h.sent,['up','ok']);
});
test('network loss, logout, hidden/blur and lost remote permission cancel input',()=>{
 assert.match(html,/function setDisconnected\(message,diagnostic=\x27connection\x27\)\{[^\n]*cancelRemoteInput\(/);
 assert.match(html,/disconnecting=true;[^\n]*cancelRemoteInput\(/);
 assert.match(html,/window\.addEventListener\('blur',cancelRemoteInput\)/);
 assert.match(html,/document\.hidden\)cancelRemoteInput\(\)/);
 assert.match(html,/if\(!grantedScopes\.has\('remote'\)\)cancelRemoteInput\(\)/);
 assert.match(html,/function cancelRemoteInput\(\)\{[^}]*padGestureMachine\.reset\(\);touchPointers\.clear\(\)/);
});
