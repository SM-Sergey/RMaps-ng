# RMaps-ng — модернизация под Android 16 (API 36)

Данный каталог является ПОЛНОЙ модернизированной копией проекта `RMaps-ng-master`,
адаптированной для сборки и работы на Android 16 (API 36) и новее. Исходный проект
(`RMaps-ng-master`) не изменялся.

## Ключевые параметры сборки

| Параметр | Значение |
|---|---|
| AGP (Android Gradle Plugin) | **8.10.1** |
| Gradle | **8.11.1** |
| compileSdk / targetSdk | **36** (Android 16) |
| minSdk | **24** (Android 7.0) |
| versionCode / versionName | **100100 / 0.10.1.0** |
| Модули | `mainActivity` (library, `com.sm.maps.applib`), `rMapsFree` (application, `com.sm.maps2`) |

## Система версий

Используется схема **MAJOR.MINOR.PATCH.BUILD** (продолжение нумерации автора проекта):

| Часть | Что означает | Пример |
|---|---|---|
| `MAJOR` | несовместимые изменения / крупные релизы | `0` |
| `MINOR` | новые возможности | `10` |
| `PATCH` | исправления | `1` |
| `BUILD` | номер сборки внутри патча | `0` |

Текущая версия: **`0.10.1.0`**.

`versionCode` вычисляется из `versionName`, чтобы гарантировать его монотонный рост:

```
versionCode = MAJOR * 1000000 + MINOR * 10000 + PATCH * 100 + BUILD
```

Пример: `0.10.1.0` → `0*1000000 + 10*10000 + 1*100 + 0` = **100100**.
Следующее исправление — `0.10.1.1` → `100101`, новые возможности — `0.10.2.0` → `100200`.

Менять нужно **оба** поля в `rMapsFree/build.gradle` (`versionCode` и `versionName`) по этой формуле.

### Почему AGP 8.10.1, а не 8.9.x

