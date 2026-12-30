import {loadVerifiedCurrentCaptures,verifiedCaptureUrl} from './current-gallery.mjs';
import {paintComponentPreview} from './evidence-studio.mjs';
import {currentPublicRelease,publicReleaseHistory,feedbackDraft,validateThemeCard,parseNativePack,nativePackCopy,themeNames,galleryViews,galleryEntry,categories,supportRecord,parseSupportRecord} from './release-center.mjs';
const $=id=>document.getElementById(id);
const show=(id,text)=>{$(id).textContent=text};
const make=(tag,text)=>{const n=document.createElement(tag); n.textContent=text;return n;};
const save=(name,text,type='text/plain;charset=utf-8')=>{
  const url=URL.createObjectURL(new Blob([text],{type}));
  const a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);
};
let current=null,loadTicket=0,selectedAsset=null;
const resetPublic=()=>{
  current=null;selectedAsset=null;$('release-abi').replaceChildren();$('release-abi').disabled=true;
  $('release-download').removeAttribute('href');$('release-download').setAttribute('aria-disabled','true');
  $('release-file').value='';$('release-file').disabled=true;
  $('release-notes').textContent='';$('release-version-link').removeAttribute('href');
  $('release-version-link').textContent='';show('release-sha','—');show('release-size','');show('release-check','');
};
const updateAsset=()=>{
  selectedAsset=current?.assets.find(a=>a.abi===$('release-abi').value)??null;
  $('release-file').value='';show('release-check','');
  if(!selectedAsset){$('release-download').removeAttribute('href');$('release-download').setAttribute('aria-disabled','true');$('release-file').disabled=true;return;}
  $('release-download').href=selectedAsset.url;$('release-download').removeAttribute('aria-disabled');
  $('release-file').disabled=false;show('release-sha',selectedAsset.sha256);
  show('release-size',(selectedAsset.bytes/1024/1024).toFixed(2)+' MiB · '+selectedAsset.name);
};
$('release-abi').addEventListener('change',updateAsset);
const publicErrors=Object.freeze({
  unavailable:'Genel yayın henüz erişilebilir değil (HTTP 404). Varsayılan indirme açılmadı; yeniden kontrol edin.',
  'rate-limited':'GitHub istek sınırı veya erişim hatası. Biraz sonra yeniden deneyin.',
  invalid:'Yayın verileri ve APK dosya kayıtları doğrulanamadı. İndirme kapalı.',
  timeout:'Yayın kontrolü zaman aşımına uğradı.',
  network:'Genel yayın verisine ulaşılamadı. Bağlantıyı kontrol edin.'
});
$('release-refresh').addEventListener('click',async()=>{
  const ticket=++loadTicket;resetPublic();show('release-status','Genel yayın ve değişmez APK kayıtları kontrol ediliyor…');
  $('release-refresh').disabled=true;
  try{
    const release=await currentPublicRelease();
    if(ticket!==loadTicket)return;
    current=release;
    for(const a of release.assets){const o=make('option',a.abi==='universal'?'Universal · mimari bilinmiyorsa':a.abi);o.value=a.abi;$('release-abi').append(o);}
    $('release-abi').disabled=false;
    $('release-version-link').href=release.url;$('release-version-link').textContent='HayalOS '+release.version;
    const date=release.published?new Date(release.published).toLocaleDateString('tr-TR'):'Tarih kaydı yok';
    show('release-status','Genel yayın verisi doğrulandı · '+date+' · sürüm kodu '+release.versionCode+'. '+(release.attested?'Yayıncı sertifika ve test edilen Universal özeti kaydı eşleşiyor.':'Eski yayın: sertifika/test özeti beyanı mevcut değil.')+' APK imzası Android’de ayrıca denetlenir.');
    show('release-notes',release.notes||'Bu yayının notu yok.');
    updateAsset();
  }catch(error){if(ticket===loadTicket)show('release-status',publicErrors[error.code]??publicErrors.network);}
  finally{if(ticket===loadTicket)$('release-refresh').disabled=false;}
});
$('release-file').addEventListener('change',async()=>{
  const file=$('release-file').files[0],selected=selectedAsset,ticket=loadTicket;
  if(!file||!selected)return;
  if(file.size!==selected.bytes){show('release-check','Boyut uyuşmuyor. Kurmayın.');return;}
  if(!globalThis.crypto?.subtle){show('release-check','HTTPS ve Web Crypto destekli tarayıcıda doğrulayın.');return;}
  show('release-check','SHA-256 yerel olarak hesaplanıyor, dosya gönderilmez…');
  try{
    const digest=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',await file.arrayBuffer())),x=>x.toString(16).padStart(2,'0')).join('');
    if(ticket!==loadTicket||$('release-file').files[0]!==file||selectedAsset!==selected)return;
    show('release-check',digest===selected.sha256?'Dosya SHA-256 eşleşti. Android kurulumda imzayı ayrıca denetler.':'SHA-256 farklı. Kurmayın.');
  }catch{if(ticket===loadTicket&&$('release-file').files[0]===file)show('release-check','Dosya okunamadı. Kurmadan önce yeniden doğrulayın.');}
});
$('release-history-refresh').addEventListener('click',async()=>{
  $('release-history-refresh').disabled=true;$('release-history').replaceChildren();
  show('release-history-status','Genel sürüm geçmişi kontrol ediliyor…');
  try{
    const records=await publicReleaseHistory();
    show('release-history-status',records.length?records.length+' tam APK kayıtlı sürüm bulundu (son 10 yayın içinden).':'Uygun ve eksiksiz genel sürüm kaydı yok.');
    for(const record of records){
      const li=make('li',''),a=make('a','HayalOS '+record.version);a.href=record.url;
      li.append(a,make('p',(record.published?new Date(record.published).toLocaleDateString('tr-TR'):'Tarih kaydı yok')+' · '+record.assets.length+' APK · '+(record.notes||'Not yok.')));
      $('release-history').append(li);
    }
  }catch(error){show('release-history-status',publicErrors[error.code]??publicErrors.network);}
  finally{$('release-history-refresh').disabled=false;}
});
resetPublic();

