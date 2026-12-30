import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {matchesCurrentCapture,groupCurrentCaptures} from './current-gallery.mjs';
const digest='a'.repeat(64),version='4.4.0-ci.101001';
const rows=[{file:'tv-home.webp',device:'tv',version,apkSha:digest,heroPopulated:true},{file:'phone-pwa.webp',device:'phone',version,apkSha:digest}];
const release={version,attested:true,assets:[{abi:'universal',sha256:digest}]};
test('requires attested current universal APK and populated hero',()=>{
  assert.equal(matchesCurrentCapture(rows,release),true);
  assert.equal(matchesCurrentCapture(rows,{...release,attested:false}),false);
  assert.equal(matchesCurrentCapture(rows,{...release,version:'4.4.0-ci.101002'}),false);
  assert.equal(matchesCurrentCapture(rows,{...release,assets:[{abi:'universal',sha256:'b'.repeat(64)}]}),false);
  assert.equal(matchesCurrentCapture(rows.map(r=>({...r,heroPopulated:false})),release),false);
  assert.equal(matchesCurrentCapture([rows[1]],release),false);
});
test('device groups distinguish PWA and actual Android screens',()=>{
  const groups=groupCurrentCaptures(rows);
  assert.equal(groups.get('Android TV · Ana ekran ve uygulamalar')[0].file,'tv-home.webp');
  assert.equal(groups.get('Telefon · HayCast PWA')[0].file,'phone-pwa.webp');
});
test('published index and dynamic gallery have no legacy asset fallback',()=>{
  const read=name=>readFileSync(new URL(name,import.meta.url),'utf8');
  const html=read('./index.html'),release=read('./release-center.mjs'),ui=read('./release-center-ui.mjs'),evidence=read('./evidence-studio-ui.mjs');
  const legacy=/assets\/(?:designs|themes|verified-pr37|screenshots|pwa-archive-v71|pwa)\/|approved-html\//;
  assert.equal(legacy.test(html),false);assert.equal(legacy.test(release),false);
  assert.match(html,/data-current-hero="tv-home\.webp"/);
  assert.match(html,/id="current-capture-groups"/);
  assert.match(ui,/loadVerifiedCurrentCaptures/);assert.match(evidence,/loadVerifiedCurrentCaptures/);
  assert.ok(!ui.includes('entry.path'));
});
