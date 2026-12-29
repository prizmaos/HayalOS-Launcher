import {API_VERSION,supportPayload,themePayload,receiptCredentials,moderationPayload,catalogRecord,statesFor,isId,isToken,packSha256} from '../../../docs/promotion/community-contract.mjs';

const HOUR=3600,DAY=86400,MAX_BODY=24*1024,MAX_ROWS=1000;
const CAP=Object.freeze({support:[12,40],theme:[6,20],receipt:[80,400],catalog:[250,2000],admin:[120,500]});
const enc=new TextEncoder();
class ApiError extends Error {constructor(status,code){super(code);this.status=status;this.code=code;}}
const fail=(status,code)=>{throw new ApiError(status,code);};
const seconds=()=>Math.floor(Date.now()/1000);
const hex=bytes=>Array.from(bytes,x=>x.toString(16).padStart(2,'0')).join('');
const bytesOf=raw=>Uint8Array.from(raw.match(/../g),x=>parseInt(x,16));
function validOrigin(value){
  try{const u=new URL(value);return u.protocol==='https:'&&u.origin===value&&u.hostname!==''&&!u.username&&!u.password;}catch{return false;}
}
function configured(env){
  return env.COMMUNITY_ENABLED==='true'&&validOrigin(env.SITE_ORIGIN)&&env.COMMUNITY_DB?.prepare&&
    isToken(env.ADMIN_TOKEN)&&isToken(env.RECEIPT_PEPPER)&&env.ADMIN_TOKEN!==env.RECEIPT_PEPPER;
}
function responseHeaders(origin,extra={}){
  return {'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer',
    ...(origin?{'Access-Control-Allow-Origin':origin,'Vary':'Origin'}:{}),...extra};
}
function json(payload,status,origin,extra={}){
  return new Response(JSON.stringify(payload),{status,headers:responseHeaders(origin,{'Content-Type':'application/json; charset=utf-8',...extra})});
}
async function readJson(request){
  if(!/^application\/json(?:;\s*charset=utf-8)?$/i.test(request.headers.get('Content-Type')||''))fail(415,'json-required');
  const length=request.headers.get('Content-Length');
  if(length!==null&&(!/^\d+$/.test(length)||Number(length)>MAX_BODY))fail(413,'body-too-large');
  if(!request.body)fail(400,'invalid-json');
  const reader=request.body.getReader(),decoder=new TextDecoder('utf-8',{fatal:true});
  let size=0,body='';
  try{
    while(true){const chunk=await reader.read();if(chunk.done)break;
      size+=chunk.value.byteLength;if(size>MAX_BODY)fail(413,'body-too-large');
      body+=decoder.decode(chunk.value,{stream:true});
    }
    body+=decoder.decode();try{return JSON.parse(body);}catch{fail(400,'invalid-json');}
  }catch(e){if(e instanceof ApiError)throw e;fail(400,'invalid-json');}
  finally{try{await reader.cancel();}catch{}reader.releaseLock();}
}
async function digest(value){return new Uint8Array(await crypto.subtle.digest('SHA-256',enc.encode(value)));}
async function authorizeAdmin(request,env){
  // Never accept a privileged mutation from a browser origin. Admin CLI uses a secret, not a cookie.
  if(request.headers.has('Origin'))fail(403,'admin-origin-denied');
  const auth=request.headers.get('Authorization')||'';
  const candidate=auth.startsWith('Bearer ')?auth.slice(7):'';
  if(!isToken(candidate))fail(401,'admin-required');
  const a=await digest(candidate),b=await digest(env.ADMIN_TOKEN);
  let difference=0;for(let i=0;i<a.length;i++)difference|=a[i]^b[i];
  if(difference!==0)fail(401,'admin-required');
}
async function receiptDigest(env,kind,id,token){
  const key=await crypto.subtle.importKey('raw',bytesOf(env.RECEIPT_PEPPER),{name:'HMAC',hash:'SHA-256'},false,['sign']);
  return hex(new Uint8Array(await crypto.subtle.sign('HMAC',key,enc.encode(kind+':'+id+':'+token))));
}
async function reserve(db,scope,period,max,now){
  const start=Math.floor(now/period)*period;
  const key=scope+':'+period+':'+start;
  const row=await db.prepare('INSERT INTO community_rate(bucket,hits,expires_at) VALUES(?,1,?) ON CONFLICT(bucket) DO UPDATE SET hits=hits+1 WHERE hits<? RETURNING hits').bind(key,start+period,max).first();
  if(!row)fail(429,'rate-limited');
}
async function limit(env,scope,now){
  const [minute,hour]=CAP[scope];
  await reserve(env.COMMUNITY_DB,scope,60,minute,now);
  await reserve(env.COMMUNITY_DB,scope,HOUR,hour,now);
}
const publicState=(row,kind)=>({kind,id:row.id,state:row.state,expiresAt:row.expires_at});
async function submit(env,kind,input,now){
  const payload=kind==='support'?supportPayload(input):themePayload(input);
  if(!payload)fail(400,'invalid-payload');
  await limit(env,kind,now);
  const id=crypto.randomUUID(),token=hex(crypto.getRandomValues(new Uint8Array(32)));
  const tokenHash=await receiptDigest(env,kind,id,token),expires=now+30*DAY;
  const stored=kind==='support'
    ?{category:payload.category,symptom:payload.symptom,device:payload.device,android:payload.android,version:payload.version}
    :{version:payload.version,license:payload.license,theme:payload.theme,fields:payload.fields,pack:payload.pack,sha256:await packSha256(payload.pack)};
  // Atomic capacity check and insert: no separate count-then-insert race.
  const row=await env.COMMUNITY_DB.prepare("INSERT INTO community_entries(id,kind,token_hash,state,payload,created_at,expires_at,published_at) SELECT ?,?,?,'pending',?,?,?,NULL WHERE (SELECT count(*) FROM community_entries WHERE kind=?)<? RETURNING id,state,expires_at")
    .bind(id,kind,tokenHash,JSON.stringify(stored),now,expires,kind,MAX_ROWS).first();
  if(!row)fail(503,'capacity-reached');
  return {format:'hayalos-community-receipt-v1',kind,id,token,state:row.state,expiresAt:row.expires_at};
}
async function lookupReceipt(env,value,remove,now){
  const data=receiptCredentials(value,remove);if(!data)fail(400,'invalid-receipt');
  await limit(env,'receipt',now);
  const hash=await receiptDigest(env,data.kind,data.id,data.token);
  if(remove){
    const row=await env.COMMUNITY_DB.prepare('DELETE FROM community_entries WHERE id=? AND kind=? AND token_hash=? AND expires_at>? RETURNING id')
      .bind(data.id,data.kind,hash,now).first();
    if(!row)fail(404,'receipt-not-found');return {deleted:true};
  }
  const row=await env.COMMUNITY_DB.prepare('SELECT id,state,expires_at FROM community_entries WHERE id=? AND kind=? AND token_hash=? AND expires_at>?')
    .bind(data.id,data.kind,hash,now).first();
  if(!row)fail(404,'receipt-not-found');
  return publicState(row,data.kind);
}
async function storedTheme(row){
  try{
    const data=JSON.parse(row.payload),p=themePayload({consent:true,ownsValues:true,license:data.license,version:data.version,pack:data.pack});
    if(!p||p.theme!==data.theme||p.fields!==data.fields||p.pack!==data.pack||!isToken(data.sha256)||await packSha256(p.pack)!==data.sha256)return null;
    return {...p,sha256:data.sha256};
  }catch{return null;}
}
async function catalogFrom(row){
  const p=await storedTheme(row);if(!p)return null;
  return catalogRecord({id:row.id,theme:p.theme,version:p.version,license:p.license,fields:p.fields,sha256:p.sha256,publishedAt:row.published_at,expiresAt:row.expires_at});
}
function cursor(value){
  if(value===null)return null;
  if(typeof value!=='string'||value.length>60)return false;
  const [t,id,...rest]=value.split(':');
  if(rest.length||!/^\d{1,12}$/.test(t)||!isId(id)||!Number.isSafeInteger(Number(t))||Number(t)<=0||Number(t)>253402300799)return false;
  return {time:Number(t),id};
}
function onlyQuery(url,names){
  const keys=[...url.searchParams.keys()];if(keys.some(k=>!names.includes(k))||new Set(keys).size!==keys.length)fail(400,'invalid-query');
}
async function browse(env,url,now){
  onlyQuery(url,['after']);const next=cursor(url.searchParams.get('after'));
  if(next===false)fail(400,'invalid-cursor');await limit(env,'catalog',now);
  const db=env.COMMUNITY_DB;
  const res=next?await db.prepare("SELECT id,payload,published_at,expires_at FROM community_entries WHERE kind='theme' AND state='published' AND expires_at>? AND (published_at<? OR (published_at=? AND id>?)) ORDER BY published_at DESC,id ASC LIMIT 41").bind(now,next.time,next.time,next.id).all()
    :await db.prepare("SELECT id,payload,published_at,expires_at FROM community_entries WHERE kind='theme' AND state='published' AND expires_at>? ORDER BY published_at DESC,id ASC LIMIT 41").bind(now).all();
  const rows=res.results||[],page=rows.slice(0,40);
  // A corrupt record is never exposed, even if an admin manually changed the database.
  const records=(await Promise.all(page.map(catalogFrom))).filter(Boolean);
  const last=page.at(-1);
  return {records,next:rows.length>40&&last?last.published_at+':'+last.id:null};
}
async function download(env,id,now){
  if(!isId(id))fail(404,'not-found');await limit(env,'catalog',now);
  const row=await env.COMMUNITY_DB.prepare("SELECT id,payload,published_at,expires_at FROM community_entries WHERE kind='theme' AND state='published' AND id=? AND expires_at>?")
    .bind(id,now).first();
  if(!row||!await catalogFrom(row))fail(404,'not-found');return (await storedTheme(row)).pack;
}
async function adminQueue(env,url,now){
  onlyQuery(url,['kind','state']);
  const kind=url.searchParams.get('kind'),state=url.searchParams.get('state')||'pending';
  if(!statesFor(kind).includes(state))fail(400,'invalid-state');
  await limit(env,'admin',now);
  const result=await env.COMMUNITY_DB.prepare('SELECT id,kind,state,payload,created_at,expires_at,published_at FROM community_entries WHERE kind=? AND state=? AND expires_at>? ORDER BY created_at ASC,id ASC LIMIT 30')
    .bind(kind,state,now).all();
  // Queue cannot contain a receipt token, token digest, IP, cookie or free text.
  const records=[];
  for(const row of result.results||[]){
    let payload;
    if(kind==='theme'){
      const p=await storedTheme(row);if(!p)continue;payload={version:p.version,license:p.license,theme:p.theme,fields:p.fields,pack:p.pack,sha256:p.sha256};
    }else{
      try{const data=JSON.parse(row.payload),p=supportPayload({...data,consent:true});if(!p)continue;
        payload={category:p.category,symptom:p.symptom,version:p.version,device:p.device,android:p.android};
      }catch{continue;}
    }
    records.push({id:row.id,kind:row.kind,state:row.state,createdAt:row.created_at,expiresAt:row.expires_at,payload});
  }
  return {records};
}
async function moderate(env,input,now){
  const data=moderationPayload(input);if(!data)fail(400,'invalid-transition');
  await limit(env,'admin',now);
  const db=env.COMMUNITY_DB;
  if(data.kind==='theme'&&data.next==='published'){
    const row=await db.prepare('SELECT id,payload FROM community_entries WHERE id=? AND kind=? AND state=? AND expires_at>?')
      .bind(data.id,data.kind,data.expected,now).first();
    if(!row||!await storedTheme(row))fail(409,'invalid-or-stale-theme');
    // Preserve and compare exact moderated payload, not simply a status that may have changed.
    const changed=await db.prepare('UPDATE community_entries SET state=?,published_at=?,expires_at=? WHERE id=? AND kind=? AND state=? AND payload=? AND expires_at>? RETURNING id,state,expires_at')
      .bind(data.next,now,now+180*DAY,data.id,data.kind,data.expected,row.payload,now).first();
    if(!changed)fail(409,'stale-transition');return publicState(changed,data.kind);
  }
  const changed=await db.prepare('UPDATE community_entries SET state=? WHERE id=? AND kind=? AND state=? AND expires_at>? RETURNING id,state,expires_at')
    .bind(data.next,data.id,data.kind,data.expected,now).first();
  if(!changed)fail(409,'stale-transition');return publicState(changed,data.kind);
}

