import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const html=read('haycast-pwa/index.html');
test('one-handed selection is bounded and defaults to unchanged centered controls',()=>{
 const code=html.slice(html.indexOf('const prefDefaults='),html.indexOf('let savedPrefs='));
 const c=vm.createContext({});vm.runInContext(code+';this.normalize=normalizePrefs;',c);
 assert.equal(c.normalize({}).hand,'center');
 assert.equal(c.normalize({hand:'left'}).hand,'left');
 assert.equal(c.normalize({hand:'right'}).hand,'right');
 assert.equal(c.normalize({hand:'bad',size:110}).hand,'center');
 assert.match(html,/field\(look,'hand'/);
 assert.match(html,/doc.dataset.remoteHand=p.hand/);
 assert.match(html,/data-remote-hand="right"[^\n]*#pwaDrawer/);
 assert.match(html,/data-remote-hand="left"[^\n]*#app/);
});
function policy(){
 const code=html.match(/\/\* HAYCAST_VOICE_POLICY_START \*\/([\s\S]*?)\/\* HAYCAST_VOICE_POLICY_END \*\//)?.[1];
 assert.ok(code,'voice safety policy missing');
 const c=vm.createContext({});vm.runInContext(code+';this.parse=parseHayCastVoice;this.current=voiceSessionCurrent;',c);
 return c;
}
test('Turkish commands exactly match; ambiguous or negative commands are not executed',()=>{
 const p=policy();
 assert.equal(p.parse('Sesi artır!').action,'vol_up');
 assert.equal(p.parse('SONRAKİ SAYFA').action,'book_next');
 assert.equal(p.parse('sesi açma').action,null);
 assert.equal(p.parse('ses aç sonra geri').action,null);
 assert.equal(p.parse('Film ara').action,null);
 assert.equal(p.parse('ses aç',.2).action,null);
});
test('voice review never crosses a session, permission or generation boundary',()=>{
 const p=policy(),ctx={base:'https://tv.example',token:'a',generation:4,allowed:true};
 assert.equal(p.current(ctx,{...ctx}),true);
 assert.equal(p.current(ctx,{...ctx,generation:5}),false);
 assert.equal(p.current(ctx,{...ctx,token:'b'}),false);
 assert.equal(p.current(ctx,{...ctx,allowed:false}),false);
});
test('actual recognition result has no auto-send, explicit review and cancellation are wired',()=>{
 const start=html.indexOf('function startVoiceRecognition()');
 assert.ok(start>=0);
 const handler=html.slice(start,html.indexOf("$('voice').onclick",start));
 const result=handler.slice(handler.indexOf('rec.onresult='),handler.indexOf('rec.onerror='));
 assert.doesNotMatch(result,/\bcommand\(|\bsendText\(/);
 assert.match(handler,/voiceConfirm.*onclick/s);
 assert.match(html,/function closeDialog\(\)\{[^\n]*cancelConnectionDiagnostic\(\);cancelVoiceRecognition\(/);
 assert.match(html,/function cancelRemoteInput\(\)\{[^\n]*invalidateRemoteInput\(\);cancelVoiceRecognition\(/);
});
function voiceHarness(){
 const source=html.slice(html.indexOf('/* HAYCAST_VOICE_POLICY_START */'),html.indexOf("$('voice').onclick=startVoiceRecognition"));
 const sent=[],nodes=new Map(),status=[],stored=new Map();
 let rec;
 class Recognition {
  constructor(){rec=this;this.aborts=0}
  start(){}
  stop(){this.onend?.()}
  abort(){this.aborts++;this.onend?.()}
  result(text,confidence=.9){this.onresult?.({results:[[{transcript:text,confidence}]]})}
 }
 const c=vm.createContext({readStored:key=>stored.get(key)||'',window:{SpeechRecognition:Recognition},document:{hidden:false},approved:true,disconnecting:false,base:'https://tv.example',token:'a',remoteInputGeneration:0,grantedScopes:new Set(['remote','player']),tvBookEnabled:true,tvPlayerEnabled:true,voiceRequest:null,setTimeout:()=>0,clearTimeout(){},commandScope:a=>['vol_up','vol_down','book_next','home','back'].includes(a)?'remote':'player',command:async a=>{sent.push(a);return true},commandFeedback:t=>status.push(t),setInputFold:()=>{},$:(id)=>nodes.get(id)||null});
 c.openDialog=()=>{c.cancel();nodes.clear();for(const id of ['voiceResult','voiceDecision','voiceConfirm','voiceCopy','voiceRetry','text'])nodes.set(id,{disabled:true,textContent:'',value:''})};
 c.closeDialog=()=>c.cancel();
 vm.runInContext(source+';this.start=startVoiceRecognition;this.cancel=cancelVoiceRecognition;',c);
 return {c,sent,nodes,status,stored,get rec(){return rec}};
}
test('mock recognition uses real review: result cannot send, double confirmation cannot duplicate',async()=>{
 const h=voiceHarness();h.c.start();h.rec.result('sesi artır');
 assert.deepEqual(h.sent,[]);assert.equal(h.nodes.get('voiceConfirm').disabled,false);
 await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,['vol_up']);
 await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,['vol_up']);
});
test('mock recognition rejects session changes and only copies an unmatched phrase locally',async()=>{
 const h=voiceHarness();h.c.start();h.rec.result('ses aç');h.c.remoteInputGeneration++;
 await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,[]);
 h.c.start();h.rec.result('sesi açma');
 assert.equal(h.nodes.get('voiceConfirm').disabled,true);assert.equal(h.nodes.get('voiceCopy').disabled,false);
 h.nodes.get('voiceCopy').onclick();assert.equal(h.nodes.get('text').value,'sesi açma');assert.deepEqual(h.sent,[]);
});
test('mock recognition aborts on cancel; late results cannot re-open confirmation',()=>{
 const h=voiceHarness();h.c.start();const stale=h.rec;h.c.cancel();
 assert.equal(stale.aborts,1);stale.result('kanal ileri');
 assert.equal(h.nodes.get('voiceConfirm').disabled,true);assert.deepEqual(h.sent,[]);
});

test('personal spoken alias uses the real action label and explicit one-shot confirmation',async()=>{
 const h=voiceHarness();h.stored.set('haycast_voice_aliases_v1',JSON.stringify([{phrase:'hayal sinema',action:'open_haytv'}]));
 h.c.start();h.rec.result('Hayal sinema');assert.deepEqual(h.sent,[]);
 assert.match(h.nodes.get('voiceDecision').textContent,/HayPlayer aç/);
 await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,['open_haytv']);
});
test('changed personal alias and revoked permission cannot send the previously reviewed command',async()=>{
 const h=voiceHarness(),key='haycast_voice_aliases_v1';h.stored.set(key,JSON.stringify([{phrase:'hayal sinema',action:'open_haytv'}]));
 h.c.start();h.rec.result('hayal sinema');h.stored.set(key,'[]');await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,[]);
 h.stored.set(key,JSON.stringify([{phrase:'hayal sinema',action:'open_haytv'}]));
 h.c.start();h.rec.result('hayal sinema');h.c.grantedScopes.delete('player');await h.nodes.get('voiceConfirm').onclick();assert.deepEqual(h.sent,[]);
});
