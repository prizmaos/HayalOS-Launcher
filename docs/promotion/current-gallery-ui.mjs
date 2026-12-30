import {loadVerifiedCurrentCaptures,verifiedCaptureUrl,groupCurrentCaptures} from './current-gallery.mjs';
const $=id=>document.getElementById(id);
const active=new Set();let generation=0;
const viewer=$('viewer'),large=$('large');
const revoke=()=>{for(const url of active)URL.revokeObjectURL(url);active.clear();};
function node(tag,text=''){const n=document.createElement(tag);n.textContent=text;return n;}
function open(url,note){large.src=url;large.alt=note;viewer.showModal();}
$('close').addEventListener('click',()=>viewer.close());
viewer.addEventListener('click',e=>{if(e.target===viewer)viewer.close();});
viewer.addEventListener('close',()=>large.removeAttribute('src'));
function attach(target,record,ticket){
  target.replaceChildren(node('p','Güncel çekimin özeti doğrulanıyor…'));
  void verifiedCaptureUrl(record).then(url=>{
    if(ticket!==generation){URL.revokeObjectURL(url);return;}active.add(url);
    const button=node('button');button.className='zoom';button.type='button';button.setAttribute('aria-label',record.note+' ekranını büyüt');
    const img=node('img');img.alt=record.note;img.src=url;img.width=record.width;img.height=record.height;
    button.append(img);button.addEventListener('click',()=>open(url,record.note));
    target.replaceChildren(button,node('small',record.version+' · '+record.note+' · '+record.width+'×'+record.height+' · SHA-256 doğrulandı'));
  }).catch(()=>{if(ticket===generation)target.replaceChildren(node('p','Bu çekim doğrulanamadı. Görsel gösterilmiyor.'));});
}
async function render(refresh=false){
  const ticket=++generation;revoke();if(viewer.open)viewer.close();
  const hero=$('current-hero'),list=$('current-capture-groups'),status=$('current-capture-status');
  hero.replaceChildren(node('p','Güncel ana ekran çekimi doğrulanıyor…'));list.replaceChildren();status.textContent='Güncel imzalı sürüm ve ekran bildirimi kontrol ediliyor.';
  try{
    const rows=await loadVerifiedCurrentCaptures(refresh);if(ticket!==generation)return;
    const home=rows.find(r=>r.file===hero.dataset.currentHero);
    if(home)attach(hero,home,ticket);else hero.replaceChildren(node('p','Güncel ana ekran çekimi henüz bulunmuyor.'));
    status.textContent=rows[0].version+' · '+rows.length+' gerçek çekim kaydı; dosyalar açıldıkça ayrı ayrı doğrulanır.';
    for(const [title,records] of groupCurrentCaptures(rows)){
      const details=node('details');details.className='feature';details.append(node('summary',title+' ('+records.length+')'));
      const grid=node('div');grid.className='themegrid';details.append(grid);
      details.addEventListener('toggle',()=>{if(!details.open||grid.childElementCount)return;
        for(const record of records){const card=node('article');card.className='shot';card.append(node('h3',record.note));
          const target=node('div');target.className='current-capture-slot';card.append(target);grid.append(card);
          const button=node('button','Gerçek ekranı göster');button.type='button';button.className='btn';target.append(button);button.addEventListener('click',()=>attach(target,record,ticket),{once:true});}
      });
      list.append(details);
    }
  }catch{if(ticket===generation){hero.replaceChildren(node('p','Güncel imzalı APK ana ekranı bekleniyor. Film, Dizi, TV ve Devam Et rafları gerçek çekimden sonra gösterilecek.'));status.textContent='Güncel imzalı APK ve eşleşen çekim bildirimi henüz doğrulanamadı. Eski ekran veya tasarım gösterilmiyor.';}}
}
$('current-capture-refresh').addEventListener('click',()=>location.reload());
window.addEventListener('pagehide',()=>{generation++;revoke();});
void render();