export async function handle(request,env,now=seconds()){
  let origin='';
  try{
    const incoming=request.headers.get('Origin');
    if(incoming&&incoming!==env.SITE_ORIGIN)fail(403,'origin-denied');
    if(incoming&&validOrigin(env.SITE_ORIGIN)&&incoming===env.SITE_ORIGIN)origin=incoming;
    if(!configured(env))fail(503,'not-configured');
    const url=new URL(request.url);
    if(request.method==='OPTIONS'){
      if(!origin||url.pathname.startsWith('/v1/admin/'))fail(403,'origin-denied');
      if(!['GET','POST'].includes(request.headers.get('Access-Control-Request-Method')))fail(405,'method-not-allowed');
      const requested=request.headers.get('Access-Control-Request-Headers')||'';
      if(requested.split(',').some(v=>v.trim()&&v.trim().toLowerCase()!=='content-type'))fail(403,'headers-denied');
      return new Response(null,{status:204,headers:responseHeaders(origin,{'Access-Control-Allow-Methods':'GET, POST','Access-Control-Allow-Headers':'Content-Type','Access-Control-Max-Age':'600'})});
    }
    const admin=url.pathname.startsWith('/v1/admin/');
    if(admin){await authorizeAdmin(request,env);}
    else if(request.method==='POST'&&!origin)fail(403,'origin-required');
    if(url.pathname==='/v1/info'&&request.method==='GET'){onlyQuery(url,[]);return json({version:API_VERSION,support:true,themes:true,moderation:true,freeText:false},200,origin);}
    if(url.pathname==='/v1/support'&&request.method==='POST'){onlyQuery(url,[]);return json(await submit(env,'support',await readJson(request),now),201,origin);}
    if(url.pathname==='/v1/themes'&&request.method==='POST'){onlyQuery(url,[]);return json(await submit(env,'theme',await readJson(request),now),201,origin);}
    if(url.pathname==='/v1/themes'&&request.method==='GET')return json(await browse(env,url,now),200,origin);
    if(url.pathname==='/v1/receipt/status'&&request.method==='POST'){onlyQuery(url,[]);return json(await lookupReceipt(env,await readJson(request),false,now),200,origin);}
    if(url.pathname==='/v1/receipt/delete'&&request.method==='POST'){onlyQuery(url,[]);return json(await lookupReceipt(env,await readJson(request),true,now),200,origin);}
    const pack=/^\/v1\/themes\/([a-z0-9-]+)\/pack$/.exec(url.pathname);
    if(pack&&request.method==='GET'){
      onlyQuery(url,[]);const body=await download(env,pack[1],now);
      return new Response(body,{status:200,headers:responseHeaders(origin,{'Content-Type':'text/plain; charset=utf-8','Content-Disposition':'attachment; filename="hayalos-'+pack[1]+'.hayaltheme"'})});
    }
    if(url.pathname==='/v1/admin/queue'&&request.method==='GET')return json(await adminQueue(env,url,now),200,'');
    if(url.pathname==='/v1/admin/moderate'&&request.method==='POST'){onlyQuery(url,[]);return json(await moderate(env,await readJson(request),now),200,'');}
    fail(404,'not-found');
  }catch(error){
    const status=error instanceof ApiError?error.status:503,code=error instanceof ApiError?error.code:'temporarily-unavailable';
    return json({error:code},status,origin,status===429?{'Retry-After':'60'}:{});
  }
}
export async function purge(env,now=seconds()){
  if(!configured(env))return false;
  await env.COMMUNITY_DB.batch([
    env.COMMUNITY_DB.prepare('DELETE FROM community_entries WHERE expires_at<=?').bind(now),
    env.COMMUNITY_DB.prepare('DELETE FROM community_rate WHERE expires_at<=?').bind(now)
  ]);return true;
}
export default {fetch:(request,env)=>handle(request,env),scheduled:async(_event,env)=>{await purge(env);}};
