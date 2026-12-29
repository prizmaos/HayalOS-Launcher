const REPO = 'https://github.com/prizmaos/HayalOS-Launcher';
const CERT = '89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f';
const ABIS = ['universal','arm64-v8a','armeabi-v7a','x86','x86_64'];
// Static allowlist: paths and provenance are never taken from an imported card.
const HISTORY='Önceki emülatör · güncel APK değildir';
const DEBUG='Önceki Android TV debug · #212 · görsel kabul tamamlanmadı';
const CONCEPT='Onaylı tasarım konsepti · APK çekimi değildir';
const PROTOTYPE='Onaylı HTML tasarım referansı · APK çekimi değildir';
const historical=(id,name,concept=null,first=false)=>({
  name, entries:{
    home:{type:'image',path:(first?'assets/themes/':'assets/verified-pr37/')+id+'.webp',label:first?HISTORY:DEBUG},
    settings:{type:'image',path:(first?'assets/themes/':'assets/verified-pr37/')+id+'-settings.webp',label:first?HISTORY:DEBUG},
    ...(concept?{concept:{type:'image',path:'assets/designs/'+concept+'.webp',label:CONCEPT}}:{})
  }
});
const design=(name,concept)=>({name,entries:{concept:{type:'image',path:'assets/designs/'+concept+'.webp',label:CONCEPT}}});
const prototype=(name,filename)=>({name,entries:{prototype:{type:'prototype',path:'approved-html/'+filename,label:PROTOTYPE}}});
const GALLERY=Object.freeze({
  midnight:historical('midnight','HayalOS',null,true),
  'skin-nature':historical('skin-nature','Doğa',null,true),
  'skin-islamic':historical('skin-islamic','İslami',null,true),
  'skin-space':historical('skin-space','Uzay',null,true),
  'skin-aurora-glass':historical('skin-aurora-glass','Kuzey Işığı Camı','aurora-glass'),
  'skin-obsidian-cinema':historical('skin-obsidian-cinema','Obsidyen Sinema','obsidian-cinema'),
  'skin-solar-luxe':historical('skin-solar-luxe','Güneş Işıltısı','solar-luxe'),
  'skin-nova-command':historical('skin-nova-command','Yıldız Komuta','nova-command'),
  'skin-mosaic-pro':historical('skin-mosaic-pro','Mozaik','mosaic-pro'),
  'skin-ivory-lounge':historical('skin-ivory-lounge','Fildişi Salonu','ivory-lounge'),
  'skin-aurora-tv':historical('skin-aurora-tv','Kuzey Işığı TV','aurora-tv'),
  'skin-gold-vista':historical('skin-gold-vista','Altın Manzara','gold-vista'),
  'web-aurora-experience':design('Kuzey Işığı Deneyimi','web-aurora-experience'),
  'web-signature-studio':design('İmza Stüdyosu','web-signature-studio'),
  'eclipse-orbit':prototype('Tutulma Yörüngesi','HayalOS-Eclipse-Orbit-3D.html'),
  'terra-atelier':prototype('Toprak Atölyesi','HayalOS-Terra-Atelier-3D.html'),
  'gold-aurora':prototype('Altın Şafak','HayalOS-Gold-Aurora-Reference.html'),
  'sky-cloud':prototype('Bulut Gökyüzü','HayalOS-Sky-Cloud-AndroidTV.html'),
  'neon-circuit':prototype('Neon Devre','HayalOS-Neon-Circuit-AndroidTV.html'),
  'grand-theater':prototype('Büyük Perde','HayalOS-Grand-Theater-AndroidTV.html')
});
const THEMES=Object.freeze(Object.fromEntries(Object.entries(GALLERY).map(([id,v])=>[id,v.name])));
export function galleryViews(theme) {
  return typeof theme==='string'&&Object.hasOwn(GALLERY,theme)?Object.keys(GALLERY[theme].entries):[];
}
export function galleryEntry(theme,view) {
  if(!galleryViews(theme).includes(view))return null;
  return {...GALLERY[theme].entries[view],name:GALLERY[theme].name};
}
const CATEGORY = ['Player','HayCast','HayBook','Ana ekran / tema','Ayarlar','Kurulum / güncelleme','Diğer'];
const hex = (value,size) => typeof value==='string'&&new RegExp('^[a-f0-9]{'+size+'}$').test(value);
const plain = value => value !== null && typeof value === 'object' && !Array.isArray(value);
export function validateRelease(item) {
  if(!plain(item)||!/^4\.4\.0-ci\.[1-9]\d{0,7}$/.test(item.version)||!hex(item.commit,40)||item.certificate!==CERT
    ||!Number.isSafeInteger(item.versionCode)||item.versionCode!==Number(item.version.split('.').at(-1))+9||item.versionCode<100009
    ||!Array.isArray(item.assets)||item.assets.length<1||item.assets.length>5) return false;
  const seen=new Set();
  return item.assets.every(a=>{
    if(!plain(a)||!ABIS.includes(a.abi)||seen.has(a.abi))return false;
    seen.add(a.abi);
    const name='HayalOS-'+item.version+(a.abi==='universal'?'':'-'+a.abi)+'.apk';
    return a.name===name && a.url===REPO+'/releases/download/v'+item.version+'/'+name &&
      Number.isSafeInteger(a.bytes)&&a.bytes>0&&a.bytes<=200*1024*1024&&hex(a.sha256,64);
  });
}
export function selectAsset(item,abi) {
  return validateRelease(item)?item.assets.find(a=>a.abi===abi)??null:null;
}
function clean(value,limit,required=false){
  if(value==null)value='';
  if(typeof value!=='string')throw new Error('Metin bekleniyor.');
  const s=value.trim();
  if(s.length>limit||(required&&!s)||/[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]/.test(s))throw new Error('Metin boş, geçersiz veya fazla uzun.');
  if(/\b(?:bearer\s+\S+|vless:\/\/|vmess:\/\/|trojan:\/\/|(?:api[_ -]?key|access[_ -]?token|password|parola|secret)\s*[:=]\s*\S+)|[?&](?:token|key|password|auth|pin)=/i.test(s))throw new Error('Erişim bilgilerini kaldırın.');
  return s;
}
export function feedbackDraft(data){
  if(!plain(data)||!CATEGORY.includes(data.category))throw new Error('Bölüm seçin.');
  const steps=clean(data.steps,1800,true);
  const lines=['HayalOS geri bildirim taslağı','Bölüm: '+data.category,'Cihaz: '+clean(data.model,80),'Android: '+clean(data.android,40),'HayalOS: '+clean(data.version,60),'Açıklama:',steps];
  if(data.shareContact===true){const contact=clean(data.contact,120);if(contact)lines.push('İletişim: '+contact);}
  return lines.join('\n');
}
export function validateThemeCard(card){
  return plain(card)&&Object.keys(card).sort().join(',')==='format,note,theme,view'&&card.format==='hayalos-design-card-v1'&&
  !!galleryEntry(card.theme,card.view)&&typeof card.note==='string'&&card.note.length<=240&&
  !/[\x00-\x1f\x7f]/.test(card.note)&&!/(?:[a-z][a-z0-9+.-]*:\/\/|bearer\s|\b(?:password|token|secret|parola|api[_ -]?key|access[_ -]?token)\s*[:=])/i.test(card.note);
}
export const themeNames=THEMES;
export const categories=Object.freeze(CATEGORY);

