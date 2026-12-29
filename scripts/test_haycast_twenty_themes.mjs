import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const html=read('haycast-pwa/index.html');
const kotlin=read('app/src/main/java/com/hayalos/launcher/HayCastApprovedLayout.kt');
const catalog=Array.from(kotlin.matchAll(/^\s+[A-Z_]+\("([^"]+)",\s*"([^"]+)",\s*"([^"]+)"\)/gm),m=>({theme:m[1],style:m[2],label:m[3]}));
test('all 20 native HayCast themes map to the corresponding PWA style',()=>{
 assert.equal(catalog.length,20);
 const source=html.match(/const tvRemoteStyles=Object\.freeze\([\s\S]*?\);\s*function effectiveRemoteStyle\([^\n]*\n/);
 assert.ok(source);
 const ctx=vm.createContext({});vm.runInContext(source[0]+';this.resolve=effectiveRemoteStyle;this.keys=Object.keys(tvRemoteStyles);',ctx);
 assert.equal(ctx.keys.length,catalog.length);
 for(const t of catalog){
  assert.equal(ctx.resolve({style:'flat',followTvStyle:true},t.theme),t.style,t.theme);
  assert.equal(ctx.resolve({style:'flat',followTvStyle:false},t.theme),'flat',t.theme);
  assert.ok(html.includes('data-tv-scenic-theme="'+t.theme+'"'),t.theme);
 }
 assert.equal(ctx.resolve({style:'flat',followTvStyle:true},'', 'orbit'),'orbit');
 assert.equal(ctx.resolve({style:'flat',followTvStyle:false},'', 'orbit'),'flat');
 assert.equal(ctx.resolve({style:'flat',followTvStyle:true},'', 'unknown'),'flat');
});
test('QR style hints do not overwrite manual handset choices and are cleared upon disconnect',()=>{
 assert.doesNotMatch(html,/savedPrefs\.style=styleHint/);
 assert.doesNotMatch(html,/savePrefs\(\{\.\.\.pwaPrefs,style:next\.preferredStyle\}\)/);
 assert.match(html,/let tvStyleHint=/);
 assert.match(html,/function setDisconnected\(message,diagnostic=\x27connection\x27\)[^\n]*tvStyleHint=''/);
 assert.match(html,/effectiveRemoteStyle\(appearance,tvThemeId,tvStyleHint\)/);
 assert.match(html,/savePrefs\(\{\.\.\.pwaPrefs,style:b.dataset.remoteStyle,followTvStyle:false\}\)/);
});