const screens=['a','b'];const urls={};const generations={a:0,b:0};
const viewNames={home:'Ana ekran',settings:'Ayarlar',hayplayer:'HayPlayer',haybook:'HayBook',haycast:'HayCast'};
const themeSelect=id=>{for(const [key,name] of Object.entries(themeNames)){const o=make('option',name);o.value=key;$(id).append(o);}};
const selectViews=(id,theme,preferred)=>{
  const node=$(id),views=galleryViews(theme);node.replaceChildren();
  for(const value of views){const o=make('option',viewNames[value]);o.value=value;node.append(o);}
  if(views.includes(preferred))node.value=preferred;
};
const captureTickets=new Map(),captureUrls=new Map();
const showEntry=(imageId,linkId,entry)=>{
  const image=$(imageId),link=$(linkId),ticket=(captureTickets.get(imageId)||0)+1;
  captureTickets.set(imageId,ticket);
  if(captureUrls.has(imageId)){URL.revokeObjectURL(captureUrls.get(imageId));captureUrls.delete(imageId);}
  image.hidden=true;image.removeAttribute('src');link.hidden=true;link.removeAttribute('href');
  if(!entry||entry.type!=='capture')return;
  const statusId=imageId==='theme-card-image'?'theme-card-status':imageId.replace('image','caption');
  void loadVerifiedCurrentCaptures().then(rows=>{
    if(captureTickets.get(imageId)!==ticket)return;
    const row=rows.find(r=>r.file===entry.file);if(!row)throw Error('missing');
    return verifiedCaptureUrl(row).then(url=>{
      if(captureTickets.get(imageId)!==ticket){URL.revokeObjectURL(url);return;}
      captureUrls.set(imageId,url);image.src=url;image.alt=row.note;image.hidden=false;
      show(statusId,row.version+' · '+row.note+' · SHA-256 doğrulandı');
    });
  }).catch(()=>{if(captureTickets.get(imageId)===ticket)show(statusId,'Güncel doğrulanmış çekim bekleniyor. Eski görsel gösterilmez.');});
};
window.addEventListener('pagehide',()=>{for(const url of captureUrls.values())URL.revokeObjectURL(url);captureUrls.clear();});
const showScreen=(side)=>{
  generations[side]++;if(urls[side]){URL.revokeObjectURL(urls[side]);delete urls[side];}
  const theme=$('compare-theme-'+side).value,view=$('compare-view-'+side).value;
  $('compare-file-'+side).value='';
  const entry=galleryEntry(theme,view);
  showEntry('compare-image-'+side,'compare-prototype-'+side,entry);
  show('compare-caption-'+side,entry?'Güncel çekim doğrulanıyor · '+entry.name:'Görsel kaydı yok.');
};
for(const side of screens){
  const select=$('compare-theme-'+side);themeSelect('compare-theme-'+side);select.value=side==='a'?'midnight':'skin-nature';
  selectViews('compare-view-'+side,select.value,'home');
  select.addEventListener('change',()=>{selectViews('compare-view-'+side,select.value,$('compare-view-'+side).value);showScreen(side);});
  $('compare-view-'+side).addEventListener('change',()=>showScreen(side));showScreen(side);
  $('compare-file-'+side).addEventListener('change',()=>{
    const file=$('compare-file-'+side).files[0];if(!file)return;const ticket=++generations[side];
    if(urls[side]){URL.revokeObjectURL(urls[side]);delete urls[side];}
    showEntry('compare-image-'+side,'compare-prototype-'+side,null);
    if(!['image/png','image/jpeg','image/webp'].includes(file.type)||file.size<=0||file.size>12*1024*1024){show('compare-caption-'+side,'Yalnız PNG/JPEG/WebP, en fazla 12 MiB.');return;}
    show('compare-caption-'+side,'Yerel görüntü inceleniyor…');
    const url=URL.createObjectURL(file),probe=new Image();
    probe.onload=()=>{
      if(ticket!==generations[side]){URL.revokeObjectURL(url);return;}
      if(!probe.naturalWidth||!probe.naturalHeight||probe.naturalWidth*probe.naturalHeight>16000000){URL.revokeObjectURL(url);show('compare-caption-'+side,'Görüntü çözünürlüğü desteklenmiyor.');return;}
      urls[side]=url;const image=$('compare-image-'+side);image.hidden=false;image.src=url;image.alt='Kullanıcının seçtiği yerel ekran görüntüsü';
      show('compare-caption-'+side,'Yerel görüntü · '+probe.naturalWidth+' × '+probe.naturalHeight+' · sürüm doğrulanmadı, dosya gönderilmedi');
    };
    probe.onerror=()=>{URL.revokeObjectURL(url);if(ticket===generations[side])show('compare-caption-'+side,'Geçersiz resim.');};probe.src=url;
  });
}
$('compare-size').addEventListener('change',()=>{$('compare-grid').dataset.size=$('compare-size').value;});
window.addEventListener('pagehide',()=>{for(const url of Object.values(urls))URL.revokeObjectURL(url);});
for(const c of categories){const o=make('option',c);o.value=c;$('feedback-category').append(o);}
const preview=()=>{try{const d=feedbackDraft({category:$('feedback-category').value,model:$('feedback-model').value,android:$('feedback-android').value,version:$('feedback-version').value,steps:$('feedback-steps').value,shareContact:$('feedback-opt-contact').checked,contact:$('feedback-contact').value});$('feedback-preview').value=d;show('feedback-status','Taslak hazır. Henüz gönderilmedi.');$('feedback-save').disabled=$('feedback-mail').disabled=false;return d;}catch(e){$('feedback-preview').value='';show('feedback-status',e.message);$('feedback-save').disabled=$('feedback-mail').disabled=true;return null;}};
$('feedback-form').addEventListener('input',()=>{$('feedback-preview').value='';$('feedback-save').disabled=$('feedback-mail').disabled=true;show('feedback-status','Değişiklikleri önizleyin.');});
$('feedback-form').addEventListener('submit',e=>{e.preventDefault();preview();});
$('feedback-save').addEventListener('click',()=>{const text=preview();if(text)save('hayalos-geri-bildirim.txt',text);});
$('feedback-mail').addEventListener('click',()=>{const text=preview();if(text)location.href='mailto:info@hayalos.tech?subject='+encodeURIComponent('HayalOS geri bildirim')+'&body='+encodeURIComponent(text);});
themeSelect('theme-card-theme');
selectViews('theme-card-view',$('theme-card-theme').value,'home');
$('theme-card-theme').addEventListener('change',()=>selectViews('theme-card-view',$('theme-card-theme').value,'home'));
const cardFrom=()=>({format:'hayalos-design-card-v1',theme:$('theme-card-theme').value,view:$('theme-card-view').value,note:$('theme-card-note').value.trim()});
const cardPreview=card=>{
  if(!validateThemeCard(card)){showEntry('theme-card-image','theme-card-prototype',null);show('theme-card-status','Geçersiz tasarım kartı.');return false;}
  const entry=galleryEntry(card.theme,card.view);showEntry('theme-card-image','theme-card-prototype',entry);
  show('theme-card-status','Güncel çekim doğrulanıyor · yalnız not kartı, APK teması veya ayar paketi değildir.');
  return true;
};
$('theme-card-save').addEventListener('click',()=>{const card=cardFrom();if(cardPreview(card))save('hayalos-tasarim-karti.json',JSON.stringify(card,null,2),'application/json');});
$('theme-card-preview').addEventListener('click',()=>cardPreview(cardFrom()));
$('theme-card-file').addEventListener('change',async()=>{const file=$('theme-card-file').files[0];if(!file)return;
  try{if(file.size>4096)throw Error();const card=JSON.parse(await file.text());if($('theme-card-file').files[0]!==file)return;if(!validateThemeCard(card))throw Error();
    $('theme-card-theme').value=card.theme;selectViews('theme-card-view',card.theme,card.view);$('theme-card-note').value=card.note;cardPreview(card);
  }catch{if($('theme-card-file').files[0]===file)show('theme-card-status','Geçersiz veya uyumsuz kart; hiçbir ayar değiştirilmedi.');}
});
cardPreview(cardFrom());

