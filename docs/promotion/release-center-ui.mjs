import {validateRelease,selectAsset,feedbackDraft,validateThemeCard,parseNativePack,themeNames,categories} from './release-center.mjs';
const snapshot={
  "version": "4.4.0-ci.100012",
  "versionCode": 100021,
  "commit": "bf4c09045b4337876cd665089422bd0d76d33478",
  "certificate": "89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f",
  "assets": [
    {
      "abi": "universal",
      "name": "HayalOS-4.4.0-ci.100012.apk",
      "url": "https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/HayalOS-4.4.0-ci.100012.apk",
      "bytes": 29307547,
      "sha256": "eafcf976de4462a2a729971c994b0e90559169b928b8255be8465ba01c1027df"
    },
    {
      "abi": "arm64-v8a",
      "name": "HayalOS-4.4.0-ci.100012-arm64-v8a.apk",
      "url": "https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/HayalOS-4.4.0-ci.100012-arm64-v8a.apk",
      "bytes": 14609559,
      "sha256": "a35bc23504e484bb1907fb9ac0aa677f59da9d7d7c10e26425ed4044db34e776"
    },
    {
      "abi": "armeabi-v7a",
      "name": "HayalOS-4.4.0-ci.100012-armeabi-v7a.apk",
      "url": "https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/HayalOS-4.4.0-ci.100012-armeabi-v7a.apk",
      "bytes": 13107160,
      "sha256": "39205b11f8a352a6d1dd34e4a6b30d89de9d5d741082a36ff6d7bb6e9c82d47f"
    },
    {
      "abi": "x86",
      "name": "HayalOS-4.4.0-ci.100012-x86.apk",
      "url": "https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/HayalOS-4.4.0-ci.100012-x86.apk",
      "bytes": 14490583,
      "sha256": "50849e69202fb0d905fec43d7dc50b98c266fadc6ea3ace157c066ccb40a855b"
    },
    {
      "abi": "x86_64",
      "name": "HayalOS-4.4.0-ci.100012-x86_64.apk",
      "url": "https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/HayalOS-4.4.0-ci.100012-x86_64.apk",
      "bytes": 14584680,
      "sha256": "3106e419210a7086b072656116f5dca1090b72a998735b9b7e367081e4c16e80"
    }
  ]
};
const $=id=>document.getElementById(id);
const show=(id,text)=>{$(id).textContent=text};
const make=(tag,text)=>{const n=document.createElement(tag); n.textContent=text;return n;};
const save=(name,text,type='text/plain;charset=utf-8')=>{
  const url=URL.createObjectURL(new Blob([text],{type}));
  const a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);
};
if(validateRelease(snapshot)){
  for(const a of snapshot.assets){const o=make('option',a.abi==='universal'?'Universal · tüm işlemciler':a.abi);o.value=a.abi;$('release-abi').append(o);}
  const update=()=>{
    const a=selectAsset(snapshot,$('release-abi').value);
    $('release-file').value='';show('release-check','');if(!a){$('release-download').removeAttribute('href');return;}
    $('release-download').href=a.url;show('release-sha',a.sha256);show('release-size',(a.bytes/1024/1024).toFixed(2)+' MiB · '+a.name);
  };$('release-abi').addEventListener('change',update);update();
  $('release-file').addEventListener('change',async()=>{
    const file=$('release-file').files[0], selected=selectAsset(snapshot,$('release-abi').value);
    if(!file||!selected)return;
    if(file.size!==selected.bytes){show('release-check','Boyut uyuşmuyor. Kurmayın.');return;}
    if(!globalThis.crypto?.subtle){show('release-check','HTTPS üzerinden doğrulayın.');return;}
    show('release-check','SHA-256 hesaplanıyor…');
    try{const digest=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',await file.arrayBuffer())),x=>x.toString(16).padStart(2,'0')).join('');
      if($('release-file').files[0]!==file||selectAsset(snapshot,$('release-abi').value)!==selected)return;
      show('release-check',digest===selected.sha256?'Dosya SHA-256 eşleşti. Android kurulumda imzayı ayrıca denetler.':'SHA-256 farklı. Kurmayın.');
    }catch{show('release-check','Dosya okunamadı. Kurmadan önce yeniden doğrulayın.');}
  });
}
const screens=['a','b'];const urls={};const generations={a:0,b:0};
const showScreen=(side)=>{
  generations[side]++;if(urls[side]){URL.revokeObjectURL(urls[side]);delete urls[side];}
  const theme=$('compare-theme-'+side).value, view=$('compare-view-'+side).value;
  $('compare-file-'+side).value='';
  $('compare-image-'+side).src='assets/themes/'+theme+(view==='settings'?'-settings':'')+'.webp';
  $('compare-image-'+side).alt=themeNames[theme]+' '+(view==='settings'?'ayarlar':'ana ekran');
  show('compare-caption-'+side,'Önceki emülatör çekimi · '+themeNames[theme]+' · güncel APK değildir');
};
for(const side of screens){
  const select=$('compare-theme-'+side);for(const [id,name] of Object.entries(themeNames)){const o=make('option',name);o.value=id;select.append(o);}
  select.value=side==='a'?'midnight':'skin-nature';
  select.addEventListener('change',()=>showScreen(side));$('compare-view-'+side).addEventListener('change',()=>showScreen(side));showScreen(side);
  $('compare-file-'+side).addEventListener('change',()=>{
    const file=$('compare-file-'+side).files[0];if(!file)return;const ticket=++generations[side];
    if(!['image/png','image/jpeg','image/webp'].includes(file.type)||file.size>12*1024*1024){show('compare-caption-'+side,'Yalnız PNG/JPEG/WebP, en fazla 12 MiB.');return;}
    const url=URL.createObjectURL(file),probe=new Image();
    probe.onload=()=>{if(ticket!==generations[side]||probe.naturalWidth*probe.naturalHeight>16000000){URL.revokeObjectURL(url);return;}if(urls[side])URL.revokeObjectURL(urls[side]);urls[side]=url;$('compare-image-'+side).src=url;$('compare-image-'+side).alt='Kullanıcının seçtiği yerel ekran görüntüsü';show('compare-caption-'+side,'Yerel görüntü · '+probe.naturalWidth+' × '+probe.naturalHeight+' · sürüm doğrulanmadı');};
    probe.onerror=()=>{URL.revokeObjectURL(url);if(ticket===generations[side])show('compare-caption-'+side,'Geçersiz resim.');};probe.src=url;
  });
}
$('compare-size').addEventListener('change',()=>{$('compare-grid').dataset.size=$('compare-size').value;});
for(const c of categories){const o=make('option',c);o.value=c;$('feedback-category').append(o);}
const preview=()=>{try{const d=feedbackDraft({category:$('feedback-category').value,model:$('feedback-model').value,android:$('feedback-android').value,version:$('feedback-version').value,steps:$('feedback-steps').value,shareContact:$('feedback-opt-contact').checked,contact:$('feedback-contact').value});$('feedback-preview').value=d;show('feedback-status','Taslak hazır. Henüz gönderilmedi.');$('feedback-save').disabled=$('feedback-mail').disabled=false;return d;}catch(e){$('feedback-preview').value='';show('feedback-status',e.message);$('feedback-save').disabled=$('feedback-mail').disabled=true;return null;}};
$('feedback-form').addEventListener('input',()=>{$('feedback-preview').value='';$('feedback-save').disabled=$('feedback-mail').disabled=true;show('feedback-status','Değişiklikleri önizleyin.');});
$('feedback-form').addEventListener('submit',e=>{e.preventDefault();preview();});
$('feedback-save').addEventListener('click',()=>{const text=preview();if(text)save('hayalos-geri-bildirim.txt',text);});
$('feedback-mail').addEventListener('click',()=>{const text=preview();if(text)location.href='mailto:info@hayalos.tech?subject='+encodeURIComponent('HayalOS geri bildirim')+'&body='+encodeURIComponent(text);});
for(const [id,name] of Object.entries(themeNames)){const o=make('option',name);o.value=id;$('theme-card-theme').append(o);}
const cardFrom=()=>({format:'hayalos-design-card-v1',theme:$('theme-card-theme').value,view:$('theme-card-view').value,note:$('theme-card-note').value.trim()});
const cardPreview=card=>{if(!validateThemeCard(card)){show('theme-card-status','Geçersiz tasarım kartı.');return false;}$('theme-card-image').src='assets/themes/'+card.theme+(card.view==='settings'?'-settings':'')+'.webp';$('theme-card-image').alt=themeNames[card.theme]+' görünümü';show('theme-card-status','Önceki emülatör tasarım kartı · APK teması veya ayar paketi değildir.');return true;};
$('theme-card-save').addEventListener('click',()=>{const card=cardFrom();if(cardPreview(card))save('hayalos-tasarim-karti.json',JSON.stringify(card,null,2),'application/json');});
$('theme-card-preview').addEventListener('click',()=>cardPreview(cardFrom()));
$('theme-card-file').addEventListener('change',async()=>{const file=$('theme-card-file').files[0];if(!file)return;try{if(file.size>4096)throw Error();const card=JSON.parse(await file.text());if($('theme-card-file').files[0]!==file)return;if(!validateThemeCard(card))throw Error();$('theme-card-theme').value=card.theme;$('theme-card-view').value=card.view;$('theme-card-note').value=card.note;cardPreview(card);}catch{show('theme-card-status','Geçersiz veya uyumsuz kart; hiçbir ayar değiştirilmedi.');}});
cardPreview(cardFrom());

$('native-pack-file').addEventListener('change',async()=>{
  const file=$('native-pack-file').files[0];$('native-pack-values').replaceChildren();if(!file)return;
  try{
    if(file.size>16384)throw Error();
    const bytes=new Uint8Array(await file.arrayBuffer());
    if($('native-pack-file').files[0]!==file)return;
    if(bytes.some(b=>b!==10&&(b<32||b>126)))throw Error();
    const pack=parseNativePack(new TextDecoder('utf-8',{fatal:true}).decode(bytes));if(!pack)throw Error();
    show('native-pack-status',pack.theme+' · '+pack.values.length+' doğrulanabilir alan. Uygulama yalnız aynı etkin temaya eklemeyi kabul eder. Dosya gönderilmedi veya uygulanmadı.');
    $('native-pack-values').replaceChildren(...pack.values.map(v=>make('li',v.key+' = '+v.value)));
  }catch{show('native-pack-status','Geçersiz veya desteklenmeyen paket. Ayarlar değiştirilmedi.');}
});
