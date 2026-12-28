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