let checkedPack=null;
$('native-pack-file').addEventListener('change',async()=>{
  const file=$('native-pack-file').files[0];$('native-pack-look').replaceChildren();$('native-pack-values').replaceChildren();checkedPack=null;$('native-pack-save').disabled=true;if(!file)return;
  try{
    if(file.size>16384)throw Error();
    const bytes=new Uint8Array(await file.arrayBuffer());
    if($('native-pack-file').files[0]!==file)return;
    if(bytes.some(b=>b!==10&&(b<32||b>126)))throw Error();
    const text=new TextDecoder('utf-8',{fatal:true}).decode(bytes),pack=parseNativePack(text),copy=nativePackCopy(text);if(!pack||!copy||!paintComponentPreview($('native-pack-look'),text))throw Error();
    show('native-pack-status',pack.theme+' · '+pack.values.length+' doğrulanabilir alan. Uygulama yalnız aynı etkin temaya eklemeyi kabul eder. Dosya gönderilmedi veya uygulanmadı.');
    $('native-pack-values').replaceChildren(...pack.values.map(v=>make('li',v.key+' = '+v.value)));checkedPack=copy;$('native-pack-save').disabled=false;
  }catch{if($('native-pack-file').files[0]===file)show('native-pack-status','Geçersiz veya desteklenmeyen paket. Ayarlar değiştirilmedi.');}
});

