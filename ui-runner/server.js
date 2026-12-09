/**
 * Pulse UI Runner
 *
 * 独立执行节点：接收平台下发的 UI 用例步骤，用 Playwright 执行，
 * 回传每步状态、截图等附件。默认 mock 模式（无需浏览器），便于联调。
 *
 * 环境变量：
 *   PORT=9090           监听端口
 *   RUNNER_MODE=mock    mock（默认）| playwright
 *   ARTIFACT_DIR=./artifacts
 */
const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const os = require('os');

const PORT = Number(process.env.PORT || 9090);
const MODE = (process.env.RUNNER_MODE || 'mock').toLowerCase();
const HEADLESS = String(process.env.HEADLESS || 'true').toLowerCase() !== 'false';
const SLOWMO = Number(process.env.SLOWMO || 0);
const ARTIFACT_DIR = process.env.ARTIFACT_DIR || path.join(__dirname, 'artifacts');
const VERSION = '1.0.0';

const runs = new Map();

function nowIso() {
  return new Date().toISOString();
}

function sendJson(res, code, data) {
  const body = JSON.stringify(data);
  res.writeHead(code, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(body);
}

function allowedOrigins() {
  return (process.env.CORS_ORIGINS || 'http://localhost:5173,http://127.0.0.1:5173')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}

function readBody(req) {
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (c) => { raw += c; });
    req.on('end', () => {
      try { resolve(raw ? JSON.parse(raw) : {}); } catch { resolve({}); }
    });
  });
}

function parseJson(value, fallback) {
  if (!value) return fallback;
  if (typeof value === 'object') return value;
  try { return JSON.parse(value); } catch { return fallback; }
}

function substitute(text, vars) {
  if (text == null) return text;
  return String(text).replace(/\{\{\s*([A-Za-z0-9_.-]+)\s*\}\}/g, (m, key) =>
    Object.prototype.hasOwnProperty.call(vars, key) ? String(vars[key]) : m);
}

function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

async function snapshot(page) {
  try {
    const buf = await page.screenshot({ type: 'jpeg', quality: 60 });
    return 'data:image/jpeg;base64,' + buf.toString('base64');
  } catch {
    return null;
  }
}

async function executeMock(run, payload, steps, vars) {
  for (let i = 0; i < steps.length; i++) {
    const step = steps[i] || {};
    const started = Date.now();
    await sleep(250);
    const selector = substitute(step.selector, vars);
    const value = substitute(step.value, vars);
    const shouldFail = /FAIL/i.test(String(selector || '')) || /FAIL/i.test(String(value || ''));
    run.steps.push({
      seq: i + 1,
      action: step.action,
      selector,
      value,
      status: shouldFail ? 'FAILED' : 'SUCCESS',
      durationMs: Date.now() - started,
      error: shouldFail ? `mock: 步骤 ${i + 1} 命中 FAIL 标记` : null
    });
    if (shouldFail) {
      run.status = 'FAILED';
      run.message = `步骤 ${i + 1} 失败（mock）`;
      run.finishedAt = nowIso();
      return;
    }
  }
  run.status = 'SUCCESS';
  run.message = `mock 执行完成，共 ${steps.length} 步`;
  run.finishedAt = nowIso();
}

