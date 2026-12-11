# PORTATIV

Гид по портативным игровым консолям: Android-приложение и облачный сбор цен.
Интерфейс на русском, английском, китайском (упрощённом) и казахском, цены в ₸ ₽ $ € ¥ ₩ ₺ AED ₹.

```mermaid
flowchart LR
  subgraph Phone["Android-приложение"]
    UI[Compose UI] --> VM[ViewModel] --> Repo[Repository]
    Repo --> Room[(Room-кэш)]
    Repo --> Seed[assets: devices / stores / games]
    Worker[WorkManager] --> Repo
    Worker --> Push[Уведомления о снижении цены]
  end
  subgraph CF["Cloudflare (бесплатный тариф)"]
    API[Worker: /devices /prices /deals /news /rates /stores /meta]
    Cron[Cron] --> Jobs[курсы · цены · новости · новинки]
    Jobs --> D1[(D1)]
    API --> D1
  end
  Repo -- HTTPS --> API
  Jobs -- RSS/XML --> Banks[НБ РК · ЦБ РФ · ЕЦБ]
  Jobs -- API с ключом --> Shops[Best Buy · eBay · AliExpress]
```

## Установить на телефон

1. Скопируйте `dist/Portativ-1.0.0.apk` на телефон (Android 8.0 и новее).
2. Откройте файл и разрешите установку из этого источника, когда телефон спросит.
3. Без сервера приложение работает на встроенном каталоге: 56 моделей, цены ≈ рекомендованные производителем.

## Собрать самому

```bash
./gradlew :app:assembleDebug            # отладочная сборка
./gradlew :app:testDebugUnitTest        # тесты логики и скриншот-тесты
./gradlew :app:assembleRelease          # подписанный release
```

Нужны JDK 21 и Android SDK (platform 37.2, build-tools 37.0.0); путь к SDK в `local.properties` (`sdk.dir=...`).
Подпись release берётся из переменных окружения `PORTATIV_KEYSTORE`, `PORTATIV_STORE_PASSWORD`, `PORTATIV_KEY_ALIAS`, `PORTATIV_KEY_PASSWORD` или из `keystore.properties` в корне. Оба варианта в git не попадают.
Адрес сервера задаётся при сборке: `PORTATIV_API=https://<ваш-worker>.workers.dev/ ./gradlew assembleRelease`.

Скриншоты экранов перезаписываются командой `./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true` (папка `docs/screenshots`).

## Развернуть сервер (бесплатно)

```bash
cd backend && npm install
npx wrangler login                       # вход в аккаунт Cloudflare (бесплатный)
npx wrangler d1 create portativ          # скопируйте database_id в wrangler.toml
npm run deploy                           # схема + каталог из data/*.json + выкладка
```

Локально без аккаунта: `npm run dev` (окружение `local`, без Workers AI). Тесты: `npm test`.

## Ключи API (необязательно)

Без ключей сервер собирает курсы валют и новости, а магазины открываются ссылками на поиск.
Ключи хранятся только в секретах Worker, в приложение они не попадают:

| Источник | Команда | Где получить |
|---|---|---|
| Best Buy | `npx wrangler secret put BESTBUY_KEY` | developer.bestbuy.com |
| eBay | `EBAY_CLIENT_ID`, `EBAY_CLIENT_SECRET` | developer.ebay.com |
| AliExpress | `ALI_APP_KEY`, `ALI_APP_SECRET`, `ALI_TRACKING_ID` | portals.aliexpress.com |
| Запуск задач вручную | `ADMIN_TOKEN` | любая длинная случайная строка |

Партнёрские ссылки выключены.

## Локальная модель для переводов

`tools/translate_llm.py` переводит строки интерфейса локально через llama.cpp (Qwen3-4B-Instruct, Apache-2.0):

```bash
pip install llama-cpp-python
LLM_GGUF=/путь/к/qwen3-4b-q4km.gguf python3 tools/translate_llm.py kk
python3 tools/gen_strings.py             # TSV -> res/values*/strings.xml
```

Все строки лежат в `tools/strings_src.tsv` (ru, en); правки для zh и kk в `tools/strings_zh.tsv` и `tools/strings_kk.tsv`.

## Где что лежит

- `app/` — приложение (Kotlin, Jetpack Compose, Hilt, Room, DataStore, Retrofit, Coil, WorkManager, Glance, Lottie)
- `backend/` — Cloudflare Worker, схема D1, тесты
- `data/` — каталог устройств, магазинов, игр и снимок курсов
- `docs/` — скриншоты
- `PLAN.md` — решения и план, `REPORT.md` — отчёт, `ATTRIBUTION.md` — лицензии
