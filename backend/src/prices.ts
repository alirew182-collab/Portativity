import { type Env, sha1, sleep, today, median, setMeta } from './util';
import { loadRates, toKzt } from './rates';
import { match, SHOW_THRESHOLD, type DeviceLite } from './match';
import { bestBuy, ebay, aliexpress, type RawOffer } from './sources';
import { parseJsonLd, robotsAllows } from './jsonld';

const robotsCache = new Map<string, string>();
async function allowed(env: Env, url: string): Promise<boolean> {
  const u = new URL(url);
  if (!robotsCache.has(u.host)) {
    try { robotsCache.set(u.host, await (await fetch(`${u.protocol}//${u.host}/robots.txt`, { headers: { 'user-agent': env.USER_AGENT } })).text()); }
    catch { robotsCache.set(u.host, 'User-agent: *\nDisallow: /'); } // не смогли проверить — не собираем
  }
  return robotsAllows(robotsCache.get(u.host)!, u.pathname + u.search);
}

export async function updatePrices(env: Env, devices: DeviceLite[]) {
  const rates = await loadRates(env);
  const now = new Date().toISOString();
  let saved = 0;
  const save = async (deviceId: string, o: RawOffer, confidence: number, condition: string) => {
    const kzt = toKzt(o.price, o.currency, rates);
    if (!isFinite(kzt)) return;
    await env.DB.prepare('INSERT OR REPLACE INTO offers(id,device_id,store_id,title,url,price,currency,price_kzt,condition,in_stock,seller,rating,confidence,seen_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)')
      .bind(await sha1(o.url), deviceId, o.storeId, o.title, o.url, o.price, o.currency, kzt, condition, o.inStock ? 1 : 0, o.seller ?? null, o.rating ?? null, confidence, now).run();
    saved++;
  };
  // 1) API-источники (только с ключами)
  for (const d of devices) {
    const q = `${d.brand} ${d.n.en}`.replace(/\(.*?\)/g, '').trim();
    const batches = await Promise.allSettled([bestBuy(env, q), ebay(env, q), aliexpress(env, q)]);
    for (const b of batches) if (b.status === 'fulfilled') for (const o of b.value) {
      const m = await match(o.title, devices, env.AI);
      if (m.deviceId === d.id && m.confidence >= 0.5) await save(d.id, o, m.confidence, o.condition === 'used' ? 'used' : m.condition);
    }
  }
  // 2) Отслеживаемые карточки магазинов с JSON-LD (только если robots.txt разрешает), с паузой
  const { results: tracked } = await env.DB.prepare('SELECT device_id, store_id, url FROM tracked_urls').all<{ device_id: string; store_id: string; url: string }>();
  for (const t of tracked) {
    try {
      if (!(await allowed(env, t.url))) continue;
      const html = await (await fetch(t.url, { headers: { 'user-agent': env.USER_AGENT } })).text();
      for (const o of parseJsonLd(html)) await save(t.device_id, { storeId: t.store_id, title: o.name ?? '', url: t.url, price: o.price, currency: o.currency, condition: o.condition, inStock: o.inStock, seller: o.seller, rating: o.rating }, 0.95, o.condition);
      await sleep(parseInt(env.CRAWL_DELAY_MS) || 3000);
    } catch { /* ошибка магазина — следующая попытка через 6 часов */ }
  }
  // 3) История: минимум и медиана за день по магазину
  const day = today();
  const { results } = await env.DB.prepare('SELECT device_id, store_id, price_kzt FROM offers WHERE seen_at >= ? AND confidence >= ? AND in_stock = 1').bind(day, SHOW_THRESHOLD).all<{ device_id: string; store_id: string; price_kzt: number }>();
  const groups = new Map<string, number[]>();
  for (const r of results) { const k = `${r.device_id}|${r.store_id}`; groups.set(k, [...(groups.get(k) ?? []), r.price_kzt]); }
  const stmts = [...groups].map(([k, v]) => { const [d, s] = k.split('|'); return env.DB.prepare('INSERT OR REPLACE INTO price_history(device_id,store_id,day,min_kzt,median_kzt) VALUES(?,?,?,?,?)').bind(d, s, day, Math.min(...v), median(v)); });
  if (stmts.length) await env.DB.batch(stmts);
  await env.DB.prepare("DELETE FROM offers WHERE seen_at < datetime('now','-3 days')").run();
  await setMeta(env, 'prices_at', now);
  return saved;
}
