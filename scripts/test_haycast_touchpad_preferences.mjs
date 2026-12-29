import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function harness(){
 const prefs=html.slice(html.indexOf('const prefDefaults='),html.indexOf('let savedPrefs='));
 const policy=html.match(/\/\* TOUCHPAD_TUNING_BEGIN \*\/([\s\S]*?)\/\* TOUCHPAD_TUNING_END \*\//)?.[1];assert.ok(policy,'touchpad tuning policy missing');
 const c=vm.createContext({});vm.runInContext(prefs+policy+';this.normalize=normalizePrefs;this.slop=touchpadSlop;this.swipe=tunedTouchpadSwipe;',c);return c;
}
const plain=x=>JSON.parse(JSON.stringify(x));
test('default preserves existing screen-coordinate swipe and 25 permille tap threshold',()=>{
 const c=harness(),p=c.normalize({}),a=c.swipe([.2,.3],[.6,.7],p);
 assert.equal(p.swipeScale,100);assert.equal(p.swipeBoost,0);assert.equal(p.swipeReverse,false);assert.equal(c.slop(p),.025);
 assert.deepEqual(plain(a),{x1:.2,y1:.3,x2:.6,y2:.7,duration:250});
});
test('scale, boost, reverse vertical and duration change actual transmitted geometry only',()=>{
 const c=harness(),p=c.normalize({swipeScale:150,swipeBoost:50,swipeDuration:480,swipeReverse:true,tapSlop:40});
 const a=c.swipe([.5,.4],[.5,.6],p);assert.equal(a.x1,.5);assert.equal(a.x2,.5);assert.ok(a.y2<.1);assert.equal(a.duration,480);
 const b=c.swipe([.6,.4],[.95,.45],p);assert.equal(b.x2,1);assert.ok(b.y2>=.4);
 assert.equal(c.slop(p),.04);assert.equal(c.swipe([.5,.5],[.51,.51],p),null);
});
test('corrupt coordinates or clipped no-op are rejected; preferences clamp safely',()=>{
 const c=harness(),p=c.normalize({swipeScale:999,swipeBoost:-5,swipeDuration:9999,tapSlop:-1,twoFingerContext:false});
 assert.equal(p.swipeScale,160);assert.equal(p.swipeBoost,0);assert.equal(p.swipeDuration,700);assert.equal(p.tapSlop,15);assert.equal(p.twoFingerContext,false);
 assert.equal(c.swipe([NaN,0],[.1,.3],p),null);assert.equal(c.swipe([-.1,0],[.1,.3],p),null);
 assert.equal(c.swipe([.5,0],[.5,.1],{...p,swipeReverse:true}),null);
});
test('settings, profile export, touchpad entry and actual swipe use the new validated options',()=>{
 for(const k of ['swipeScale','swipeBoost','swipeDuration','swipeReverse','tapSlop','twoFingerContext']){
  assert.ok(html.includes("field(input,'"+k+"'"));assert.ok(html.includes("'"+k+"'"));
 }
 assert.match(html,/tunedTouchpadSwipe\(start,end,session\.prefs\)/);
 assert.match(html,/if\(kind==='twoTap'&&!session\.prefs\.twoFingerContext\)return false/);
 assert.match(html,/touchpadSlop\(session\.prefs\)/);
 assert.match(html,/touchPointers.delete\(e.pointerId\);padGestureMachine.up\(/);
});
