// Генерирует seed.sql из общих данных репозитория (data/*.json)
import { readFileSync, writeFileSync } from 'node:fs';
const root = new URL('../../data/', import.meta.url);
const q = (s) => "'" + String(s).replaceAll("'", "''") + "'";
const now = new Date().toISOString();
const dev = JSON.parse(readFileSync(new URL('devices.json', root)));
const st = JSON.parse(readFileSync(new URL('stores.json', root)));
const out = [];
for (const d of dev.devices) out.push(`INSERT OR REPLACE INTO devices(id,json,status,updated_at) VALUES(${q(d.id)},${q(JSON.stringify(d))},'confirmed',${q(now)});`);
for (const s of st.stores) out.push(`INSERT OR REPLACE INTO stores(id,json) VALUES(${q(s.id)},${q(JSON.stringify(s))});`);
out.push(`INSERT OR REPLACE INTO meta(key,value) VALUES('devices_at',${q(now)});`);
writeFileSync(new URL('../seed.sql', import.meta.url), out.join('\n') + '\n');
console.log(`seed.sql: ${dev.devices.length} devices, ${st.stores.length} stores`);
