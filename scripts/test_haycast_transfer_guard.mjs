import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const code=html.match(/\/\* TRANSFER_NAV_GUARD_BEGIN \*\/([\s\S]*?)\/\* TRANSFER_NAV_GUARD_END \*\//)?.[1];
 assert.ok(code,'transfer navigation guard missing');
 const handlers=new Map(),calls=[];
 const c=vm.createContext({uploadBusy:false,downloadAbort:null,window:{addEventListener:(type,fn)=>{calls.push(['add',type]);handlers.set(type,fn)},removeEventListener:(type,fn)=>{calls.push(['remove',type]);if(handlers.get(type)===fn)handlers.delete(type)}}});
 vm.runInContext(code+';this.sync=syncTransferNavigationGuard;',c);
 return {c,handlers,calls};
}
test('warns only while real page-owned upload or download is pending and releases listener',()=>{
 const {c,handlers,calls}=harness();c.sync();assert.equal(handlers.size,0);
 c.uploadBusy=true;c.sync();c.sync();assert.equal(calls.length,1);
 const event={preventDefault(){this.prevented=true},returnValue:null};handlers.get('beforeunload')(event);assert.equal(event.prevented,true);assert.equal(event.returnValue,'');
 c.uploadBusy=false;c.downloadAbort={};c.sync();assert.equal(calls.length,1);
 c.downloadAbort=null;c.sync();assert.equal(handlers.size,0);assert.equal(calls.length,2);
});
test('actual transfer entry and finally paths register and deregister dynamically',()=>{
 assert.match(html,/uploadBusy=true;syncTransferNavigationGuard\(\)/);assert.match(html,/uploadBusy=false;syncTransferNavigationGuard\(\)/);
 assert.match(html,/downloadAbort=controller;syncTransferNavigationGuard\(\)/);assert.match(html,/downloadAbort=null;syncTransferNavigationGuard\(\)/);
 assert.match(html,/Tarayıcı.*kapat.*aktar/i);
});
