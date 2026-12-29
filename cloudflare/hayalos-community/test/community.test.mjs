import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import worker,{handle,purge} from '../src/index.mjs';
import {createCommunityClient} from '../../../docs/promotion/community-api.mjs';
import {themePayload,packSha256,NATIVE_THEMES} from '../../../docs/promotion/community-contract.mjs';
const schema=readFileSync(new URL('../schema.sql',import.meta.url),'utf8');
const ORIGIN='https://promotion.example.test',HOST='https://community.example.test',NOW=1798516800;
const TOKEN='1'.repeat(64),PEPPER='2'.repeat(64);
const validSupport={consent:true,category:'player',symptom:'epg',device:'tv',android:12,version:'4.4.0-ci.100018'};
const rawPack='HAYALOS_THEME_APPEARANCE_V1\nTHEME=skin-nature\ntop.clock.background=-1\ndock.container.width=3';
const validTheme={consent:true,ownsValues:true,license:'CC0-1.0',version:'4.4.0-ci.100018',pack:rawPack};
function database(){
  const sqlite=new DatabaseSync(':memory:');sqlite.exec(schema);
  const db={prepare(sql){return {bind(...args){const statement=sqlite.prepare(sql);
    return {async first(){const row=statement.get(...args);return row?{...row}:null;},
      async all(){return {results:statement.all(...args).map(v=>({...v}))};},
      async run(){return statement.run(...args);}};
  }};},async batch(statements){sqlite.exec('BEGIN');try{const results=[];for(const s of statements)results.push(await s.run());sqlite.exec('COMMIT');return results;}
    catch(e){sqlite.exec('ROLLBACK');throw e;}}};
  const env={COMMUNITY_ENABLED:'true',SITE_ORIGIN:ORIGIN,COMMUNITY_DB:db,ADMIN_TOKEN:TOKEN,RECEIPT_PEPPER:PEPPER};
  return {env,sqlite};
}
function call(env,path,{method='GET',body,origin=ORIGIN,authorization,now=NOW,headers={}}={}){
  const h={...headers,...(origin===null?{}:{Origin:origin}),...(authorization?{Authorization:authorization}:{}),...(body!==undefined?{'Content-Type':'application/json'}:{})};
  return handle(new Request(HOST+path,{method,headers:h,...(body!==undefined?{body:JSON.stringify(body)}:{})}),env,now);
}
const post=(env,path,body,opts={})=>call(env,path,{method:'POST',body,...opts});
async function error(response,status,code){assert.equal(response.status,status);assert.deepEqual(await response.json(),{error:code});}
const admin={origin:null,authorization:'Bearer '+TOKEN};
const creds=r=>({kind:r.kind,id:r.id,token:r.token});
async function submitSupport(env){const response=await post(env,'/v1/support',validSupport);assert.equal(response.status,201);return response.json();}
async function submitTheme(env,body=validTheme){const response=await post(env,'/v1/themes',body);assert.equal(response.status,201);return response.json();}
test('unconfigured and wrong origins fail closed; preflights are exact',async()=>{
  const {env,sqlite}=database();
  await error(await call({...env,COMMUNITY_ENABLED:'false'},'/v1/info'),503,'not-configured');
  await error(await call({...env,ADMIN_TOKEN:undefined},'/v1/info'),503,'not-configured');
  await error(await call(env,'/v1/info',{origin:'https://evil.test'}),403,'origin-denied');
  const ok=await call(env,'/v1/info');assert.equal(ok.status,200);assert.equal(ok.headers.get('Access-Control-Allow-Origin'),ORIGIN);
  assert.equal((await ok.json()).freeText,false);
  const pre=await call(env,'/v1/support',{method:'OPTIONS',headers:{'Access-Control-Request-Method':'POST','Access-Control-Request-Headers':'content-type'}});
  assert.equal(pre.status,204);assert.equal(pre.headers.get('Access-Control-Allow-Credentials'),null);
  await error(await call(env,'/v1/admin/queue',{method:'OPTIONS',headers:{'Access-Control-Request-Method':'GET'}}),403,'origin-denied');
  await error(await post(env,'/v1/support',validSupport,{origin:null}),403,'origin-required');
  assert.equal(sqlite.prepare('SELECT count(*) AS n FROM community_entries').get().n,0);
});
test('support accepts only strict consented enums, bounded JSON, no personal or secret fields',async()=>{
  const {env,sqlite}=database();
  for(const value of [{...validSupport,consent:false},{...validSupport,steps:'private@example.test'},{...validSupport,symptom:'pair'},
    {...validSupport,device:'123456'},{...validSupport,android:7},{...validSupport,version:'https://example.test/private'}])
    await error(await post(env,'/v1/support',value),400,'invalid-payload');
  const big=new Request(HOST+'/v1/support',{method:'POST',headers:{Origin:ORIGIN,'Content-Type':'application/json'},body:'a'.repeat(25000)});
  await error(await handle(big,env,NOW),413,'body-too-large');
  const wrong=new Request(HOST+'/v1/support',{method:'POST',headers:{Origin:ORIGIN,'Content-Type':'text/plain'},body:'{}'});
  await error(await handle(wrong,env,NOW),415,'json-required');
  const receipt=await submitSupport(env);
  const row=sqlite.prepare('SELECT * FROM community_entries WHERE id=?').get(receipt.id);
  assert.equal(row.state,'pending');assert.notEqual(row.token_hash,receipt.token);
  assert.deepEqual(JSON.parse(row.payload),{category:'player',symptom:'epg',device:'tv',android:12,version:'4.4.0-ci.100018'});
  assert.ok(!JSON.stringify(row).includes(receipt.token));assert.equal(receipt.expiresAt,NOW+30*86400);
});
test('receipt auth, bound state, admin authorization, optimistic transitions and deliberate deletion',async()=>{
  const {env,sqlite}=database(),r=await submitSupport(env);
  await error(await post(env,'/v1/receipt/status',{...creds(r),token:'f'.repeat(64)}),404,'receipt-not-found');
  await error(await post(env,'/v1/receipt/status',{...creds(r),kind:'theme'}),404,'receipt-not-found');
  const s=await post(env,'/v1/receipt/status',creds(r));assert.equal((await s.json()).state,'pending');
  await error(await call(env,'/v1/admin/queue?kind=support',{origin:null,authorization:'Bearer '+'0'.repeat(64)}),401,'admin-required');
  await error(await call(env,'/v1/admin/queue?kind=support',{authorization:'Bearer '+TOKEN}),403,'admin-origin-denied');
  const queue=await call(env,'/v1/admin/queue?kind=support',admin);
  const q=await queue.json();assert.equal(q.records[0].id,r.id);assert.ok(!JSON.stringify(q).includes(r.token));assert.ok(!JSON.stringify(q).includes('token_hash'));
  const publish={kind:'support',id:r.id,expected:'pending',next:'resolved'};
  await error(await post(env,'/v1/admin/moderate',publish,admin),400,'invalid-transition');
  const review={kind:'support',id:r.id,expected:'pending',next:'reviewed'};
  assert.equal((await post(env,'/v1/admin/moderate',review,admin)).status,200);
  await error(await post(env,'/v1/admin/moderate',review,admin),409,'stale-transition');
  assert.equal((await post(env,'/v1/admin/moderate',{...review,expected:'reviewed',next:'resolved'},admin)).status,200);
  assert.equal((await (await post(env,'/v1/receipt/status',creds(r))).json()).state,'resolved');
  await error(await post(env,'/v1/receipt/delete',{...creds(r),confirm:false}),400,'invalid-receipt');
  assert.equal((await (await post(env,'/v1/receipt/delete',{...creds(r),confirm:true})).json()).deleted,true);
  await error(await post(env,'/v1/receipt/status',creds(r)),404,'receipt-not-found');
  assert.equal(sqlite.prepare('SELECT count(*) AS n FROM community_entries').get().n,0);
});
test('theme strict schema and consent, pending not exposed, moderation, approved actual pack digest and withdrawal',async()=>{
  const {env,sqlite}=database();
  for(const v of [{...validTheme,ownsValues:false},{...validTheme,license:'all rights reserved'},{...validTheme,note:'sensitive'},
    {...validTheme,pack:rawPack.replace('skin-nature','private-theme')},{...validTheme,pack:rawPack+'\napp.private.id.width=2'},{...validTheme,pack:rawPack+'\ntop.clock.width=100000'}])
    await error(await post(env,'/v1/themes',v),400,'invalid-payload');
  const r=await submitTheme(env),pending=await call(env,'/v1/themes');
  assert.deepEqual((await pending.json()).records,[]);
  await error(await call(env,'/v1/themes/'+r.id+'/pack'),404,'not-found');
  const action={kind:'theme',id:r.id,expected:'pending',next:'published'};
  assert.equal((await post(env,'/v1/admin/moderate',action,admin)).status,200);
  const record=(await (await call(env,'/v1/themes')).json()).records[0];
  assert.equal(record.theme,'skin-nature');assert.equal(record.fields,2);assert.equal(record.license,'CC0-1.0');
  assert.equal(record.expiresAt,NOW+180*86400);
  const pack=await call(env,'/v1/themes/'+r.id+'/pack');
  assert.equal(pack.status,200);assert.equal(pack.headers.get('Content-Type'),'text/plain; charset=utf-8');
  const text=await pack.text();assert.equal(text,themePayload(validTheme).pack);assert.equal(record.sha256,await packSha256(text));
  assert.equal((await post(env,'/v1/admin/moderate',{...action,expected:'published',next:'withdrawn'},admin)).status,200);
  assert.deepEqual((await (await call(env,'/v1/themes')).json()).records,[]);
  await error(await call(env,'/v1/themes/'+r.id+'/pack'),404,'not-found');
  assert.equal(sqlite.prepare('SELECT state FROM community_entries WHERE id=?').get(r.id).state,'withdrawn');
});
test('corrupt stored theme never approved or downloaded; user can withdraw published via authenticated removal',async()=>{
  const {env,sqlite}=database(),r=await submitTheme(env);
  const payload=JSON.parse(sqlite.prepare('SELECT payload FROM community_entries WHERE id=?').get(r.id).payload);
  const changed={...payload,pack:payload.pack.replace('width=3','width=2')};
  sqlite.prepare('UPDATE community_entries SET payload=? WHERE id=?').run(JSON.stringify(changed),r.id);
  await error(await post(env,'/v1/admin/moderate',{kind:'theme',id:r.id,expected:'pending',next:'published'},admin),409,'invalid-or-stale-theme');
  sqlite.prepare('UPDATE community_entries SET payload=? WHERE id=?').run(JSON.stringify(payload),r.id);
  assert.equal((await post(env,'/v1/admin/moderate',{kind:'theme',id:r.id,expected:'pending',next:'published'},admin)).status,200);
  sqlite.prepare('UPDATE community_entries SET payload=? WHERE id=?').run(JSON.stringify(changed),r.id);
  assert.deepEqual((await(await call(env,'/v1/themes')).json()).records,[]);
  await error(await call(env,'/v1/themes/'+r.id+'/pack'),404,'not-found');
  assert.equal((await post(env,'/v1/receipt/delete',{...creds(r),confirm:true})).status,200);
});
test('atomic global rate cap per minute and bounded table capacity',async()=>{
  const {env,sqlite}=database();
  const responses=await Promise.all(Array.from({length:18},()=>post(env,'/v1/support',validSupport)));
  assert.equal(responses.filter(r=>r.status===201).length,12);
  assert.equal(responses.filter(r=>r.status===429).length,6);
  assert.equal(sqlite.prepare("SELECT count(*) AS n FROM community_entries WHERE kind='support'").get().n,12);
  const insert=sqlite.prepare("INSERT INTO community_entries(id,kind,token_hash,state,payload,created_at,expires_at) VALUES(?,'theme',?,'pending','{}',?,?)");
  for(let i=0;i<1000;i++)insert.run(crypto.randomUUID(),'3'.repeat(64),NOW,NOW+10000);
  await error(await post(env,'/v1/themes',validTheme),503,'capacity-reached');
});
test('catalog pagination stable at equal timestamp and true public state only',async()=>{
  const {env,sqlite}=database(),p=themePayload(validTheme),sha256=await packSha256(p.pack);
  const payload=JSON.stringify({version:p.version,license:p.license,theme:p.theme,fields:p.fields,pack:p.pack,sha256});
  const insert=sqlite.prepare("INSERT INTO community_entries(id,kind,token_hash,state,payload,created_at,expires_at,published_at) VALUES(?,'theme',?,'published',?,?,?,?)");
  for(let i=0;i<45;i++)insert.run(crypto.randomUUID(),'3'.repeat(64),payload,NOW-10,NOW+10000,NOW-1);
  const first=await(await call(env,'/v1/themes')).json();assert.equal(first.records.length,40);assert.ok(first.next);
  const second=await(await call(env,'/v1/themes?after='+encodeURIComponent(first.next))).json();assert.equal(second.records.length,5);assert.equal(second.next,null);
  assert.equal(new Set([...first.records,...second.records].map(r=>r.id)).size,45);
  await error(await call(env,'/v1/themes?after=fake'),400,'invalid-cursor');
  await error(await call(env,'/v1/themes?after=x&after=y'),400,'invalid-query');
});
test('expiry is enforced before purge; purge removes records and old rate counters',async()=>{
  const {env,sqlite}=database(),r=await submitSupport(env);
  await error(await post(env,'/v1/receipt/status',creds(r),{now:r.expiresAt}),404,'receipt-not-found');
  assert.equal(await purge(env,r.expiresAt+HOUR_FIXTURE),true);
  assert.equal(sqlite.prepare('SELECT count(*) AS n FROM community_entries').get().n,0);
  assert.equal(sqlite.prepare('SELECT count(*) AS n FROM community_rate').get().n,0);
});
const HOUR_FIXTURE=3600;
test('browser client unconfigured is quiet; configured client calls real handlers explicitly without credentials and validates data',async()=>{
  const {env}=database();let calls=0;
  assert.equal(createCommunityClient(null,()=>{calls++;}),null);
  assert.equal(createCommunityClient(HOST+'/bad',()=>{calls++;}),null);assert.equal(calls,0);
  const client=createCommunityClient(HOST,async(url,init)=>{
    calls++;assert.equal(init.credentials,'omit');assert.equal(init.redirect,'error');assert.equal(init.referrerPolicy,'no-referrer');
    assert.equal(new URL(url).origin,HOST);
    return handle(new Request(url,{...init,headers:{...init.headers,Origin:ORIGIN}}),env,NOW);
  });
  assert.equal(calls,0);assert.equal((await client.info()).version,1);
  const r=await client.submitSupport(validSupport);assert.equal((await client.status(r)).state,'pending');
  await assert.rejects(client.remove(r,false),{code:'invalid-receipt'});
  assert.equal(await client.remove(r,true),true);
  const t=await client.submitTheme(validTheme);assert.equal((await client.catalog()).records.length,0);
  await post(env,'/v1/admin/moderate',{kind:'theme',id:t.id,expected:'pending',next:'published'},admin);
  const catalog=await client.catalog(),entry=catalog.records[0];assert.ok(entry);
  assert.equal(await client.pack(entry),themePayload(validTheme).pack);
  // Same schema/theme/field count but different numeric data must not match the recorded digest.
  const tampered=createCommunityClient(HOST,async()=>new Response(themePayload(validTheme).pack.replace('width=3','width=2'),{headers:{'Content-Type':'text/plain'}}));
  await assert.rejects(tampered.pack(entry),{code:'invalid-response'});
  assert.equal(Object.keys(NATIVE_THEMES).length,20);
});
test('Worker default fetch wrapper takes platform context without misusing it as a clock',async()=>{
  const {env}=database(),r=await worker.fetch(new Request(HOST+'/v1/info',{headers:{Origin:ORIGIN}}),env,{waitUntil(){}});
  assert.equal(r.status,200);
});