/** Preview a data-only native pack; no application or transmission on the web. */
export function parseNativePack(text){
  if(typeof text!=='string'||text.length===0||text.length>16384||/[^\x20-\x7e\n]/.test(text))return null;
  const lines=text.split('\n');
  if(lines.length<3||lines.length>258||lines[0]!=='HAYALOS_THEME_APPEARANCE_V1'||!/^THEME=[A-Za-z0-9_-]{1,80}$/.test(lines[1]))return null;
  const fixed=new Set(['top.clock','top.weather','top.prayer','top.adhan','dock.container','dock.home','html.cards']);
  const colors=new Set(['background','foreground','border','shadowColor','glowColor']);
  const ranges={radius:5,width:4,height:4,shadow:3,glow:3,animation:4,font:4,iconPack:5,backgroundPack:5,borderWidth:4,textSize:4,overlay:4,artworkFit:3,artworkPositionX:4,artworkPositionY:4,textAlignment:2,textPositionY:2,textPadding:4,titleAlignment:2,subtitleAlignment:2,titleTextSize:4,subtitleTextSize:4,borderStyle:3,titlePositionY:4,subtitlePositionY:4,artworkZoom:4};
  const seen=new Set(),values=[];
  for(const line of lines.slice(2)){
    const m=/^([a-zA-Z0-9_.-]+)=(-?(?:0|[1-9]\d*))$/.exec(line);
    if(!m||seen.has(m[1]))return null;
    const key=m[1],edge=key.lastIndexOf('.'),field=key.slice(edge+1),value=Number(m[2]);
    if(!fixed.has(key.slice(0,edge))||!Number.isSafeInteger(value)||String(value)!==m[2]||value< -2147483648||value>2147483647||
      (!colors.has(field)&&(!Object.hasOwn(ranges,field)||value<0||value>ranges[field])))return null;
    seen.add(key);values.push({key,value});
  }
  return {theme:lines[1].slice(6),values};
}

