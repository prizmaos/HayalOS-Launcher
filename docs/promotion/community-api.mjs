import {API_VERSION,exact,isId,receiptRecord,receiptCredentials,stateRecord,supportPayload,themePayload,catalogRecord,publishedPackMatches,packSha256} from './community-contract.mjs';
export class CommunityError extends Error {constructor(code){super(code);this.code=code;}}
const fail=code=>{throw new CommunityError(code);};
const ERRORS=new Set(['not-configured','origin-denied','origin-required','rate-limited','capacity-reached','invalid-payload','invalid-receipt','receipt-not-found','invalid-json','body-too-large','not-found','temporarily-unavailable']);
function configuredOrigin(value){
  if(typeof value!=='string')return null;
  try{const url=new URL(value);return url.protocol==='https:'&&url.origin===value&&url.hostname&&!url.username&&!url.password?url.origin:null;}catch{return null;}
}
function validCursor(value){
  if(typeof value!=='string'||value.length>60)return false;
  const [t,id,...rest]=value.split(':');return !rest.length&&/^\d{1,12}$/.test(t)&&Number(t)>0&&Number(t)<=253402300799&&isId(id);
}
async function readBody(response,cap){
  if(!response.body?.getReader)fail('invalid-response');
  const header=response.headers?.get('Content-Length');if(header&&(!/^\d+$/.test(header)||Number(header)>cap))fail('invalid-response');
  const reader=response.body.getReader(),decoder=new TextDecoder('utf-8',{fatal:true});let size=0,result='';
  try{while(true){const item=await reader.read();if(item.done)break;size+=item.value.byteLength;if(size>cap)fail('invalid-response');
    result+=decoder.decode(item.value,{stream:true});
  }return result+decoder.decode();}
  catch(e){if(e instanceof CommunityError)throw e;fail('invalid-response');}
  finally{try{await reader.cancel();}catch{}reader.releaseLock();}
}
function parse(text){try{return JSON.parse(text);}catch{fail('invalid-response');}}
export function createCommunityClient(config,fetcher=globalThis.fetch){
  const origin=configuredOrigin(config);if(!origin||typeof fetcher!=='function')return null;
  const request=async(path,{method='GET',data=null,plain=false,expected=200}={})=>{
    const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),12000),url=origin+path;
    try{
      const response=await fetcher(url,{method,credentials:'omit',redirect:'error',cache:'no-store',referrerPolicy:'no-referrer',signal:controller.signal,
        headers:{Accept:plain?'text/plain':'application/json',...(data?{'Content-Type':'application/json'}:{})},...(data?{body:JSON.stringify(data)}:{})});
      if(response.url&&response.url!==url)fail('invalid-response');
      if(response.status!==expected){
        let err;try{err=parse(await readBody(response,4096));}catch{}
        if(exact(err,['error'])&&ERRORS.has(err.error))fail(err.error);
        fail(response.status===429?'rate-limited':'network');
      }
      const type=response.headers?.get('Content-Type')||'';
      if(!(plain?/^text\/plain(?:;|$)/i:/^application\/json(?:;|$)/i).test(type))fail('invalid-response');
      const body=await readBody(response,plain?16384:256*1024);
      return plain?body:parse(body);
    }catch(error){if(error instanceof CommunityError)throw error;fail(controller.signal.aborted?'timeout':'network');}
    finally{clearTimeout(timer);}
  };
  const submissionReceipt=(value,kind)=>{
    const r=receiptRecord(value);if(!r||r.kind!==kind||r.state!=='pending')fail('invalid-response');return r;
  };
  return Object.freeze({
    async info(){
      const i=await request('/v1/info');
      if(!exact(i,['version','support','themes','moderation','freeText'])||i.version!==API_VERSION||i.support!==true||i.themes!==true||i.moderation!==true||i.freeText!==false)fail('invalid-response');
      return i;
    },
    async submitSupport(value){
      const p=supportPayload(value);if(!p)fail('invalid-payload');
      return submissionReceipt(await request('/v1/support',{method:'POST',data:p,expected:201}),'support');
    },
    async submitTheme(value){
      const p=themePayload(value);if(!p)fail('invalid-payload');
      const data={consent:p.consent,ownsValues:p.ownsValues,license:p.license,version:p.version,pack:p.pack};
      return submissionReceipt(await request('/v1/themes',{method:'POST',data,expected:201}),'theme');
    },
    async status(receipt){
      const r=receiptRecord(receipt);if(!r)fail('invalid-receipt');
      const creds=receiptCredentials({kind:r.kind,id:r.id,token:r.token});
      const state=stateRecord(await request('/v1/receipt/status',{method:'POST',data:creds}));
      if(!state||state.kind!==r.kind||state.id!==r.id)fail('invalid-response');return state;
    },
    async remove(receipt,confirmation){
      const r=receiptRecord(receipt);if(!r||confirmation!==true)fail('invalid-receipt');
      const data=receiptCredentials({kind:r.kind,id:r.id,token:r.token,confirm:true},true);
      const removed=await request('/v1/receipt/delete',{method:'POST',data});
      if(!exact(removed,['deleted'])||removed.deleted!==true)fail('invalid-response');return true;
    },
    async catalog(after=null){
      if(after!==null&&!validCursor(after))fail('invalid-cursor');
      const result=await request('/v1/themes'+(after?'?after='+encodeURIComponent(after):''));
      if(!exact(result,['records','next'])||!Array.isArray(result.records)||result.records.length>40||
        !(result.next===null||validCursor(result.next)))fail('invalid-response');
      const records=result.records.map(catalogRecord),ids=records.map(r=>r?.id);
      if(records.some(r=>!r)||new Set(ids).size!==ids.length)fail('invalid-response');
      return {records,next:result.next};
    },
    async pack(record){
      const r=catalogRecord(record);if(!r)fail('invalid-payload');
      const body=await request('/v1/themes/'+r.id+'/pack',{plain:true});
      const checked=publishedPackMatches(r,body);if(!checked||await packSha256(checked)!==r.sha256)fail('invalid-response');return checked;
    }
  });
}
