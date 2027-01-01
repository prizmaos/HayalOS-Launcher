import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const root = new URL('../',import.meta.url);
const read = path => readFileSync(new URL(path,root),'utf8');
const source = read('cloudflare/haycast-relay/src/index.ts');
const { default: router, HayCastRoom } = await import('data:text/javascript;base64,'+Buffer.from(source).toString('base64'));
const sw = read('haycast-pwa/sw.js');
const html = read('haycast-pwa/index.html');
const version = sw.match(/const CACHE = PREFIX \+ "v(\d+)";/)?.[1];
assert.ok(version);
assert.equal(version, html.match(/const pwaVersion='(\d+)'/)?.[1]);

function healthExpected(protocol) {
  return { ok:true, service:'HayCast Relay', protocol, roomProtocol:4, pwaVersion:version, guestSessions:true };
}
function assertFresh(response) {
  assert.equal(response.status,200);
  assert.equal(response.headers.get('cache-control'),'no-store');
}
const forbidden = new Proxy({}, { get() { throw Error('Health must never access rooms, storage or bindings'); } });

test('public health reports exact bundled version without room access',async()=>{
  const response = await router.fetch(new Request('https://example.invalid/health'), forbidden);
  assertFresh(response);
  assert.deepEqual(await response.json(),healthExpected(3));
});
test('room health preserves protocol 4 and reports the same bundled version without storage',async()=>{
  const room = new HayCastRoom(forbidden,forbidden);
  const response = await room.fetch(new Request('https://example.invalid/health'));
  assertFresh(response);
  assert.deepEqual(await response.json(),healthExpected(4));
});
test('both health endpoints reject non-GET requests and are never cached',async()=>{
  const room = new HayCastRoom(forbidden,forbidden);
  for(const method of ['HEAD','POST','DELETE']) {
    const request = new Request('https://example.invalid/health',{method});
    for(const response of [await router.fetch(request,forbidden),await room.fetch(request)]) {
      assert.equal(response.status,405);
      assert.equal(response.headers.get('allow'),'GET');
      assert.equal(response.headers.get('cache-control'),'no-store');
    }
  }
});
test('public unrelated routes are not forwarded or made visible',async()=>{
  const response = await router.fetch(new Request('https://example.invalid/sw.js'),forbidden);
  assert.equal(response.status,404);
});
