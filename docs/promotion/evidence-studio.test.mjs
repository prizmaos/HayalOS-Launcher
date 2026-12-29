import test from 'node:test';
import assert from 'node:assert/strict';
import {captureManifest,componentPreview,LESSONS} from './evidence-studio.mjs';
import {readFileSync} from 'node:fs';
const row={file:'tv-home.webp',device:'tv',package:'com.hayalos.launcher',version:'4.4.0-ci.100099',commit:'a'.repeat(40),
  apk_sha256:'b'.repeat(64),sha256:'c'.repeat(64),width:1440,height:810,note:'Ana ekran',android:'13',captured_at:'2026-12-29T00:00:00Z'};
const phone={...row,file:'phone-home.webp',device:'phone',sha256:'d'.repeat(64),width:720,height:1440};
test('capture list binds device, app, release, exact APK digest and valid image metadata',()=>{
  assert.equal(captureManifest([row,phone]).length,2);
  for(const r of [{...phone,file:'../../x.webp'},{...phone,version:'4.4.0-ci.100098'},{...phone,apk_sha256:'f'.repeat(64)},{...phone,package:'com.hayalos.launcher.debug'},{...phone,width:30000},{...phone,device:'tv'}]){
    assert.equal(captureManifest([row,r]),null);
  }
  assert.equal(captureManifest([row,row]),null);
});
test('portable theme preview is fixed native field data only with correct ARGB swatch',()=>{
  const base='HAYALOS_THEME_APPEARANCE_V1\nTHEME=midnight\n';
  const p=componentPreview(base+'top.clock.background=-65536\ndock.home.width=3');
  assert.equal(p.groups[0].fields[0].swatch,'#ff0000ff');
  assert.equal(p.groups[1].fields[0].swatch,null);
  assert.equal(componentPreview(base+'dock.home.width=5'),null);
  assert.equal(componentPreview(base.replace('midnight','not-a-theme')+'dock.home.width=3'),null);
  assert.equal(componentPreview(base+'https://example.test=1'),null);
});
test('academy lesson references actual capture naming; controls wired without private repository access',()=>{
  for(const l of Object.values(LESSONS))assert.ok(/^(tv|phone)-[a-z0-9-]+\.webp$/.test(l.a)&&/^(tv|phone)-[a-z0-9-]+\.webp$/.test(l.b)&&l.steps.length>=3);
  const html=readFileSync(new URL('./index.html',import.meta.url),'utf8');
  for(const id of ['evidence-load','evidence-screen-a','evidence-screen-b','academy-screens','feedback-release-check','native-pack-look'])assert.ok(html.includes('id="'+id+'"'));
  assert.ok(!html.includes('github.com/prizmaos/HayalOS-Launcher'));
});
