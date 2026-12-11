import { type Env, json, median } from './util';
import { updateRates, loadRates } from './rates';
import { updatePrices } from './prices';
import { updateNews, discover } from './news';
import { SHOW_THRESHOLD, type DeviceLite } from './match';
import { KZ_CUSTOMS, SHIPPING_USD_PER_KG, PROXY_DEFAULT } from './landed';

async function loadDevices(env: Env): Promise<any[]> {
  const { results } = await env.DB.prepare("SELECT json FROM devices WHERE status='confirmed'").all<{ json: string }>();
  return results.map((r) => JSON.parse(r.json));
}
async function meta(env: Env) {
  const { results } = await env.DB.prepare('SELECT key,value FROM meta').all<{ key: string; value: string }>();
  return Object.fromEntries(results.map((r) => [r.key, r.value]));
}

async function history(env: Env, id: string) {
  const { results } = await env.DB.prepare("SELECT day, MIN(min_kzt) AS minKzt, AVG(median_kzt) AS medianKzt FROM price_history WHERE device_id=? AND day >= date('now','-90 days') GROUP BY day ORDER BY day").bind(id).all<{ day: string; minKzt: number; medianKzt: number }>();
  const cut30 = new Date(Date.now() - 30 * 864e5).toISOString().slice(0, 10);
  return { deviceId: id, points: results, median30: median(results.filter((p) => p.day >= cut30).map((p) => p.minKzt)), median90: median(results.map((p) => p.minKzt)) };
}