async function executePlaywright(run, payload, steps, vars) {  let playwright;
  try {
    playwright = require('playwright');
  } catch (e) {
    run.status = 'FAILED';
    run.message = '未安装 playwright：请在 ui-runner 下执行 npm install && npx playwright install';
    run.finishedAt = nowIso();
    return;
  }
  const browserName = String(payload.browser || 'chrome').toLowerCase();
  const engine = browserName.includes('firefox') ? 'firefox'
    : browserName.includes('webkit') ? 'webkit' : 'chromium';
  const browser = await playwright[engine].launch({ headless: HEADLESS, slowMo: SLOWMO });
  const context = await browser.newContext();
  const page = await context.newPage();
  const baseUrl = payload.baseUrl || '';
  try {
    for (let i = 0; i < steps.length; i++) {
      const step = steps[i] || {};
      const started = Date.now();
      const selector = substitute(step.selector, vars);
      const value = substitute(step.value, vars);
      const timeout = Number(step.timeout || 15000);
      try {
        switch ((step.action || '').toLowerCase()) {
          case 'goto': {
            const url = /^https?:\/\//i.test(selector)
              ? selector
              : `${baseUrl.replace(/\/$/, '')}${selector.startsWith('/') ? '' : '/'}${selector}`;
            await page.goto(url, { waitUntil: 'domcontentloaded', timeout });
            break;
          }
          case 'click':
            await page.locator(selector).first().click({ timeout });
            break;
          case 'fill':
          case 'input':
            await page.locator(selector).first().fill(value || '', { timeout });
            break;
          case 'select':
            await page.locator(selector).first().selectOption(value || '', { timeout });
            break;
          case 'asserttext':
            await page.locator(selector).first().filter({ hasText: value || '' }).waitFor({ timeout });
            break;
          case 'assertvisible':
            await page.locator(selector).first().waitFor({ state: 'visible', timeout });
            break;
          case 'wait':
            await sleep(Number(value || step.timeout || 1000));
            break;
          case 'js':
            await page.evaluate(value || '');
            break;
          case 'upload':
            await page.locator(selector).first().setInputFiles(value || '', { timeout });
            break;
          default:
            throw new Error(`不支持的动作: ${step.action}`);
        }
        const stepResult = {
          seq: i + 1, action: step.action, selector, value,
          status: 'SUCCESS', durationMs: Date.now() - started, error: null
        };
        if (payload.debug) {
          const shot = await snapshot(page);
          if (shot) stepResult.screenshot = shot;
        }
        run.steps.push(stepResult);
      } catch (e) {
        const debugShot = payload.debug ? await snapshot(page) : null;
        run.steps.push({
          seq: i + 1, action: step.action, selector, value,
          status: 'FAILED', durationMs: Date.now() - started,
          error: e && e.message ? e.message : String(e),
          ...(debugShot ? { screenshot: debugShot } : {})
        });
        const dir = path.join(ARTIFACT_DIR, run.id);
        fs.mkdirSync(dir, { recursive: true });
        const file = path.join(dir, `step-${i + 1}.png`);
        try {
          await page.screenshot({ path: file, fullPage: true });
          run.artifacts.push({ type: 'screenshot', name: `步骤 ${i + 1} 截图`, path: file });
        } catch { /* 截图失败忽略 */ }
        run.status = 'FAILED';
        run.message = `步骤 ${i + 1} 失败：${run.steps[run.steps.length - 1].error}`;
        run.finishedAt = nowIso();
        return;
      }
    }
    const dir = path.join(ARTIFACT_DIR, run.id);
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, 'final.png');
    await page.screenshot({ path: file, fullPage: true });
    run.artifacts.push({ type: 'screenshot', name: '最终截图', path: file });
    run.status = 'SUCCESS';
    run.message = `执行完成，共 ${steps.length} 步`;
    run.finishedAt = nowIso();
  } finally {
    await context.close();
    await browser.close();
  }
}

async function execute(run, payload) {
  const steps = parseJson(payload.steps, []);
  const vars = parseJson(payload.variables, {});
  try {
    if (MODE === 'playwright') {
      await executePlaywright(run, payload, steps, vars);
    } else {
      await executeMock(run, payload, steps, vars);
    }
  } catch (e) {
    run.status = 'FAILED';
    run.message = `执行异常：${e && e.message ? e.message : e}`;
    run.finishedAt = nowIso();
  }
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const pathname = url.pathname;

  const origin = req.headers.origin;
  const allowed = allowedOrigins();
  if (origin && (allowed.includes('*') || allowed.includes(origin))) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
  }
  res.setHeader('Access-Control-Allow-Methods', 'GET,POST,OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
  if (req.method === 'OPTIONS') {
    res.writeHead(204);
    res.end();
    return;
  }

  if (req.method === 'GET' && pathname === '/api/info') {
    return sendJson(res, 200, {
      status: 'UP',
      version: VERSION,
      browser: MODE === 'playwright' ? 'chromium/firefox/webkit' : 'mock',
      systemCpu: 0,
      memUsedBytes: os.totalmem() - os.freemem(),
      memTotalBytes: os.totalmem()
    });
  }

  if (req.method === 'POST' && pathname === '/api/run') {
    const payload = await readBody(req);
    const id = crypto.randomUUID();
    const run = {
      id,
      caseId: payload.caseId || null,
      caseName: payload.caseName || null,
      status: 'RUNNING',
      message: '执行中',
      steps: [],
      artifacts: [],
      startedAt: nowIso(),
      finishedAt: null
    };
    runs.set(id, run);
    execute(run, payload);
    return sendJson(res, 202, { runId: id, status: run.status });
  }

  if (req.method === 'GET' && pathname.startsWith('/api/run/')) {
    const id = pathname.substring('/api/run/'.length);
    const run = runs.get(id);
    if (!run) return sendJson(res, 404, { message: 'run not found' });
    return sendJson(res, 200, run);
  }

  sendJson(res, 404, { message: 'not found' });
});

server.listen(PORT, process.env.HOST || '0.0.0.0', () => {
  console.log(`Pulse UI Runner listening on :${PORT} (mode=${MODE}, headless=${HEADLESS}, artifacts=${ARTIFACT_DIR})`);
});
