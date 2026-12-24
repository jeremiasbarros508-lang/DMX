// Guarda o painel no aparelho pra ele abrir sem internet.
// Com internet, busca a versão mais nova; se demorar mais de 2,5 s, usa a guardada.
const PREFIXO = 'painel-do-muve-', CACHE = PREFIXO + '6';
const ARQUIVOS = ['./', 'index.html', 'manifest.webmanifest', 'icone-192.png', 'icone-512.png', 'icone-recorte.png'];

self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(ARQUIVOS)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys()
  .then(nomes => Promise.all(nomes.filter(n => n.startsWith(PREFIXO) && n !== CACHE).map(n => caches.delete(n))))
  .then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method === 'GET' && url.href.startsWith(self.registration.scope)) e.respondWith(responder(e.request));
});

async function responder(pedido) {
  const cache = await caches.open(CACHE), guardado = await cache.match(pedido, { ignoreSearch: true });
  const rede = fetch(pedido, { cache: 'no-cache' }).then(r => { if (r.ok) cache.put(pedido, r.clone()); return r; });
  if (!guardado) return rede;
  return Promise.race([rede.catch(() => guardado), new Promise(ok => setTimeout(() => ok(guardado), 2500))]);
}
