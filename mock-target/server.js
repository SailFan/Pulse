const http = require('http');

// 轻量 CPU 消耗：模拟业务处理，单位毫秒
function busyWork(ms) {
  const end = Date.now() + ms;
  while (Date.now() < end) {
    /* spin */
  }
}

function nowStr() {
  return new Date().toLocaleTimeString('zh-CN', { hour12: false });
}

const server = http.createServer((req, res) => {
  const start = Date.now();
  let url;
  try {
    url = new URL(req.url, `http://${req.headers.host}`);
  } catch {
    url = new URL('http://x' + req.url);
  }
  const path = url.pathname;

  let body = '';
  req.on('data', (c) => { body += c; });
  req.on('end', () => {
    // CPU 消耗：?cpu=毫秒（默认 2ms，范围 0~50ms），模拟真实业务处理
    const cpuMs = Math.min(Math.max(parseInt(url.searchParams.get('cpu') || '2', 10) || 0, 0), 50);
    if (cpuMs > 0) busyWork(cpuMs);

    const elapsed = Date.now() - start;
    // 打印接收到的请求：方法、路径、query、body、耗时、CPU
    console.log(
      `[${nowStr()}] ${req.method} ${path}${url.search || ''} body=${body || '-'} resp=200 ${elapsed}ms (cpu=${cpuMs}ms)`
    );

    res.writeHead(200, { 'Content-Type': 'application/json' });
    if (path === '/health') {
      res.end(JSON.stringify({ status: 'ok', ts: Date.now() }));
    } else if (path === '/api/submit') {
      let received = null;
      try {
        received = body ? JSON.parse(body) : null;
      } catch {
        received = body;
      }
      res.end(JSON.stringify({ code: 0, message: 'ok', received }));
    } else {
      const q = Object.fromEntries(url.searchParams);
      res.end(JSON.stringify({ status: 'ok', path, query: q }));
    }
  });
});

server.listen(3000, () => console.log('mock target listening on :3000 (cpu work default 2ms, ?cpu=Nms)'));
