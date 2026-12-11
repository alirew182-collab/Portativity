// Сопоставление объявлений с моделью: правила + (опционально) эмбеддинги bge-m3 через Workers AI.
export interface DeviceLite { id: string; n: { en: string; ru?: string; zh?: string }; brand: string; aliases?: string[] }

const ACCESSORY = [
  // ru
  'чехол', 'чехла', 'стекло', 'плёнка', 'пленка', 'стик', 'стики', 'накладк', 'док-станц', 'докстанц', 'коробка', 'коробку', 'запчаст', 'на запчасти', 'не работает', 'шлейф', 'дисплей для', 'аккумулятор для', 'кейс', 'сумка', 'подставка', 'зарядка для', 'копия', 'реплика',
  // en
  'case', 'cover', 'screen protector', 'tempered glass', 'protector', 'film', 'thumbstick', 'joystick replacement', 'grip', 'dock', 'stand', 'box only', 'empty box', 'for parts', 'parts only', 'broken', 'skin', 'sticker', 'charger', 'replacement', 'bag', 'pouch', 'replica', 'shell',
  // zh
  '保护壳', '保护套', '钢化膜', '贴膜', '摇杆帽', '摇杆', '底座', '包装盒', '空盒', '配件', '维修', '拆机', '收纳包', '外壳', '充电器', '仿品', '高仿',
];
const USED = ['б/у', 'бу ', 'used', 'pre-owned', 'refurbished', 'восстановлен', '二手', '闲置', '95新', '9成新', '中古'];

/** Нормализация: нижний регистр, разрыв на границах букв/цифр/иероглифов. */
export function normalize(s: string): string[] {
  return s
    .toLowerCase()
    .replace(/[™®©]/g, '')
    .replace(/([a-zа-яё])(\d)/g, '$1 $2')
    .replace(/(\d)([a-zа-яё])/g, '$1 $2')
    .replace(/([一-鿿])([a-z0-9])/g, '$1 $2')
    .replace(/([a-z0-9])([一-鿿])/g, '$1 $2')
    .split(/[^a-zа-яё0-9一-鿿+]+/)
    .filter(Boolean);
}

const STOP = new Set(['nintendo', 'sony', 'asus', 'lenovo', 'valve', 'msi', 'acer', 'ayn', 'retroid', 'anbernic', 'ayaneo', 'miyoo', 'trimui', 'powkiddy', 'logitech', 'playstation', 'rog', 'xbox', 'gpd', 'onexplayer', 'analogue', 'modretro', 'panic', 'new']);

/** Фразы-ключи модели: имя без бренда + дополнительные алиасы. */
export function phrases(d: DeviceLite): string[][] {
  const base = d.n.en.replace(/\(.*?\)/g, '');
  const full = normalize(base);
  let toks = full.filter((t) => !STOP.has(t));
  if (toks.length < 2 || toks.every((t) => /^\d+$/.test(t))) toks = full; // «AYANEO 3», «Analogue Pocket» — без бренда слишком общо
  const list = [toks, ...(d.aliases ?? []).map(normalize)];
  if (d.n.zh) list.push(normalize(d.n.zh).filter((t) => !STOP.has(t)));
  return list.filter((p) => p.length);
}

function containsSeq(hay: string[], needle: string[]): boolean {
  outer: for (let i = 0; i + needle.length <= hay.length; i++) {
    for (let j = 0; j < needle.length; j++) if (hay[i + j] !== needle[j]) continue outer;
    return true;
  }
  return false;
}

export interface MatchResult { deviceId: string | null; confidence: number; condition: 'new' | 'used'; reason: string }

export function ruleMatch(title: string, devices: DeviceLite[]): MatchResult {
  const low = ' ' + title.toLowerCase() + ' ';
  const condition = USED.some((u) => low.includes(u)) ? 'used' : 'new';
  const acc = ACCESSORY.find((a) => low.includes(a));
  if (acc) return { deviceId: null, confidence: 0, condition, reason: `accessory:${acc}` };
  const toks = normalize(title);
  let best: { id: string; len: number; spec: number } | null = null;
  let tie = false;
  for (const d of devices) {
    for (const p of phrases(d)) {
      if (!containsSeq(toks, p)) continue;
      const spec = p.filter((t) => !STOP.has(t)).length * 10 + p.length; // специфичность: значимые токены важнее брендов
      if (!best || spec > best.spec) { best = { id: d.id, len: p.length, spec }; tie = false; }
      else if (spec === best.spec && best.id !== d.id) tie = true;
    }
  }
  if (!best) return { deviceId: null, confidence: 0, condition, reason: 'no-model' };
  // Уверенность: длина совпавшей фразы относительно длины заголовка + штраф за ничью.
  const coverage = Math.min(1, (best.len + 2) / Math.max(4, toks.length * 0.6));
  const conf = Math.max(0, Math.min(1, 0.7 + 0.3 * coverage - (tie ? 0.4 : 0)));
  return { deviceId: best.id, confidence: +conf.toFixed(2), condition, reason: tie ? 'tie' : 'phrase' };
}

export const cosine = (a: number[], b: number[]) => {
  let d = 0, na = 0, nb = 0;
  for (let i = 0; i < a.length; i++) { d += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]; }
  return d / Math.sqrt(na * nb || 1);
};

/** Итоговая уверенность: правила + эмбеддинги (если доступен Workers AI). */
export async function match(title: string, devices: DeviceLite[], ai?: Ai): Promise<MatchResult> {
  const r = ruleMatch(title, devices);
  if (!r.deviceId || !ai) return r;
  try {
    const dev = devices.find((d) => d.id === r.deviceId)!;
    const out = (await ai.run('@cf/baai/bge-m3' as any, { text: [title, `${dev.brand} ${dev.n.en}`] })) as unknown as { data: number[][] };
    const sim = cosine(out.data[0], out.data[1]);
    return { ...r, confidence: +(0.6 * r.confidence + 0.4 * Math.max(0, sim)).toFixed(2), reason: r.reason + '+emb' };
  } catch {
    return r;
  }
}
export const SHOW_THRESHOLD = 0.75;