async function route(req: Request, env: Env): Promise<Response> {
  const url = new URL(req.url);
  const p = url.pathname.replace(/\/+$/, '') || '/';
  const seg = p.split('/').filter(Boolean);
  if (req.method === 'OPTIONS') return new Response(null, { headers: { 'access-control-allow-origin': '*', 'access-control-allow-methods': 'GET,POST', 'access-control-allow-headers': 'content-type' } });

  if (p === '/meta') {
    const m = await meta(env);
    const c = await env.DB.prepare('SELECT (SELECT COUNT(*) FROM devices) d, (SELECT COUNT(*) FROM offers) o, (SELECT COUNT(*) FROM news) n, (SELECT COUNT(*) FROM drafts WHERE status=\'review\') r').first<any>();
    return json({ version: 1, updatedAt: { devices: m.devices_at, prices: m.prices_at, rates: m.rates_at, news: m.news_at, discover: m.discover_at }, counts: { devices: c.d, offers: c.o, news: c.n, drafts: c.r }, ratesEcbDiff: m.rates_ecb_diff ? +m.rates_ecb_diff : null, customs: KZ_CUSTOMS, shippingUsdPerKg: SHIPPING_USD_PER_KG, proxyDefault: PROXY_DEFAULT }, 200, 60);
  }
  if (p === '/devices') return json({ devices: await loadDevices(env), updatedAt: (await meta(env)).devices_at }, 200, 3600);
  if (seg[0] === 'devices' && seg[1]) {
    const r = await env.DB.prepare('SELECT json FROM devices WHERE id=?').bind(seg[1]).first<{ json: string }>();
    return r ? json(JSON.parse(r.json), 200, 3600) : json({ error: 'not_found' }, 404);
  }
  if (seg[0] === 'prices' && seg[1] && seg[2] === 'history') return json(await history(env, seg[1]), 200, 1800);
  if (seg[0] === 'prices' && seg[1]) {
    const { results } = await env.DB.prepare('SELECT store_id storeId, title, url, price, currency, price_kzt priceKzt, condition, in_stock inStock, seller, rating, confidence, seen_at seenAt FROM offers WHERE device_id=? AND confidence>=? ORDER BY price_kzt LIMIT 100').bind(seg[1], SHOW_THRESHOLD).all();
    return json({ deviceId: seg[1], offers: results.map((o: any) => ({ ...o, inStock: !!o.inStock })), updatedAt: (await meta(env)).prices_at }, 200, 900);
  }
  if (p === '/deals') {
    const { results } = await env.DB.prepare(`SELECT o.device_id deviceId, o.store_id storeId, MIN(o.price_kzt) priceKzt, o.url url,
      (SELECT AVG(h.median_kzt) FROM price_history h WHERE h.device_id=o.device_id AND h.day>=date('now','-90 days')) median90
      FROM offers o WHERE o.confidence>=? AND o.in_stock=1 AND o.condition='new' GROUP BY o.device_id`).bind(SHOW_THRESHOLD).all<any>();
    const deals = results.filter((d) => d.median90 && d.priceKzt < d.median90 * 0.95).map((d) => ({ ...d, dropPct: Math.round((1 - d.priceKzt / d.median90) * 100) })).sort((a, b) => b.dropPct - a.dropPct).slice(0, 20);
    return json({ deals }, 200, 900);
  }
  if (p === '/news') {
    const { results } = await env.DB.prepare('SELECT id,title,url,source,lang,published_at publishedAt,device_ids deviceIds FROM news ORDER BY published_at DESC LIMIT 60').all<any>();
    return json({ items: results.map((r) => ({ ...r, deviceIds: JSON.parse(r.deviceIds) })) }, 200, 600);
  }
  if (p === '/rates') {
    const r = await env.DB.prepare('SELECT source, date FROM rates WHERE code=\'USD\'').first<{ source: string; date: string }>();
    return json({ base: 'KZT', date: r?.date ?? null, source: r?.source ?? null, rates: await loadRates(env) }, 200, 3600);
  }
  if (p === '/stores') {
    const { results } = await env.DB.prepare('SELECT json FROM stores').all<{ json: string }>();
    return json({ stores: results.map((r) => JSON.parse(r.json)) }, 200, 86400);
  }
  if (p === '/drafts') {
    const { results } = await env.DB.prepare("SELECT * FROM drafts WHERE status='review' ORDER BY found_at DESC").all();
    return json({ drafts: results }, 200, 600);
  }
  if (p === '/parse' && req.method === 'POST') {
    // «Скажи словами»: разбор фразы открытой моделью Workers AI в JSON-параметры.
    if (!env.AI) return json({ error: 'ai_unavailable' }, 501);
    const { text } = (await req.json()) as { text: string };
    const prompt = `Extract handheld console wishes from the user text (Russian, English or Chinese). Reply ONLY JSON: {"budget":number|null,"currency":"KZT|RUB|USD|CNY|EUR|null","games":[string],"platforms":[one of pc_aaa,pc_indie,gamepass,switch2,switch1,retro,ps1,n64_dc_psp,ds_3ds,ps2_gc_wii,vita,ps3_x360,ps5_stream,android],"place":"home|commute|bed|null","kid":boolean,"used":boolean}. Text: ${text.slice(0, 400)}`;
    const out: any = await env.AI.run('@cf/qwen/qwen2.5-coder-32b-instruct' as any, { prompt, max_tokens: 256 });
    const m = String(out.response ?? '').match(/\{[\s\S]*\}/);
    try { return json(m ? JSON.parse(m[0]) : {}, 200, 0); } catch { return json({ error: 'parse_failed' }, 422); }
  }
  if (p === '/admin/run' && req.method === 'POST') {
    if (!env.ADMIN_TOKEN || req.headers.get('authorization') !== `Bearer ${env.ADMIN_TOKEN}`) return json({ error: 'forbidden' }, 403);
    const job = url.searchParams.get('job') ?? 'rates';
    return json({ job, result: await runJob(env, job) }, 200, 0);
  }
  if (p === '/') return json({ name: 'Portativ API', endpoints: ['/devices', '/devices/{id}', '/prices/{id}', '/prices/{id}/history', '/deals', '/news', '/rates', '/stores', '/meta'] });
  return json({ error: 'not_found' }, 404);
}

async function runJob(env: Env, job: string) {
  const devices = (await loadDevices(env)) as DeviceLite[];
  switch (job) {
    case 'prices': return updatePrices(env, devices);
    case 'rates': return updateRates(env);
    case 'news': return updateNews(env, devices);
    case 'discover': return discover(env, devices);
  }
  return null;
}
const CRON_JOBS: Record<string, string> = { '0 */6 * * *': 'prices', '30 2 * * *': 'rates', '15 * * * *': 'news', '45 3 * * 1': 'discover' };

export default {
  fetch: (req: Request, env: Env) => route(req, env).catch((e) => json({ error: 'internal', message: String(e) }, 500, 0)),
  scheduled: async (ev: ScheduledController, env: Env, ctx: ExecutionContext) => { ctx.waitUntil(runJob(env, CRON_JOBS[ev.cron] ?? 'rates')); },
} satisfies ExportedHandler<Env>;
