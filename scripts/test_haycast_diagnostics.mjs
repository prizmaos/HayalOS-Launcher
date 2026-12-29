import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function contextFor(responses,valid=()=>true,timer=setTimeout){
 const source=html.match(/\/\* HAYCAST_DIAGNOSTIC_POLICY_START \*\/([\s\S]*?)\/\* HAYCAST_DIAGNOSTIC_POLICY_END \*\//)?.[1];
 assert.ok(source,'connection diagnostic implementation is missing');
 let elapsed=0;const calls=[];
 const c=vm.createContext({AbortController,setTimeout:timer,clearTimeout,performance:{now:()=>elapsed}});
 vm.runInContext(source+';this.measure=measureHayCastConnection;this.summary=summarizeHayCastConnection;',c);
 const request=async(path,opts)=>{calls.push([path,opts.method]);const response=responses[calls.length-1];elapsed+=response.ms||0;if(response.error)throw response.error;return {status:response.code,ok:response.code===200,json:response.readBody?()=>response.readBody(opts.signal):async()=>response.body};};
 return {c,calls,run:()=>c.measure(request,valid,new AbortController().signal)};
}
test('measures actual paired response latency and separates offline relay',async()=>{
 const {c,calls,run}=contextFor([{code:200,ms:30,body:{approved:true,connected:true}},{code:200,ms:70,body:{approved:true,connected:false}},{code:200,ms:50,body:{approved:true,connected:true}}]);
 const s=await run();const stats=c.summary(s);
 assert.equal(stats.connected,2);assert.equal(stats.offline,1);assert.equal(stats.median,40);
 assert.deepEqual(calls,[['/pairing-status','GET'],['/pairing-status','GET'],['/pairing-status','GET']]);
});
test('denied and malformed responses are not successful TV samples',async()=>{
 const {c,run}=contextFor([{code:403,ms:7,body:{}},{code:200,ms:8,body:{approved:true}},{code:503,ms:9,body:{}}]);
 const stats=c.summary(await run());
 assert.equal(stats.connected,0);assert.equal(stats.denied,1);assert.equal(stats.invalid,1);assert.equal(stats.offline,1);assert.equal(stats.median,null);
});
test('does not issue a second request after session changes',async()=>{
 let checks=0;const {calls,run}=contextFor([{code:200,ms:20,body:{approved:true,connected:true}}],()=>++checks<2);
 await run();assert.equal(calls.length,1);
});
test('real UI wiring, cancellation and synchronized files',()=>{
 assert.match(html,/id="connectionDiagnostics"/);assert.match(html,/onclick=showConnectionDiagnostics/);
 assert.match(html,/function closeDialog\(\)\{[^\n]*cancelConnectionDiagnostic\(\)/);
 assert.match(html,/if\(!approved\|\|!base\|\|pairCode\)/);
 assert.equal(html,readFileSync(new URL('../app/src/main/assets/haycast/index.html',import.meta.url),'utf8'));
});

test('response-body abort is a timeout, not a malformed response',async()=>{
 const body=signal=>new Promise((resolve,reject)=>signal.addEventListener('abort',()=>reject(Error('aborted')),{once:true}));
 const {c,run}=contextFor([{code:200,readBody:body},{code:200,readBody:body},{code:200,readBody:body}],()=>true,(fn)=>setTimeout(fn,5));
 const info=c.summary(await run());assert.equal(info.timeout,3);assert.equal(info.invalid,0);
});

test('diagnostics refuse extra queries to an insecure nonlocal relay',()=>{
 assert.match(html,/if\(!localMode\(\)&&new URL\(base\)\.protocol!=='https:'\)/);
 assert.match(html,/Röle için güvenli HTTPS bağlantısı gerekli/);
});
