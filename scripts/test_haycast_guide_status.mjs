import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const html=fs.readFileSync('haycast-pwa/index.html','utf8');
const marker=html.match(/\/\* HAYCAST_GUIDE_POLICY_BEGIN \*\/([\s\S]*?)\/\* HAYCAST_GUIDE_POLICY_END \*\//);
const policy=()=>{assert.ok(marker,'guide policy missing');const c=vm.createContext({});vm.runInContext(marker[1]+';this.present=playerGuidePresentation;',c);return c.present};
test('paired player sees current time remaining and next title',()=>{
 const p=policy();const r=p({page:'haytv',serverTimeMs:1000,guide:{current:{title:'Haber',startMs:0,endMs:61000},next:{title:'Belgesel',startMs:61000,endMs:120000}}},true);
 assert.deepEqual(Array.from(r),['Şimdi: Haber • 1 dk kaldı','Sonra: Belgesel']);
});
test('remote-only, other page and expired schedule reveal nothing',()=>{
 const p=policy();const s={page:'haytv',serverTimeMs:120000,guide:{current:{title:'Eski',startMs:0,endMs:61000},next:{title:'Geçti',startMs:61000,endMs:120000}}};
 assert.equal(p(s,false).length,0);assert.equal(p({...s,page:'home'},true).length,0);assert.equal(p(s,true).length,0);
});
test('invalid schedule and strings are rejected',()=>{
 const p=policy();const s={page:'haytv',serverTimeMs:1000,guide:{current:{title:'Yanlış',startMs:0,endMs:'61000'},next:{title:'Geçersiz',startMs:2000,endMs:1000}}};
 assert.equal(p(s,true).length,0);
});
test('server guide metadata remains inside player scope and PWA assets match',()=>{
 const k=fs.readFileSync('app/src/main/java/com/hayalos/launcher/HayTvPhoneRemote.kt','utf8');
 const block=k.split('if (canViewPlayer) {')[1].split('newFixedLengthResponse')[0];
 assert.match(block,/ui.page=="haytv"/);assert.match(block,/snapshot.put\("guide"/);
 assert.equal(html,fs.readFileSync('app/src/main/assets/haycast/index.html','utf8'));
});
