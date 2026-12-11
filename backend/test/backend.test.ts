import { describe, it, expect } from 'vitest';
import { readFileSync } from 'node:fs';
import { parseNbk, parseCbr, parseEcb, kztFromCbr, crossCheck, toKzt } from '../src/rates';
import { ruleMatch, normalize, type DeviceLite } from '../src/match';
import { landedKz } from '../src/landed';
import { parseJsonLd, robotsAllows } from '../src/jsonld';
import { parseRss, looksLikeNewDevice, devicesIn } from '../src/news';
import { aliSign } from '../src/sources';

const fx = (n: string) => readFileSync(new URL(`./fixtures/${n}`, import.meta.url));
const devices: DeviceLite[] = JSON.parse(readFileSync(new URL('../../data/devices.json', import.meta.url), 'utf8')).devices;

describe('курсы', () => {
  it('НБ РК: quant учитывается', () => {
    const r = parseNbk(fx('nbk.xml').toString());
    expect(r.date).toBe('2026-12-11');
    expect(r.rates.USD).toBeCloseTo(517.42);
    expect(r.rates.JPY).toBeCloseTo(3.208);
    expect(r.rates.KRW).toBeCloseTo(0.3512);
  });
  it('ЦБ РФ (настоящий XML в windows-1251) → KZT кросс-курс', () => {
    const c = parseCbr(new TextDecoder('windows-1251').decode(fx('cbr.xml')));
    expect(c.date).toMatch(/^\d{4}-\d\d-\d\d$/);
    expect(c.rub.USD).toBeGreaterThan(10);
    const k = kztFromCbr(c);
    expect(k.USD).toBeGreaterThan(100);
    expect(k.RUB).toBeGreaterThan(1);
  });
  it('ЕЦБ (настоящий XML) и сверка', () => {
    const e = parseEcb(fx('ecb.xml').toString());
    expect(e.perEur.USD).toBeGreaterThan(0.5);
    const n = parseNbk(fx('nbk.xml').toString());
    expect(crossCheck(n.rates, e)).toBeLessThan(0.05);
  });
  it('конвертация', () => { expect(toKzt(100, 'USD', { USD: 500 })).toBe(50000); expect(toKzt(5, 'KZT', {})).toBe(5); });
});

describe('сопоставление объявлений (ru/en/zh)', () => {
  const m = (t: string) => ruleMatch(t, devices).deviceId;
  it('нормализация CJK/цифр', () => expect(normalize('任天堂Switch2游戏机')).toEqual(['任天堂', 'switch', '2', '游戏机']));
  it.each([
    ['Nintendo Switch 2 256GB, Mario Kart World bundle', 'switch-2'],
    ['Игровая приставка Nintendo Switch OLED белая', 'switch-oled'],
    ['任天堂Switch2 国行 游戏机', 'switch-2'],
    ['Консоль Nintendo Switch Lite бирюзовая', 'switch-lite'],
    ['AYN Odin3 Max 16+512 掌机', 'ayn-odin-3'],
    ['Retroid Pocket 6 12/256 AMOLED', 'retroid-pocket-6'],
    ['Steam Deck OLED 1TB б/у отличное состояние', 'steam-deck-oled'],
    ['ASUS ROG Xbox Ally X 24GB 1TB', 'rog-xbox-ally-x'],
    ['ROG XBOX Ally X20 OLED', 'rog-xbox-ally-x20'],
    ['Anbernic RG35XX H ретро консоль', 'anbernic-rg35xx-h'],
  ])('%s → %s', (t, id) => expect(m(t)).toBe(id));
  it.each([
    'Чехол для Steam Deck OLED',
    'Tempered glass screen protector for Nintendo Switch 2',
    'Switch2 钢化膜 高清',
    'Стики для ROG Ally X',
    'Steam Deck OLED на запчасти',
    'AYN Odin 3 保护壳',
  ])('аксессуар отсекается: %s', (t) => expect(m(t)).toBeNull());
  it('б/у распознаётся на трёх языках', () => {
    expect(ruleMatch('Switch OLED б/у', devices).condition).toBe('used');
    expect(ruleMatch('Steam Deck OLED used', devices).condition).toBe('used');
    expect(ruleMatch('Steam Deck OLED 二手 95新', devices).condition).toBe('used');
  });
  it('высокая уверенность для чистого заголовка', () => expect(ruleMatch('Retroid Pocket 6', devices).confidence).toBeGreaterThanOrEqual(0.75));
});

