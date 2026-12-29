const PREFIX = "haycast-shell:" + self.registration.scope + ":";
const CACHE = PREFIX + "v112";
const SHELL = ["./", "./index.html", "./manifest.webmanifest", "./icon.svg"];
/* HAYCAST_NATIVE_SHARE_POLICY_BEGIN */
/* HAYCAST_PROTECTED_BOOK_FILE_BEGIN */
const protectedBookMagic='HAYBOOK_PROTECTED_PROGRESS_V1\n';
function isProtectedBookName(file){return typeof file?.name==='string'&&/\.haysecure$/i.test(file.name)}
function protectedBookFileValid(file){
 return isProtectedBookName(file)&&file.name.length>10&&file.name.length<=120&&!/[\\/\u0000-\u001f\u007f]/.test(file.name)&&
  (file.type===''||file.type==='application/octet-stream')&&Number.isSafeInteger(file.size)&&file.size>=protectedBookMagic.length+45&&file.size<=4_000_000+protectedBookMagic.length+44&&typeof file.slice==='function';
}
async function protectedBookHeaderValid(file){
 if(!protectedBookFileValid(file))return false;
 try{const bytes=new Uint8Array(await file.slice(0,protectedBookMagic.length).arrayBuffer());return bytes.length===protectedBookMagic.length&&bytes.every((v,i)=>v===protectedBookMagic.charCodeAt(i))}catch{return false}
}
/* HAYCAST_PROTECTED_BOOK_FILE_END */
const nativeShareMaxBytes=64*1024*1024,nativeShareTtl=5*60*1000;
const nativeShareExtensions=new Set(['mp4','m4v','mkv','webm','mov','avi','ts','mpeg','mpg','mp3','m4a','aac','ogg','opus','wav','flac','jpg','jpeg','png','webp','gif','bmp','pdf','txt','csv','doc','docx','xls','xlsx','pptx','apk','url','haysecure']);
function nativeShareFileValid(file){
 if(isProtectedBookName(file))return protectedBookFileValid(file)&&typeof file.arrayBuffer==='function';
 return !!file&&typeof file.name==='string'&&file.name.length>0&&file.name.length<=120&&!/[\\/\u0000-\u001f\u007f]/.test(file.name)&&file.name.includes('.')&&nativeShareExtensions.has(file.name.split('.').pop().toLowerCase())&&Number.isSafeInteger(file.size)&&file.size>0&&file.size<=nativeShareMaxBytes&&typeof file.type==='string'&&file.type.length<=120&&(!file.type||/^[a-zA-Z0-9.+-]+\/[a-zA-Z0-9.+-]+$/.test(file.type))&&typeof file.arrayBuffer==='function';
}
function nativeShareLink(value){
 if(typeof value!=='string'||value.length>8192)return '';
 const candidate=(value.trim().match(/^https?:\/\/\S+$/i)||value.match(/https?:\/\/[^\s]+/i))?.[0];if(!candidate||candidate.length>4096)return '';
 try{const url=new URL(candidate);return ['http:','https:'].includes(url.protocol)&&!url.username&&!url.password&&url.href.length<=4096?url.href:''}catch{return ''}
}
function nativeSharePayload(form){
 const files=form.getAll('file');if(!Array.isArray(files)||files.length>1||files.length===1&&!nativeShareFileValid(files[0]))return null;
 const file=files[0]||null,url=nativeShareLink(form.get('url'))||nativeShareLink(form.get('text'));
 return file||url?{file,url}:null;
}
function validNativeShareRecord(value,now){
 if(!value||Object.keys(value).sort().join(',')!=='created,expires,file,id,url'||typeof value.id!=='string'||!/^[a-f0-9]{32}$/.test(value.id)||!Number.isSafeInteger(value.created)||!Number.isSafeInteger(value.expires)||value.created>now||value.created<=0||value.expires!==value.created+nativeShareTtl||now>=value.expires)return false;
 return (value.file===null||nativeShareFileValid(value.file))&&typeof value.url==='string'&&(!value.url||nativeShareLink(value.url)===value.url)&&!!(value.file||value.url);
}
/* HAYCAST_NATIVE_SHARE_POLICY_END */
const shareDbName="haycast-native-share-v1:"+self.registration.scope;
function openShareDatabase(){
 return new Promise((resolve,reject)=>{
  const request=indexedDB.open(shareDbName,1);
  request.onupgradeneeded=()=>{if(!request.result.objectStoreNames.contains("pending"))request.result.createObjectStore("pending")};
  request.onsuccess=()=>resolve(request.result);request.onerror=()=>reject(request.error||Error("Share database"));request.onblocked=()=>reject(Error("Share database blocked"));
 });
}
async function shareTransaction(action){
 const db=await openShareDatabase();
 try{return await new Promise((resolve,reject)=>{
  const tx=db.transaction("pending","readwrite"),store=tx.objectStore("pending");let value=null;
  tx.oncomplete=()=>resolve(value);tx.onerror=()=>reject(tx.error||Error("Share transaction"));tx.onabort=()=>reject(tx.error||Error("Share transaction aborted"));
  try{action(store,result=>value=result)}catch(error){try{tx.abort()}catch{}reject(error)}
 })}finally{db.close()}
}
function stageNativeShare(payload){
 const id=Array.from(crypto.getRandomValues(new Uint8Array(16)),v=>v.toString(16).padStart(2,"0")).join("");
 const created=Date.now(),record={id,created,expires:created+nativeShareTtl,file:payload.file,url:payload.url};
 if(!validNativeShareRecord(record,created))return Promise.reject(Error("Invalid share"));
 return shareTransaction((store,done)=>{store.put(record,"only");done(id)});
}
function takeNativeShare(id){
 return shareTransaction((store,done)=>{const read=store.get("only");read.onsuccess=()=>{
  const row=read.result;if(!validNativeShareRecord(row,Date.now())){store.delete("only");return}
  if(row.id!==id)return;store.delete("only");done(row)
 };});
}
function pruneNativeShare(){
 return shareTransaction(store=>{const read=store.get("only");read.onsuccess=()=>{if(!validNativeShareRecord(read.result,Date.now()))store.delete("only")}});
}
async function readBoundedShareRequest(request,limit=nativeShareMaxBytes+128*1024){
 const rawLength=request.headers.get("content-length"),length=rawLength===null?null:Number(rawLength);
 if(length!==null&&(!Number.isSafeInteger(length)||length<1||length>limit))throw Error("Share too large");
 const reader=request.body?.getReader();if(!reader)throw Error("Share streaming unavailable");
 const chunks=[];let total=0;
 try{while(true){const result=await reader.read();if(result.done)break;if(!(result.value instanceof Uint8Array))throw Error("Invalid share body");
  total+=result.value.byteLength;if(total>limit){await reader.cancel();throw Error("Share exceeds local limit")}chunks.push(result.value)
 }if(total<1)throw Error("Empty share");return chunks}
 finally{try{reader.releaseLock()}catch{}}
}
async function receiveNativeShare(request,scope){
 const redirect=(ok,id)=>Response.redirect(new URL("./?"+(ok?"shareReceipt="+id:"shareError=1"),scope).href,303);
 try{
  const type=request.headers.get("content-type")||"";
  if(request.mode!=="navigate"||type.length>256||!/^multipart\/form-data\s*;/i.test(type))return redirect(false);
  const chunks=await readBoundedShareRequest(request);
  const form=await new Response(new Blob(chunks,{type}),{headers:{"Content-Type":type}}).formData();
  const payload=nativeSharePayload(form);if(!payload||isProtectedBookName(payload.file)&&!await protectedBookHeaderValid(payload.file))throw Error("Unsupported share");
  return redirect(true,await stageNativeShare(payload));
 }catch{return redirect(false)}
}
function shareClientAllowed(client,id){
 if(!client||typeof client.url!=="string"||!/^[a-f0-9]{32}$/.test(id))return false;
 try{const url=new URL(client.url),scope=new URL(self.registration.scope);return url.origin===scope.origin&&(url.pathname===scope.pathname||url.pathname===scope.pathname+"index.html")&&url.searchParams.get("shareReceipt")===id}catch{return false}
}
self.addEventListener("install", event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL.map(path => new Request(new URL(path,self.registration.scope),{cache:"reload"})))));
});
self.addEventListener("message", event => {
  if (event.origin && event.origin !== self.location.origin) return;
  if (event.data?.type === "HAYCAST_SKIP_WAITING") event.waitUntil(self.skipWaiting());
  if(event.data?.type==="HAYCAST_TAKE_NATIVE_SHARE"){
    const id=event.data.id,port=event.ports?.[0];
    if(!port||!shareClientAllowed(event.source,id))return;
    event.waitUntil(takeNativeShare(id).then(row=>port.postMessage(row?{ok:true,row}:{ok:false})).catch(()=>port.postMessage({ok:false})));
  }
});
self.addEventListener("activate", event => {
  event.waitUntil(Promise.all([caches.keys().then(keys => Promise.all(keys.filter(key => key.startsWith(PREFIX) && key !== CACHE).map(key => caches.delete(key)))).then(()=>self.clients.claim()),pruneNativeShare().catch(()=>{})]));
});
self.addEventListener("fetch", event => {
  const request = event.request;
  const url = new URL(request.url), scope = new URL(self.registration.scope);
  if(url.origin!==scope.origin||!url.pathname.startsWith(scope.pathname))return;
  const path=url.pathname.slice(scope.pathname.length);
  if(path==="share-target"&&!url.search&&request.method==="POST"){event.respondWith(receiveNativeShare(request,scope));return}
  if(request.method!=="GET")return;
  if(request.mode==="navigate" && (path===""||path==="index.html")){
    event.respondWith(fetch(request).catch(()=>caches.open(CACHE).then(cache=>cache.match(new URL("./index.html",scope)))));
    return;
  }
  if(["index.html","manifest.webmanifest","icon.svg"].includes(path) && !url.search){
    event.respondWith(caches.open(CACHE).then(cache=>fetch(request).then(async response=>{if(response.ok)await cache.put(request,response.clone());return response}).catch(()=>cache.match(request))));
  }
  // Authenticated API calls and media always use the network.
});
