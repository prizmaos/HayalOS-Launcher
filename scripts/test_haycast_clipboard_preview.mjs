import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const state=html.match(/\/\* TEXT_SESSION_BEGIN \*\/([\s\S]*?)\/\* TEXT_SESSION_END \*\//)?.[1],
       paste=html.match(/\/\* CLIPBOARD_PREVIEW_BEGIN \*\/([\s\S]*?)\/\* CLIPBOARD_PREVIEW_END \*\//)?.[1],
       send=html.match(/\/\* TEXT_SEND_BEGIN \*\/([\s\S]*?)\/\* TEXT_SEND_END \*\//)?.[1];
 assert.ok(state&&paste&&send,'text/clipboard session policy missing');
 const nodes={text:{value:''},inputFold:{hidden:false},pasteClipboard:{},sendtext:{}},feedback=[],sent=[],queue=[],reads=[];
 const c=vm.createContext({approved:true,guestSession:null,disconnecting:false,base:'https://mock.tv',token:'a',remoteInputGeneration:1,grantedScopes:new Set(['remote']),document:{hidden:false},window:{isSecureContext:true},navigator:{clipboard:{readText:()=>new Promise(resolve=>reads.push(resolve))}},$:(id)=>nodes[id]||null,status:m=>feedback.push(m),commandFeedback:m=>feedback.push(m),AbortController,setTimeout,clearTimeout,api:(_p,o)=>{sent.push(JSON.parse(o.body));return new Promise(resolve=>queue.push(resolve))}});
 vm.runInContext(state+'\n'+paste+'\n'+send+';this.invalidate=invalidateTextClipboard;this.send=sendText;this.paste=pasteClipboardPreview;',c);
 return {c,nodes,feedback,sent,queue,reads};
}
const tick=async()=>{for(let i=0;i<6;i++)await Promise.resolve()};
test('clipboard is explicit preview only; no transfer until send, never silently truncates',async()=>{
 const h=harness(),job=h.c.paste();h.reads.shift()('private text');await job;
 assert.equal(h.nodes.text.value,'private text');assert.deepEqual(h.sent,[]);
 const oversized=h.c.paste();h.reads.shift()('x'.repeat(513));await oversized;assert.equal(h.nodes.text.value,'private text');
 const send=h.c.send(h.nodes.text.value);assert.equal(h.sent[0].text,'private text');
 h.queue.shift()({ok:true,json:async()=>({ok:true})});await send;assert.equal(h.nodes.text.value,'');
});
test('stale read cannot replace a new typed draft or another TV session',async()=>{
 const h=harness();let job=h.c.paste();h.nodes.text.value='typed while waiting';h.reads.shift()('clipboard');await job;assert.equal(h.nodes.text.value,'typed while waiting');
 job=h.c.paste();h.c.remoteInputGeneration++;h.c.invalidate();h.reads.shift()('old TV secret');await job;assert.equal(h.nodes.text.value,'typed while waiting');assert.equal(h.sent.length,0);
});
test('session invalidation clears only an unchanged clipboard preview and stale send reply cannot clear new text',async()=>{
 const h=harness();let job=h.c.paste();h.reads.shift()('first');await job;assert.equal(h.nodes.text.value,'first');h.c.invalidate();assert.equal(h.nodes.text.value,'');
 job=h.c.paste();h.reads.shift()('next');await job;h.nodes.text.value='changed';h.c.invalidate();assert.equal(h.nodes.text.value,'changed');
 const send=h.c.send('changed');const duplicate=h.c.send('changed');await duplicate;assert.equal(h.sent.length,1);
 h.c.remoteInputGeneration++;h.c.invalidate();h.nodes.text.value='new TV';h.queue.shift()({ok:true,json:async()=>({ok:true})});await send;assert.equal(h.nodes.text.value,'new TV');
});
test('no scope, hidden or closed input prevents clipboard access',async()=>{
 const h=harness();h.c.grantedScopes.clear();await h.c.paste();assert.equal(h.reads.length,0);
 h.c.grantedScopes.add('remote');h.nodes.inputFold.hidden=true;await h.c.paste();assert.equal(h.reads.length,0);
 h.nodes.inputFold.hidden=false;h.c.document.hidden=true;await h.c.paste();assert.equal(h.reads.length,0);
});
