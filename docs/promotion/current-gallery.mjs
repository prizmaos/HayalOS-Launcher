import {loadCaptureManifest,verifyCapture} from './evidence-studio.mjs';
import {currentPublicRelease} from './release-center.mjs';

/** Gate manifest against the attested current public universal APK, not visual fallback. */
export function matchesCurrentCapture(rows,release){
  const a=release?.assets?.find(x=>x.abi==='universal');
  return !!(release?.attested===true && a && rows?.length && rows.some(r=>r.file==='tv-home.webp'&&r.heroPopulated===true) && rows.every(r=>r.version===release.version && r.apkSha===a.sha256));
}
let pending;
export function loadVerifiedCurrentCaptures(refresh=false){
  if(refresh||!pending) pending=Promise.all([loadCaptureManifest(),currentPublicRelease()]).then(([rows,release])=>{
    if(!matchesCurrentCapture(rows,release))throw Error('Capture release mismatch');
    return rows;
  });
  return pending;
}
export async function verifiedCaptureUrl(record){
  const blob=await verifyCapture(record);
  const url=URL.createObjectURL(blob);
  try{
    const probe=new Image();probe.src=url;await probe.decode();
    if(probe.naturalWidth!==record.width||probe.naturalHeight!==record.height)throw Error('Capture dimensions mismatch');
    return url;
  }catch(error){URL.revokeObjectURL(url);throw error;}
}
export function groupCurrentCaptures(rows){
  const groups=new Map();
  for(const row of rows){
    const name=row.file.replace(/^(tv|phone)-/,'');
    const category=name.startsWith('pwa')?'HayCast PWA':name.startsWith('theme-')?'Temalar ve modülleri':name.startsWith('kurulum-')?'Kurulum':/^(movie|series|hayplayer|radio|tv|film|record|epg|media)/.test(name)?'Medya ve içerik ayrıntıları':/^(settings|permissions|control|updates|health|diagnostics|wallpaper|ambient|themes|custom|about|contact)/.test(name)?'Ayarlar ve sistem':'Ana ekran ve uygulamalar';
    const key=(row.device==='tv'?'Android TV':'Telefon')+' · '+category;
    if(!groups.has(key))groups.set(key,[]);
    groups.get(key).push(row);
  }
  return groups;
}
