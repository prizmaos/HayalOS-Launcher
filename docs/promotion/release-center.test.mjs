import test from 'node:test';
import assert from 'node:assert/strict';
import { validateRelease, selectAsset, feedbackDraft, validateThemeCard, parseNativePack, nativePackCopy, galleryEntry, galleryViews, themeNames, publicAliasVersion, parsePublicRelease, currentPublicRelease, publicReleaseHistory, exactPublicRelease, supportRecord, parseSupportRecord, PUBLIC_PAGE } from './release-center.mjs';
const base='https://github.com/prizmaos/HayalOS-Launcher/releases/download/v4.4.0-ci.100012/';
const item={version:'4.4.0-ci.100012',versionCode:100021,commit:'bf4c09045b4337876cd665089422bd0d76d33478',certificate:'89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f',assets:[{abi:'universal',name:'HayalOS-4.4.0-ci.100012.apk',url:base+'HayalOS-4.4.0-ci.100012.apk',bytes:29307547,sha256:'eafcf976de4462a2a729971c994b0e90559169b928b8255be8465ba01c1027df'}]};
test('exact signed release only',()=>{assert.equal(validateRelease(item),true);assert.equal(selectAsset(item,'universal').sha256,item.assets[0].sha256);assert.equal(selectAsset(item,'arm64-v8a'),null);assert.equal(validateRelease({...item,certificate:'0'.repeat(64)}),false);assert.equal(validateRelease({...item,versionCode:18}),false)});
test('no arbitrary download hosts or mislabeled APKs',()=>{for(const asset of [{...item.assets[0],url:'https://evil.example/a.apk'},{...item.assets[0],abi:'arm64-v8a'},{...item.assets[0],sha256:'bad'},{...item.assets[0],bytes:0}])assert.equal(validateRelease({...item,assets:[asset]}),false);assert.equal(validateRelease({...item,assets:[item.assets[0],item.assets[0]]}),false)});
test('feedback is explicit bounded local draft, never includes identity by default',()=>{const result=feedbackDraft({category:'Player',model:'Mi Box',android:'9',version:'4.4.0-ci.100012',steps:'Kategori açınca liste kayıyor',contact:'private@example.org',shareContact:false});assert.ok(result.includes('Mi Box'));assert.ok(!result.includes('private@example.org'));assert.throws(()=>feedbackDraft({category:'Player',steps:'Bearer abcdefghijklmnop'}));assert.throws(()=>feedbackDraft({category:'Player',steps:'x'.repeat(1801)}));assert.throws(()=>feedbackDraft({category:'wrong',steps:'test'}))});
test('theme reference cards never accept arbitrary links or pretend native preset import',()=>{const card={format:'hayalos-design-card-v1',theme:'skin-nature',view:'home',note:'Yeşil görünüm'};assert.equal(validateThemeCard(card),true);assert.equal(validateThemeCard({...card,url:'https://evil.example'}),false);assert.equal(validateThemeCard({...card,theme:'../../private'}),false);assert.equal(validateThemeCard({...card,format:'native-backup'}),false);assert.equal(validateThemeCard({...card,note:'x'.repeat(241)}),false)});
import {readFileSync,existsSync} from 'node:fs';
test('the website uses current repo and actual known comparison images',()=>{const html=readFileSync(new URL('./index.html',import.meta.url),'utf8');assert.ok(!html.includes('gitlab.com/paketlemesistemleri'));assert.ok(!html.includes('github.com/yataypak'));assert.ok(!html.includes('prizmaos/HayalOS-Launcher'));assert.ok(html.includes('https://github.com/prizmaos/HayalOS-Updates/releases'));assert.ok(html.includes('id="release-refresh"'));for(const id of ['midnight','skin-nature','skin-islamic','skin-space'])for(const suffix of ['', '-settings'])assert.ok(existsSync(new URL('./assets/themes/'+id+suffix+'.webp',import.meta.url)));assert.ok(html.includes('release-center-ui.mjs'))});
test('native appearance pack preview exactly matches fixed allowed components',()=>{const text='HAYALOS_THEME_APPEARANCE_V1\nTHEME=midnight\ntop.clock.background=-1\ndock.container.width=3';assert.deepEqual(parseNativePack(text),{theme:'midnight',values:[{key:'top.clock.background',value:-1},{key:'dock.container.width',value:3}]});for(const value of ['app.secret.thing.width=2','top.clock.width=5','top.clock.width=2\ntop.clock.width=3','top.clock.width=+2','top.clock.token=1','top.clock.width=2\n'])assert.equal(parseNativePack('HAYALOS_THEME_APPEARANCE_V1\nTHEME=midnight\n'+value),null);assert.equal(parseNativePack(text.replace('V1','V2')),null)});

