import { blocks, tag, type Env, setMeta } from './util';

export const CURRENCIES = ['USD', 'EUR', 'RUB', 'CNY', 'JPY', 'KRW', 'TRY', 'AED', 'INR', 'GBP'] as const;
export type Rates = Record<string, number>; // KZT за 1 единицу валюты

/** НБ РК: RSS, description = курс за quant единиц. */
export function parseNbk(xml: string): { date: string; rates: Rates } {
  const rates: Rates = {};
  let date = '';
  for (const it of blocks(xml, 'item')) {
    const code = tag(it, 'title');
    const val = parseFloat((tag(it, 'description') ?? '').replace(',', '.'));
    const quant = parseFloat(tag(it, 'quant') ?? '1') || 1;
    const d = tag(it, 'pubDate') ?? '';
    if (code && isFinite(val)) rates[code] = val / quant;
    if (!date && d) {
      const [dd, mm, yy] = d.split('.');
      date = `20${yy}-${mm}-${dd}`;
    }
  }
  return { date, rates };
}

/** ЦБ РФ: XML_daily, Value = RUB за Nominal единиц. Возвращает RUB за 1 единицу. */
export function parseCbr(xml: string): { date: string; rub: Rates } {
  const rub: Rates = {};
  const dm = xml.match(/ValCurs Date="(\d\d)\.(\d\d)\.(\d{4})"/);
  for (const v of blocks(xml, 'Valute')) {
    const code = tag(v, 'CharCode');
    const nominal = parseFloat(tag(v, 'Nominal') ?? '1');
    const value = parseFloat((tag(v, 'Value') ?? '').replace(',', '.'));
    if (code && isFinite(value)) rub[code] = value / nominal;
  }
  return { date: dm ? `${dm[3]}-${dm[2]}-${dm[1]}` : '', rub };
}

/** ЕЦБ: eurofxref-daily, rate = единиц валюты за 1 EUR. */
export function parseEcb(xml: string): { date: string; perEur: Rates } {
  const perEur: Rates = {};
  const dm = xml.match(/time=['"](\d{4}-\d\d-\d\d)['"]/);
  for (const m of xml.matchAll(/currency=['"]([A-Z]{3})['"]\s+rate=['"]([\d.]+)['"]/g)) perEur[m[1]] = parseFloat(m[2]);
  return { date: dm?.[1] ?? '', perEur };
}

/** Резерв: курсы в тенге через ЦБ РФ (в его XML есть KZT) и кросс-курсы. */
export function kztFromCbr(c: { rub: Rates }): Rates {
  const kztInRub = c.rub['KZT'];
  if (!kztInRub) return {};
  const out: Rates = { RUB: 1 / kztInRub };
  for (const [k, v] of Object.entries(c.rub)) if (k !== 'KZT') out[k] = v / kztInRub;
  return out;
}

/** Сверка с ЕЦБ: относительное расхождение USD/EUR между источниками. */
export function crossCheck(kzt: Rates, ecb: { perEur: Rates }): number {
  const usdPerEur = ecb.perEur['USD'];
  if (!usdPerEur || !kzt.USD || !kzt.EUR) return 0;
  return Math.abs(kzt.EUR / kzt.USD - usdPerEur) / usdPerEur;
}

export async function updateRates(env: Env): Promise<{ source: string; count: number }> {
  const ua = { headers: { 'user-agent': env.USER_AGENT } };
  let rates: Rates = {};
  let date = '';
  let source = 'nbk';
  try {
    const r = await fetch('https://nationalbank.kz/rss/rates_all.xml', ua);
    const p = parseNbk(await r.text());
    rates = p.rates;
    date = p.date;
  } catch { /* резерв ниже */ }
  if (!rates.USD) {
    const r = await fetch('https://www.cbr.ru/scripts/XML_daily.asp', ua);
    const buf = await r.arrayBuffer();
    const c = parseCbr(new TextDecoder('windows-1251').decode(buf));
    rates = kztFromCbr(c);
    date = c.date;
    source = 'cbr';
  }
  try {
    const e = parseEcb(await (await fetch('https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml', ua)).text());
    await setMeta(env, 'rates_ecb_diff', crossCheck(rates, e).toFixed(4));
  } catch { /* сверка необязательна */ }
  const stmts = Object.entries(rates)
    .filter(([k]) => (CURRENCIES as readonly string[]).includes(k))
    .map(([k, v]) => env.DB.prepare('INSERT OR REPLACE INTO rates(code,per_kzt,source,date) VALUES(?,?,?,?)').bind(k, v, source, date));
  stmts.push(env.DB.prepare('INSERT OR REPLACE INTO rates(code,per_kzt,source,date) VALUES(?,?,?,?)').bind('KZT', 1, source, date));
  if (stmts.length > 1) await env.DB.batch(stmts);
  await setMeta(env, 'rates_at', new Date().toISOString());
  return { source, count: stmts.length };
}

export async function loadRates(env: Env): Promise<Rates> {
  const { results } = await env.DB.prepare('SELECT code, per_kzt FROM rates').all<{ code: string; per_kzt: number }>();
  return Object.fromEntries(results.map((r) => [r.code, r.per_kzt]));
}
export const toKzt = (price: number, cur: string, r: Rates) => (cur === 'KZT' ? price : price * (r[cur] ?? NaN));
