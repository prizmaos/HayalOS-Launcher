import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const source = readFileSync(new URL('../cloudflare/haycast-relay/src/index.ts',import.meta.url),'utf8');
const { HayCastRoom } = await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'));
const db = new Map();
const room = new HayCastRoom({
  storage:{get:async key=>db.get(key),put:async(k,v)=>db.set(k,v),getAlarm:async()=>0},
  getWebSockets:()=>[]
},{});
const token='a'.repeat(64), hash=await room.hash(token);
const grant=scopes=>db.set('phone:'+hash,{scopes, expires:Date.now()+60000});
const request=(path, method)=>room.fetch(new Request('https://example.org'+path+'?token='+token,{method}));
for(const [path,method,scope] of [
  ['/capture/start','POST','screen'],['/capture/stop','POST','screen'],
  ['/capture/status','GET','screen'],['/transfer/delete','POST','media'],['/transfer/read','GET','media'],['/transfer/status','GET','media'],
  ['/tap','POST','remote'],['/swipe','POST','remote'],['/pointer','POST','remote']
]){
  grant([]);
  assert.equal((await request(path,method)).status,403,path);
  grant([scope]);
  // A permitted call reaches the offline TV check.
  assert.equal((await request(path,method)).status,503,path);
}
// Notification summaries are deliberately a separate, read-only, opt-in scope.
for (const scope of ['remote','player','screen','apps','media','content']) {
  grant([scope]);
  assert.equal((await request('/notification-summary','GET')).status,403,scope);
}
for(const path of ['/watch-queue/propose','/watch-queue/status']){grant(['remote']);assert.equal((await request(path,'POST')).status,403);grant(['media']);assert.equal((await request(path,'POST')).status,503);assert.equal((await request(path,'GET')).status,405)}
grant(['media']);assert.equal((await request('/watch-queue/select','POST')).status,404,'Remote queue selection must not exist');
grant(['media','remote']);assert.equal((await request('/share-target','POST')).status,405,'Uncontrolled share requests must never be forwarded');
grant(['media_resume','media','remote']);for(const path of ['/resume/read','/resume/submit','/resume/seek'])assert.equal((await request(path,'POST')).status,403,'Media resume must never traverse relay');
grant(['layout_proposal','remote']);
for(const [path,method] of [['/layout/catalog','GET'],['/layout/propose','POST'],['/layout/status','GET'],['/layout/confirm','POST']])assert.equal((await request(path,method)).status,403,'Layout proposals and approvals must never traverse relay');
grant(['notifications_read','notifications']);
assert.equal((await request('/notification-read-state','GET')).status,403,'read flags must never traverse relay');
assert.equal((await request('/notification-read-state','POST')).status,403,'read mutation must never traverse relay');
for(const [path,method] of [['/transfer/ack','POST'],['/transfer/probe','GET']]){
 grant(['remote']);assert.equal((await request(path,method)).status,403);
 grant(['media']);assert.equal((await request(path,method)).status,503);
 assert.equal((await request(path,method==='GET'?'POST':'GET')).status,405);
}
grant(['notifications']);
assert.equal((await request('/notification-summary','GET')).status,503);
assert.equal((await request('/notification-summary','POST')).status,405);
grant(['remote']);
assert.equal((await request('/notification-summary','GET')).status,403,'revoked scope');
grant(['remote']);
assert.equal((await request('/signal-ticket','POST')).status,403);
grant(['screen']);
const ticket=await(await request('/signal-ticket','POST')).json();
assert.match(ticket.ticket,/^[0-9a-f]{64}$/);
assert.equal(ticket.expiresIn,30);
assert.equal(db.get('signalTicket:'+await room.hash(ticket.ticket)).phoneHash,hash);
const messages=[];
const tv={send:msg=>messages.push(JSON.parse(msg)),deserializeAttachment:()=>({role:'tv'})};
const phone={send:msg=>messages.push(JSON.parse(msg)),deserializeAttachment:()=>({role:'phone',phoneHash:hash})};
room.state.getWebSockets=tag=>tag==='tv'?[tv]:tag==='phone:'+hash?[phone]:[];
for (const [from,kind] of [[phone,'offer'],[tv,'answer'],[tv,'offer'],[phone,'answer'],[phone,'ice']]){
  messages.length=0;
  await room.webSocketMessage(from,JSON.stringify({type:'webrtc_signal',phoneHash:hash,kind,signal:{type:kind}}));
  assert.equal(messages[0].phoneHash,hash);
  assert.equal(messages[0].kind,kind);
}
console.log('HayCast relay scopes, ticket and two-way signaling passed.');


// Drive the actual relay RPC with a mock connected TV. Revoke before response returns.
grant(['notifications']);
messages.length=0;
const runSummaryRpc=async()=> {
  const result=request('/notification-summary','GET');
  for(let i=0;i<100&&messages.length===0;i++)await new Promise(resolve=>setTimeout(resolve,1));
  assert.equal(messages.length,1);
  const rpc=messages.pop();
  assert.equal(rpc.type,'rpc');
  assert.equal(rpc.deviceId,hash);
  assert.equal(rpc.method,'GET');
  return {rpc,result};
};
let summaryRpc=await runSummaryRpc();
await room.webSocketMessage(tv,JSON.stringify({type:'rpc_response',id:summaryRpc.rpc.id,status:200,body:'{"available":true,"total":3,"unread":2}'}));
let summaryResponse=await summaryRpc.result;
assert.equal(summaryResponse.status,200);
assert.equal(summaryResponse.headers.get('Cache-Control'),'no-store');
assert.deepEqual(await summaryResponse.json(),{available:true,total:3,unread:2});
summaryRpc=await runSummaryRpc();
grant(['remote']);
await room.webSocketMessage(tv,JSON.stringify({type:'rpc_response',id:summaryRpc.rpc.id,status:200,body:'{"available":true,"total":3,"unread":2}'}));
summaryResponse=await summaryRpc.result;
assert.equal(summaryResponse.status,403);
assert.equal((await summaryResponse.json()).available,undefined);

// Self-disconnect is durable even with the TV offline; it cannot revoke a different device.
const otherToken='b'.repeat(64),otherHash=await room.hash(otherToken);
db.set('phone:'+otherHash,{scopes:['remote'],expires:Date.now()+60000});
grant(['screen']);
messages.length=0;
let phoneClosed=false;
phone.close=()=>{phoneClosed=true};
let revokeResult=await request('/disconnect','POST');
assert.equal(revokeResult.status,200);
assert.equal((await revokeResult.json()).revoked,true);
assert.equal(db.get('phone:'+hash).revoked,true);
assert.equal(phoneClosed,true);
assert.deepEqual(messages,[{type:'device_revoked',deviceId:hash}]);
assert.equal(db.get('phone:'+otherHash).revoked,undefined);
assert.equal((await request('/disconnect','POST')).status,403);
room.state.getWebSockets=()=>[];
grant(['remote']);
assert.equal((await request('/disconnect','POST')).status,200);
assert.equal(db.get('phone:'+hash).revoked,true);

