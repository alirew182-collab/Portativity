import { blocks, tag, sha1, setMeta, type Env } from './util';
import { normalize, phrases, type DeviceLite } from './match';

export const FEEDS = [
  { url: 'https://liliputing.com/feed', source: 'Liliputing', lang: 'en' },
  { url: 'https://retrohandhelds.gg/feed/', source: 'Retro Handhelds', lang: 'en' },
  { url: 'https://www.gamingonlinux.com/article_rss.php', source: 'GamingOnLinux', lang: 'en' },
  { url: 'https://www.notebookcheck.net/News.152.100.html', source: 'Notebookcheck', lang: 'en' },
  { url: 'https://3dnews.ru/news/rss/', source: '3DNews', lang: 'ru' },
  { url: 'https://www.ixbt.com/export/news.rss', source: 'iXBT', lang: 'ru' },
  { url: 'https://www.ithome.com/rss/', source: 'IT之家', lang: 'zh' },
];
export const HANDHELD_WORDS = ['handheld', 'портатив', 'приставк', 'консол', '掌机', '游戏掌机', 'steam deck', 'switch', 'retroid', 'anbernic', 'ayaneo', 'ayn ', 'odin', 'miyoo', 'trimui', 'legion go', 'rog ally', 'xbox ally', 'claw', 'playstation portal'];

export interface NewsItem { title: string; url: string; publishedAt: string }
export function parseRss(xml: string): NewsItem[] {
  const items = blocks(xml, 'item');
  const entries = items.length ? items : blocks(xml, 'entry');
  return entries.map((it) => {
    const link = tag(it, 'link') || it.match(/<link[^>]+href=["']([^"']+)/)?.[1] || '';
    const pub = tag(it, 'pubDate') ?? tag(it, 'published') ?? tag(it, 'updated') ?? '';
    const d = new Date(pub);
    return { title: (tag(it, 'title') ?? '').replace(/<[^>]+>/g, ''), url: link.trim(), publishedAt: isNaN(+d) ? new Date().toISOString() : d.toISOString() };
  }).filter((x) => x.title && x.url.startsWith('http'));
}
export const isHandheldNews = (t: string) => { const l = t.toLowerCase(); return HANDHELD_WORDS.some((w) => l.includes(w)); };
export function devicesIn(title: string, devices: DeviceLite[]): string[] {
  const toks = normalize(title).join(' ');
  return devices.filter((d) => phrases(d).some((p) => (' ' + toks + ' ').includes(' ' + p.join(' ') + ' '))).map((d) => d.id);
}

export async function updateNews(env: Env, devices: DeviceLite[]) {
  let n = 0;
  for (const f of FEEDS) {
    try {
      const r = await fetch(f.url, { headers: { 'user-agent': env.USER_AGENT } });
      if (!r.ok) continue;
      const items = parseRss(await r.text()).filter((i) => isHandheldNews(i.title)).slice(0, 20);
      const stmts = [];
      for (const i of items) {
        stmts.push(env.DB.prepare('INSERT OR IGNORE INTO news(id,title,url,source,lang,published_at,device_ids) VALUES(?,?,?,?,?,?,?)')
          .bind(await sha1(i.url), i.title, i.url, f.source, f.lang, i.publishedAt, JSON.stringify(devicesIn(i.title, devices))));
      }
      if (stmts.length) { await env.DB.batch(stmts); n += stmts.length; }
    } catch { /* источник недоступен — пропускаем, следующий запуск через час */ }
  }
  await env.DB.prepare("DELETE FROM news WHERE published_at < datetime('now','-60 days')").run();
  await setMeta(env, 'news_at', new Date().toISOString());
  return n;
}

/** Автообнаружение: новости про портативки, где не найдено ни одной известной модели, но есть признаки анонса. */
const ANNOUNCE = ['announc', 'unveil', 'launch', 'pre-order', 'preorder', 'анонс', 'представил', 'выходит', 'предзаказ', '发布', '预售', '官宣', '曝光'];
export function looksLikeNewDevice(title: string, devices: DeviceLite[]): boolean {
  const l = title.toLowerCase();
  return isHandheldNews(title) && ANNOUNCE.some((w) => l.includes(w)) && devicesIn(title, devices).length === 0;
}
export async function discover(env: Env, devices: DeviceLite[]) {
  const { results } = await env.DB.prepare("SELECT title,url,lang FROM news WHERE published_at > datetime('now','-8 days')").all<{ title: string; url: string; lang: string }>();
  const stmts = [];
  for (const r of results) if (looksLikeNewDevice(r.title, devices)) stmts.push(env.DB.prepare('INSERT OR IGNORE INTO drafts(id,title,source_url,lang,found_at) VALUES(?,?,?,?,?)').bind(await sha1(r.url), r.title, r.url, r.lang, new Date().toISOString()));
  if (stmts.length) await env.DB.batch(stmts);
  await setMeta(env, 'discover_at', new Date().toISOString());
  return stmts.length;
}