describe('цена под ключ (РК)', () => {
  const base = { eurKzt: 560, usdKzt: 517 };
  it('Казахстан: без доставки и пошлин', () => {
    const l = landedKz({ ...base, priceKzt: 250000, storeCountry: 'KZ', needsProxy: false, weightKg: 0.6 });
    expect(l.total).toBe(250000);
  });
  it('Китай через посредника, ниже 200 €: без пошлины', () => {
    const l = landedKz({ ...base, priceKzt: 100000, storeCountry: 'CN', needsProxy: true, weightKg: 0.4 });
    expect(l.duty).toBe(0);
    expect(l.proxy).toBeGreaterThan(8000);
    expect(l.shipping).toBe(Math.round(8 * 1 * 517));
  });
  it('США дороже 200 €: 15 % с превышения', () => {
    const l = landedKz({ ...base, priceKzt: 560 * 700, storeCountry: 'US', needsProxy: false, weightKg: 0.7 });
    expect(l.duty).toBe(Math.round(500 * 0.15 * 560));
  });
  it('свои доставка и посредник', () => {
    const l = landedKz({ ...base, priceKzt: 100000, storeCountry: 'CN', needsProxy: true, weightKg: 0.4, shippingKzt: 5000, proxyPct: 0.05, proxyFixedKzt: 0 });
    expect(l.total).toBe(110000);
  });
});

describe('парсеры магазинов (сохранённые HTML-образцы)', () => {
  it('JSON-LD Product/Offer', () => {
    const o = parseJsonLd(fx('product.html').toString());
    expect(o).toHaveLength(1);
    expect(o[0]).toMatchObject({ price: 289990, currency: 'KZT', inStock: true, condition: 'new' });
  });
  it('JSON-LD @graph + AggregateOffer + нет в наличии', () => {
    const o = parseJsonLd(fx('product-graph.html').toString());
    expect(o[0]).toMatchObject({ price: 459, currency: 'USD', inStock: false });
  });
  it('robots.txt', () => {
    const r = 'User-agent: *\nDisallow: /search\nDisallow: /cart\nAllow: /search/help\n\nUser-agent: BadBot\nDisallow: /';
    expect(robotsAllows(r, '/p/steam-deck-oled')).toBe(true);
    expect(robotsAllows(r, '/search?q=x')).toBe(false);
    expect(robotsAllows(r, '/search/help')).toBe(true);
    expect(robotsAllows('User-agent: *\nDisallow: /', '/anything')).toBe(false);
  });
});

describe('новости и новинки', () => {
  it('RSS', () => {
    const items = parseRss(fx('feed.xml').toString());
    expect(items).toHaveLength(3);
    expect(devicesIn(items[0].title, devices)).toContain('retroid-pocket-6');
  });
  it('черновик новинки только для неизвестных моделей', () => {
    expect(looksLikeNewDevice('Anbernic announces RG 999X handheld with Dimensity chip', devices)).toBe(true);
    expect(looksLikeNewDevice('Retroid Pocket 6 launch date announced', devices)).toBe(false);
    expect(looksLikeNewDevice('AYANEO 发布 全新掌机 Pocket Z', devices)).toBe(true);
  });
});

it('подпись AliExpress детерминирована', async () => {
  expect(await aliSign({ b: '2', a: '1' }, 'secret')).toMatch(/^[0-9A-F]{64}$/);
});