AGP 8.9.x поддерживает максимум API 35 (Android 15). Для `compileSdk 36` требуется AGP
**8.10.x** (первая стабильная ветка с поддержкой API 36; минимум Gradle 8.11.1). Поэтому
была выбрана пара **AGP 8.10.1 + Gradle 8.11.1** (Gradle 8.11.1 удовлетворяет минимальному
требованию AGP 8.10). Источник: официальные release notes AGP 8.10
(https://developer.android.com/build/releases/past-releases/agp-8-10-0-release-notes).

## Что было изменено и почему

### 1. Gradle / конфигурация сборки
- `settings.gradle`: добавлены `pluginManagement` и `dependencyResolutionManagement`
  (репозитории `google()` + `mavenCentral()`, режим `FAIL_ON_PROJECT_REPOS`), имя проекта
  `RMaps-ng`, подключены оба модуля.
- Корневой `build.gradle`: старый блок `buildscript` (AGP 3.5.3, jcenter) удалён; теперь
  используется блок `plugins` с `com.android.application` и `com.android.library` версии 8.10.1.
- `gradle.properties` (создан): `android.useAndroidX=true`, `android.enableJetifier=false`,
  `android.nonTransitiveRClass=true`, настройки JVM.
- `gradle/wrapper/gradle-wrapper.properties`: distributionUrl заменён на
  `gradle-8.11.1-bin.zip`.
- `mainActivity/build.gradle` и `rMapsFree/build.gradle`: переведены на блок `plugins`,
  добавлен `namespace`, `compileSdk 36`, `minSdk 24`, `targetSdk 36`; сохранены release
  buildType и lintOptions; удалён `buildToolsVersion` (AGP сам выбирает актуальную версию).
- Зависимости переведены на AndroidX:
  - `mainActivity`: `androidx.appcompat:appcompat:1.7.0`, `androidx.annotation:annotation:1.9.1`,
    `androidx.core:core:1.15.0`, `androidx.loader:loader:1.1.0`,
    `androidx.viewpager:viewpager:1.0.0` (добавлен для `ViewPager` в `geodata_activity.xml`).
  - `rMapsFree`: `project(':mainActivity')` + `androidx.appcompat:appcompat:1.7.0`.

### 2. Миграция исходников на AndroidX
Все вхождения `android.support.*` в `*.java`/`*.xml`/`*.gradle` заменены на
соответствующие классы AndroidX (21 файл):
- `android.support.v4.view.GestureDetectorCompat` → `androidx.core.view.GestureDetectorCompat`
- `android.support.v4.view.MotionEventCompat` → `androidx.core.view.MotionEventCompat`
- `android.support.v4.view.ScaleGestureDetectorCompat` → `androidx.core.view.ScaleGestureDetectorCompat`
- `android.support.v4.view.ViewConfigurationCompat` → `androidx.core.view.ViewConfigurationCompat`
- `android.support.v4.content.AsyncTaskLoader` → `androidx.loader.content.AsyncTaskLoader`
- `android.support.v4.content.Loader` → `androidx.loader.content.Loader`
- `android.support.v7.app.AppCompatActivity` → `androidx.appcompat.app.AppCompatActivity`
- `android.support.v7.app.AppCompatCallback` → `androidx.appcompat.app.AppCompatCallback`
- `android.support.v7.app.AppCompatDelegate` → `androidx.appcompat.app.AppCompatDelegate`
- `android.support.v7.view.ActionMode` → `androidx.appcompat.view.ActionMode`
- `android.support.annotation.Nullable` → `androidx.annotation.Nullable`
- `android.support.v4.view.ViewPager` (в `geodata_activity.xml`) →
  `androidx.viewpager.widget.ViewPager` (отдельная, корректная замена, а не наивная
  замена префикса).

`android.preference.*` НЕ трогались — это framework-классы, которые по-прежнему
компилируются на API 36 (они deprecated, но присутствуют). Миграция на
`androidx.preference` не выполнялась, чтобы не сломать `PreferenceActivity` /
`PreferenceManager`.

### 3. Манифесты
- Удалены `android:sharedUserId` и `android:sharedUserLabel` (атрибут удалён на API 30+;
  блокировал бы установку на Android 16).
- Удалён атрибут `package="..."` из `<manifest>` (AGP 8 запрещает; namespace теперь в
  `build.gradle`).
- Удалены `android:versionCode` / `android:versionName` (теперь задаются в `defaultConfig`).
- Каждому `<activity>`/`<service>`/`<provider>` добавлен `android:exported`:
  `true` для компонентов с `<intent-filter>` (MainActivity, TrackWriterService,
  MapDownloaderService) и для `SearchSuggestionsProvider`; `false` для всех остальных.
- `TrackWriterService` (процесс `:trackwriter`): добавлен `android:foregroundServiceType="location"`.
- `MapDownloaderService` (процесс `:mapdownloader`): добавлен `android:foregroundServiceType="dataSync"`.
- Разрешения:
  - удалено `WRITE_EXTERNAL_STORAGE`;
  - сохранены `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `INTERNET`,
    `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`;
  - добавлены `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`), `READ_MEDIA_IMAGES`,
    `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_DATA_SYNC`,
    `MANAGE_EXTERNAL_STORAGE` (с `xmlns:tools` и `tools:ignore="ScopedStorage"`).
- На `<application>` добавлены `android:usesCleartextTraffic="true"` (легаси-онлайн-серверы
  тайлов могут работать по http) и `android:allowBackup="true"`; сохранён `android:largeHeap`.

**Почему `MANAGE_EXTERNAL_STORAGE`:** приложение содержит собственный файловый менеджер
(`org.openintents`) и обходит произвольное хранилище через `java.io.File`, чтобы открывать
файлы карт. Для sideload-приложения `MANAGE_EXTERNAL_STORAGE` — прагматичный выбор
(см. «Ограничения» ниже).

### 4. Темы и ресурсы
- `res/values/themes.xml` уже использовал `@style/Theme.AppCompat` в качестве родителя для
  `AppTheme` и `AppThemeTitle` — изменения НЕ потребовались (все activity-темы наследуются
  от `Theme.AppCompat`).
- `res/values/styles.xml` содержит только текстовые стили (без родительских тем) — изменений нет.
- Все layout/menu, использующие атрибуты с префиксом `app:`, уже объявляют
  `xmlns:app="http://schemas.android.com/apk/res-auto"` — изменений нет.

### 5. API-фиксы
- `org.apache.http` / `DefaultHttpClient` в проекте НЕ найдены — замены не потребовались.
- `TileProviderInet.java` (сетевая загрузка тайлов) уже использует `java.net.URL` /
  `java.net.HttpURLConnection` — подтверждено, изменений нет.
- AIDL-файлы (`IRemoteService`, `IDownloaderCallback`, `ITrackWriterCallback`) — простые
  интерфейсы без ссылок на `android.support`, совместимы с AGP 8 — изменений нет.
- `AsyncTask`, `Activity.onActivityResult`, `Cursor`, gesture detectors,
  `android.database.sqlite`, `BitmapFactory` оставлены без изменений (компилируются на API 36).

### 6. Прочее
- Удалены устаревшие IntelliJ-артефакты `*.iml` (RMaps.Free.iml, mainActivity.iml,
  rMapsFree.iml), ссылавшиеся на старый SDK и `com.android.support`; Android Studio
  пересоздаёт их при импорте/синхронизации.

## Как собрать

### Android Studio (рекомендуется)
1. Установите Android Studio **Ladybug (2024.2.1) или новее** (лучше Meerkat), JDK 17+.
2. Установите через SDK Manager: **SDK Platform 36** (Android 16) и Build Tools 36.x.
3. Откройте папку проекта (`RMaps-ng-android16`) как проект, дождитесь синхронизации Gradle.
4. Выберите модуль **`rMapsFree`** и запустите сборку (Build > Make Project или
   Build APK).

### Командная строка
- Требуется JDK 17+.
- `gradlew.bat assembleDebug` (или `assembleRelease`) из корня проекта.
- Используются версии AGP 8.10.1 и Gradle 8.11.1 (указаны выше).

## Проверка сборки (выполнена)

Проект скомпилирован и собран в этой среде:

- Android SDK 36 (platform + build-tools 36.0.0) + **AGP 8.10.1 + Gradle 8.11.1 + JDK 22**;
- `:rMapsFree:assembleDebug` → **BUILD SUCCESSFUL**;
- APK: `rMapsFree/build/outputs/apk/debug/rMapsFree-debug.apk` (~4.9 МБ).

В ходе сборки были устранены следующие проблемы миграции:

1. **UTF-8 BOM** в 18 `.java`-файлах (был добавлен скриптом find/replace) — убран,
   т.к. javac выдаёт `illegal character: '\ufeff'`.
2. **`Notification.setLatestEventInfo()`** (удалён в API 23) — заменён на
   `Notification.Builder` в `MapDownloaderService` и `TrackWriterService`.
3. **Генерация AIDL** не запускалась — включена явно через `buildFeatures { aidl = true }`
   (без этого `IRemoteService`/`ITrackWriterCallback`/`IDownloaderCallback` не находились).
4. **Запрос runtime-разрешений** — реализован в `MainActivity` (геолокация, уведомления,
   «доступ ко всем файлам»); вызовы `LocationManager` защищены от `SecurityException`.
5. **Устаревший `GpsStatus` API** — `LocationManager.getGpsStatus()` / `removeGpsStatusListener()`
   на новых прошивках бросают `UnsupportedOperationException` («use GnssStatus APIs instead»).
   В `IndicatorManager` эти вызовы обёрнуты в `try/catch` (показатели спутников просто не
   обновляются, приложение не падает). Выявлено при запуске на реальном устройстве (WSA).

Остались только безвредные предупреждения (source/target 8 устарел, deprecated API) и
следующие замечания:

1. **Gradle wrapper JAR** — `gradle/wrapper/gradle-wrapper.jar` остался от Gradle 5.4.1;
   сборка выше выполнялась напрямую через Gradle 8.11.1 (минуя wrapper). Для запуска через
   `gradlew` перегенерируйте wrapper (`gradle wrapper --gradle-version 8.11.1`) или откройте
   проект в Android Studio.
2. **`proguard-rules.txt`** — файл отсутствует, но упомянут в release buildType; пока
   `minifyEnabled false` это не критично.
3. **Foreground-сервисы** — код вызывает `startForeground(int, Notification)` через рефлексию;
   работает, но в перспективе лучше перейти на 3-аргументный вариант с `foregroundServiceType`.
4. **Edge-to-edge** — на targetSdk 35+ могут потребоваться insets для кастомных вью.
5. **`MANAGE_EXTERNAL_STORAGE`** — выдаётся через системный экран «Доступ ко всем файлам»
   (в приложение встроен диалог с кнопкой «Открыть настройки»).

## Запрос runtime-разрешений (реализовано в `MainActivity`)

При первом запуске `MainActivity` запрашивает:

- `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION` — для GPS/определения местоположения;
- `POST_NOTIFICATIONS` (API 33+) — для уведомлений фоновых сервисов.

После выдачи разрешения на местоположение повторно запускается определение позиции
(`onRequestPermissionsResult` → `getBestProvider()` / `setLastKnownLocation()`).

Для **доступа ко всем файлам** (`MANAGE_EXTERNAL_STORAGE`, API 30+) приложение показывает
диалог с кнопкой «Открыть настройки», ведущей на системный экран
`ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`. Вызовы `LocationManager` без разрешения
больше не приводят к `SecurityException` (добавлены проверки/`try-catch`).

## Ограничения и примечания по доступу к файлам

- **`MANAGE_EXTERNAL_STORAGE`** требует особого разрешения: пользователь должен вручную
  включить его в **Настройки → Приложения → RMaps → «Доступ ко всем файлам»** (или через
  `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`). Это разрешение не выдаётся обычным
  runtime-диалогом.
- Для публикации в **Google Play** доступ к файлам следует в итоге перевести на
  **Storage Access Framework (SAF)** / `MediaStore`, так как `MANAGE_EXTERNAL_STORAGE`
  ограничен политиками Play (Play Console). Для sideload-распространения текущий подход
  приемлем.

## Статическая проверка (результаты)

- `android.support` (включая `com.android.support`) в `*.java`/`*.xml`/`*.gradle`: **0**
  (во всех файлах проекта: **0**).
- `sharedUserId` / `sharedUserLabel`: **0**.
- `org.apache.http` / `DefaultHttpClient`: **0**.
- `WRITE_EXTERNAL_STORAGE`: **0**.
- Атрибут `package=` в обоих манифестах: **0** (удалён).
- Каждый `<activity>`/`<service>`/`<provider>` в манифесте `rMapsFree` имеет
  `android:exported` (25 компонентов); в манифесте `mainActivity` компонентов нет.
- `android.preference.*` сохранены (59 вхождений, как и ожидалось).
- `jcenter` в проекте: **0**.
