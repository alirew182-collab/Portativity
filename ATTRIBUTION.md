# Лицензии и авторы

Все ресурсы ниже разрешают коммерческое использование.

## Шрифты
- Unbounded — The Unbounded Project Authors (Luke Prowse, Jean-Baptiste Morizot, Fátima Lázaro, Florian Runge), SIL Open Font License 1.1 (Google Fonts). Подмножество латиница + кириллица.
- Manrope — Mikhail Sharanda, SIL Open Font License 1.1 (Google Fonts). Подмножество латиница + кириллица.
- Китайский текст выводится системным шрифтом Noto CJK; в приложение он не встроен.

## Графика
- Иконки — Material Symbols / Material Icons (Google), Apache License 2.0, через `androidx.compose.material:material-icons-extended`.
- Силуэты консолей, иконка приложения, иконка уведомлений, анимации Lottie (`res/raw/empty.json`, `res/raw/success.json`) — сделаны для этого проекта, логотипы производителей не используются.

## Библиотеки приложения
AndroidX (Compose, Room, DataStore, Navigation, WorkManager, Glance, Browser, AppCompat, Splash), Dagger Hilt, Kotlin и kotlinx.serialization/coroutines, Retrofit, OkHttp, Coil 3, Lottie — Apache License 2.0.
Тесты: JUnit 4 (EPL 1.0), Robolectric (MIT), Roborazzi (Apache 2.0).

## Сервер
Cloudflare Workers, wrangler, @cloudflare/workers-types — Apache 2.0 / MIT; TypeScript — Apache 2.0; Vitest — MIT.
Модели Workers AI: `@cf/baai/bge-m3` (MIT) для сопоставления названий, `@cf/qwen/qwen2.5-coder-32b-instruct` (Apache 2.0) для разбора запроса «скажи словами» на сервере.

## Локальная модель
Qwen3-4B-Instruct-2507, квантизация Q4_K_M (unsloth), Apache License 2.0; запуск через llama-cpp-python (MIT). Использовалась для черновика китайского перевода; казахский перевод сделан вручную.

## Данные
- Курсы валют: Банк России (cbr.ru), Европейский центральный банк (ecb.europa.eu), Национальный банк РК (nationalbank.kz) — открытые публикации.
- Характеристики и цены устройств — из страниц производителей и обзоров, ссылки указаны у каждой модели в `data/devices.json` с датой проверки.

## Инструменты, использованные при разработке
Навыки для Claude Code: unslop (heydamir), ui-ux-pro-max (nextlevelbuilder), humanizer (blader) — применялись для проверки экранов и текстов; в приложение их код не входит.
