# RMaps-ng

Картографическое приложение для Android: офлайн-карты (`.sqlitedb`, `.mbtiles`), онлайн-карты,
точки (POI), запись и просмотр треков, измерение расстояний, офлайн-навигация.

Репозиторий содержит два направления:

| Папка | Что это |
|---|---|
| [`RMaps-ng/`](RMaps-ng/) | **Android-приложение**, текущая версия **1.00.0000** — Android 16 (API 36) и новее |
| [`web/`](web/) | **HTML-версия** — автономный `index.html` для просмотра карт и данных с локального диска, без интернета |

- Старая версия приложения для прежних версий Android сохранена в ветке **`old_android_support`**.
- Полный список добавленного относительно предыдущей версии — в [`CHANGELOG.md`](CHANGELOG.md).
- Приложение устанавливается как **rmaps2** (`com.sm.maps2`) и не заменяет ранее установленную RMaps-ng.

## Android-приложение (`RMaps-ng/`)

- **Android 16 (API 36)**, minSdk 24.
- AGP 8.10.1, Gradle 8.11.1, JDK 17+ (проверено на JDK 22), AndroidX.
- Сборка: `gradlew :rMapsFree:assembleDebug` → `RMaps-ng/rMapsFree/build/outputs/apk/debug/`.
- Перед сборкой задайте путь к SDK (`ANDROID_HOME` / `local.properties`) — `local.properties` в git не входит.

## HTML-версия (`web/`)

Откройте [`web/index.html`](web/index.html) двойным щелчком в любом современном браузере —
файл полностью автономен (Leaflet и SQLite-движок sql.js зашиты внутрь), интернет не нужен.
Подробнее — в [`web/README.md`](web/README.md).

## Лицензия

GPL-3.0 — см. [`RMaps-ng/LICENSE`](RMaps-ng/LICENSE).
