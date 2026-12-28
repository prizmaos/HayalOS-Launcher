import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const source=html.match(/\/\* HAYCAST_CAPABILITIES_START \*\/([\s\S]*?)\/\* HAYCAST_CAPABILITIES_END \*\//)?.[1];
 assert.ok(source);
 const c=vm.createContext({});vm.runInContext(source+';this.inspect=hayCastCapabilities;',c);return c.inspect;
}
test('HTTPS requirement distinguished from API presence and no permission fabricated',()=>{
 const inspect=harness(),rows=inspect({secure:false,installed:false,serviceWorker:true,clipboard:true,screenCapture:true,speech:true});
 const byId=Object.fromEntries(rows.map(r=>[r.id,r]));
 assert.equal(byId.install.state,'secure-required');
 assert.equal(byId.share.state,'secure-required');
 assert.equal(byId.clipboard.state,'secure-required');
 assert.equal(byId.screen.state,'secure-required');
 assert.equal(byId.speech.state,'secure-required');
 assert.equal(byId.gamepad.state,'unavailable');
});
test('supported interface not conflated with successful permission or paired device',()=>{
 const inspect=harness(),rows=inspect({secure:true,installed:true,serviceWorker:true,clipboard:true,screenCapture:true,speech:true,gamepad:true,webRtc:true});
 const byId=Object.fromEntries(rows.map(r=>[r.id,r]));
 assert.equal(byId.install.state,'installed');
 assert.equal(byId.share.state,'available');
 assert.equal(byId.screen.state,'available');
 assert.equal(byId.clipboard.state,'available');
 assert.equal(byId.gamepad.state,'available');
 assert.equal(byId.qr.state,'unavailable');
 assert.equal(byId.notify.state,'unavailable');
});
test('compatibility panel wired from information page, no live permission probes',()=>{
 assert.match(html,/id="pwaCapabilityOpen"/);
 assert.match(html,/function showPwaCapabilities\(/);
 const panel=html.slice(html.indexOf('function showPwaCapabilities('),html.indexOf('function showSettings('));
 assert.doesNotMatch(panel,/getUserMedia\(|getDisplayMedia\(|requestPermission\(|readText\(|requestDevice\(/);
 assert.match(panel,/window.isSecureContext/);
});
