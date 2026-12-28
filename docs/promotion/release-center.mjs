const REPO = 'https://github.com/prizmaos/HayalOS-Launcher';
const CERT = '89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f';
const ABIS = ['universal','arm64-v8a','armeabi-v7a','x86','x86_64'];
const THEMES = Object.freeze({
  midnight:'HayalOS', 'skin-nature':'Doğa','skin-islamic':'İslami','skin-space':'Uzay'
});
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
  Object.hasOwn(THEMES,card.theme)&&['home','settings'].includes(card.view)&&typeof card.note==='string'&&card.note.length<=240&&
  !/[\x00-\x1f\x7f]/.test(card.note)&&!/(https?:\/\/|vless:\/\/|bearer\s|\b(?:password|token|secret|parola)\s*[:=])/i.test(card.note);
}
export const themeNames=THEMES;
export const categories=Object.freeze(CATEGORY);
