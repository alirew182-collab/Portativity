export interface Env {
  DB: D1Database;
  AI?: Ai;
  USER_AGENT: string;
  CRAWL_DELAY_MS: string;
  BESTBUY_KEY?: string;
  EBAY_CLIENT_ID?: string;
  EBAY_CLIENT_SECRET?: string;
  ALI_APP_KEY?: string;
  ALI_APP_SECRET?: string;
  ALI_TRACKING_ID?: string;
  ADMIN_TOKEN?: string;
}
export const json = (data: unknown, status = 200, maxAge = 300) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': `public, max-age=${maxAge}`, 'access-control-allow-origin': '*' },
  });
export const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
export const today = () => new Date().toISOString().slice(0, 10);
export const median = (xs: number[]) => {
  if (!xs.length) return 0;
  const s = [...xs].sort((a, b) => a - b);
  const m = s.length >> 1;
  return s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2;
};
export async function setMeta(env: Env, key: string, value: string) {
  await env.DB.prepare('INSERT OR REPLACE INTO meta(key,value) VALUES(?,?)').bind(key, value).run();
}
export async function sha1(s: string) {
  const b = await crypto.subtle.digest('SHA-1', new TextEncoder().encode(s));
  return [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, '0')).join('').slice(0, 16);
}
/** Простой извлекатель текста тега из XML (без DOM в Workers). */
export function tag(xml: string, name: string): string | null {
  const m = xml.match(new RegExp(`<${name}[^>]*>([\\s\\S]*?)</${name}>`, 'i'));
  if (!m) return null;
  return m[1].replace(/^<!\[CDATA\[|\]\]>$/g, '').trim();
}
export function blocks(xml: string, name: string): string[] {
  return [...xml.matchAll(new RegExp(`<${name}[\\s>][\\s\\S]*?</${name}>`, 'gi'))].map((m) => m[0]);
}
