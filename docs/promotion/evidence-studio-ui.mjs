import {loadVerifiedCurrentCaptures} from './current-gallery.mjs';
import {verifyCapture,LESSONS} from './evidence-studio.mjs';
import {exactPublicRelease} from './release-center.mjs';
const $=id=>document.getElementById(id);
const text=(id,value)=>{$(id).textContent=value;};
const node=(tag,value)=>{const n=document.createElement(tag);n.textContent=value;return n;};
let rows=[],generation=0;
const sideState={a:{ticket:0,url:null},b:{ticket:0,url:null}};
function clear(side){
  const s=sideState[side];s.ticket++;if(s.url)URL.revokeObjectURL(s.url);s.url=null;
  $('evidence-image-'+side).removeAttribute('src');$('evidence-image-'+side).hidden=true;
}
function choices(side,preferred){
  const select=$('evidence-screen-'+side);
  const device=$('evidence-device-'+side).value;select.replaceChildren();
  for(const r of rows.filter(r=>r.device===device)){const o=node('option',r.note);o.value=r.file;select.append(o);}
  if([...select.options].some(o=>o.value===preferred))select.value=preferred;
  select.disabled=!select.options.length;
}
async function view(side){
  clear(side);const s=sideState[side],ticket=s.ticket;
  const record=rows.find(r=>r.file===$('evidence-screen-'+side).value);
  if(!record){text('evidence-caption-'+side,'Bu cihaz için doğrulanmış çekim dosyası yok.');return;}
  text('evidence-caption-'+side,'Görüntü özeti kontrol ediliyor…');
  try{
    const blob=await verifyCapture(record);
    if(ticket!==s.ticket)return;
    const url=URL.createObjectURL(blob),probe=new Image();
    probe.onload=()=>{
      if(ticket!==s.ticket){URL.revokeObjectURL(url);return;}
      if(probe.naturalWidth!==record.width||probe.naturalHeight!==record.height){URL.revokeObjectURL(url);text('evidence-caption-'+side,'Görüntü boyutu uyuşmadı.');return;}
      s.url=url;const image=$('evidence-image-'+side);image.src=url;image.hidden=false;image.alt=record.note;
      text('evidence-caption-'+side,record.version+' · '+(record.device==='tv'?'Android TV':'Telefon / PWA')+' çekim kaydı · Android '+record.android+' · '+record.width+'×'+record.height+' · '+new Date(record.capturedAt).toLocaleDateString('tr-TR')+' · SHA-256 eşleşti. Fiziksel cihaz kabulü değildir.');
    };
    probe.onerror=()=>{URL.revokeObjectURL(url);if(ticket===s.ticket)text('evidence-caption-'+side,'Resim açılamadı.');};probe.src=url;
  }catch{if(ticket===s.ticket)text('evidence-caption-'+side,'Görüntü ulaşılamadı veya doğrulanamadı; tasarım ile değiştirilmedi.');}
}
for(const side of ['a','b']){
  $('evidence-device-'+side).addEventListener('change',()=>{choices(side);void view(side);});
  $('evidence-screen-'+side).addEventListener('change',()=>void view(side));
}
$('evidence-size').addEventListener('change',()=>{$('evidence-grid').dataset.size=$('evidence-size').value;});
for(const [key,value] of Object.entries(LESSONS)){const o=node('option',value.title);o.value=key;$('academy-lesson').append(o);}
function lesson(){
  const l=LESSONS[$('academy-lesson').value];if(!l)return;
  $('academy-steps').replaceChildren(...l.steps.map(step=>node('li',step)));
  $('academy-screens').disabled=!rows.length;
}
$('academy-lesson').addEventListener('change',lesson);lesson();
$('academy-screens').addEventListener('click',()=>{
  const l=LESSONS[$('academy-lesson').value];if(!l||!rows.length)return;
  for(const side of ['a','b']){
    const wanted=l[side],record=rows.find(r=>r.file===wanted);
    clear(side);
    if(!record){text('evidence-caption-'+side,'Bu ders için gerçek çekim mevcut değil.');continue;}
    $('evidence-device-'+side).value=record.device;choices(side,wanted);void view(side);
  }
});
$('evidence-load').addEventListener('click',async()=>{
  const ticket=++generation;rows=[];for(const side of ['a','b']){clear(side);choices(side);}
  lesson();$('evidence-load').disabled=true;text('evidence-status','Aynı kökendeki imzalı çekim bildirimi kontrol ediliyor…');
  try{
    const loaded=await loadVerifiedCurrentCaptures();if(ticket!==generation)return;rows=loaded;
    text('evidence-status',rows[0].version+' · '+rows.length+' gerçek emülatör / PWA çekim kaydı. Her seçilen dosyanın SHA-256 özeti ayrıca kontrol edilir. Güncel doğrulanmış genel Universal APK özetiyle eşleşir; fiziksel cihaz kabulü değildir.');
    for(const side of ['a','b']){choices(side,side==='a'?'tv-home.webp':'phone-home.webp');void view(side);}lesson();
  }catch{if(ticket===generation)text('evidence-status','Yeni çekim bildirimi henüz yayımlanmadı veya doğrulanamadı. Eski ekran veya tasarım gösterilmez.');}
  finally{if(ticket===generation)$('evidence-load').disabled=false;}
});
window.addEventListener('pagehide',()=>{for(const side of ['a','b'])clear(side);});
let releaseTicket=0;
const version=$('feedback-version'),link=$('feedback-release-link'),button=$('feedback-release-check');
function resetRelease(){releaseTicket++;link.hidden=true;link.removeAttribute('href');link.textContent='';text('feedback-release-status','Yayın bağlantısı henüz doğrulanmadı.');button.disabled=false;}
version.addEventListener('input',resetRelease);
button.addEventListener('click',async()=>{
  const ticket=++releaseTicket,selected=version.value.trim();
  link.hidden=true;link.removeAttribute('href');button.disabled=true;text('feedback-release-status','Yalnız bu sürümün genel kaydı kontrol ediliyor…');
  try{
    const r=await exactPublicRelease(selected);
    if(ticket!==releaseTicket||version.value.trim()!==selected)return;
    link.href=r.url;link.textContent=r.version+' · resmi yayın';link.hidden=false;
    text('feedback-release-status','İlgili genel yayın doğrulandı. Bağlantıyı raporunuza ayrı olarak ekleyebilirsiniz.');
  }catch{if(ticket===releaseTicket)text('feedback-release-status','Bu sürüm için doğrulanmış genel yayın bulunamadı; özel bağlantı gösterilmez.');}
  finally{if(ticket===releaseTicket)button.disabled=false;}
});
