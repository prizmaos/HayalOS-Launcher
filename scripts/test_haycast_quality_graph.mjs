import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
const html=readFileSync(new URL('../haycast-pwa/index.html',import.meta.url),'utf8');
function policy(){
 const source=html.match(/\/\* HAYCAST_QUALITY_GRAPH_START \*\/([\s\S]*?)\/\* HAYCAST_QUALITY_GRAPH_END \*\//)?.[1];
 assert.ok(source,'live measured quality policy missing');
 const c=vm.createContext({});vm.runInContext(source+';this.push=appendQualitySample;this.summary=summarizeQualitySamples;this.current=sameQualitySession;',c);
 return c;
}
test('separate bounded samples and measured median, no invented data',()=>{
 const p=policy();let rows=[];
 assert.equal(p.summary(rows,'pair').median,null);
 for(let i=1;i<=30;i++)rows=p.push(rows,'pair',i);
 rows=p.push(rows,'status',800);
 rows=p.push(rows,'bad',123);
 rows=p.push(rows,'pair',NaN);
 rows=p.push(rows,'pair',-1);
 assert.equal(rows.length,24);
 assert.equal(p.summary(rows,'status').median,800);
 assert.equal(p.summary(rows,'pair').median,19);
 assert.equal(p.summary(rows,'pair').count,23);
});
test('same endpoint/token after reconnect is a different quality session',()=>{
 const p=policy();const a={base:'https://tv',token:'mock',client:'a',epoch:2,allowed:true};
 assert.equal(p.current(a,{...a}),true);
 assert.equal(p.current(a,{...a,epoch:3}),false);
 assert.equal(p.current(a,{...a,allowed:false}),false);
});
test('live graph uses real existing response timings and resets on disconnect',()=>{
 assert.match(html,/id="connectionQualityGraph"/);
 assert.match(html,/recordQualitySample\('pair',rttMs\)/);
 assert.match(html,/recordQualitySample\('status',rtt\)/);
 assert.match(html,/function setDisconnected\(message,diagnostic=\x27connection\x27\)[^\n]*clearQualitySamples\(/);
 assert.match(html,/const target=base,session=token,qualityEpoch=shortcutEpoch,t0=performance.now\(\)/);
});
