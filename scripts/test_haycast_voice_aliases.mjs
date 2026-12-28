import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function policy(){
 const code=html.match(/\/\* HAYCAST_VOICE_POLICY_START \*\/([\s\S]*?)\/\* HAYCAST_VOICE_POLICY_END \*\//)?.[1];
 const c=vm.createContext({});vm.runInContext(code+';this.parse=parseHayCastVoice;',c);
 assert.equal(typeof c.normalizeVoiceAliases,'function','local alias policy not implemented');
 return c;
}
test('only exact explicitly mapped Hayal-prefixed Turkish phrase may propose an allowlisted action',()=>{
 const c=policy(),a=[{phrase:'Hayal sinema',action:'open_haytv'},{phrase:'hayal ses',action:'vol_up'}];
 assert.equal(c.parse('HAYAL SİNEMA!',.95,a).action,'open_haytv');
 assert.equal(c.parse('hayal sinema sonra geri',.95,a).action,null);
 assert.equal(c.parse('hayal sinema',.2,a).action,null);
 assert.equal(c.parse('sinema',.95,a).action,null);
 assert.equal(c.parse('sesi artır',.95,a).action,'vol_up');
});
test('malformed, conflicting, dangerous and excess aliases are rejected',()=>{
 const c=policy(),bad=[{phrase:'ses aç',action:'vol_down'},{phrase:'hayal sil',action:'delete'},{phrase:'hayal güç',action:'power'},{phrase:'hayal <script>',action:'home'},{phrase:'hayal',action:'home'},{phrase:'hayal ev',action:'home'},{phrase:'HAYAL EV',action:'back'}];
 const normalized=c.normalizeVoiceAliases(bad);
 assert.equal(normalized.length,1);assert.equal(normalized[0].action,'home');
 assert.equal(c.normalizeVoiceAliases(Array.from({length:30},(_,i)=>({phrase:'hayal kod '+i,action:'home'}))).length,12);
 assert.equal(c.parse('hayal güç',.9,bad).action,null);
});
test('actual settings and recognition are wired with explicit confirmation and action label',()=>{
 assert.ok(/id="editVoiceAliases"/.test(html));
 assert.ok(/\$\('editVoiceAliases'\)\.onclick=showVoiceAliasSettings/.test(html));
 assert.ok(/parseHayCastVoice\(alternative\?\.transcript,alternative\?\.confidence,readVoiceAliases\(\)\)/.test(html));
 assert.ok(/voiceAliasLabels\[decision\.action\]/.test(html));
 assert.ok(/id="saveVoiceAlias"/.test(html));
});
test('actual alias editor persists and deletes locally, rejects duplicate and stale UI',()=>{
 const prefix=html.slice(html.indexOf('/* HAYCAST_VOICE_POLICY_START */'),html.indexOf('function voiceContext()'));
 const storage=new Map(),nodes=new Map(),messages=[];
 const el=()=>({value:'',textContent:'',children:[],disabled:false,append(...v){this.children.push(...v)},appendChild(v){this.children.push(v)},replaceChildren(){this.children=[];this.textContent=''}});
 const ctx=vm.createContext({document:{createElement:el},localStorage:{setItem:(k,v)=>storage.set(k,v),getItem:k=>storage.get(k)||null},readStored:k=>storage.get(k)||'',status:m=>messages.push(m),$:(id)=>nodes.get(id)||null,showSettings:()=>{}});
 ctx.openDialog=()=>{nodes.clear();for(const id of ['voiceAliasList','voiceAliasPhrase','voiceAliasAction','saveVoiceAlias','backVoiceSettings'])nodes.set(id,el());nodes.set('overlay',{classList:{contains:()=>true}})};
 vm.runInContext(prefix,ctx);
 ctx.showVoiceAliasSettings();
 const input=nodes.get('voiceAliasPhrase'),select=nodes.get('voiceAliasAction'),add=nodes.get('saveVoiceAlias');
 input.value='Hayal salon';select.value='home';add.onclick();
 assert.equal(ctx.readVoiceAliases().length,1);assert.equal(ctx.readVoiceAliases()[0].action,'home');
 input.value='HAYAL SALON';select.value='open_haytv';add.onclick();assert.equal(ctx.readVoiceAliases().length,1);assert.equal(ctx.readVoiceAliases()[0].action,'home');
 const remove=nodes.get('voiceAliasList').children[0].children[1];remove.onclick();assert.equal(ctx.readVoiceAliases().length,0);
 ctx.showVoiceAliasSettings();input.value='Hayal eski';add.onclick();assert.equal(ctx.readVoiceAliases().length,0);
});
