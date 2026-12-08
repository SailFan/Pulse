const http = require('http');

// 极简被压对象：任意请求都返回 200，供压测平台打。
const server = http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'application/json' });

  if (req.url.startsWith('/health')) {
    res.end(JSON.stringify({ status: 'ok', ts: Date.now() }));
    return;
  }

  if (req.url.startsWith('/api/submit')) {
    let body = '';
    req.on('data', (c) => (body += c));
    req.on('end', () => res.end(JSON.stringify({ code: 0, message: 'ok' })));
    return;
  }

  res.end(JSON.stringify({ status: 'ok', path: req.url }));
});

server.listen(3000, () => console.log('mock target listening on :3000'));
