// Same-origin signed-release screenshot evidence; never infer a missing image from a design.
import {parseNativePack} from './release-center.mjs';
import {NATIVE_THEMES} from './community-contract.mjs';
const SHA=/^[a-f0-9]{64}$/;
const FILE=/^(tv|phone)-[a-z0-9-]{1,100}\.webp$/;
const VERSION=/^4\.4\.0-ci\.[1-9]\d{0,9}$/;
const CATALOG_CAP=256;
export function captureManifest(rows){
  if(!Array.isArray(rows)||rows.length<2||rows.length>CATALOG_CAP)return null;
  const seen=new Set(),devices=new Set(),first=rows[0],out=[];
  for(const r of rows){
    if(!r||!FILE.test(r.file)||seen.has(r.file)||!['tv','phone'].includes(r.device)||!r.file.startsWith(r.device+'-')||
       r.package!=='com.hayalos.launcher'||!VERSION.test(r.version)||r.version!==first.version||
       !/^[a-f0-9]{40}$/.test(r.commit)||r.commit!==first.commit||!SHA.test(r.apk_sha256)||r.apk_sha256!==first.apk_sha256||
       !SHA.test(r.sha256)||typeof r.note!=='string'||r.note.length<1||r.note.length>200||
       !Number.isInteger(r.width)||!Number.isInteger(r.height)||Math.min(r.width,r.height)<320||Math.max(r.width,r.height)>1440||
       typeof r.android!=='string'||!/^\d{1,2}(?:\.\d{1,2}){0,2}$/.test(r.android)||
       typeof r.captured_at!=='string'||!Number.isFinite(Date.parse(r.captured_at)))return null;
    seen.add(r.file);devices.add(r.device);
    out.push({file:r.file,device:r.device,note:r.note,version:r.version,commit:r.commit,apkSha:r.apk_sha256,
      sha256:r.sha256,width:r.width,height:r.height,android:r.android,capturedAt:r.captured_at,heroPopulated:r.file==='tv-home.webp'&&r.hero_populated===true});
  }
  return devices.size===2?out:null;
}
const CAPTURE_URL=new URL('./assets/captures/',import.meta.url);
async function boundedRead(url,cap,fetcher){
  const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),12000);
  try{
    const reply=await fetcher(url.href,{credentials:'omit',mode:'same-origin',redirect:'error',cache:'no-cache',referrerPolicy:'no-referrer',signal:controller.signal});
    if(!reply.ok||(reply.url&&reply.url!==url.href)||!reply.body?.getReader)throw Error('unavailable');
    const length=reply.headers?.get('content-length');
    if(length&&(!/^\d+$/.test(length)||Number(length)>cap))throw Error('invalid');
    const reader=reply.body.getReader(),chunks=[];let size=0;
    try{while(true){const c=await reader.read();if(c.done)break;size+=c.value.byteLength;if(size>cap)throw Error('invalid');chunks.push(c.value);}}
    finally{try{await reader.cancel();}catch{}reader.releaseLock();}
    const out=new Uint8Array(size);let offset=0;for(const c of chunks){out.set(c,offset);offset+=c.byteLength;}return out;
  }finally{clearTimeout(timer);}
}
export async function loadCaptureManifest(fetcher=globalThis.fetch){
  const bytes=await boundedRead(new URL('index.json',CAPTURE_URL),512*1024,fetcher);
  const data=captureManifest(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes)));
  if(!data)throw Error('invalid manifest');return data;
}
export async function verifyCapture(record,fetcher=globalThis.fetch){
  if(!record||!FILE.test(record.file)||!SHA.test(record.sha256)||!globalThis.crypto?.subtle)throw Error('invalid record');
  const data=await boundedRead(new URL(record.file,CAPTURE_URL),4*1024*1024,fetcher);
  if(data.length<12||new TextDecoder().decode(data.slice(0,4))!=='RIFF'||new TextDecoder().decode(data.slice(8,12))!=='WEBP')throw Error('invalid image');
  const digest=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',data)),x=>x.toString(16).padStart(2,'0')).join('');
  if(digest!==record.sha256)throw Error('image digest mismatch');
  return new Blob([data],{type:'image/webp'});
}
export const LESSONS=Object.freeze({
  setup:{title:'Kurulum ve izinler',a:'phone-kurulum-05.webp',b:'tv-permissions.webp',steps:['Kurulum sihirbazında izin ekranına gelin.','Yalnız kullanacağınız işlevin iznini Android ekranında onaylayın.','İzin Merkezi’nde sonradan değişiklik yapabilirsiniz; cihaz üreticisi seçenekleri sınırlayabilir.']},
  update:{title:'Sürüm ve güncelleme',a:'tv-updates.webp',b:'phone-updates.webp',steps:['Sistem → Güncelleme Merkezi’ni açın.','Genel sürümü kontrol edip uygun APK ve dosya özetini karşılaştırın.','Android’in kurulum onayını kullanın. İmza farklıysa uygulamayı kaldırmayın.']},
  media:{title:'HayPlayer ve medya ayrıntıları',a:'tv-hayplayer.webp',b:'tv-movie.webp',steps:['Erişim yetkinizin olduğu kaynağı Kaynak Merkezi’nden seçin.','TV, film, dizi veya radyo görünümüne geçin.','Kayıt yapmadan önce hedef alanı ve izinleri, EPG için kaynak ve saati kontrol edin.']},
  cast:{title:'HayCast kumanda ve dosya aktarımı',a:'tv-haycast.webp',b:'phone-pwa-files.webp',steps:['Aynı güvenilir ağdaki TV’nin HayCast ekranında eşleştirmeyi açın.','Telefonla QR okutun ve TV’de isteği onaylayın.','Yalnız kendi dosyanızı seçip aktarın; erişimi bitirmek için TV’den eşleşmeyi kaldırın.']},
  book:{title:'HayBook kitaplık',a:'tv-haybook.webp',b:'phone-haybook.webp',steps:['Kitaplıkta kullanım hakkınız olan dosyayı seçin.','Okuma ve ses seçeneklerini cihazın desteklediği biçimde ayarlayın.','Konumu kaydedip sonraki okumada kaldığınız yerden devam edin.']},
  themes:{title:'Tema ve görünüm',a:'tv-themes.webp',b:'tv-wallpaper.webp',steps:['Tema galerisine gidin ve görünümü seçin.','Duvar kağıdı ve bileşenleri önizleyin; yalnız haklarına sahip olduğunuz görselleri kullanın.','Yerel görünüm yedeğini alın; yeni tasarım konsepti APK ekranıyla aynı kanıt değildir.']}
});
const colors=new Set(['background','foreground','border','shadowColor','glowColor']);
const labels={'top.clock':'Saat','top.weather':'Hava','top.prayer':'Namaz','top.adhan':'Ezan','dock.container':'Alt menü','dock.home':'Ana ekran düğmesi','html.cards':'Kart'};
export function componentPreview(text){
  const pack=parseNativePack(text);
  if(!pack||!Object.hasOwn(NATIVE_THEMES,pack.theme))return null;
  const groups=new Map();
  for(const {key,value} of pack.values){
    const i=key.lastIndexOf('.'),component=key.slice(0,i),field=key.slice(i+1);
    if(!groups.has(component))groups.set(component,{component,label:labels[component],fields:[]});
    let swatch=null;
    if(colors.has(field)){
      const argb=(value>>>0).toString(16).padStart(8,'0');
      swatch='#'+argb.slice(2)+argb.slice(0,2); // Compose signed ARGB -> CSS RRGGBBAA
    }
    groups.get(component).fields.push({field,value,swatch});
  }
  return {theme:pack.theme,name:NATIVE_THEMES[pack.theme],groups:[...groups.values()]};
}
export function paintComponentPreview(target,text){
  target.replaceChildren();
  const p=componentPreview(text);if(!p)return false;
  const note=document.createElement('p');note.textContent=p.name+' · veri temsili; tam Android ekranı değildir. Aynı etkin tema ve V1 şeması gerekir; uygulama uyumu ayrıca denetler.';target.append(note);
  for(const group of p.groups){
    const card=document.createElement('article');card.className='native-look-card';
    const heading=document.createElement('strong');heading.textContent=group.label;
    const sample=document.createElement('div');sample.className='native-look-sample';sample.textContent=group.label;
    for(const item of group.fields){if(!item.swatch)continue;
      if(item.field==='background')sample.style.backgroundColor=item.swatch;
      if(item.field==='foreground')sample.style.color=item.swatch;
      if(item.field==='border')sample.style.borderColor=item.swatch;}
    const list=document.createElement('ul');
    for(const item of group.fields){
      const line=document.createElement('li');line.textContent=item.field+' = '+item.value;
      if(item.swatch){const swatch=document.createElement('span');swatch.className='native-color-swatch';swatch.style.backgroundColor=item.swatch;swatch.title=item.swatch;line.append(' ',swatch,' '+item.swatch);}
      list.append(line);
    }
    card.append(heading,sample,list);target.append(card);
  }
  return true;
}