/** Public channel only. A metadata match is NOT independent APK signer verification. */
export const PUBLIC_PAGE='https://github.com/prizmaos/HayalOS-Updates/releases';
const PUBLIC_API='https://api.github.com/repos/prizmaos/HayalOS-Updates/releases';
const PUBLIC_LIMIT=1024*1024;
const PUBLISH_RE=/^4\.4\.0-ci\.([1-9]\d{0,9})$/;
function publishedVersion(version) {
  const match=typeof version==='string'?PUBLISH_RE.exec(version):null;
  if(!match)return null;
  const run=Number(match[1]);
  return Number.isSafeInteger(run)&&run>=100000&&run+9<=2147483647?version:null;
}
export function publicAliasVersion(item){
  if(!plain(item)||item.tag_name!=='latest'||item.draft!==false||item.html_url!==PUBLIC_PAGE+'/tag/latest'
    ||typeof item.name!=='string'||!item.name.startsWith('HayalOS '))return null;
  return publishedVersion(item.name.slice(8));
}
export function parsePublicRelease(item,version) {
  if(!publishedVersion(version)||!plain(item)||item.tag_name!=='v'+version||item.name!=='HayalOS '+version
    ||item.draft!==false||item.html_url!==PUBLIC_PAGE+'/tag/v'+version||!Array.isArray(item.assets)||item.assets.length!==ABIS.length)return null;
  const assets=[];
  for(const abi of ABIS) {
    const name='HayalOS-'+version+(abi==='universal'?'':'-'+abi)+'.apk';
    const matches=item.assets.filter(a=>plain(a)&&a.name===name);
    if(matches.length!==1)return null;
    const a=matches[0],digest=typeof a.digest==='string'&&a.digest.startsWith('sha256:')?a.digest.slice(7):null;
    if(a.state!=='uploaded'||!Number.isSafeInteger(a.size)||a.size<=0||a.size>350*1024*1024||!hex(digest,64)
      ||a.browser_download_url!==PUBLIC_PAGE+'/download/v'+version+'/'+name
      ||typeof a.url!=='string'||!a.url.startsWith(PUBLIC_API+'/assets/')
      ||!/^\d+$/.test(a.url.slice((PUBLIC_API+'/assets/').length)))return null;
    assets.push({abi,name,bytes:a.size,url:a.browser_download_url,sha256:digest});
  }
  const published=typeof item.published_at==='string'&&/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ$/.test(item.published_at)&&Number.isFinite(Date.parse(item.published_at))?item.published_at:null;
  const notes=typeof item.body==='string'?item.body.slice(0,2000):'';
  // These are publisher attestations, not a browser extraction of the APK signer.
  const certNote=notes.match(/^HayalOS-Certificate-SHA256: ([a-f0-9]{64})$/m)?.[1]??null;
  const testedNote=notes.match(/^HayalOS-Tested-Universal-SHA256: ([a-f0-9]{64})$/m)?.[1]??null;
  const attested=certNote===CERT&&testedNote===assets.find(a=>a.abi==='universal')?.sha256;
  if((notes.includes('HayalOS-Certificate-SHA256:')||notes.includes('HayalOS-Tested-Universal-SHA256:'))&&!attested)return null;
  return {version,versionCode:Number(version.split('.').at(-1))+9,published,notes,url:item.html_url,assets,attested};
}
export class PublicReleaseError extends Error {
  constructor(code){super(code);this.code=code;}
}
async function readPublicJson(url,fetcher){
  const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),12000);
  try{
    const response=await fetcher(url,{method:'GET',credentials:'omit',redirect:'error',cache:'no-store',
      referrerPolicy:'no-referrer',signal:controller.signal,headers:{Accept:'application/vnd.github+json'}});
    if(response.status===404)throw new PublicReleaseError('unavailable');
    if(response.status===403||response.status===429)throw new PublicReleaseError('rate-limited');
    if(response.status!==200)throw new PublicReleaseError('network');
    if(response.url&&response.url!==url)throw new PublicReleaseError('invalid');
    const header=response.headers?.get('content-length');
    if(header&&(!/^\d+$/.test(header)||Number(header)>PUBLIC_LIMIT))throw new PublicReleaseError('invalid');
    if(!response.body?.getReader)throw new PublicReleaseError('invalid');
    const reader=response.body.getReader(),decoder=new TextDecoder('utf-8',{fatal:true});let size=0,body='';
    try{
      while(true){const part=await reader.read();if(part.done)break;size+=part.value.byteLength;
        if(size>PUBLIC_LIMIT)throw new PublicReleaseError('invalid');
        body+=decoder.decode(part.value,{stream:true});
      }
      body+=decoder.decode();
    }finally{try{await reader.cancel();}catch{}reader.releaseLock();}
    try{return JSON.parse(body);}catch{throw new PublicReleaseError('invalid');}
  }catch(error){if(error instanceof PublicReleaseError)throw error;
    throw new PublicReleaseError(controller.signal.aborted?'timeout':'network');
  }finally{clearTimeout(timer);}
}
// Called on explicit user action. No private fallback and no persisted stale "latest".
export async function currentPublicRelease(fetcher=globalThis.fetch){
  const alias=await readPublicJson(PUBLIC_API+'/tags/latest',fetcher);
  const version=publicAliasVersion(alias);if(!version)throw new PublicReleaseError('invalid');
  const exact=await readPublicJson(PUBLIC_API+'/tags/v'+version,fetcher);
  const release=parsePublicRelease(exact,version);if(!release)throw new PublicReleaseError('invalid');
  return release;
}
export async function exactPublicRelease(version,fetcher=globalThis.fetch){
  if(!publishedVersion(version))throw new PublicReleaseError('invalid');
  const result=parsePublicRelease(await readPublicJson(PUBLIC_API+'/tags/v'+version,fetcher),version);
  if(!result)throw new PublicReleaseError('invalid');return result;
}
export async function publicReleaseHistory(fetcher=globalThis.fetch){
  const raw=await readPublicJson(PUBLIC_API+'?per_page=10',fetcher);
  if(!Array.isArray(raw)||raw.length>10)throw new PublicReleaseError('invalid');
  const parsed=[],seen=new Set();
  for(const item of raw){
    const version=typeof item?.tag_name==='string'?item.tag_name.slice(1):'';
    const record=parsePublicRelease(item,version);
    if(record&&!seen.has(version)){seen.add(version);parsed.push(record);}
  }
  return parsed.sort((a,b)=>b.versionCode-a.versionCode);
}
// Return a canonical data-only file, never execute or apply it.
export function nativePackCopy(text) {
  const pack=parseNativePack(text);if(!pack)return null;
  return ['HAYALOS_THEME_APPEARANCE_V1','THEME='+pack.theme,...pack.values.map(v=>v.key+'='+v.value)].join('\n');
}
const TRACK_STATUS=Object.freeze(['draft','sent-by-user','waiting','resolved']);
export function supportRecord(data){
  if(!plain(data)||!CATEGORY.includes(data.category)||!TRACK_STATUS.includes(data.status))return null;
  try{
    const version=clean(data.version,60,true),ref=clean(data.reference,48);
    if(!/^[0-9][A-Za-z0-9.+_-]{0,59}$/.test(version))return null;
    if(ref&&!/^[A-Za-z0-9#_.-]{1,48}$/.test(ref))return null;
    if(typeof data.date!=='string'||!/^\d{4}-\d\d-\d\d$/.test(data.date))return null;
    const dt=new Date(data.date+'T00:00:00Z');if(!Number.isFinite(dt.valueOf())||dt.toISOString().slice(0,10)!==data.date)return null;
    return {format:'hayalos-support-record-v1',category:data.category,version,status:data.status,reference:ref,date:data.date};
  }catch{return null;}
}
export function parseSupportRecord(data){
  if(!plain(data)||Object.keys(data).sort().join(',')!=='category,date,format,reference,status,version'
    ||data.format!=='hayalos-support-record-v1')return null;
  return supportRecord(data);
}
