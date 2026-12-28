import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const html=fs.readFileSync('haycast-pwa/index.html','utf8');
const policy=()=>{const m=html.match(/\/\* HAYCAST_NOTICE_DELTA_BEGIN \*\/([\s\S]*?)\/\* HAYCAST_NOTICE_DELTA_END \*\//);assert.ok(m);const c=vm.createContext({});vm.runInContext(m[1]+';this.next=noticeDelta;',c);return c.next};
test('first reading establishes a baseline and only unread increase notifies',()=>{
 const p=policy();const a=p(null,{total:5,unread:3},1000);assert.equal(a.alert,false);
 const b=p(a.state,{total:6,unread:4},1500);assert.equal(b.alert,true);
 const c=p(b.state,{total:7,unread:5},2000);assert.equal(c.alert,false);
 const d=p(c.state,{total:8,unread:6},15000);assert.equal(d.alert,true);
});
test('count decreases and invalid data never notify, clock rollback resets',()=>{
 const p=policy(),a=p(null,{total:5,unread:3},1000);
 assert.equal(p(a.state,{total:6,unread:2},2000).alert,false);
 assert.equal(p(a.state,{total:2,unread:6},2000).state,null);
 assert.equal(p(a.state,{total:6,unread:4},500).alert,false);
});
test('user controls foreground only and no title or message is requested',()=>{
 assert.match(html,/notificationWatchCurrent\(session\)/);
 assert.match(html,/Notification\.requestPermission\(\)/);
 assert.match(html,/grantedScopes\.has\('notifications'\).*document\.hidden/);
 assert.match(html,/showNotification\('HayCast',\{body:'TV’de yeni bildirim var\.'/);
 assert.match(html,/foregroundNotificationNotice/);
});
