// Shared browser/Worker V1 contract. No free-form support text or theme metadata.
import {nativePackCopy,parseNativePack} from './release-center.mjs';
export const API_VERSION=1;
export const NATIVE_THEMES=Object.freeze({
  midnight:'HayalOS','skin-nature':'Doğa','skin-islamic':'İslami','skin-space':'Uzay',
  'skin-aurora-glass':'Kuzey Işığı Camı','skin-obsidian-cinema':'Obsidyen Sinema','skin-solar-luxe':'Güneş Işıltısı',
  'skin-nova-command':'Yıldız Komuta','skin-mosaic-pro':'Mozaik','skin-ivory-lounge':'Fildişi Salonu',
  'skin-aurora-tv':'Kuzey Işığı TV','skin-gold-vista':'Altın Manzara',
  'skin-web-aurora-experience':'Kuzey Işığı Deneyimi','skin-web-signature-studio':'İmza Stüdyosu',
  'skin-eclipse-orbit':'Tutulma Yörüngesi','skin-terra-atelier':'Toprak Atölyesi','skin-gold-aurora':'Altın Şafak',
  'skin-sky-cloud':'Bulut Gökyüzü','skin-neon-circuit':'Neon Devre','skin-grand-theater':'Büyük Perde'
});
export const SUPPORT_SYMPTOMS=Object.freeze({
  player:Object.freeze({no_playback:'Oynatma başlamıyor',controls:'Kumanda/oynatma denetimi',epg:'Program akışı',recording:'Kayıt'}),
  cast:Object.freeze({pair:'Eşleşme',transfer:'Dosya aktarımı',input:'Kumanda ve giriş',screen:'Ekran paylaşımı'}),
  book:Object.freeze({open:'Kitap açılamıyor',reading:'Okuma görünümü',notes:'Not/konum',audio:'Sesli okuma'}),
  home:Object.freeze({layout:'Yerleşim',theme:'Tema/görünüm',focus:'Kumanda odağı'}),
  settings:Object.freeze({permission:'İzin',backup:'Yedekleme',storage:'Depolama',other:'Diğer ayar'}),
  install:Object.freeze({install:'Kurulum',update:'Güncelleme',signature:'İmza/sürüm uyuşmazlığı'}),
  other:Object.freeze({other:'Diğer teknik sorun'})
});
export const SUPPORT_CATEGORIES=Object.freeze({player:'HayPlayer',cast:'HayCast',book:'HayBook',home:'Ana ekran / tema',settings:'Ayarlar',install:'Kurulum / güncelleme',other:'Diğer'});
export const DEVICE_CLASSES=Object.freeze({tv:'Android TV / TV Box',phone:'Telefon',tablet:'Tablet',unknown:'Belirtilmedi'});
const SUPPORT_STATES=Object.freeze(['pending','reviewed','resolved','closed']);
const THEME_STATES=Object.freeze(['pending','published','rejected','withdrawn']);
export const STATE_LABELS=Object.freeze({pending:'İnceleme bekliyor',reviewed:'İncelendi',resolved:'Çözüldü',closed:'Kapatıldı',published:'Yayımlandı',rejected:'Reddedildi',withdrawn:'Yayından kaldırıldı'});
const isObject=value=>value!==null&&typeof value==='object'&&!Array.isArray(value);
export const exact=(value,keys)=>isObject(value)&&Object.keys(value).length===keys.length&&keys.every(k=>Object.hasOwn(value,k));
export const isId=value=>typeof value==='string'&&/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(value);
export const isToken=value=>typeof value==='string'&&/^[0-9a-f]{64}$/.test(value);
const own=(obj,key)=>typeof key==='string'&&Object.hasOwn(obj,key);
export function releaseVersion(value){
  if(typeof value!=='string'||!/^\d{1,2}\.\d{1,2}\.\d{1,3}(?:-(?:ci|debug)\.(?:[1-9]\d{0,8}|local))?$/.test(value))return null;
  return value;
}
const validEpoch=v=>Number.isSafeInteger(v)&&v>0&&v<=253402300799;
export function statesFor(kind){return kind==='support'?SUPPORT_STATES:kind==='theme'?THEME_STATES:[]}
export function supportPayload(value){
  if(!exact(value,['consent','category','symptom','device','android','version'])||value.consent!==true||
    !own(SUPPORT_SYMPTOMS,value.category)||!own(SUPPORT_SYMPTOMS[value.category],value.symptom)||
    !own(DEVICE_CLASSES,value.device)||!releaseVersion(value.version)||
    !(value.android===null||(Number.isInteger(value.android)&&value.android>=8&&value.android<=30)))return null;
  return {consent:true,category:value.category,symptom:value.symptom,device:value.device,android:value.android,version:value.version};
}
export function themePayload(value){
  if(!exact(value,['consent','ownsValues','license','version','pack'])||value.consent!==true||value.ownsValues!==true||
    value.license!=='CC0-1.0'||!releaseVersion(value.version)||typeof value.pack!=='string')return null;
  const pack=parseNativePack(value.pack),copy=nativePackCopy(value.pack);
  if(!pack||!copy||!own(NATIVE_THEMES,pack.theme)||!pack.values.length)return null;
  // The native parser allows only fixed components/known fields and bounded Int values.
  // A canonical order prevents a different whitespace/order representation from becoming a different public item.
  const canonical=['HAYALOS_THEME_APPEARANCE_V1','THEME='+pack.theme,...pack.values.slice().sort((a,b)=>a.key<b.key?-1:a.key>b.key?1:0).map(v=>v.key+'='+v.value)].join('\n');
  return {consent:true,ownsValues:true,license:'CC0-1.0',version:value.version,pack:canonical,theme:pack.theme,fields:pack.values.length};
}
export function receiptCredentials(value,remove=false){
  if(!exact(value,remove?['kind','id','token','confirm']:['kind','id','token'])||!statesFor(value.kind).length||
     !isId(value.id)||!isToken(value.token)||(remove&&value.confirm!==true))return null;
  return {kind:value.kind,id:value.id,token:value.token,...(remove?{confirm:true}:{})};
}
export function receiptRecord(value){
  if(!exact(value,['format','kind','id','token','state','expiresAt'])||value.format!=='hayalos-community-receipt-v1'||
    !statesFor(value.kind).includes(value.state)||!isId(value.id)||!isToken(value.token)||!validEpoch(value.expiresAt))return null;
  return {...value};
}
export function stateRecord(value){
  if(!exact(value,['kind','id','state','expiresAt'])||!statesFor(value.kind).includes(value.state)||
     !isId(value.id)||!validEpoch(value.expiresAt))return null;
  return {...value};
}
export function moderationPayload(value){
  if(!exact(value,['kind','id','expected','next'])||!isId(value.id))return null;
  const transitions=value.kind==='support'?{pending:['reviewed','closed'],reviewed:['resolved','closed'],resolved:['closed']}:value.kind==='theme'?{pending:['published','rejected'],published:['withdrawn']}:null;
  if(!transitions||!own(transitions,value.expected)||!transitions[value.expected].includes(value.next))return null;
  return {...value};
}
export function catalogRecord(value){
  if(!exact(value,['id','theme','version','license','fields','sha256','publishedAt','expiresAt'])||!isId(value.id)||
    !own(NATIVE_THEMES,value.theme)||!releaseVersion(value.version)||value.license!=='CC0-1.0'||
    !Number.isInteger(value.fields)||value.fields<1||value.fields>256||!isToken(value.sha256)||
    !validEpoch(value.publishedAt)||!validEpoch(value.expiresAt)||value.publishedAt>=value.expiresAt)return null;
  return {...value};
}
export function publishedPackMatches(record,text){
  const r=catalogRecord(record);if(!r)return null;
  const pack=themePayload({consent:true,ownsValues:true,license:'CC0-1.0',version:r.version,pack:text});
  return pack&&pack.theme===r.theme&&pack.fields===r.fields&&pack.pack===text?pack.pack:null;
}

export async function packSha256(text){const bytes=new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(text)));return Array.from(bytes,x=>x.toString(16).padStart(2,'0')).join('');}
