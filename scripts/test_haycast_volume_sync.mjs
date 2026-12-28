import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const html=read('haycast-pwa/index.html');
function policy(){
 const source=html.match(/\/\* HAYCAST_VOLUME_POLICY_START \*\/([\s\S]*?)\/\* HAYCAST_VOLUME_POLICY_END \*\//)?.[1];
 assert.ok(source,'phone volume presentation policy missing');
 const c=vm.createContext({});vm.runInContext(source+';this.present=playerVolumePresentation;',c);return c.present;
}
test('night limit presents target output separately from user volume',()=>{
 const p=policy(),r=p({page:'haytv',volumePercent:90,effectiveVolumePercent:25,nightVolumeLimitPercent:25,muted:false},true);
 assert.equal(r.meter,25);assert.match(r.text,/25.*90.*25/);
});
test('older TV reports only the configured volume and mute still wins',()=>{
 const p=policy();
 const legacy=p({page:'haytv',volumePercent:73},true);assert.equal(legacy.meter,73);assert.match(legacy.text,/ayar/i);
 const mute=p({page:'haytv',volumePercent:90,effectiveVolumePercent:10,muted:true},true);assert.equal(mute.meter,0);assert.match(mute.text,/kapalı/);
});
test('non-player scope and unrelated pages cannot reveal audio state',()=>{
 const p=policy(),s={page:'haytv',volumePercent:90,effectiveVolumePercent:25};
 assert.equal(p(s,false),null);assert.equal(p({...s,page:'settings'},true),null);
 assert.equal(p({...s,volumePercent:'90',effectiveVolumePercent:NaN},true),null);
});
test('TV publishes live cap/duck state only in its existing player scope',()=>{
 const kotlin=read('app/src/main/java/com/hayalos/launcher/HayTvPhoneRemote.kt'),player=read('app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt');
 assert.match(player,/effectiveVolumePercent = \(HayTvNightVolumePolicy\.output\(/);
 assert.match(player,/LaunchedEffect\(currentChannel\?\.sourceId[^\n]*audioFocusGain[^\n]*nightVolumeEnabled[^\n]*nightVolumeLimit/);
 const scope=kotlin.split('if (canViewPlayer) {')[1].split('newFixedLengthResponse')[0];
 assert.match(scope,/\.put\("effectiveVolumePercent", playback\.effectiveVolumePercent/);
 assert.match(scope,/\.put\("nightVolumeLimitPercent", playback\.nightVolumeLimitPercent/);
 assert.match(html,/playerVolumePresentation\(state,canPlayer\)/);
});