$('native-pack-save').addEventListener('click',()=>{if(checkedPack)save('hayalos-gorunum.hayaltheme',checkedPack);});
for(const category of categories){const o=make('option',category);o.value=category;$('support-category').append(o);}
const localDate=()=>{const d=new Date();return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');};
$('support-date').value=localDate();
$('support-save').addEventListener('click',()=>{
  const record=supportRecord({category:$('support-category').value,version:$('support-version').value,
    status:$('support-state').value,reference:$('support-reference').value,date:$('support-date').value});
  if(!record){show('support-status','Geçersiz sürüm, tarih veya takip numarası; kişisel veri ve bağlantı eklemeyin.');return;}
  save('hayalos-takip-kaydi.json',JSON.stringify(record,null,2),'application/json');show('support-status','Yalnız yerel takip kaydı indirildi. Sunucudan durum sorgulanmadı.');
});
$('support-file').addEventListener('change',async()=>{
  const file=$('support-file').files[0];if(!file)return;
  try{if(file.size>4096)throw Error();const data=parseSupportRecord(JSON.parse(await file.text()));if($('support-file').files[0]!==file)return;if(!data)throw Error();
    $('support-category').value=data.category;$('support-version').value=data.version;$('support-state').value=data.status;
    $('support-reference').value=data.reference;$('support-date').value=data.date;show('support-status','Yerel kayıt açıldı; durum kullanıcı tarafından girilmiş, sunucudan doğrulanmadı.');
  }catch{if($('support-file').files[0]===file)show('support-status','Geçersiz kayıt; hiçbir şey gönderilmedi.');}
});