// Simulate the service worker CacheStorage/fetch boundary without a browser.
// Only the known shell may be stored; authentication query strings and API responses never are.
const vm=await import('node:vm');
const swSource=readFileSync(new URL('../haycast-pwa/sw.js',import.meta.url),'utf8');
const pwaHtml=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
assert.equal(readFileSync(new URL('../app/src/main/assets/haycast/sw.js',import.meta.url),'utf8'),swSource);
assert.equal(readFileSync(new URL('../app/src/main/assets/haycast/index.html',import.meta.url),'utf8'),pwaHtml);
const version=pwaHtml.match(/const pwaVersion='(\d+)'/);
assert.ok(version,'Missing PWA version');
assert.equal(swSource.match(/const CACHE = PREFIX \+ "v(\d+)";/)?.[1],version[1],'SW version must match HTML');
for(const [name,expected] of [['UI_HTML',pwaHtml],['UI_SW',swSource]]){
 const line=source.split('\n').find(line=>line.startsWith('const '+name+' = '));
 assert.ok(line,'Missing relay constant '+name);
 assert.equal(JSON.parse(line.slice(line.indexOf(' = ')+3,-1)),expected,'Relay serves stale '+name);
}
const scope='https://example.org/haycast/', handlers={}, stores=new Map();
let networkOnline=true;
const normalizeKey=request=>typeof request==='string'?request:request.url||request.href;
const caches={
 async open(key){
  if(!stores.has(key))stores.set(key,new Map());
  const store=stores.get(key);
  return {
   async addAll(reqs){for(const req of reqs)store.set(normalizeKey(req),new Response('shell '+normalizeKey(req)));},
   async put(key,response){store.set(normalizeKey(key),response);},
   async match(key){return store.get(normalizeKey(key))?.clone();},
  };
 },
 async keys(){return [...stores.keys()];},
 async delete(key){return stores.delete(key);}
};
const workerSelf={registration:{scope},location:{origin:new URL(scope).origin},clients:{claim:async()=>{}},skipWaiting:async()=>true,addEventListener(name,fn){handlers[name]=fn}};
vm.runInNewContext(swSource,{self:workerSelf,caches,Request,Response,URL,fetch:async request=>{if(!networkOnline)throw Error('offline');return new Response('network '+request.url);}});
async function lifecycle(name){let task;handlers[name]({waitUntil(value){task=value;}});await task;}
await lifecycle('install');
stores.set('haycast-shell:'+scope+':v72',new Map());
stores.set('haycast-shell:'+scope+':v73',new Map());
stores.set('haycast-shell:'+scope+':v74',new Map());
stores.set('haycast-shell:'+scope+':v76',new Map());
stores.set('haycast-shell:'+scope+':v77',new Map());
stores.set('haycast-shell:'+scope+':v78',new Map());
stores.set('haycast-shell:'+scope+':v79',new Map());
stores.set('haycast-shell:'+scope+':v81',new Map());
stores.set('haycast-shell:'+scope+':v82',new Map());
stores.set('haycast-shell:'+scope+':v84',new Map());
stores.set('haycast-shell:'+scope+':v85',new Map());
stores.set('haycast-shell:'+scope+':v86',new Map());
stores.set('haycast-shell:'+scope+':v87',new Map());
stores.set('haycast-shell:'+scope+':v88',new Map());
stores.set('haycast-shell:'+scope+':v89',new Map());
const currentCache='haycast-shell:'+scope+':v'+version[1];
assert.equal(stores.has(currentCache),true,'Install must create current shell cache');
const staleVersions=new Set([90,91,92,Number(version[1])-1].filter(v=>v>=0&&v<Number(version[1])));
for(const v of staleVersions)stores.set('haycast-shell:'+scope+':v'+v,new Map());
const otherScopeCache='haycast-shell:https://example.org/other/:v91';
stores.set(otherScopeCache,new Map());
stores.set('unrelated-cache',new Map());
await lifecycle('activate');
assert.equal(stores.has('haycast-shell:'+scope+':v72'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v73'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v74'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v76'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v77'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v78'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v79'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v81'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v82'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v84'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v85'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v86'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v87'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v88'),false);
assert.equal(stores.has('haycast-shell:'+scope+':v89'),false);
for(const v of staleVersions)assert.equal(stores.has('haycast-shell:'+scope+':v'+v),false,'Stale cache v'+v+' not removed');
assert.equal(stores.has(currentCache),true,'Activation must preserve current shell');
assert.equal(stores.has(otherScopeCache),true,'Other scope cache must not be removed');
assert.deepEqual([...stores.keys()].filter(k=>k.startsWith('haycast-shell:'+scope+':')),[currentCache]);
assert.equal(stores.has('unrelated-cache'),true);
function runFetch(path,{method='GET',mode='cors'}={}){let promise;handlers.fetch({request:{url:new URL(path,scope).href,method,mode},respondWith(value){promise=value;}});return promise;}
assert.equal(runFetch('index.html?token=secret'),undefined);
assert.equal(runFetch('../status?token=secret'),undefined);
assert.equal(runFetch('notification-summary?token=secret'),undefined);
assert.equal(runFetch('../command',{method:'POST'}),undefined);
assert.match(await(await runFetch('index.html?token=secret',{mode:'navigate'})).text(),/^network/);
assert.equal(stores.get(currentCache).has(new URL('index.html?token=secret',scope).href),false);
networkOnline=false;
assert.match(await(await runFetch('index.html?token=secret',{mode:'navigate'})).text(),/^shell/);
assert.equal(stores.get(currentCache).has(new URL('index.html?token=secret',scope).href),false);
assert.match(await(await runFetch('index.html',{mode:'navigate'})).text(),/^shell/);
assert.match(await(await runFetch('icon.svg')).text(),/^shell/);
console.log('HayCast self-disconnect isolation and service worker offline/update/cache checks passed.');

// Exercise the actual layout reordering function with a minimal DOM contract.
// Browser CI separately tests pixel overflow and the real HTTP command for each style.
const arrangement=pwaHtml.slice(pwaHtml.indexOf('const remoteGroupOrder='),pwaHtml.indexOf('function applyPrefs()'));
const defaultGroups=['.session','.v8system','.v8main','.v8split','.v8input','.v8media','#haybookRemote','.v8tools','.remote-feedback'];
const expectedOrders={
 'nova-command':['.session','.v8system','.v8main','.v8split','.v8media','.v8input','.v8tools','#haybookRemote','.remote-feedback'],
 'mosaic-pro':['.session','.v8main','.v8media','.v8split','.v8input','.v8system','#haybookRemote','.v8tools','.remote-feedback'],
 'ivory-lounge':['.session','.v8system','.v8main','.v8media','.v8split','.v8input','#haybookRemote','.v8tools','.remote-feedback']
};
const groupNodes=defaultGroups.map(selector=>({selector}));
const split=groupNodes[3],numbers={selector:'.v8numbers'},apps={selector:'.v8apps'};
split.children=[numbers,apps];
split.querySelector=selector=>split.children.find(node=>node.selector===selector);
Object.defineProperty(split,'firstElementChild',{get:()=>split.children[0]});
split.prepend=node=>{split.children=[node,...split.children.filter(child=>child!==node)];};
const shell={children:[...groupNodes],dataset:{}, querySelector:selector=>groupNodes.find(node=>node.selector===selector.replace(':scope > ','')),
 append(node){this.children=this.children.filter(child=>child!==node);this.children.push(node);},contains(node){return this.children.includes(node);}};
const names={'nova-command':'Yıldız Komuta','mosaic-pro':'Mozaik','ivory-lounge':'Fildişi Salonu'},brand={textContent:''};
const layoutContext=vm.createContext({document:{querySelector:()=>shell,activeElement:null},isApprovedStyle:style=>style in names,approvedStyles:names,$:()=>brand});
vm.runInContext(arrangement,layoutContext);
for(const [style,expected] of Object.entries(expectedOrders)){
 vm.runInContext('reorderRemoteGroups(document.querySelector(),'+JSON.stringify(['flat','glass','3d'].includes(style)?'classic':style)+')',layoutContext);
 assert.deepEqual(shell.children.map(node=>node.selector),expected);
 assert.equal(shell.dataset.premiumLayout,style);
 assert.equal(split.firstElementChild,style==='mosaic-pro'?apps:numbers);
 assert.equal(new Set(shell.children).size,9);
}
for(const style of ['orbit','mosaic','frost','flat','glass','3d']){
 vm.runInContext('reorderRemoteGroups(document.querySelector(),'+JSON.stringify(['flat','glass','3d'].includes(style)?'classic':style)+')',layoutContext);
 assert.equal(new Set(shell.children).size,9);
}
assert.deepEqual(shell.children.map(node=>node.selector),defaultGroups);
assert.equal(split.firstElementChild,numbers);
assert.equal(shell.dataset.premiumLayout,undefined);
// The real shell also includes a direct child for the authorized alternate-route notice.
// It must stay fixed, but it must not block theme/group reordering.
assert.match(pwaHtml, /id="routeFallbackNotice"/);
const routeNoticeNode={selector:'#routeFallbackNotice',hidden:true};
groupNodes.push(routeNoticeNode);shell.children.push(routeNoticeNode);
for(const style of ['nova-command','mosaic-pro','ivory-lounge']){
 routeNoticeNode.hidden=style!=='mosaic-pro';
 assert.equal(vm.runInContext('reorderRemoteGroups(document.querySelector(),'+JSON.stringify(style)+')',layoutContext),true,style+' route notice must not prevent reordering');
 assert.deepEqual(shell.children.map(node=>node.selector),[...expectedOrders[style],'#routeFallbackNotice']);
 assert.equal(shell.children.at(-1),routeNoticeNode);
 assert.equal(routeNoticeNode.hidden,style!=='mosaic-pro');
}
assert.equal(vm.runInContext('reorderRemoteGroups(document.querySelector(),"classic")',layoutContext),true);
assert.deepEqual(shell.children.map(node=>node.selector),[...defaultGroups,'#routeFallbackNotice']);
shell.children.pop();groupNodes.pop();
console.log('HayCast nine main group orders preserve the original nodes; browser checks the relocated controls.');

// Execute the actual PWA download code with a mock TV; check bytes, progress,
// cancellation and that a revoked scope cannot begin a request.
const transferDecl=pwaHtml.slice(pwaHtml.indexOf('let downloadAbort=null'),pwaHtml.indexOf('function cookieMode()'));
const protectedBookTransferPolicy=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_PROTECTED_BOOK_FILE_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_PROTECTED_BOOK_FILE_END */'));
const transferSource=protectedBookTransferPolicy+transferDecl+pwaHtml.slice(pwaHtml.indexOf('function captureMediaSession'),pwaHtml.indexOf('let mirrorTimer=null'));
const transmitted=new Uint8Array(300000).map((_,i)=>i%251),writes=[],reports=[],progress={value:0};
let calls=0,aborted=false,closed=false,fail=false;
const transferContext=vm.createContext({
 approved:true,disconnecting:false,connectionGeneration:0,document:{hidden:false},grantedScopes:new Set(['media']),base:'https://example.org/v1/tv/',token:'mock',
 window:{showSaveFilePicker:async()=>({createWritable:async()=>({write:async data=>writes.push(new Uint8Array(data)),close:async()=>{closed=true},abort:async()=>{aborted=true}})})},
 $:id=>id==='fileProgress'?progress:null,status:message=>reports.push(message),AbortController,URL,Blob,Number,Uint8Array,
 api:async path=>{calls++;const offset=Number(new URL(path,'https://example.org').searchParams.get('offset'));const bytes=transmitted.slice(offset,offset+256*1024);return {ok:true,arrayBuffer:async()=>fail?new ArrayBuffer(1):bytes.buffer}},
 transferId:'',transferCancelRequested:false
});
vm.runInContext(transferSource,transferContext);
await vm.runInContext("downloadTransfer({id:'file-a',name:'sample.pdf',bytes:300000})",transferContext);
assert.equal(calls,2);assert.equal(progress.value,100);assert.equal(closed,true);
assert.deepEqual(Buffer.concat(writes.map(x=>Buffer.from(x))),Buffer.from(transmitted));
vm.runInContext("grantedScopes.clear()",transferContext);
await vm.runInContext("downloadTransfer({id:'file-a',name:'sample.pdf',bytes:300000})",transferContext);
assert.equal(calls,2);
vm.runInContext("grantedScopes.add('media')",transferContext);
fail=true;
await vm.runInContext("downloadTransfer({id:'file-a',name:'sample.pdf',bytes:300000})",transferContext);
assert.equal(aborted,true);assert.match(reports.at(-1),/Eksik/);
console.log('HayCast PWA bounded file download bytes, progress, scope and failed-chunk abort passed.');


/* Transfer panel reflects the actual owner-scoped TV receipt history. */
const transferRowsFixture={
 active:[{id:'a'.repeat(32),name:'yarım.mp4',received:200,total:1000}],
 completed:[
  {id:'b'.repeat(32),name:'Çığır.pdf',bytes:2048,outgoing:false,completedAt:10000,mime:'application/pdf',verifiedAtReceipt:true,sha256:'private-digest'},
  {id:'c'.repeat(32),name:'Tatil.jpg',bytes:4096,outgoing:true,completedAt:20000,mime:'image/jpeg'},
  {id:'d'.repeat(32),name:'eski.mp3',bytes:1024,outgoing:false},
  {id:'e'.repeat(32),name:'malformed',bytes:-1,outgoing:false},
  {id:'f'.repeat(32),name:'duplicate.pdf',bytes:5,outgoing:false},
  {id:'f'.repeat(32),name:'duplicate-out.pdf',bytes:5,outgoing:true}
 ]
};
const filePanelSource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_FILE_CATEGORY_BEGIN */'),pwaHtml.indexOf('let mirrorTimer=null'));
const fileRateSource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_TRANSFER_RATE_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_TRANSFER_RATE_END */'));
const filePolicy=vm.createContext({fixture:transferRowsFixture,uploadBusy:false,downloadAbort:null});
vm.runInContext(filePanelSource+fileRateSource,filePolicy);
const projectFiles=filter=>JSON.parse(vm.runInContext('JSON.stringify(filterTransferRows(transferRows(fixture.active,fixture.completed),'+JSON.stringify(filter)+'))',filePolicy));
assert.equal(projectFiles({}).length,4);
assert.equal(projectFiles({query:'cigir'}).at(0).name,'Çığır.pdf');
assert.equal(projectFiles({query:'tatil',category:'documents'}).length,0);
assert.equal(projectFiles({direction:'outgoing',state:'active'}).length,0);
assert.deepEqual(projectFiles({state:'completed',sort:'newest'}).map(x=>x.name),['Tatil.jpg','Çığır.pdf','eski.mp3']);
assert.deepEqual(projectFiles({state:'completed',sort:'size'}).map(x=>x.bytes),[4096,2048,1024]);
assert.equal(projectFiles({category:'audio'}).at(0).completedAt,null);
assert.equal(projectFiles({query:'cigir'}).at(0).verifiedAtReceipt,true);
assert.ok(!JSON.stringify(projectFiles({})).includes('private-digest'));
assert.deepEqual(JSON.parse(vm.runInContext('JSON.stringify(transferSummary(transferRows(fixture.active,fixture.completed)))',filePolicy)),{count:4,active:1,completed:3,completedBytes:7168});
assert.equal(vm.runInContext('transferRows(Array.from({length:300},(_,i)=>({id:i.toString(16).padStart(32,"0"),name:"n.mp4",received:0,total:1})),[]).length',filePolicy),256);
assert.equal(vm.runInContext('measuredTransferRate(transferRateSample(500,1000),750,1000,1300)',filePolicy),null);
assert.equal(vm.runInContext('measuredTransferRate(transferRateSample(500,1000),400,1000,2000)',filePolicy),null);
assert.deepEqual(JSON.parse(vm.runInContext('JSON.stringify(measuredTransferRate(transferRateSample(500,1000),750,1000,2000))',filePolicy)),{rate:250,remainingSeconds:1});
console.log('HayCast receipt list: Turkish search, intersections, sorting, actual receipts, duplicate rejection and elapsed-byte rate passed.');

const makeFileNode=(value='')=>({value,style:{},children:[],disabled:false,textContent:'',append(...items){this.children.push(...items)},appendChild(item){this.children.push(item)},replaceChildren(){this.children=[];this.textContent=''}});
const fileNodes={fileList:makeFileNode(),fileListSummary:makeFileNode(),fileSearch:makeFileNode(),fileCategory:makeFileNode('all'),fileState:makeFileNode('all'),fileDirection:makeFileNode('all'),fileSort:makeFileNode('category')};
let filePanelRequests=0;
const filePanelContext=vm.createContext({
 approved:true,guestSession:null,disconnecting:false,connectionGeneration:0,document:{hidden:false,createElement:()=>makeFileNode()},grantedScopes:new Set(['media']),base:'https://example.test/v1/tv/',token:'fixture',
 AbortController,window:{confirm:()=>true},confirm:()=>true,$:id=>fileNodes[id]||null,status:()=>{},
 api:async()=>{filePanelRequests++;return {ok:true,json:async()=>({ok:true,...transferRowsFixture})}}
});
vm.runInContext(transferSource,filePanelContext);
await vm.runInContext('refreshFiles()',filePanelContext);
assert.equal(filePanelRequests,1);assert.equal(fileNodes.fileList.children.length,4);
fileNodes.fileSearch.value='cigir';fileNodes.fileSearch.oninput();
assert.equal(fileNodes.fileList.children.length,1);
assert.match(fileNodes.fileList.children[0].children[0].textContent,/Alındığında SHA-256 doğrulandı/);
assert.match(fileNodes.fileListSummary.textContent,/1\/4 kayıt/);
const staleFilter=fileNodes.fileSearch.oninput;
filePanelContext.grantedScopes.clear();vm.runInContext('invalidateMediaTransfer()',filePanelContext);
staleFilter();assert.equal(fileNodes.fileList.children.length,0);assert.equal(fileNodes.fileSearch.value,'');
await vm.runInContext('refreshFiles()',filePanelContext);assert.equal(filePanelRequests,1);
console.log('HayCast actual receipt panel local filtering, owner scope and revoked stale projection passed.');

const pwaUpdateGateSource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_UPDATE_TRANSFER_GATE_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_UPDATE_TRANSFER_GATE_END */'));
const updateApply=makeFileNode(),updateMessages=[],updateStatus=[];
const updateContext=vm.createContext({uploadBusy:true,downloadAbort:null,haycastReloadOnControllerChange:false,haycastUpdateReloadTimer:null,
 $:id=>id==='haycastUpdateApply'?updateApply:null,status:value=>updateStatus.push(value),paintUpdateCenter(){},
 setTimeout:()=>123,clearTimeout(){},reg:{waiting:{postMessage:message=>updateMessages.push(message.type)}}});
vm.runInContext(fileRateSource+pwaUpdateGateSource,updateContext);
assert.equal(vm.runInContext('applyWaitingPwaUpdate(reg)',updateContext),false);
assert.equal(updateMessages.length,0);
vm.runInContext('uploadBusy=false; downloadAbort={}',updateContext);
assert.equal(vm.runInContext('applyWaitingPwaUpdate(reg)',updateContext),false);
vm.runInContext('downloadAbort=null',updateContext);
assert.equal(vm.runInContext('applyWaitingPwaUpdate(reg)',updateContext),true);
assert.equal(updateContext.haycastReloadOnControllerChange,true);
assert.deepEqual(updateMessages,['HAYCAST_SKIP_WAITING']);
assert.equal(vm.runInContext('applyWaitingPwaUpdate(reg)',updateContext),false);
console.log('HayCast PWA update guarded during upload/download and duplicate application passed.');

const uploadReports=[],uploadProgress={value:0};let finalAckBytes=300000;const uploadId='7'.repeat(32),uploadFixture=new File([new Uint8Array(300000)],'sample.pdf',{type:'application/pdf'});
const uploadContext=vm.createContext({
 approved:true,disconnecting:false,connectionGeneration:0,document:{hidden:false},grantedScopes:new Set(['media']),
 base:'https://example.test',token:'fixture',window:{},AbortController,Number,Uint8Array,btoa,setTimeout,clearTimeout,File,
 $:id=>id==='fileProgress'?uploadProgress:null,status:message=>uploadReports.push(message),
 transferId:'',transferCancelRequested:false,fixture:uploadFixture,
 api:async(path,options)=>{
  const payload=JSON.parse(options.body);
  if(path==='/transfer/start')return {ok:true,json:async()=>({ok:true,id:uploadId,offset:0,integrity:false})};
  if(path==='/transfer/chunk')return {ok:true,json:async()=>({ok:true,total:300000,received:payload.offset+Buffer.from(payload.data,'base64').length})};
  if(path==='/transfer/complete')return {ok:true,json:async()=>({ok:true,bytes:finalAckBytes})};
  throw Error('unexpected route');
 }
});
vm.runInContext(transferSource,uploadContext);
await vm.runInContext('uploadFile(fixture)',uploadContext);
assert.equal(uploadContext.transferId,'');assert.equal(uploadProgress.value,100);
assert.match(uploadReports.at(-1),/Dosya TV’ye gönderildi/);
finalAckBytes=7;uploadReports.length=0;
await vm.runInContext('uploadFile(fixture)',uploadContext);
assert.equal(uploadContext.transferId,uploadId);
assert.ok(uploadReports.every(text=>!/Dosya TV’ye gönderildi/.test(text)));
assert.match(uploadReports.at(-1),/son boyut onayı geçersiz/);
console.log('HayCast actual upload completion requires exact TV byte acknowledgement passed.');


/* Execute the actual pad gesture policy with a deterministic clock and scoped TV session. */
const prefPolicySource=pwaHtml.slice(pwaHtml.indexOf('const prefDefaults='),pwaHtml.indexOf('function normalizePrefs(raw)'))+
 pwaHtml.split('\n').find(line=>line.startsWith('function normalizePrefs(raw)'));
const padTuneSource=pwaHtml.slice(pwaHtml.indexOf('/* TOUCHPAD_TUNING_BEGIN */'),pwaHtml.indexOf('/* TOUCHPAD_TUNING_END */'));
const padPolicySource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_PAD_GESTURE_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_PAD_GESTURE_POLICY_END */'));
const padContext=vm.createContext({});
vm.runInContext(prefPolicySource+padTuneSource+padPolicySource,padContext);
const mapping=JSON.parse(vm.runInContext('JSON.stringify(normalizeGestureMap(JSON.parse(\'{"tap":"power","double":"back","twoUp":"native","unknown":"home","long":"constructor"}\')))',padContext));
assert.equal(mapping.tap,'native');assert.equal(mapping.long,'native');assert.equal(mapping.double,'back');assert.equal(mapping.twoUp,'native');assert.equal(mapping.twoDown,'off');assert.ok(!('unknown' in mapping));
vm.runInContext(`
let clockNow=1000,sessionEpoch=1,nextTimer=0,timers=new Map(),events=[];
const state=()=>({epoch:sessionEpoch,prefs:normalizePrefs(null),mapping:normalizeGestureMap(null)});
const machine=createPadGestureMachine({snapshot:state,current:s=>!!s&&s.epoch===sessionEpoch,
 emit:(kind,start,end,s)=>events.push({kind,start,end,epoch:s.epoch}),now:()=>clockNow,
 schedule:(fn,delay)=>{const id=++nextTimer;timers.set(id,{at:clockNow+delay,fn});return id},cancel:id=>timers.delete(id)});
function advance(ms){const end=clockNow+ms;while(true){const sorted=[...timers].filter(([,t])=>t.at<=end).sort((a,b)=>a[1].at-b[1].at);if(!sorted.length)break;const [id,t]=sorted[0];timers.delete(id);clockNow=t.at;t.fn()}clockNow=end}
function single(id,x,y){machine.down(id,[x,y]);machine.up(id,[x,y]);}
function clean(){machine.reset();events=[]}
`,padContext);
const padRun=body=>vm.runInContext(body,padContext);
const padEvents=()=>JSON.parse(padRun('JSON.stringify(events)'));
padRun('single(1,.5,.5);advance(359)');assert.equal(padEvents().length,0);
padRun('advance(1)');assert.deepEqual(padEvents().map(e=>e.kind),['tap']);
padRun('clean();single(1,.5,.5);advance(100);single(2,.51,.51);advance(500)');assert.deepEqual(padEvents().map(e=>e.kind),['double']);
padRun('clean();single(1,.1,.1);advance(100);single(2,.9,.9);advance(500)');assert.deepEqual(padEvents().map(e=>e.kind),['tap','tap']);
padRun('clean();machine.down(1,[.3,.3]);advance(550);machine.up(1,[.3,.3]);advance(500)');assert.deepEqual(padEvents().map(e=>e.kind),['long']);
padRun('clean();machine.down(1,[.3,.3]);machine.move(1,[.6,.3]);machine.up(1,[.6,.3]);advance(500)');assert.deepEqual(padEvents().map(e=>e.kind),['swipeRight']);
padRun('clean();machine.down(1,[.3,.3]);machine.move(1,[.6,.3]);machine.up(1,[.3,.3]);advance(800)');assert.equal(padEvents().length,0);
padRun('clean();machine.down(1,[.35,.55]);machine.down(2,[.65,.55]);machine.up(1,[.35,.55]);machine.up(2,[.65,.55]);advance(800)');assert.deepEqual(padEvents().map(e=>e.kind),['twoTap']);
padRun('clean();machine.down(1,[.35,.7]);machine.down(2,[.65,.7]);machine.move(1,[.35,.4]);machine.move(2,[.65,.4]);machine.up(1,[.35,.4]);machine.up(2,[.65,.4])');
assert.deepEqual(padEvents().map(e=>e.kind),['twoUp']);assert.ok(padEvents()[0].start[1]>padEvents()[0].end[1]);
padRun('clean();machine.down(1,[.35,.55]);machine.down(2,[.65,.55]);machine.move(1,[.2,.55]);machine.move(2,[.8,.55]);machine.up(1,[.2,.55]);machine.up(2,[.8,.55]);advance(800)');assert.equal(padEvents().length,0);
padRun('clean();machine.down(1,[.35,.55]);machine.down(2,[.65,.55]);machine.down(3,[.5,.7]);machine.up(1,[.35,.55]);machine.up(2,[.65,.55]);machine.up(3,[.5,.7]);advance(800)');assert.equal(padEvents().length,0);
padRun('clean();single(1,.4,.4);sessionEpoch++;advance(800)');assert.equal(padEvents().length,0);
padRun('clean();machine.down(1,[.4,.4]);sessionEpoch++;advance(1000);machine.up(1,[.4,.4]);advance(800)');assert.equal(padEvents().length,0);
padRun('clean();machine.down(1,[.4,.4]);machine.reset();advance(800);single(1,.4,.4);advance(360)');assert.deepEqual(padEvents().map(e=>e.kind),['tap']);
console.log('HayCast actual gesture palette: strict action allowlist, tap/double/long, directional swipe, two-finger motion, no pinch/third finger or stale timer passed.');

const gestureAckSource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_GESTURE_ACK_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_GESTURE_ACK_END */'));
let gestureEpoch=1,gesturePermission=true,gestureReply,gestureNetworkCalls=0,gestureAbort=false;
const gestureAckCtx=vm.createContext({AbortController,setTimeout,clearTimeout,
 captureTextContext:()=>({epoch:gestureEpoch,allowed:gesturePermission}),
 textContextCurrent:old=>!!old&&old.allowed&&gesturePermission&&old.epoch===gestureEpoch,
 api:(_path,options)=>{gestureNetworkCalls++;return new Promise((resolve,reject)=>{gestureReply=resolve;options.signal.addEventListener('abort',()=>{gestureAbort=true;reject(Error('aborted'));},{once:true})})}
});
vm.runInContext(gestureAckSource,gestureAckCtx);
const sendPad=()=>vm.runInContext('sendGesture("/tap",{x:.5,y:.5})',gestureAckCtx);
let sent=sendPad();gestureReply({ok:true,json:async()=>({ok:false})});await assert.rejects(sent,/onaylanmadı/);
sent=sendPad();gestureReply({ok:true,json:async()=>({ok:true})});assert.equal(await sent,true);
sent=sendPad();gestureEpoch++;gestureReply({ok:false,json:async()=>({ok:false,error:'previous-tv-error'})});assert.equal(await sent,false);
const callsBeforeGesture=gestureNetworkCalls;gesturePermission=false;await assert.rejects(sendPad(),/Kumanda izni/);assert.equal(gestureNetworkCalls,callsBeforeGesture);
gesturePermission=true;sent=sendPad();let second=sendPad();await assert.rejects(sendPad(),/kuyruğu dolu/);
vm.runInContext('for(const controller of gestureRequests)controller.abort();gestureRequests.clear()',gestureAckCtx);
assert.equal(gestureAbort,true);assert.equal(await sent,false);assert.equal(await second,false);
console.log('HayCast gesture HTTP result, stale scope, bounded in-flight queue and controller cancellation passed.');

const padDispatchSource=pwaHtml.slice(pwaHtml.indexOf("const gestureMapKey='haycast_touchpad_mapping_v1'"),pwaHtml.indexOf('function showGestureMapSettings('));
let padRaw='',padAllowed=true,padOverlay=false;const padDispatchCalls=[];
const padDispatchCtx=vm.createContext({
 readStored:()=>padRaw,captureTextContext:()=>({allowed:padAllowed}),textContextCurrent:ctx=>!!ctx&&ctx.allowed&&padAllowed,
 $:()=>({classList:{contains:()=>padOverlay}}),command:async action=>{padDispatchCalls.push({action});return true},
 sendGesture:async(path,payload)=>{padDispatchCalls.push({path,payload:JSON.parse(JSON.stringify(payload))});return true},commandFeedback(){},pwaPrefs:{}
});
vm.runInContext(prefPolicySource+padTuneSource+padPolicySource+padDispatchSource,padDispatchCtx);
const padDispatch=()=>vm.runInContext("dispatchPadGesture('twoUp',[.5,.8],[.5,.3],padSessionSnapshot())",padDispatchCtx);
assert.equal(await padDispatch(),false);assert.equal(padDispatchCalls.length,0);
padRaw=JSON.stringify({twoUp:'native',double:'back'});
assert.equal(await padDispatch(),true);assert.deepEqual(padDispatchCalls.at(-1),{path:'/swipe',payload:{x1:.5,y1:.8,x2:.5,y2:.3,duration:250}});
assert.equal(await vm.runInContext("dispatchPadGesture('double',[.5,.5],[.5,.5],padSessionSnapshot())",padDispatchCtx),true);
assert.deepEqual(padDispatchCalls.at(-1),{action:'back'});
vm.runInContext("let oldPadSession=padSessionSnapshot()",padDispatchCtx);
padRaw=JSON.stringify({twoUp:'vol_up'});assert.equal(await vm.runInContext("dispatchPadGesture('twoUp',[.5,.8],[.5,.3],oldPadSession)",padDispatchCtx),false);
padOverlay=true;assert.equal(await padDispatch(),false);padOverlay=false;padAllowed=false;assert.equal(await padDispatch(),false);
assert.equal(padDispatchCalls.length,2);
console.log('HayCast actual mapped dispatch: opt-in native two-finger scroll, allowed command, stale settings/overlay/permission blocked.');

// Execute the actual notification-dialog implementation; no permission or hidden page may fetch.
const summarySource=pwaHtml.slice(pwaHtml.indexOf('let notificationSummaryRequest='),pwaHtml.indexOf('const prefsKey='));
let summaryCalls=0, pendingSummary, summaryVisible=true;
const summaryBox={textContent:''}, summaryDocument={hidden:false,addEventListener(){}};
const summaryCtx=vm.createContext({
 document:summaryDocument,approved:true,grantedScopes:new Set(['remote']),connectionGeneration:1,base:'http://tv',token:'fake',
 $:id=>id==='pwaNotificationCount'?summaryBox:id==='overlay'?{classList:{contains(){return summaryVisible}}}:null,
 AbortController,setTimeout,clearTimeout,api:()=>{summaryCalls++;return new Promise(resolve=>{pendingSummary=resolve})}
});
vm.runInContext(summarySource,summaryCtx);
const summaryRefresh=()=>vm.runInContext('refreshNotificationSummary()',summaryCtx);
await summaryRefresh();assert.equal(summaryCalls,0);assert.match(summaryBox.textContent,/İzin yok/);
summaryCtx.grantedScopes.add('notifications');
let inFlight=summaryRefresh();
pendingSummary({ok:true,json:async()=>({available:true,total:3,unread:2,title:'private text'})});
await inFlight;assert.equal(summaryBox.textContent,'2 okunmamış · 3 toplam');
// A stale successful request must never repopulate a revoked view.
inFlight=summaryRefresh();
summaryCtx.grantedScopes.clear();
vm.runInContext("clearNotificationSummary('İzin yok.')",summaryCtx);
pendingSummary({ok:true,json:async()=>({available:true,total:4,unread:4})});
await inFlight;assert.equal(summaryBox.textContent,'İzin yok.');
summaryCtx.grantedScopes.add('notifications');
summaryDocument.hidden=true;const callsBefore=summaryCalls;
await summaryRefresh();assert.equal(summaryCalls,callsBefore);
summaryDocument.hidden=false;
inFlight=summaryRefresh();
pendingSummary({ok:true,json:async()=>({available:true,total:99,unread:100})});
await inFlight;assert.equal(summaryBox.textContent,'TV bildirim özeti alınamadı.');
summaryVisible=false;const callsBeforeClose=summaryCalls;
await summaryRefresh();assert.equal(summaryCalls,callsBeforeClose);
console.log('HayCast notification summary consent, count-only rendering, stale-response rejection and visibility passed.');

/* Diagnostics must retain only fixed categories, not even partially redacted remote messages. */
const diagnosticSource=pwaHtml.slice(pwaHtml.indexOf('const remoteErrorLog=[];'),pwaHtml.indexOf('let commandTail='));
const diagnosticRenderSource=pwaHtml.slice(pwaHtml.indexOf('function paintDiagErrors()'),pwaHtml.indexOf('function showConnectionDiagnostics()'));
const diagNode=()=>({children:[],textContent:'',style:{},append(...nodes){this.children.push(...nodes)},replaceChildren(){this.children=[]}});
const diagBox=diagNode(),feedback={textContent:'',classList:{toggle(){}}},vibrations=[];
const secret='f'.repeat(64),privatePath='/private/family-picture.png',pairingPin='719284',ipv6='2001:db8:abcd::4455';
const sensitive='TV hata '+secret+' PIN '+pairingPin+' '+ipv6+' '+privatePath+' https://secret.example/session';
const diagCtx=vm.createContext({
 $:id=>id==='remoteFeedback'?feedback:id==='connectionErrorHistory'?diagBox:null,
 document:{createElement:diagNode},navigator:{onLine:true,vibrate:pattern=>vibrations.push(JSON.parse(JSON.stringify(pattern)))},
 pwaPrefs:{haptics:true},base:'https://'+ipv6,token:secret,pairCode:pairingPin,approved:true,localMode:()=>true,
 pwaVersion:version[1],window:{isSecureContext:true},sensitive
});
vm.runInContext(diagnosticSource+diagnosticRenderSource,diagCtx);
vm.runInContext("commandFeedback(sensitive,true,true,'command')",diagCtx);
assert.equal(feedback.textContent,sensitive,'Keep immediate warning visible to the user');
assert.deepEqual(vibrations.at(-1),[38,24,38]);
const readDiag=()=>JSON.parse(vm.runInContext('JSON.stringify(remoteErrorLog)',diagCtx));
const summary=()=>vm.runInContext('buildDiagSummary()',diagCtx);
const assertPrivateAbsent=value=>{for(const fragment of [secret,privatePath,pairingPin,ipv6,'secret.example','TV hata'])assert.ok(!value.includes(fragment),'Diagnostic retained private content')};
assertPrivateAbsent(JSON.stringify(readDiag()));assertPrivateAbsent(summary());
assert.equal(readDiag()[0].code,'command');assert.deepEqual(Object.keys(readDiag()[0]).sort(),['code','count','time']);
assert.match(summary(),/TV komutu başarısız/);
vm.runInContext("commandFeedback(sensitive+' again',true,true,'command')",diagCtx);
assert.equal(readDiag().length,1);assert.equal(readDiag()[0].count,2);
vm.runInContext("recordDiagError(sensitive); recordDiagError('constructor'); recordDiagError('__proto__');",diagCtx);
assert.equal(readDiag()[0].code,'other');assert.equal(readDiag()[0].count,3);
assertPrivateAbsent(JSON.stringify(readDiag()));assertPrivateAbsent(summary());
vm.runInContext("paintDiagErrors()",diagCtx);assertPrivateAbsent(JSON.stringify(diagBox));assert.match(JSON.stringify(diagBox),/Bağlantı veya komut uyarısı/);
for(let i=0;i<20;i++)vm.runInContext(i%2?"recordDiagError('offline')":"recordDiagError('timeout')",diagCtx);
assert.equal(readDiag().length,12);assert.equal(summary().split('\n').slice(7).length,8);
vm.runInContext("for(let i=0;i<10010;i++)recordDiagError('offline')",diagCtx);
assert.equal(readDiag()[0].count,9999);
const beforeHaptics=vibrations.length;vm.runInContext("pwaPrefs.haptics=false;commandFeedback(sensitive,true,true,'textSend')",diagCtx);
assert.equal(vibrations.length,beforeHaptics);assert.match(summary(),/Metin gönderimi doğrulanamadı/);
vm.runInContext("pwaPrefs.haptics=true; triggerHaptic('ok'); triggerHaptic('disconnect')",diagCtx);
assert.deepEqual(vibrations.slice(-2),[[12,18,22],[28,22,28]]);
vm.runInContext("remoteErrorLog.length=0; paintDiagErrors()",diagCtx);
assert.equal(readDiag().length,0);assert.match(summary(),/Uyarı sayısı: 0/);
console.log('HayCast diagnostics fixed categories, privacy, bounded history, and haptics passed.');



/* Guest invitation uses the same authenticated TV owner and the real relay method, never owner-token fallback. */
const guestDb=new Map(),guestMessages=[];
const guestRoom=new HayCastRoom({
 storage:{get:async key=>guestDb.get(key),put:async(k,v)=>guestDb.set(k,structuredClone(v)),delete:async k=>guestDb.delete(k),list:async({prefix})=>new Map([...guestDb].filter(([k])=>k.startsWith(prefix)))},
 getWebSockets:tag=>tag==='tv'?[{send:m=>guestMessages.push(JSON.parse(m))}]:[]
},{});
const guestTvSecret='x'.repeat(64);guestDb.set('tvHash',await guestRoom.hash(guestTvSecret));
const tvRequest=(path,body)=>guestRoom.fetch(new Request('https://example.org'+path,{method:'POST',headers:{Authorization:'Bearer '+guestTvSecret,'Content-Type':'application/json'},body:JSON.stringify(body)}));
const tvGet=path=>guestRoom.fetch(new Request('https://example.org'+path,{headers:{Authorization:'Bearer '+guestTvSecret}}));
const guestCode='A'.repeat(32),guestCode2='B'.repeat(32),guestClient='a'.repeat(32),otherGuestClient='b'.repeat(32);
const pairStatus=(code,client)=>guestRoom.fetch(new Request('https://example.org/pairing-status?pairCode='+code+'&clientId='+client));
const health=await (await guestRoom.fetch(new Request('https://example.org/health'))).json();
assert.equal(health.guestSessions,true);
assert.equal((await tvRequest('/pair/open',{code:guestCode})).status,200);
assert.equal((await (await pairStatus(guestCode,guestClient)).json()).pending,true);
const requestId=guestMessages.find(x=>x.type==='pair_request').requestId;
assert.equal((await tvRequest('/pair/approve',{requestId,scopes:['remote','media'],guestMinutes:15})).status,400);
assert.equal((await tvRequest('/pair/approve',{requestId,scopes:['remote'],guestMinutes:999})).status,400);
const concurrent=await Promise.all([tvRequest('/pair/approve',{requestId,scopes:['remote'],guestMinutes:15}),tvRequest('/pair/approve',{requestId,scopes:['remote'],guestMinutes:15})]);
assert.equal(concurrent.filter(x=>x.status===200).length,1);
const guestApproval=await concurrent.find(x=>x.status===200).json();
assert.equal(guestApproval.guestMinutes,15);assert.ok(guestApproval.expiresAt-guestApproval.serverTimeMs<=15*60000);
const guestPair=await (await pairStatus(guestCode,guestClient)).json();
assert.deepEqual(guestPair.scopes,['remote']);assert.equal(guestPair.guestMinutes,15);
assert.equal((await tvRequest('/phone/scopes',{tokenHash:guestApproval.deviceId,scopes:['remote','media']})).status,403);
const guestReq=(path,method='GET',body)=>guestRoom.fetch(new Request('https://example.org'+path+'?token='+guestPair.token,{method,...(body?{headers:{'Content-Type':'application/json'},body:JSON.stringify(body)}:{})}));
for(const [path,method,body] of [['/text','POST',{text:'hello'}],['/tap','POST',{x:.5,y:.5}],['/swipe','POST',{x1:.5,y1:.5,x2:.6,y2:.6}],['/command','POST',{action:'power'}],['/transfer/status','GET'],['/notification-summary','GET']]){
 const denied=await guestReq(path,method,body);assert.equal(denied.status,403,path)
}
guestRoom.state.getWebSockets=()=>[];
assert.equal((await guestReq('/command','POST',{action:'up'})).status,503,'allowed guest command reaches offline TV gate');
const savedGuest=guestDb.get('phone:'+guestApproval.deviceId);guestDb.set('phone:'+guestApproval.deviceId,{...savedGuest,expires:Date.now()-1});
assert.equal((await guestReq('/pairing-status')).status,403);assert.equal((await guestReq('/status')).status,403);
guestRoom.state.getWebSockets=tag=>tag==='tv'?[{send:m=>guestMessages.push(JSON.parse(m))}]:[];
guestMessages.length=0;assert.equal((await pairStatus(guestCode,otherGuestClient)).status,200);
const staleId=guestMessages[0].requestId;
assert.equal((await tvRequest('/pair/open',{code:guestCode2})).status,200);
assert.equal((await tvRequest('/pair/approve',{requestId:staleId,scopes:['remote'],guestMinutes:30})).status,404,'renewed invitation rejects old pending approval');
const devices=(await(await tvGet('/devices')).json()).devices;
assert.equal(devices.filter(d=>d.guestMinutes===15).length,1,'duplicate approval never created another token');
console.log('HayCast actual guest relay: exact scoped approval, bounded expiry, concurrent dedup, forbidden commands, stale QR renewal and expired-token rejection passed.');
const pwaGuestSource=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_GUEST_CLIENT_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_GUEST_CLIENT_END */'));
const pwaGuestCtx=vm.createContext({});vm.runInContext(pwaGuestSource,pwaGuestCtx);
assert.equal(vm.runInContext('parseGuestSession({},10).valid',pwaGuestCtx),true);
assert.equal(vm.runInContext('parseGuestSession({guestMinutes:15,expiresAt:10000,serverTimeMs:100,scopes:["remote","media"]},10).valid',pwaGuestCtx),false);
assert.equal(vm.runInContext('parseGuestSession({guestMinutes:15,expiresAt:10000,serverTimeMs:100,scopes:["remote"]},10).session.deadline',pwaGuestCtx),9910);
assert.equal(vm.runInContext('guestActionAllowed("power")',pwaGuestCtx),false);
assert.equal(vm.runInContext('guestActionAllowed("digit_8")',pwaGuestCtx),true);
vm.runInContext('guestSession={minutes:15,deadline:1000}',pwaGuestCtx);
assert.equal(vm.runInContext('guestSessionActive(999)',pwaGuestCtx),true);assert.equal(vm.runInContext('guestSessionActive(1000)',pwaGuestCtx),false);
console.log('HayCast guest PWA strict metadata/commands and monotonic countdown passed.');

/* Context shortcuts, real battery presentation, bounded opt-in local diagnostics. */
const contextSource98=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_CONTEXT_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_CONTEXT_POLICY_END */'));
const diagArchiveSource98=pwaHtml.slice(pwaHtml.indexOf('const remoteErrorLog=[];'),pwaHtml.indexOf('function triggerHaptic'));
new Function(contextSource98+diagArchiveSource98+"const cases=[\n [null,[],false,[]],\n [{page:'haytv',kind:'live',playerEnabled:true},['player'],false,['play_pause','channel_prev','channel_next','epg','info']],\n [{page:'haytv',kind:'movie',playerEnabled:true},['player'],false,['play_pause','seek_back','seek_forward','audio_track','subtitle_toggle']],\n [{page:'haybook',bookEnabled:true},['remote'],false,['book_previous','book_next','book_read','book_pause','book_library']],\n [{page:'haybook',bookEnabled:true},['remote'],true,[]],\n [{page:'haytv',playerEnabled:false},['player'],false,[]]];\nfor(const [state,scopes,guest,want] of cases){if(JSON.stringify(contextRemoteActions(state,new Set(scopes),guest).map(a=>a[0]))!==JSON.stringify(want))throw Error('Context contract mismatch')}\nif(batteryPresentation({level:.12,charging:true})!=='Telefon pili %12 • şarj oluyor'||batteryPresentation({level:1.3,charging:false})!=='Telefon pili okunamadı')throw Error('Battery contract mismatch');\nconst now=Date.now();let rows=updateDiagArchive([], 'command',now);rows=updateDiagArchive(rows,'command',now+2);if(rows[0].count!==2||rows[0].code!=='command')throw Error('archive aggregation');\nif(parseDiagArchive(JSON.stringify([{code:'https://secret',at:now,count:1}]),now).length)throw Error('archive private data');if(parseDiagArchive(JSON.stringify([{code:'command',at:now-8*86400000,count:1}]),now).length)throw Error('archive expiry');\n")();
console.log('HayCast context-aware scope-safe shortcuts, validated battery presentation, and private archive bounds passed.');

/* Primary group layout, independent device appearance, deliberately bounded manual sequences. */
const workspaceSource100=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_WORKSPACE_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_WORKSPACE_POLICY_END */'));
const workspacePrefs100=pwaHtml.slice(pwaHtml.indexOf('const prefDefaults='),pwaHtml.indexOf('let savedPrefs='));
await new Function(workspacePrefs100+workspaceSource100+"const a=['.v8main','.v8system','.v8split','.v8input','.v8media','#haybookRemote','.v8tools'];\nif(JSON.stringify(normalizePrimaryOrder(a))!==JSON.stringify(a)||normalizePrimaryOrder([...a.slice(0,6),'.session'])!==null||normalizePrimaryOrder([...a.slice(0,6),a[0]])!==null)throw Error('primary order contract');\nconst id='a'.repeat(32),other='b'.repeat(32),p=makeWorkspaceAppearance({style:'glass',theme:2,hand:'left',followTvStyle:false,background:1,size:120,radius:7,gap:6,labels:true,motion:false});\nconst record=writeWorkspaceMap({},id,p,a);\nif(!record||record[id].appearance.style!=='glass'||record[id].order.length!==7||record[other])throw Error('workspace binding');\nif(parseWorkspaceMap(JSON.stringify({[id]:{appearance:{...p,token:'secret'},order:a}}))!==null)throw Error('workspace private fields accepted');\nif(writeWorkspaceMap(record,'secret',p,a)!==null)throw Error('workspace id invalid');\nconst macro=[{name:'Ana',actions:['home','right','ok']}];\nif(JSON.stringify(parseMacroRows(JSON.stringify(macro)))!==JSON.stringify(macro)||parseMacroRows(JSON.stringify([{name:'X',actions:['power']}]))!==null||parseMacroRows(JSON.stringify([{name:'X',actions:Array(7).fill('up')}]))!==null)throw Error('macro safety');\n"+'return (async()=>{'+"let sent=[],valid=true;const response=await runMacroActions(['home','right','ok'],{current:()=>valid,send:async a=>{sent.push(a);return true},pause:async()=>{valid=false}});if(response!==1||sent.join()!=='home')throw Error('macro did not stop on stale session');sent=[];const reject=await runMacroActions(['up','down'],{current:()=>true,send:async a=>{sent.push(a);return false},pause:async()=>{}});if(reject!==0||sent.join()!=='up')throw Error('macro did not stop on failed acknowledgment');if(await runMacroActions(['power'],{current:()=>true,send:async()=>{throw Error('unsafe')},pause:async()=>{}})!==0)throw Error('unsafe macro dispatched');"+'})()')();
vm.runInContext(workspaceSource100,layoutContext);
const customPrimaryOrder100=['.v8main','.v8system','.v8tools','.v8split','.v8input','.v8media','#haybookRemote'];
vm.runInContext('reorderRemoteGroups(document.querySelector(),"classic",'+JSON.stringify(customPrimaryOrder100)+')',layoutContext);
assert.deepEqual(shell.children.map(node=>node.selector),['.session',...customPrimaryOrder100,'.remote-feedback']);
assert.equal(shell.dataset.userOrder,'true');
vm.runInContext('reorderRemoteGroups(document.querySelector(),"classic")',layoutContext);
assert.deepEqual(shell.children.map(node=>node.selector),defaultGroups);assert.equal(shell.dataset.userOrder,undefined);
console.log('HayCast primary remote layout, independent validated workspaces and manual macro safety passed.');

/* Local read-state lease and transfer history/probe policy. */
const readHistoryProbe102=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_READ_HISTORY_PROBE_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_READ_HISTORY_PROBE_END */'));
new Function(readHistoryProbe102+"const id='a'.repeat(32),opaque='b'.repeat(48),snapshot='c'.repeat(48);\nif(!parseNotificationReadSnapshot({ok:true,snapshot,items:[{id:opaque,read:false}]}))throw Error('read snapshot valid rejected');\nif(parseNotificationReadSnapshot({ok:true,snapshot,items:[{id:opaque,read:false,title:'private'}]})||parseNotificationReadSnapshot({ok:true,snapshot,items:[{id:opaque,read:false},{id:opaque,read:true}]}))throw Error('read private/duplicate accepted');\nconst now=Date.now(),row={id,state:'stored',category:'video',bytes:7,outgoing:false,at:now};\nif(parseTransferHistory([row]).length!==1||parseTransferHistory([{...row,name:'secret.jpg'}]).length!==0||parseTransferHistory([{...row,state:'saved'}]).length!==0)throw Error('history validation');\nif(!parseCompatibilityReport({ok:true,kind:'media',result:'tracks_read',tracks:[{mime:'video/avc',decoder:true,width:1920,height:1080}]}))throw Error('compat report valid rejected');\nif(parseCompatibilityReport({ok:true,kind:'media',result:'tracks_read',tracks:[{mime:'video/avc',decoder:true,path:'/secret'}]})||parseCompatibilityReport({ok:true,kind:'media',result:'guaranteed',tracks:[]}))throw Error('compat private/unsupported report accepted');\n")();
const nbRuntime102=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_READ_HISTORY_PROBE_BEGIN */'),pwaHtml.indexOf('function showNotificationSummary(){'));
await new Function("return (async()=>{\n const rows={children:[],_text:'',set textContent(v){this._text=v;this.children=[]},get textContent(){return this._text},replaceChildren(){this.children=[];this._text=''},append(node){this.children.push(node)}},load={disabled:false},overlay={classList:{contains:()=>true}};\n let approved=true,guestSession=null,disconnecting=false,base='http://tv',token='t',clientId='a',connectionGeneration=1,local=true,grantedScopes=new Set(['notifications']);\n const document={hidden:false,createElement:()=>({style:{},textContent:'',onclick:null})},$=id=>id==='pwaReadStateRows'?rows:id==='pwaReadStateLoad'?load:id==='overlay'?overlay:null,localMode=()=>local;\n const performance={now:()=>0};let calls=[],delayed=false,resolvePending;\n class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}\n const setTimeout=()=>1,clearTimeout=()=>{},status=()=>{},refreshNotificationSummary=()=>{};\n const snapshot='a'.repeat(48),opaque='b'.repeat(48);\n const api=async(path,opts)=>{calls.push({path,opts});if(delayed)return new Promise(r=>resolvePending=r);return {ok:true,json:async()=>opts.method==='POST'?{ok:true,read:JSON.parse(opts.body).read}:{ok:true,snapshot,items:[{id:opaque,read:false}]}}};\n "+nbRuntime102+" await loadNotificationReadState();if(calls.length!==0)throw Error('count scope broadened');\n grantedScopes.add('notifications_read');local=false;await loadNotificationReadState();if(calls.length!==0)throw Error('relay read request transmitted');\n local=true;await loadNotificationReadState();if(calls.length!==1||rows.children.length!==1)throw Error('local snapshot not rendered');\n await rows.children[0].onclick();if(calls.length!==3||calls[1].opts.method!=='POST'||JSON.parse(calls[1].opts.body).read!==true||calls[2].opts.method)throw Error('mutation did not refresh');\n delayed=true;const pending=loadNotificationReadState();grantedScopes.delete('notifications_read');clearNotificationReadState('revoked');resolvePending({ok:true,json:async()=>({ok:true,snapshot,items:[{id:opaque,read:true}]})});await pending;if(rows.textContent!=='revoked'||rows.children.length)throw Error('stale read leak');\n})()")();
const ackRuntime102=pwaHtml.slice(pwaHtml.indexOf('async function acknowledgeTransferReceipt'),pwaHtml.indexOf('async function downloadTransfer'));
await new Function("return(async()=>{let active=true,calls=[];const mediaSessionCurrent=()=>active,setTimeout=()=>1,clearTimeout=()=>{};class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const signal={aborted:false,addEventListener(){},removeEventListener(){}},api=async(path,opts)=>{calls.push({path,opts});return {ok:true,json:async()=>({ok:true,state:JSON.parse(opts.body).state})}};"+ackRuntime102+"const file={id:'a'.repeat(32)};if(!await acknowledgeTransferReceipt(file,7,true,{},signal)||calls.length!==1||calls[0].path!=='/transfer/ack'||JSON.parse(calls[0].opts.body).state!=='picker_written')throw Error('ack incorrect');\nactive=false;if(await acknowledgeTransferReceipt(file,7,false,{},signal)||calls.length!==1)throw Error('stale ack transmitted');\n})()")();
console.log('HayCast separate local read-state lease, exact download acknowledgment, private history and truthful compatibility report passed.');

/* LA09 fixed data-only layout proposal, local cookie route, no remote apply. */
const layoutProposalPolicy103=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_LAYOUT_PROPOSAL_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_LAYOUT_PROPOSAL_END */'));
new Function(layoutProposalPolicy103+"const shelves=['movies','series','channels','radio','favorite_tv','favorite_radio','widgets'],vis=['poster','movies','series','channels','favorite_tv','favorite_radio','radio','radio_bar','widgets'],size=['top','poster','continue','movies','series','channels','favorite_tv','favorite_radio','radio','dock'];\nconst catalog=parseLayoutProposalCatalog({ok:true,theme:'midnight',visible:vis,size,shelves});\nif(!catalog||buildLayoutProposal(catalog,{poster:false},{poster:120},null)!=='HAYALOS_LAYOUT_PROPOSAL_V1\\nTHEME=midnight\\nVISIBLE.poster=0\\nSIZE.poster=120')throw Error('valid proposal');\nif(buildLayoutProposal(catalog,{dock:false},{},null)||buildLayoutProposal(catalog,{},{poster:125},null)||buildLayoutProposal(catalog,{},{},[...shelves.slice(0,6),shelves[0]])||buildLayoutProposal(catalog,{},{},null)||parseLayoutProposalCatalog({ok:true,theme:'midnight',visible:[...vis,'private'],size,shelves})||parseLayoutProposalCatalog({ok:true,theme:'https://secret',visible:vis,size,shelves}))throw Error('invalid proposal accepted');\n")();
const localLayoutTransport103=pwaHtml.slice(pwaHtml.indexOf('function layoutPhoneAllowed'),pwaHtml.indexOf('function showLayoutProposalEditor'));
await new Function("return(async()=>{let approved=true,disconnecting=false,guestSession=null,base='http://tv',token='',clientId='local',connectionGeneration=1,mode=true,cookie=true,grantedScopes=new Set(['layout_proposal']),layoutPhoneRequest=null,layoutPhoneSequence=0,layoutPhonePending=null;const location={origin:'http://tv'},document={hidden:false},localMode=()=>mode,cookieMode=()=>cookie,box={textContent:''},overlay={classList:{contains:()=>true}},$=id=>id==='layoutProposalResult'?box:id==='overlay'?overlay:null;class URL{constructor(path,origin){this.href=origin+path}}class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const setTimeout=()=>1,clearTimeout=()=>{};let calls=[],resolve,wait=false;const fetch=async(url,opts)=>{calls.push({url,opts});if(wait)return new Promise(r=>resolve=r);return {ok:true,status:200,json:async()=>({ok:true,theme:'midnight'})}};\n"+localLayoutTransport103+"const ctx=layoutPhoneContext();const r=await layoutPhoneFetch('/layout/catalog',{method:'GET'},ctx,box);if(!r?.ok||calls[0].url.href!=='http://tv/layout/catalog'||calls[0].opts.credentials!=='same-origin'||calls[0].opts.headers['X-HayCast-Layout-Proposal']!=='1')throw Error('same-origin cookie route');\ntoken='secret';if(await layoutPhoneFetch('/layout/catalog',{method:'GET'},ctx,box)||calls.length!==1)throw Error('token route accepted');token='';mode=false;if(await layoutPhoneFetch('/layout/catalog',{method:'GET'},ctx,box)||calls.length!==1)throw Error('relay route accepted');mode=true;\nif(await layoutPhoneFetch('/layout/confirm',{method:'POST'},ctx,box)||calls.length!==1)throw Error('remote apply allowed');\nwait=true;const pending=layoutPhoneFetch('/layout/catalog',{method:'GET'},ctx,box);grantedScopes.clear();clearLayoutPhoneSession();resolve({ok:true,status:200,json:async()=>({ok:true,theme:'private'})});if(await pending)throw Error('stale grant reply');\n})()")();
console.log('HayCast local-only layout proposal schema, cookie-only transport, no remote apply and stale grant refusal passed.');

/* Rebind physical and on-screen remote press lifecycles safely. */
const pressPolicy104=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_KEY_PRESS_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_KEY_PRESS_POLICY_END */'));
const exactRouteKey104=pwaHtml.slice(pwaHtml.indexOf('function exactRouteCredentialKey'),pwaHtml.indexOf('const tokenKey='));
new Function(exactRouteKey104+pressPolicy104+"const cfg={enabled:true,bindings:{ok:{short:'ok',long:'home',double:'back'}}};if(!parseRemotePressMap(JSON.stringify(cfg))||parseRemotePressMap(JSON.stringify({enabled:true,bindings:{ok:{short:'power',long:'off',double:'off'}}}))||parseRemotePressMap(JSON.stringify({enabled:true,bindings:{unknown:{short:'ok',long:'off',double:'off'}}})))throw Error('press schema');let time=0,id=0,timers=new Map(),events=[],valid=true;const snapshot=source=>({source,row:cfg.bindings[source],longMs:500,doubleMs:300});const machine=createRemotePressMachine({snapshot,current:s=>valid&&!!s?.row,emit:(action)=>events.push(action),now:()=>time,schedule:(fn,delay)=>{timers.set(++id,{fn,at:time+delay});return id},cancel:key=>timers.delete(key)});function tick(ms){const end=time+ms;while(true){const next=[...timers.entries()].filter(([,x])=>x.at<=end).sort((a,b)=>a[1].at-b[1].at)[0];if(!next)break;timers.delete(next[0]);time=next[1].at;next[1].fn()}time=end}\nmachine.down('p','ok');tick(60);machine.up('p');tick(299);if(events.length)throw Error('single too early');tick(1);if(events.join()!=='ok')throw Error('single lost');events=[];machine.down('p','ok');tick(40);machine.up('p');tick(100);machine.down('p','ok');tick(40);machine.up('p');tick(500);if(events.join()!=='back')throw Error('double duplicated');events=[];machine.down('p','ok');tick(501);machine.up('p');tick(400);if(events.join()!=='home')throw Error('long duplicated');events=[];machine.down('p','ok');tick(50);machine.up('p');valid=false;tick(400);if(events.length)throw Error('stale single transmitted');valid=true;machine.down('p','ok');machine.reset();tick(700);if(events.length)throw Error('cancelled hold transmitted');\nif(exactRouteCredentialKey('token','https://a-b.example/v1/x-y')===exactRouteCredentialKey('token','https://a-b.example/v1/x_y'))throw Error('credential key collision');")();
const routeChooser104=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_ROUTE_CHOOSER_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_ROUTE_CHOOSER_END */'));
new Function(routeChooser104+"const valid=canonicalApprovedRoute('https://tv.example/v1/room-a');if(!valid||valid.kind!=='relay'||valid.base!=='https://tv.example/v1/room-a')throw Error('relay canonical');if(canonicalApprovedRoute('http://tv.example/v1/room-a')||canonicalApprovedRoute('https://u:p@tv.example/v1/room-a')||canonicalApprovedRoute('https://tv.example/v1/room-a?token=secret')||canonicalApprovedRoute('https://tv.example/v1/room-a#secret')||canonicalApprovedRoute('https://tv.example/other'))throw Error('unsafe history');const list=upsertApprovedRoute([],'https://tv.example/v1/room-a',22,1000);if(!list||list.length!==1||Object.keys(list[0]).sort().join(',')!=='at,base,kind,rtt'||JSON.stringify(list).includes('token'))throw Error('route record schema');if(parseApprovedRoutes(JSON.stringify([{...list[0],token:'secret'}]))||parseApprovedRoutes(JSON.stringify([...list,...list])))throw Error('duplicate or secret route accepted');")();
console.log('HayCast short/long/double key gestures, cancellation, exact endpoint key isolation and explicitly saved route validation passed.');

/* Installed Android/Chromium share target source: one-shot local stage, bounded bytes and explicit receipt. */
const manifest105=readFileSync(new URL('../haycast-pwa/manifest.webmanifest',import.meta.url),'utf8');
assert.equal(readFileSync(new URL('../app/src/main/assets/haycast/manifest.webmanifest',import.meta.url),'utf8'),manifest105);
const embeddedManifest105=source.split('\n').find(line=>line.startsWith('const UI_MANIFEST = '));assert.equal(JSON.parse(embeddedManifest105.slice(embeddedManifest105.indexOf(' = ')+3,-1)),manifest105);
assert.equal(JSON.parse(manifest105).share_target.method,'POST');assert.equal(JSON.parse(manifest105).share_target.enctype,'multipart/form-data');
const sharePolicy105=swSource.slice(swSource.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_BEGIN */'),swSource.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_END */'));
assert.equal(sharePolicy105,pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_END */')));
new Function(sharePolicy105+"const file={name:'foto.jpg',size:5,type:'image/jpeg',arrayBuffer:async()=>new ArrayBuffer(5)};if(!nativeShareFileValid(file)||nativeShareFileValid({...file,name:'../foto.jpg'})||nativeShareFileValid({...file,size:64*1024*1024+1})||nativeShareFileValid({...file,name:'payload.exe'}))throw Error('file validation');const form={getAll:()=>[file],get:()=>''};if(nativeSharePayload(form)?.file!==file||nativeSharePayload({...form,getAll:()=>[file,file]}))throw Error('one file consent');const now=1000000,row={id:'a'.repeat(32),created:now,expires:now+nativeShareTtl,file,url:''};if(!validNativeShareRecord(row,now)||validNativeShareRecord(row,row.expires)||validNativeShareRecord({...row,id:'token'},now))throw Error('receipt TTL');")();
const shareStage105=swSource.slice(swSource.indexOf('function stageNativeShare'),swSource.indexOf('function pruneNativeShare')),shareRead105=swSource.slice(swSource.indexOf('async function readBoundedShareRequest'),swSource.indexOf('async function receiveNativeShare'));
await new Function("return(async()=>{let now=1000,record=null;const Date={now:()=>now},crypto={getRandomValues:a=>a.fill(0xaa)};const shareTransaction=async action=>{let answer=null,reads=[];const store={put(value){record=value},get(){const req={result:record};reads.push(req);return req},delete(){record=null}};action(store,v=>answer=v);for(const req of reads)req.onsuccess();return answer};"+sharePolicy105+shareStage105+shareRead105+"const file={name:'test.png',size:4,type:'image/png',arrayBuffer:async()=>new ArrayBuffer(4)};const id=await stageNativeShare({file,url:''});if(id!=='a'.repeat(32)||!record)throw Error('stage failed');if(await takeNativeShare('b'.repeat(32))||!record)throw Error('wrong receipt consumed');if((await takeNativeShare(id))?.file!==file||record!==null||await takeNativeShare(id))throw Error('receipt reused');const id2=await stageNativeShare({file,url:''});now+=nativeShareTtl;if(await takeNativeShare(id2)||record!==null)throw Error('expired receipt returned');\nlet cancelled=false,release=false,index=0;const request={headers:{get:()=>null},body:{getReader:()=>({read:async()=>index++<2?{done:false,value:new Uint8Array(4)}:{done:true},cancel:async()=>{cancelled=true},releaseLock:()=>{release=true}})}};try{await readBoundedShareRequest(request,5);throw Error('expected cap rejection')}catch(error){if(!cancelled||!release||!String(error.message).includes('limit'))throw error}index=0;cancelled=false;release=false;const chunks=await readBoundedShareRequest(request,8);if(chunks.length!==2||cancelled||!release)throw Error('bounded body failed');\n})()")();
const shareReceipt105=pwaHtml.slice(pwaHtml.indexOf('async function retrieveNativeShare'),pwaHtml.indexOf('async function loadIncomingNativeShare'));
await new Function("return(async()=>{const Date={now:()=>1000},window={isSecureContext:true};let posts=[];const setTimeout=()=>1,clearTimeout=()=>{};const row={id:'a'.repeat(32),created:1000,expires:301000,file:{name:'sample.pdf',size:12,type:'application/pdf',arrayBuffer:async()=>new ArrayBuffer(12)},url:''};let resultRow=row;class MessageChannel{constructor(){this.port1={close(){}};this.port2={post:value=>this.port1.onmessage({data:value})}}}const navigator={serviceWorker:{controller:{postMessage(data,ports){posts.push(data);ports[0].post({ok:true,row:resultRow})}}}};\n"+sharePolicy105+shareReceipt105+"if((await retrieveNativeShare('bad')).ok||posts.length)throw Error('invalid receipt messaged');const value=await retrieveNativeShare(row.id);if(!value.ok||value.row.file!==row.file||posts.length!==1||Object.keys(posts[0]).sort().join(',')!=='id,type')throw Error('share IPC invalid');resultRow={...row,id:'b'.repeat(32)};if((await retrieveNativeShare(row.id)).ok)throw Error('wrong receipt accepted');window.isSecureContext=false;if((await retrieveNativeShare(row.id)).ok||posts.length!==2)throw Error('insecure fallback');\n})()")();
console.log('HayCast native share manifest, one-shot local stage, bounded reader, owner-review receipt IPC and relay refusal passed.');

/* P17 real local-file SHA, actual seekable media, revocable cookie-only proposal transport. */
const resumePolicy106=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_MEDIA_RESUME_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_MEDIA_RESUME_POLICY_END */'));
new Function(resumePolicy106+"const sha=createMediaResumeSha256();sha.update(Uint8Array.from([97]));sha.update(Uint8Array.from([98,99]));if(sha.digest()!=='ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad')throw Error('SHA abc');const empty=createMediaResumeSha256();if(empty.digest()!=='e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855')throw Error('SHA empty');const block=createMediaResumeSha256();block.update(new Uint8Array(1000).fill(97));if(block.digest()!=='41edece42d63e8d9bf515a9ba6932e1c20cbc9f5a5d134645adb5db1b9737ea3')throw Error('SHA multi block');\nconst ranges={length:1,start:()=>0,end:()=>10};if(JSON.stringify(phoneResumePosition({duration:10,currentTime:5,seekable:ranges}))!==JSON.stringify({positionMs:5000,durationMs:10000})||phoneResumePosition({duration:10,currentTime:5,seekable:{length:0}})||phoneResumePosition({duration:Infinity,currentTime:5,seekable:ranges})||phoneResumePosition({duration:10,currentTime:11,seekable:ranges}))throw Error('actual seekable time');\nif(!parsePhoneResumeRead({ok:true,revision:'0',position:null,leaseMs:120000})||parsePhoneResumeRead({ok:true,revision:'token-secret',position:null,leaseMs:120000})||parsePhoneResumeRead({ok:true,revision:'0',position:{positionMs:7,durationMs:5},leaseMs:120000}))throw Error('revision/position schema');")();
await new Function("return(async()=>{"+resumePolicy106+"const bytes=Uint8Array.from([97,98,99]),file={size:3,slice:(start,end)=>({arrayBuffer:async()=>bytes.slice(start,end).buffer})};let progress=0,valid=true;const result=await hashMediaResumeFile(file,()=>valid,(n)=>progress=n);if(result!=='ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad'||progress!==3)throw Error('selected file SHA');valid=false;if(await hashMediaResumeFile(file,()=>valid,()=>{throw Error('stale hash')}))throw Error('stale hash accepted');const v=createMediaResumeSha256();const text='abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq',raw=Uint8Array.from([...text].map(ch=>ch.charCodeAt(0)));v.update(raw.slice(0,17));v.update(raw.slice(17));if(v.digest()!=='248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1')throw Error('SHA padding boundary')})()")();
const resumeTransport106=pwaHtml.slice(pwaHtml.indexOf('function mediaResumeAllowed'),pwaHtml.indexOf('function showPhoneMediaResume'));
await new Function("return(async()=>{let approved=true,guestSession=null,disconnecting=false,base='http://tv',token='',clientId='local',connectionGeneration=1,scope=true,mode=true,grantedScopes=new Set(['media','media_resume']),resumeEditor=null,resumeAbort=null,resumeSequence=0;const document={hidden:false},location={origin:'http://tv'},localMode=()=>mode,cookieMode=()=>true,captureMediaSession=()=>({}),mediaSessionCurrent=()=>scope,box={textContent:''},$=id=>id==='resumePhoneInfo'?box:null;class URL{constructor(path,origin){this.href=origin+path}}class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const setTimeout=()=>1,clearTimeout=()=>{};let calls=[],wait=false,resolve;const fetch=async(url,opts)=>{calls.push({url,opts});if(wait)return new Promise(r=>resolve=r);return {ok:true,json:async()=>({ok:true,revision:'0',position:null,leaseMs:120000})}};\n"+resumeTransport106+"const editor={ctx:mediaResumeContext(),box};resumeEditor=editor;const body={id:'a'.repeat(32),digest:'b'.repeat(64)};const r=await phoneResumeFetch('/resume/read',body,editor,0);if(!r?.ok||calls.length!==1||calls[0].url.href!=='http://tv/resume/read'||calls[0].opts.credentials!=='same-origin'||calls[0].opts.body!==JSON.stringify(body))throw Error('cookie body transport');\ngrantedScopes.delete('media_resume');if(await phoneResumeFetch('/resume/read',body,editor,0)||calls.length!==1)throw Error('separate scope leak');grantedScopes.add('media_resume');mode=false;if(await phoneResumeFetch('/resume/read',body,editor,0)||calls.length!==1)throw Error('relay allowed');mode=true;token='secret';if(await phoneResumeFetch('/resume/read',body,editor,0)||calls.length!==1)throw Error('token allowed');token='';if(await phoneResumeFetch('/resume/seek',body,editor,0)||calls.length!==1)throw Error('direct seek route allowed');\nwait=true;const pending=phoneResumeFetch('/resume/read',body,editor,0);grantedScopes.clear();clearResumeEditor();resolve({ok:true,json:async()=>({ok:true,revision:'0',position:null,leaseMs:120000})});if(await pending)throw Error('stale response');\n})()")();
console.log('HayCast real streamed SHA-256, seekable actual local media time, separate local-only continuation proposal and stale grant refusal passed.');

/* Album QR is only a mode hint; selected photo batches stop on actual negative ACK or revoked media scope. */
const albumPolicy107=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_ALBUM_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_ALBUM_POLICY_END */'));
new Function(albumPolicy107+"const a={name:'a.jpg',size:12,type:'image/jpeg'},b={name:'b.png',size:20,type:'image/png'},wrong={name:'c.pdf',size:5,type:'application/pdf'};if(!validateAlbumPhotos([a,b])||validateAlbumPhotos([wrong])||validateAlbumPhotos([{...a,type:'image/png'}])||validateAlbumPhotos([{...a,name:'../a.jpg'}])||validateAlbumPhotos(Array(13).fill(a))||validateAlbumPhotos(Array(5).fill({...a,size:32*1024*1024})))throw Error('album selection validation');")();
await new Function("return(async()=>{"+albumPolicy107+"const a={name:'a.jpg',size:12,type:'image/jpeg'},b={name:'b.png',size:20,type:'image/png'},files=[a,b,a];if(validateAlbumPhotos([{...a,name:'x.constructor',type:''}]))throw Error('prototype extension');let calls=[],acks=[],valid=true;let result=await runAlbumBatch(files,{current:()=>valid,send:async file=>{calls.push(file.name);return calls.length!==2},acknowledged:n=>acks.push(n)});if(result.state!=='failed'||result.count!==1||calls.length!==2||acks.join()!=='1')throw Error('failed ACK batch did not stop');calls=[];acks=[];valid=true;result=await runAlbumBatch(files,{current:()=>valid,send:async file=>{calls.push(file.name);return true},acknowledged:n=>{acks.push(n);valid=false}});if(result.state!=='stopped'||result.count!==1||calls.length!==1)throw Error('revoked batch continued');valid=true;calls=[];result=await runAlbumBatch([a,b],{current:()=>valid,send:async f=>{calls.push(f.name);return true},acknowledged:()=>{}});if(result.state!=='completed'||result.count!==2)throw Error('actual ACK sequence')})()")();
console.log('HayCast selected image-only album count/size/type, sequential acknowledgment and revocation stop passed.');

/* C08 manual owner-only watch queue + CX01 fixed public focus badges. */
const watchQueuePolicy108=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_WATCH_QUEUE_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_WATCH_QUEUE_END */'));
new Function(watchQueuePolicy108+"const value=parseWatchProposal('https://media.example/video.mp4','Test');if(!value||value.title!=='Test'||parseWatchProposal('file:///x','x')||parseWatchProposal('https://u:p@media.example/v','x')||parseWatchProposal('http://127.0.0.1/admin','x')||parseWatchProposal('https://media.example/v','a\\u0001b'))throw Error('watch endpoint validation');if(!parseWatchResponse({ok:true,status:'pending',id:'00000000-0000-0000-0000-000000000001'},true)||parseWatchResponse({ok:true,status:'playing',id:'00000000-0000-0000-0000-000000000001'},true)||parseWatchResponse({ok:true,status:'selected',url:'private'},false))throw Error('watch status schema');")();
const watchTransport108=pwaHtml.slice(pwaHtml.indexOf('function watchPhoneAllowed'),pwaHtml.indexOf('function showWatchPhoneQueue'));
await new Function("return(async()=>{let approved=true,disconnecting=false,guestSession=null,base='http://tv',clientId='local',grantedScopes=new Set(['media']),watchPhoneRows=[],watchPhoneSession=null,watchPhoneAbort=null,watchPhoneSequence=0;const document={hidden:false},localMode=()=>true,captureMediaSession=()=>({}),mediaSessionCurrent=()=>true,box={textContent:''},overlay={classList:{contains:()=>true}},$=id=>id==='watchPhoneRows'?box:id==='overlay'?overlay:null;class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const setTimeout=()=>1,clearTimeout=()=>{};let calls=[],wait=false,resolve;const api=async(path,opts)=>{calls.push({path,opts});if(wait)return new Promise(r=>resolve=r);return {ok:true,json:async()=>({ok:true,status:'pending',id:'00000000-0000-0000-0000-000000000001'})}};\n"+watchTransport108+"const ctx=watchPhoneContext(),body={url:'https://media.example/video.mp4',title:'Video'};const response=await watchPhoneFetch('/watch-queue/propose',body,ctx,box);if(!response?.ok||calls.length!==1||calls[0].opts.body!==JSON.stringify(body))throw Error('proposal transport');\nif(await watchPhoneFetch('/watch-queue/select',body,ctx,box)||calls.length!==1)throw Error('remote select allowed');guestSession={};if(await watchPhoneFetch('/watch-queue/propose',body,ctx,box)||calls.length!==1)throw Error('guest proposal');guestSession=null;wait=true;const pending=watchPhoneFetch('/watch-queue/status',{id:'00000000-0000-0000-0000-000000000001'},ctx,box);grantedScopes.clear();clearWatchPhoneState();resolve({ok:true,json:async()=>({ok:true,status:'pending'})});if(await pending)throw Error('stale queue response');})()")();
const publicFocusPolicy108=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_PUBLIC_FOCUS_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_PUBLIC_FOCUS_END */'));
new Function(publicFocusPolicy108+"if(publicFocusLabel('nav_home')!=='Ana ekran'||publicFocusLabel('private message')!==null||publicFocusLabel('constructor')!==null||publicFocusLabel('apps_card:secret-id')!==null)throw Error('raw focus accepted');")();
console.log('HayCast manual watch proposal endpoint validation, owner-only selection, revoked scope and fixed public focus labels passed.');

/* CX04 actual movement-only pointer payload, ACK, and gesture suppression while active. */
const pointerPolicy109=pwaHtml.slice(pwaHtml.indexOf('/* HAYCAST_POINTER_POLICY_BEGIN */'),pwaHtml.indexOf('/* HAYCAST_POINTER_POLICY_END */'));
new Function(pointerPolicy109+"const id='a'.repeat(32);const p=makePointerPayload(id,1,true,true,[.5,.6]);if(!p||Object.keys(p).sort().join(',')!=='activate,mode,sequence,visible,x,y'||makePointerPayload(id,2,true,true,[.5,.6])||makePointerPayload(id,1,true,false,[.5,.6])||makePointerPayload(id,2,false,true,[Infinity,0])||makePointerPayload('token',1,true,true,[.5,.6]))throw Error('pointer movement payload');if(!pointerAck({ok:true,visible:true},true)||pointerAck({ok:true,visible:false},true)||pointerAck({ok:true,visible:true,click:true},true))throw Error('actual ACK schema');")();
const pointerRuntime109=pwaHtml.slice(pwaHtml.indexOf('function tvPointerContextCurrent'),pwaHtml.indexOf("const pad=$('touchpad')"));
await new Function("return(async()=>{let tvPointerMode=null,tvPointerRequest=null,guestSession=null,valid=true,approved=true,disconnecting=false;const grantedScopes=new Set(['remote']),document={hidden:false},performance={now:()=>1000},textContextCurrent=()=>valid,$=id=>id==='overlay'?{classList:{contains:()=>false}}:null;const tvCursorPointers=new Set();class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const setTimeout=()=>1,clearTimeout=()=>{};let calls=[],wait=false,resolve;const api=async(path,opts)=>{calls.push({path,opts});if(wait)return new Promise(r=>resolve=r);return {ok:true,json:async()=>({ok:true,visible:true})}};\n"+pointerPolicy109+pointerRuntime109+"const mode={id:'a'.repeat(32),sequence:0,enabled:false,context:{},point:[.4,.6],lastSent:0};tvPointerMode=mode;if(!await postTvPointer(mode,[.4,.6],true)||calls.length!==1||calls[0].path!=='/pointer'||JSON.parse(calls[0].opts.body).activate!==true)throw Error('visual enable ack');guestSession={};if(await postTvPointer(mode,[.2,.2])||calls.length!==1)throw Error('guest pointer');guestSession=null;wait=true;const pending=postTvPointer(mode,[.3,.3]);valid=false;clearTvPointerMode(false);resolve({ok:true,json:async()=>({ok:true,visible:true})});if(await pending)throw Error('stale overlay ACK');})()")();
const pointerGesture109=pwaHtml.slice(pwaHtml.indexOf('function cancelRemoteInput'),pwaHtml.indexOf('async function discoverBle'));
new Function("const handlers={},events=[],pad={addEventListener(name,fn){(handlers[name]??=[]).push(fn)},setPointerCapture(){}},touchPointers=new Set(),tvCursorPointers=new Set();let tvPointerMode={enabled:true};const padPoint=e=>[e.x,e.y],padGestureMachine={down:(...a)=>events.push('down'),move:(...a)=>events.push('move'),up:(...a)=>events.push('up'),reset(){}};"+pointerGesture109+"const event={pointerId:1,x:.4,y:.5};for(const name of ['pointerdown','pointermove','pointerup'])handlers[name].forEach(fn=>fn(event));if(events.length||tvCursorPointers.size||touchPointers.size)throw Error('visual pointer emitted touch input');tvPointerMode=null;for(const name of ['pointerdown','pointermove','pointerup'])handlers[name].forEach(fn=>fn(event));if(events.join()!=='down,move,up')throw Error('normal touchpad regression');")();
console.log('HayCast actual pointer movement-only payload, exact ACK, revoked scope and zero gesture input in pointer mode passed.');

const pdfControl110=pwaHtml.split('/* HAYCAST_BOOK_CONTROL_BEGIN */')[1].split('/* HAYCAST_BOOK_CONTROL_END */')[0];
new Function("let approved=true,guestSession=null,disconnecting=false,grantedScopes=new Set(['remote','book_control']),base='local',token='',location={origin:'local'},localMode=()=>true,cookieMode=()=>true;const document={hidden:false,querySelectorAll:()=>[],addEventListener:()=>{}};const $=()=>null;"+pdfControl110+"const state={generation:'12345678-1234-1234-1234-123456789012',page:1,total:4,zoom:2};if(!validPdfControl(state)||!pdfControlAllowed())throw Error('valid PDF control');for(const broken of [{...state,page:0},{...state,total:100001},{...state,zoom:5},{...state,generation:'path'}])if(validPdfControl(broken))throw Error('invalid PDF control');guestSession={};if(pdfControlAllowed())throw Error('guest PDF');guestSession=null;grantedScopes.delete('book_control');if(pdfControlAllowed())throw Error('scope PDF');")();
console.log('HayCast bounded PDF status and explicit local-only owner scope passed.');

await new Function("return(async()=>{let approved=true,guestSession=null,disconnecting=false,grantedScopes=new Set(['remote','book_control']),base='local',token='',location={origin:'local'},localMode=()=>true,cookieMode=()=>true;const document={hidden:false,querySelectorAll:()=>[],addEventListener:()=>{}};const labels={},$=id=>id==='pdfPhoneLaser'?null:(labels[id]??={});let calls=[],defer=false,resolve;class AbortController{constructor(){this.signal={aborted:false}}abort(){this.signal.aborted=true}}const setTimeout=()=>1,clearTimeout=()=>{},refreshStatus=()=>{};const api=async(path,opts)=>{calls.push([path,JSON.parse(opts.body)]);if(defer)return new Promise(r=>resolve=r);return{ok:true,json:async()=>({ok:true})}};"+pdfControl110+"const data={generation:'12345678-1234-1234-1234-123456789012',page:1,total:4,zoom:2};paintPdfControl(data);if(!await sendPdfControl('laser',.3,.6)||calls[0][0]!=='/book_control'||calls[0][1].x!==.3)throw Error('laser');if(await sendPdfControl('laser',1.1,.6)||calls.length!==1)throw Error('range');defer=true;const pending=sendPdfControl('next');paintPdfControl();resolve({ok:true,json:async()=>({ok:true})});if(await pending)throw Error('stale');})()")();

const protectedBookPolicy111=swSource.slice(swSource.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_BEGIN */'),swSource.indexOf('/* HAYCAST_NATIVE_SHARE_POLICY_END */'));
await new Function(protectedBookPolicy111+"return(async()=>{const mk=(name='a.haysecure',type='application/octet-stream',size=protectedBookMagic.length+45,good=true)=>({name,type,size,arrayBuffer:async()=>new ArrayBuffer(size),slice:()=>({arrayBuffer:async()=>Uint8Array.from(protectedBookMagic,c=>good?c.charCodeAt(0):0).buffer})});const good=mk();if(protectedBookMagic.length!==30||!nativeShareFileValid(good)||!await protectedBookHeaderValid(good)||!nativeShareFileValid(mk('a.haysecure',''))||nativeShareFileValid(mk('a.haysecure','application/pdf'))||nativeShareFileValid(mk('a.bin'))||nativeShareFileValid(mk('a.haysecure','',74))||nativeShareFileValid(mk('a.haysecure','',4000075))||await protectedBookHeaderValid(mk('a.haysecure','',75,false)))throw Error('protected HayBook gate');return true})()")();
console.log('HayBook protected envelope extension/MIME, bounds, header and generic binary rejection passed.');

const bootstrap112=pwaHtml.indexOf('// Bootstrap only after every scope, input, workspace and reader state is initialized.');
assert.ok(bootstrap112>0);
for(const fn of ['applyPrefs','paintKeyboard','renderShortcuts','applyGrantedScopes','begin']){
 const topLevelCalls=[...pwaHtml.matchAll(new RegExp('^'+fn+'\\(\\);$','gm'))];
 assert.equal(topLevelCalls.length,1,fn+' startup invocation must be unique');
 assert.ok(topLevelCalls[0].index>bootstrap112,fn+' must execute after all scope and reader state declarations');
}
for(const state of ['let pdfControl=','let resumeEditor=','let tvPointerMode=','let keyboardShift=','const primaryOrderKey=','const shortcutDefaults=','const padGestureMachine=']){
 assert.ok(pwaHtml.indexOf(state)>=0&&pwaHtml.indexOf(state)<bootstrap112,state+' must initialize before startup rendering');
}
console.log('HayCast startup rendering runs after all scope, reader, workspace and input state initialization.');
