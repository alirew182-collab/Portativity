// Цена «под ключ» для Казахстана. Правила — в конфиге, с источником и датой проверки.
export const KZ_CUSTOMS = {
  dutyFreeEur: 200,
  dutyFreeKg: 31,
  dutyRate: 0.15,
  dutyMinEurPerKg: 2,
  vatRate: 0,
  source: 'Решение Совета ЕЭК № 107 от 20.12.2017 (нормы с 01.01.2020): товары для личного пользования, доставляемые перевозчиком, — без пошлин до 200 € и 31 кг на отправление; сверх — 15 %, но не менее 2 € за кг превышения.',
  verifyUrl: 'https://kgd.gov.kz/',
  checked: '2026-12-11',
  approximate: true,
};
export const SHIPPING_USD_PER_KG: Record<string, number> = { KZ: 0, RU: 6, CN: 8, US: 15, DE: 14, GB: 15, FR: 14, IT: 14, ES: 14, AT: 14, JP: 16, KR: 14, SG: 14, AE: 12, TR: 10, IN: 12 };
export const PROXY_DEFAULT = { pct: 0.08, fixedUsd: 3 };

export interface LandedInput {
  priceKzt: number; storeCountry: string; needsProxy: boolean; weightKg: number;
  eurKzt: number; usdKzt: number;
  shippingKzt?: number; proxyPct?: number; proxyFixedKzt?: number;
}
export interface Landed { item: number; shipping: number; proxy: number; duty: number; vat: number; total: number }

export function landedKz(i: LandedInput): Landed {
  const domestic = i.storeCountry === 'KZ';
  const kg = Math.max(1, Math.ceil(i.weightKg + 0.3)); // + упаковка
  const shipping = domestic ? 0 : i.shippingKzt ?? (SHIPPING_USD_PER_KG[i.storeCountry] ?? 15) * kg * i.usdKzt;
  const proxy = i.needsProxy ? i.priceKzt * (i.proxyPct ?? PROXY_DEFAULT.pct) + (i.proxyFixedKzt ?? PROXY_DEFAULT.fixedUsd * i.usdKzt) : 0;
  let duty = 0;
  if (!domestic) {
    const valueEur = i.priceKzt / i.eurKzt;
    const overEur = Math.max(0, valueEur - KZ_CUSTOMS.dutyFreeEur);
    const overKg = Math.max(0, i.weightKg - KZ_CUSTOMS.dutyFreeKg);
    const byValue = overEur * KZ_CUSTOMS.dutyRate;
    const byKg = overKg * KZ_CUSTOMS.dutyMinEurPerKg;
    duty = Math.max(byValue, byKg) * i.eurKzt;
  }
  const vat = domestic ? 0 : (i.priceKzt + shipping) * KZ_CUSTOMS.vatRate;
  const r = (x: number) => Math.round(x);
  const total = i.priceKzt + shipping + proxy + duty + vat;
  return { item: r(i.priceKzt), shipping: r(shipping), proxy: r(proxy), duty: r(duty), vat: r(vat), total: r(total) };
}
