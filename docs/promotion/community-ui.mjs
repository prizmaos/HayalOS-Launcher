import {paintComponentPreview} from './evidence-studio.mjs';
import {COMMUNITY_ORIGIN} from './community-config.mjs';
import {createCommunityClient} from './community-api.mjs';
import {NATIVE_THEMES,SUPPORT_CATEGORIES,SUPPORT_SYMPTOMS,DEVICE_CLASSES,STATE_LABELS,receiptRecord,supportPayload,themePayload} from './community-contract.mjs';
const $=id=>document.getElementById(id);
const set=(id,text)=>{$(id).textContent=text;};
const el=(tag,text)=>{const node=document.createElement(tag);node.textContent=text;return node;};
const option=(select,value,label)=>{const o=el('option',label);o.value=value;select.append(o);};
const fill=(id,map)=>{const select=$(id);select.replaceChildren();for(const [value,label] of Object.entries(map))option(select,value,label);};
const save=(name,value,type)=>{const url=URL.createObjectURL(new Blob([value],{type})),a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);};
const messages=Object.freeze({
  'not-configured':'Hizmet henüz yapılandırılmadı. Yerel araçlar kullanılabilir.',
  'origin-denied':'Bu sayfa hizmet tarafından yetkilendirilmemiş.',
  'origin-required':'Hizmet kaynak sayfayı kabul etmedi.',
  'invalid-payload':'Geçersiz veya desteklenmeyen veri. Gönderim yapılmadı.',
  'invalid-receipt':'Geçersiz takip makbuzu.',
  'receipt-not-found':'Kayıt bulunamadı, silinmiş veya süresi dolmuş olabilir.',
  'rate-limited':'Hizmet istek sınırına ulaştı. Daha sonra tekrar deneyin.',
  'capacity-reached':'Hizmet geçici kapasite sınırına ulaştı.',
  'not-found':'Yayımlanmış kayıt artık erişilebilir değil.',
  'invalid-response':'Hizmet yanıtı doğrulanamadı. Sonuç tamamlanmış sayılmaz.',
  timeout:'Hizmet zaman aşımına uğradı. Sonuç doğrulanmadı.',
  network:'Hizmete ulaşılamadı. Sonuç doğrulanmadı.',
  'temporarily-unavailable':'Hizmet geçici olarak kullanılamıyor.'
});
const client=createCommunityClient(COMMUNITY_ORIGIN);
let ready=false,busy=false,receipt=null,receiptSaved=false,catalogCursor=null,catalogCount=0;
fill('community-category',SUPPORT_CATEGORIES);fill('community-device',DEVICE_CLASSES);
const symptomOptions=()=>fill('community-symptom',SUPPORT_SYMPTOMS[$('community-category').value]||{});
$('community-category').addEventListener('change',symptomOptions);symptomOptions();
const state=()=>{
  $('community-check').disabled=!client||busy;$('community-controls').disabled=!ready||busy;
  $('community-receipt-save').disabled=!receipt;$('community-receipt-check').disabled=!receipt;
  $('community-receipt-remove').disabled=!receipt||!$('community-remove-confirm').checked;
  $('community-catalog-more').disabled=!catalogCursor||catalogCount>=200;
  $('community-submit-support').disabled=!!receipt&&!receiptSaved;
  $('community-submit-theme').disabled=!!receipt&&!receiptSaved;
};
const receiptView=()=>{
  if(!receipt){set('community-receipt-info','Henüz yerel makbuz yok.');}
  else{const stateName=STATE_LABELS[receipt.state]??'Bilinmiyor';
    set('community-receipt-info',(receipt.kind==='theme'?'Tema':'Destek')+' · '+stateName+' · '+receipt.id+
      ' · sona erme: '+new Date(receipt.expiresAt*1000).toLocaleDateString('tr-TR')+' · gizli anahtarı yalnız makbuz dosyanızda saklayın.'+
      (receiptSaved?'':' Yeni gönderimden önce bu makbuzu indirin.'));
  }
  state();
};
async function run(action){
  if(!ready||busy||!client)return;
  busy=true;state();
  try{await action();}catch(error){set('community-status',messages[error?.code]||messages['temporarily-unavailable']);}
  finally{busy=false;receiptView();}
}
$('community-check').addEventListener('click',async()=>{
  if(!client||busy)return;busy=true;ready=false;state();set('community-status','Hizmet kontrol ediliyor…');
  try{await client.info();ready=true;set('community-status','Hizmet yanıt verdi. Gönderim kendiliğinden başlamaz; açık onay gerekir.');}
  catch(error){set('community-status',messages[error?.code]||messages.network);}
  finally{busy=false;state();}
});
const adopt=r=>{receipt=r;receiptSaved=false;$('community-remove-confirm').checked=false;receiptView();};
$('community-support-form').addEventListener('submit',e=>{
  e.preventDefault();
  void run(async()=>{
    if(receipt&&!receiptSaved)return;
    const raw=$('community-android').value,android=raw===''?null:Number(raw);
    const p=supportPayload({consent:$('community-support-consent').checked,category:$('community-category').value,
      symptom:$('community-symptom').value,device:$('community-device').value,android,version:$('community-version').value});
    if(!p){set('community-status',messages['invalid-payload']);return;}
    set('community-status','Sadece seçtiğiniz teknik sınıflandırma gönderiliyor…');
    adopt(await client.submitSupport(p));$('community-support-consent').checked=false;
    set('community-status','Destek kaydı kabul edildi ve inceleme bekliyor. Makbuzu saklayın.');
  });
});
$('community-theme-form').addEventListener('submit',e=>{
  e.preventDefault();
  void run(async()=>{
    if(receipt&&!receiptSaved)return;
    const file=$('community-theme-file').files[0],consent=$('community-theme-consent').checked;
    if(!file||file.size<=0||file.size>16384||!consent){set('community-status',messages['invalid-payload']);return;}
    const bytes=new Uint8Array(await file.arrayBuffer());
    if($('community-theme-file').files[0]!==file||!$('community-theme-consent').checked||
       bytes.some(b=>b!==10&&(b<32||b>126))){set('community-status',messages['invalid-payload']);return;}
    let pack;try{pack=new TextDecoder('utf-8',{fatal:true}).decode(bytes);}catch{set('community-status',messages['invalid-payload']);return;}
    const value={consent:true,ownsValues:true,license:'CC0-1.0',version:$('community-theme-version').value,pack};
    if(!themePayload(value)){set('community-status',messages['invalid-payload']);return;}
    set('community-status','Yalnız doğrulanmış sayısal görünüm verileri gönderiliyor…');
    adopt(await client.submitTheme(value));
    $('community-theme-consent').checked=false;$('community-theme-file').value='';
    set('community-status','Tema paketi kabul edildi; moderatör onayı olmadan katalogda görünmez. Makbuzu saklayın.');
  });
});
$('community-receipt-save').addEventListener('click',()=>{
  if(!receipt)return;
  save('hayalos-gizli-makbuz.json',JSON.stringify(receipt,null,2),'application/json');
  receiptSaved=true;receiptView();set('community-status','Yerel makbuz indirme işlemi başlatıldı. Dosyayı özel tutun.');
});
$('community-receipt-file').addEventListener('change',async()=>{
  const file=$('community-receipt-file').files[0];if(!file||!ready||busy)return;
  if(receipt&&!receiptSaved){$('community-receipt-file').value='';set('community-status','Önce mevcut makbuzu indirin.');return;}
  try{
    if(file.size>4096)throw Error();const data=receiptRecord(JSON.parse(await file.text()));
    if($('community-receipt-file').files[0]!==file||busy)return;if(!data)throw Error();
    receipt=data;receiptSaved=true;$('community-remove-confirm').checked=false;receiptView();
    set('community-status','Makbuz yalnız yerel olarak açıldı. Durumu sorgulamak için ayrı düğmeye basın.');
  }catch{if($('community-receipt-file').files[0]===file)set('community-status',messages['invalid-receipt']);}
});
$('community-receipt-check').addEventListener('click',()=>void run(async()=>{
  const selected=receipt;if(!selected)return;
  const status=await client.status(selected);if(receipt!==selected)return;
  receipt={...selected,state:status.state,expiresAt:status.expiresAt};receiptView();
  set('community-status','Hizmet durumu doğrulandı: '+STATE_LABELS[receipt.state]+'. Makbuzunuzu güncelleyebilirsiniz.');
}));
$('community-remove-confirm').addEventListener('change',state);
$('community-receipt-remove').addEventListener('click',()=>void run(async()=>{
  const selected=receipt;if(!selected||!$('community-remove-confirm').checked)return;
  await client.remove(selected,true);if(receipt!==selected)return;
  receipt=null;receiptSaved=false;$('community-remove-confirm').checked=false;$('community-receipt-file').value='';receiptView();
  $('community-catalog-list').replaceChildren();catalogCursor=null;catalogCount=0;
  set('community-status','Kayıt sunucudan silindi; önceki yerel/başkalarınca indirilen kopyalar geri çağrılamaz.');
}));
const renderCatalogArticle=record=>{
  const item=el('li',''),title=el('strong',NATIVE_THEMES[record.theme]);
  const details=el('p',record.version+' · '+record.fields+' alan · '+record.license+
    ' · yayımlandı '+new Date(record.publishedAt*1000).toLocaleDateString('tr-TR'));
  const preview=el('button','Bileşen önizle');preview.type='button';preview.className='btn';
  const looks=el('div','');looks.className='native-look-grid';
  const button=el('button','Doğrulanmış paketi indir');button.type='button';button.className='btn';button.disabled=true;
  let snapshot=null;
  preview.addEventListener('click',()=>void run(async()=>{
    snapshot=null;button.disabled=true;looks.replaceChildren();
    const pack=await client.pack(record);
    if(!paintComponentPreview(looks,pack))throw Error('invalid-response');
    snapshot=pack;button.disabled=false;
    set('community-status','SHA-256 ve V1 veri şeması doğrulandı. Önizleme yalnız renkleri ve alanları gösterir; Android uygulama uyumluluğu ayrıca kontrol edilir.');
  }));
  button.addEventListener('click',()=>void run(async()=>{
    if(!snapshot)return;
    // Recheck published status and digest before exporting, not a stale cached package.
    const current=await client.pack(record);
    if(current!==snapshot){snapshot=null;button.disabled=true;looks.replaceChildren();throw Error('invalid-response');}
    save('hayalos-'+record.theme+'.hayaltheme',current,'text/plain;charset=utf-8');
    set('community-status','Veri paketi indirme işlemi başlatıldı. Uygulama aynı etkin temada uyumluluğu ayrıca denetler.');
  }));
  item.append(title,details,preview,button,looks);return item;
};
async function catalog(reset){
  if(reset){catalogCursor=null;catalogCount=0;$('community-catalog-list').replaceChildren();}
  const page=await client.catalog(reset?null:catalogCursor);
  const records=page.records.slice(0,200-catalogCount);
  for(const record of records)$('community-catalog-list').append(renderCatalogArticle(record));
  catalogCount+=records.length;catalogCursor=page.next;
  set('community-catalog-status',catalogCount?catalogCount+' yayımlanmış veri paketi gösteriliyor. '+(catalogCount>=200?'Liste sınırına ulaşıldı.':catalogCursor?'Daha eski paketler var.':'Sayfa tamamlandı.'):'Yayımlanmış paket yok.');
  if(!records.length&&catalogCursor)set('community-catalog-status','Bu sayfada desteklenen kayıt yok, sonraki sayfa olabilir.');
}
$('community-catalog-refresh').addEventListener('click',()=>void run(()=>catalog(true)));
$('community-catalog-more').addEventListener('click',()=>void run(()=>catalog(false)));
if(!client)set('community-status','Genel topluluk ve destek hizmeti henüz yapılandırılmadı. Yerel geri bildirim ve tasarım kartlarını kullanabilirsiniz.');
else set('community-status','Hizmet yapılandırılmış; kullanmak için açıkça kontrol edin. Şimdilik hiçbir veri gönderilmedi.');
state();receiptView();
