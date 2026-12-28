import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const html=fs.readFileSync('haycast-pwa/index.html','utf8');
const policy=()=>{const m=html.match(/\/\* HAYCAST_PDF_STATUS_BEGIN \*\/([\s\S]*?)\/\* HAYCAST_PDF_STATUS_END \*\//);assert.ok(m);const c=vm.createContext({});vm.runInContext(m[1]+';this.present=bookPagePresentation;',c);return c.present};
test('paired remote displays real PDF page index',()=>{
 const p=policy(),s={page:'haybook',book:{page:7,total:50,kind:'pdf'}};
 assert.equal(p(s,true),'PDF • Sayfa 7 / 50');
});
test('no remote permission, stale page or invalid index produces no data',()=>{
 const p=policy(),s={page:'haybook',book:{page:7,total:50,kind:'pdf'}};
 assert.equal(p(s,false),'');assert.equal(p({...s,page:'home'},true),'');
 assert.equal(p({...s,book:{page:51,total:50,kind:'pdf'}},true),'');
 assert.equal(p({...s,book:{page:7,total:50,kind:'book'}},true),'');
});
test('TV publishes only active PDF count in remote scope',()=>{
 const remote=fs.readFileSync('app/src/main/java/com/hayalos/launcher/HayTvPhoneRemote.kt','utf8');
 const book=fs.readFileSync('app/src/main/java/com/hayalos/launcher/HayBookPage.kt','utf8');
 assert.match(remote,/canRemote&&ui.page=="haybook"&&ui.bookEnabled/);
 assert.match(book,/HayTvPhoneRemote.updateBookStatus/);
 assert.match(html,/bookPagePresentation\(state,grantedScopes.has\('remote'\)\)/);
});
