# PORTATIV — план (живой документ)

## Решения
- **Приложение**: один модуль `:app`, пакеты по Clean Architecture (`data` / `domain` / `ui`), MVVM, Hilt (KSP), Room, DataStore, Retrofit + kotlinx.serialization, Coil 3, WorkManager, Glance, Lottie, свои Canvas-графики (меньше зависимостей, чем Vico).
- **Сборка**: AGP 9.5.3 (builtInKotlin=false), Gradle 9.9.4, Kotlin 2.4.21, compileSdk/targetSdk 37 (Android 17), minSdk 26.
- **Бэкенд**: Cloudflare Workers + D1 + Cron Triggers + Workers AI. Причина: бесплатный тариф (100k запросов/день, 5 ГБ D1, cron бесплатно), нет «засыпания» как у бесплатного Supabase, Workers AI даёт открытые модели (bge-m3, Qwen/Llama) бесплатно в пределах дневной квоты — замена платным LLM.
- **Единый источник данных**: `data/devices.json`, `data/stores.json`, `data/games.json`. Бэкенд сидирует D1 из них, приложение кладёт их в assets как офлайн-кэш первого запуска.
- **Мощность 1–10**: `power = clamp(round(10·√(perf/300)), 1, 10)`, где `perf` — относительный индекс GPU (Steam Deck = 100) по публичным 3DMark Wild Life Extreme / Time Spy и FPS из обзоров.
- **Тексты**: плюсы/минусы/«кому подходит» — коды-теги, переводятся ресурсами (ru/en/zh/kk). Никаких строк в коде.

## Схема D1
devices(id PK, json, status, updated_at) · drafts(id PK, title, source_url, lang, found_at, status='review')
offers(id PK, device_id, store_id, title, url, price, currency, price_kzt, condition, in_stock, seller, rating, confidence, seen_at)
price_history(device_id, store_id, day, min_kzt, median_kzt, PK(device_id,store_id,day))
rates(code PK, per_kzt, source, date) · news(id PK, title, url, source, lang, published_at, device_ids)
stores(id PK, json) · meta(key PK, value)

## Расписание (cron, UTC)
- `0 */6 * * *` цены (API-источники с ключами; JSON-LD у магазинов, где robots.txt разрешает)
- `30 2 * * *` курсы: НБ РК (RSS), ЦБ РФ (XML), ЕЦБ (XML); CNY/JPY/KRW/TRY/AED/INR — кросс-курс через НБ РК
- `15 * * * *` новости (RSS)
- `45 3 * * 1` автообнаружение новинок (по новостям, 3 языка) → drafts

## Методы доступа к магазинам
api (Best Buy Products, eBay Browse, AliExpress Affiliate, Amazon PA-API) → только с ключом в секретах Worker;
jsonld (schema.org Offer в HTML) → только при разрешении robots.txt и с паузой ≥ 3 с; link → только переход.
Taobao / Tmall / Pinduoduo / 1688 / Xianyu / Kaspi / Avito / Mercari и т.п. — link (защищены или запрещают сбор). Полный справочник — `data/stores.json`.

## Этапы
1 план ✔ · 2 модели+референсы · 3 бэкенд · 4 каталог · 5 приложение-ядро · 6 подбор/сравнение/график · 7 где купить/цены/уведомления · 8 новости/новинки · 9 полировка/виджет · 10 тесты/release