const api='https://api.github.com/repos/prizmaos/HayalOS-Updates/releases';
const version='4.4.0-ci.100099', abis=['universal','arm64-v8a','armeabi-v7a','x86','x86_64'];
function fixture(v=version){
  return {name:'HayalOS '+v,tag_name:'v'+v,draft:false,prerelease:true,published_at:'2026-12-29T04:00:00Z',html_url:PUBLIC_PAGE+'/tag/v'+v,body:'Test notu',assets:abis.map((abi,i)=>{
    const name='HayalOS-'+v+(abi==='universal'?'':'-'+abi)+'.apk';
    return {name,state:'uploaded',size:12345+i,digest:'sha256:'+'a'.repeat(64),url:api+'/assets/'+(i+1),browser_download_url:PUBLIC_PAGE+'/download/v'+v+'/'+name};
  })};
}
const alias={tag_name:'latest',name:'HayalOS '+version,draft:false,html_url:PUBLIC_PAGE+'/tag/latest'};
test('public alias only exact separate repository, monotonic version contract and stable channel',()=>{
  assert.equal(publicAliasVersion(alias),version);
  for(const d of [{...alias,draft:true},{...alias,name:'HayalOS 4.4.0-debug.100099'},{...alias,name:'HayalOS 4.4.0-ci.1'},{...alias,name:'HayalOS 4.4.0-ci.9999999999'},{...alias,html_url:'https://evil.test/latest'},{...alias,tag_name:'v'+version}])assert.equal(publicAliasVersion(d),null);
});
test('public exact release validates five ABI assets, hash, byte sizes, upload state and exact URLs',()=>{
  const raw=fixture(), result=parsePublicRelease(raw,version);
  assert.equal(result.version,version);assert.equal(result.assets.length,5);assert.equal(result.versionCode,100108);
  for(const changed of [{...raw,draft:true},{...raw,name:'wrong'},{...raw,tag_name:'v4.4.0-ci.100098'},{...raw,assets:raw.assets.slice(1)},{...raw,assets:[raw.assets[0],raw.assets[0],...raw.assets.slice(2)]}])assert.equal(parsePublicRelease(changed,version),null);
  for(const change of [{digest:null},{url:api+'/assets/1?secret=unknown'},{state:'new'},{size:0},{size:350*1024*1024+1},{browser_download_url:'https://github.com/prizmaos/HayalOS-Launcher/releases/download/a.apk'}]){
    assert.equal(parsePublicRelease({...raw,assets:[{...raw.assets[0],...change},...raw.assets.slice(1)]},version),null);
  }
});
test('public check requests only fixed public alias then exact immutable release, no credentials or redirects',async()=>{
  const calls=[], mock=async(url,init)=>{
    calls.push(url);assert.equal(init.method,'GET');assert.equal(init.credentials,'omit');assert.equal(init.redirect,'error');assert.equal(init.referrerPolicy,'no-referrer');assert.equal(init.cache,'no-store');assert.equal(init.headers.Authorization,undefined);
    return new Response(JSON.stringify(url.endsWith('/latest')?alias:fixture()));
  };
  assert.equal((await currentPublicRelease(mock)).version,version);
  assert.deepEqual(calls,[api+'/tags/latest',api+'/tags/v'+version]);
});
test('missing / rate-limited / invalid publication fails closed, no fallback private requests',async()=>{
  for(const [status,code] of [[404,'unavailable'],[403,'rate-limited'],[429,'rate-limited'],[500,'network']]){
    let calls=0;await assert.rejects(currentPublicRelease(async()=>{calls++;return new Response('{}',{status})}),{code});assert.equal(calls,1);
  }
  let calls=0;await assert.rejects(currentPublicRelease(async()=>{calls++;return new Response(JSON.stringify(calls===1?alias: {...fixture(),assets:[]}))}),{code:'invalid'});assert.equal(calls,2);
  await assert.rejects(currentPublicRelease(async()=>new Response('x'.repeat(1024*1024+1))),{code:'invalid'});
});
test('public history shows only complete versioned public records in descending order',async()=>{
  const raw=[alias,fixture('4.4.0-ci.100097'),{...fixture(),draft:true},fixture(),fixture(),{...fixture('4.4.0-ci.100098'),assets:[]}];
  const result=await publicReleaseHistory(async(url,init)=>{assert.equal(url,api+'?per_page=10');assert.equal(init.credentials,'omit');return new Response(JSON.stringify(raw));});
  assert.deepEqual(result.map(x=>x.version),[version,'4.4.0-ci.100097']);
});
test('20 themes map only current capture identifiers; absent screenshots are pending',()=>{
  assert.equal(Object.keys(themeNames).length,20);
  for(const id of Object.keys(themeNames))for(const view of galleryViews(id)){
    const e=galleryEntry(id,view);assert.ok(e);assert.equal(e.type,'capture');
    assert.match(e.file,/^tv-[a-z0-9-]+\.webp$/);assert.equal(e.path,undefined);
  }
  assert.equal(galleryEntry('midnight','home').file,'tv-home.webp');
  assert.equal(galleryEntry('eclipse-orbit','home').file,'tv-theme-eclipse-orbit.webp');
  assert.equal(galleryEntry('eclipse-orbit','prototype'),null);
  assert.equal(galleryEntry('__proto__','home'),null);
  assert.equal(validateThemeCard({format:'hayalos-design-card-v1',theme:'eclipse-orbit',view:'prototype',note:'Eski referans'}),false);
  assert.equal(validateThemeCard({format:'hayalos-design-card-v1',theme:'eclipse-orbit',view:'home',note:'Güncel çekim seçimi'}),true);
});
test('safe native copy, explicit manual support tracking and reject injected fields',()=>{
  const pack='HAYALOS_THEME_APPEARANCE_V1\nTHEME=midnight\ntop.clock.background=-1\ndock.container.width=3';
  assert.equal(nativePackCopy(pack),pack);assert.equal(nativePackCopy(pack+'\ndock.key=1'),null);
  const data={category:'HayBook',version:'4.4.0-ci.100099',status:'waiting',reference:'#123',date:'2026-12-29',contact:'private@example.tld',steps:'Not included'};
  const record=supportRecord(data);assert.ok(record);assert.deepEqual(parseSupportRecord(record),record);assert.ok(!JSON.stringify(record).includes('private@example.tld'));
  assert.equal(supportRecord({...data,reference:'https://evil.test'}),null);assert.equal(supportRecord({...data,version:'https://example.test/private'}),null);assert.equal(supportRecord({...data,version:''}),null);assert.equal(supportRecord({...data,date:'2026-02-30'}),null);
  assert.equal(parseSupportRecord({...record,contact:'secret'}),null);
  assert.equal(supportRecord({...data,status:'server-confirmed'}),null);
});
test('web remains fail-closed and public-only; gallery controls, local files, support card all wired',()=>{
  const html=readFileSync(new URL('./index.html',import.meta.url),'utf8'),ui=readFileSync(new URL('./release-center-ui.mjs',import.meta.url),'utf8');
  assert.ok(!html.includes('/releases/download/latest/'));assert.ok(!html.includes('prizmaos/HayalOS-Launcher'));
  assert.ok(html.includes('id="release-download" aria-disabled="true"'));assert.ok(html.includes('id="release-file" accept=".apk,application/vnd.android.package-archive" disabled'));
  for(const id of ['release-refresh','release-history-refresh','compare-prototype-a','compare-prototype-b','theme-card-prototype','support-save','support-file','native-pack-save'])assert.ok(html.includes('id="'+id+'"'),id);
  assert.ok(ui.includes("selectedAsset!==selected"));assert.ok(ui.includes("release-refresh').addEventListener('click'"));assert.ok(ui.includes("support-save').addEventListener('click'"));
});

test('publisher attestation matches exact universal digest and original signer',()=>{
  const raw=fixture(),cert=item.certificate;
  const body='Türkçe not\nHayalOS-Certificate-SHA256: '+cert+'\nHayalOS-Tested-Universal-SHA256: '+'a'.repeat(64);
  assert.equal(parsePublicRelease({...raw,body},version).attested,true);
  assert.equal(parsePublicRelease({...raw,body:body.replace(cert,'b'.repeat(64))},version),null);
  assert.equal(parsePublicRelease({...raw,body:body.replace('a'.repeat(64),'c'.repeat(64))},version),null);
  assert.equal(parsePublicRelease(raw,version).attested,false);
});
test('explicit support release lookup cannot request a private or arbitrary URL',async()=>{
  let calls=0;
  const fetcher=async(url,init)=>{calls++;assert.equal(url,api+'/tags/v'+version);assert.equal(init.credentials,'omit');return new Response(JSON.stringify(fixture()));};
  await assert.rejects(exactPublicRelease('https://example.test/a',fetcher),{code:'invalid'});
  assert.equal(calls,0);assert.equal((await exactPublicRelease(version,fetcher)).version,version);assert.equal(calls,1);
});
