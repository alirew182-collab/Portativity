// Официальные/партнёрские API. Работают только при наличии ключей в секретах Worker.
import type { Env } from './util';
export interface RawOffer { storeId: string; title: string; url: string; price: number; currency: string; condition: string; inStock: boolean; seller?: string; rating?: number }

export async function bestBuy(env: Env, query: string): Promise<RawOffer[]> {
  if (!env.BESTBUY_KEY) return [];
  const terms = query.split(/\s+/).map((w) => `search=${encodeURIComponent(w)}`).join('&');
  const u = `https://api.bestbuy.com/v1/products(${terms})?apiKey=${env.BESTBUY_KEY}&format=json&pageSize=10&show=name,salePrice,url,onlineAvailability,condition,customerReviewAverage`;
  const r = await fetch(u);
  if (!r.ok) return [];
  const j: any = await r.json();
  return (j.products ?? []).map((p: any) => ({ storeId: 'bestbuy', title: p.name, url: p.url, price: p.salePrice, currency: 'USD', condition: /used|refurb|open/i.test(p.condition ?? '') ? 'used' : 'new', inStock: !!p.onlineAvailability, rating: p.customerReviewAverage ?? undefined }));
}

let ebayToken: { v: string; exp: number } | null = null;
async function ebayAuth(env: Env): Promise<string | null> {
  if (!env.EBAY_CLIENT_ID || !env.EBAY_CLIENT_SECRET) return null;
  if (ebayToken && ebayToken.exp > Date.now()) return ebayToken.v;
  const r = await fetch('https://api.ebay.com/identity/v1/oauth2/token', {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded', authorization: 'Basic ' + btoa(`${env.EBAY_CLIENT_ID}:${env.EBAY_CLIENT_SECRET}`) },
    body: 'grant_type=client_credentials&scope=https%3A%2F%2Fapi.ebay.com%2Foauth%2Fapi_scope',
  });
  if (!r.ok) return null;
  const j: any = await r.json();
  ebayToken = { v: j.access_token, exp: Date.now() + (j.expires_in - 60) * 1000 };
  return ebayToken.v;
}

export async function ebay(env: Env, query: string): Promise<RawOffer[]> {
  const t = await ebayAuth(env);
  if (!t) return [];
  const u = `https://api.ebay.com/buy/browse/v1/item_summary/search?q=${encodeURIComponent(query)}&limit=30&filter=buyingOptions:{FIXED_PRICE}`;
  const r = await fetch(u, { headers: { authorization: `Bearer ${t}`, 'X-EBAY-C-MARKETPLACE-ID': 'EBAY_US' } });
  if (!r.ok) return [];
  const j: any = await r.json();
  return (j.itemSummaries ?? []).map((i: any) => ({ storeId: 'ebay', title: i.title, url: i.itemWebUrl, price: parseFloat(i.price?.value), currency: i.price?.currency ?? 'USD', condition: /new/i.test(i.condition ?? '') ? 'new' : 'used', inStock: true, seller: i.seller?.username, rating: i.seller?.feedbackPercentage ? parseFloat(i.seller.feedbackPercentage) / 20 : undefined }));
}

/** AliExpress Affiliate API (aliexpress.affiliate.product.query), подпись HMAC-SHA256. */
export async function aliSign(params: Record<string, string>, secret: string): Promise<string> {
  const base = Object.keys(params).sort().map((k) => k + params[k]).join('');
  const key = await crypto.subtle.importKey('raw', new TextEncoder().encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const sig = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(base));
  return [...new Uint8Array(sig)].map((b) => b.toString(16).padStart(2, '0')).join('').toUpperCase();
}
export async function aliexpress(env: Env, query: string): Promise<RawOffer[]> {
  if (!env.ALI_APP_KEY || !env.ALI_APP_SECRET) return [];
  const p: Record<string, string> = {
    app_key: env.ALI_APP_KEY, method: 'aliexpress.affiliate.product.query', sign_method: 'sha256', timestamp: String(Date.now()),
    keywords: query, target_currency: 'USD', target_language: 'EN', ship_to_country: 'KZ', page_size: '20', tracking_id: env.ALI_TRACKING_ID ?? '',
  };
  p.sign = await aliSign(p, env.ALI_APP_SECRET);
  const r = await fetch('https://api-sg.aliexpress.com/sync?' + new URLSearchParams(p));
  if (!r.ok) return [];
  const j: any = await r.json();
  const items = j?.aliexpress_affiliate_product_query_response?.resp_result?.result?.products?.product ?? [];
  return items.map((i: any) => ({ storeId: 'aliexpress', title: i.product_title, url: i.promotion_link ?? i.product_detail_url, price: parseFloat(i.target_sale_price), currency: i.target_sale_price_currency ?? 'USD', condition: 'new', inStock: true, seller: i.shop_name, rating: i.evaluate_rate ? parseFloat(i.evaluate_rate) / 20 : undefined }));
}
