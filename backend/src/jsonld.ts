// Разбор schema.org Product/Offer из HTML и проверка robots.txt.
export interface Offer { name?: string; price: number; currency: string; inStock: boolean; condition: 'new' | 'used' | 'refurbished'; seller?: string; rating?: number; url?: string }

export function parseJsonLd(html: string): Offer[] {
  const out: Offer[] = [];
  for (const m of html.matchAll(/<script[^>]+type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)) {
    let data: any;
    try { data = JSON.parse(m[1].trim()); } catch { continue; }
    const nodes: any[] = [];
    const walk = (x: any) => {
      if (!x || typeof x !== 'object') return;
      if (Array.isArray(x)) return x.forEach(walk);
      if (x['@graph']) walk(x['@graph']);
      const t = x['@type'];
      if (t === 'Product' || (Array.isArray(t) && t.includes('Product'))) nodes.push(x);
    };
    walk(data);
    for (const p of nodes) {
      const offers = Array.isArray(p.offers) ? p.offers : p.offers?.offers ?? (p.offers ? [p.offers] : []);
      for (const o of offers) {
        const price = parseFloat(String(o.price ?? o.lowPrice ?? '').replace(/\s/g, '').replace(',', '.'));
        if (!isFinite(price) || price <= 0) continue;
        const cond = String(o.itemCondition ?? '').toLowerCase();
        out.push({
          name: p.name,
          price,
          currency: o.priceCurrency ?? 'KZT',
          inStock: !/outofstock|soldout|discontinued/i.test(String(o.availability ?? '')),
          condition: cond.includes('used') ? 'used' : cond.includes('refurb') ? 'refurbished' : 'new',
          seller: o.seller?.name,
          rating: p.aggregateRating?.ratingValue ? parseFloat(p.aggregateRating.ratingValue) : undefined,
          url: o.url,
        });
      }
    }
  }
  return out;
}

/** Минимальный парсер robots.txt: группа для нашего UA или '*', самое длинное совпадение Allow/Disallow. */
export function robotsAllows(robots: string, path: string, ua = 'portativbot'): boolean {
  const groups: { agents: string[]; rules: { allow: boolean; p: string }[] }[] = [];
  let cur: (typeof groups)[number] | null = null;
  let lastWasAgent = false;
  for (const raw of robots.split(/\r?\n/)) {
    const line = raw.replace(/#.*/, '').trim();
    const m = line.match(/^([a-z-]+)\s*:\s*(.*)$/i);
    if (!m) continue;
    const k = m[1].toLowerCase(), v = m[2].trim();
    if (k === 'user-agent') {
      if (!cur || !lastWasAgent) { cur = { agents: [], rules: [] }; groups.push(cur); }
      cur.agents.push(v.toLowerCase());
      lastWasAgent = true;
    } else if (cur && (k === 'allow' || k === 'disallow')) {
      if (v || k === 'allow') cur.rules.push({ allow: k === 'allow', p: v });
      lastWasAgent = false;
    } else lastWasAgent = false;
  }
  const g = groups.find((x) => x.agents.some((a) => a !== '*' && ua.includes(a))) ?? groups.find((x) => x.agents.includes('*'));
  if (!g) return true;
  let best: { allow: boolean; len: number } = { allow: true, len: -1 };
  for (const r of g.rules) {
    const rx = new RegExp('^' + r.p.replace(/[.+?^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '.*').replace(/\\\$$/, '$'));
    if (rx.test(path) && r.p.length > best.len) best = { allow: r.allow, len: r.p.length };
  }
  return best.allow;
}
