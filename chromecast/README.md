# JW Video — Chromecast with Google TV (Android TV)

Нативное Android TV / Google TV приложение (Kotlin + Jetpack Compose + AndroidX Media3 ExoPlayer) для онлайн-стриминга свободнодоступной видеотеки на **Chromecast with Google TV (HD / 4K)** с управлением белым пультом Google TV.

## Возможности (100% паритет с версией для Tizen)
- **Исключительно стриминг**: потоковое воспроизведение через Media3 ExoPlayer без скачивания файлов на устройство.
- **Полный каталог**: Избранное, Новые видео, все категории и вложенные разделы, «Начать просмотр», «Воспроизвести все», «В случайном порядке», «Смотреть все» и пагинация («Загрузить ещё»).
- **Плеер для пульта Google TV**: Play/Pause, перемотка `-5с` / `+15с` и по шкале времени (`-10с` / `+10с`), предыдущее/следующее видео, автопереход по очереди, отключение звука, WebVTT-субтитры, скорость (`0.75×`–`2×`), качество (`Авто`, `720p`, `480p`, `360p`, `240p`), переключение языка конкретного видео с сохранением позиции и переключение языка всего каталога.
- **Надёжность для Google Play TV Review**: декларация `android.software.leanback` (`required="true"`), `touchscreen` (`required="false"`), баннер `320×180`, чёткий D-Pad фокус без утечки фокуса за пределы модалок/плеера, пошаговый `Back`, отслеживание сети и диалог подтверждения выхода.

## Нативный Gradle и шорткат-раннеры (как в BibleReader)

### Через Gradle напрямую (`chromecast/`):
```bash
./gradlew publishReleaseWithBump                   # Автоинкремент patch + release notes + AAB + деплой в alpha + dist/ + git tag
./gradlew publishReleaseWithBump -Pbump=minor      # Автоинкремент minor и публикация в alpha
./gradlew publishReleaseWithBump -Ptrack=internal  # Автоинкремент patch и публикация в internal
./gradlew publishReleaseBundle                     # Публикация текущей версии без инкремента version.properties
./gradlew playStatus                               # Live-статус всех треков и загруженных AAB через Google Play API
./gradlew printVersion                             # Текущая версия из version.properties
./gradlew bumpVersionPatch                         # Поднять patch-версию (и versionCode)
./gradlew bumpVersionMinor                         # Поднять minor-версию (и versionCode)
./gradlew bumpVersionMajor                         # Поднять major-версию (и versionCode)
./gradlew generateReleaseNotes                     # Экспорт заметок из CHANGELOG.txt (до 500 символов)
./gradlew runTvEmulator                            # Запустить приложение в эмуляторе Google TV / Android TV
```

### Через shell-раннеры (`chromecast/`):
```bash
./scripts/run_tv_emulator.sh                       # Собрать debug APK и запустить на Google TV / Android TV эмуляторе
./upload_GPConsole.sh                              # Автоинкремент patch + загрузка в alpha и internal
./upload_GPConsole.sh --status                     # Проверка live-статуса в Google Play Console
./upload_GPConsole.sh --track=internal             # Публикация только в указанный трек (alpha / internal / beta / production)
./upload_GPConsole.sh --promote-to=beta            # Продвижение релиза из alpha в beta
./upload_GPConsole.sh --no-bump                    # Публикация без инкремента версии (alpha + internal)
./upload_GPConsole.sh --no-tag                     # Публикация без создания git-тега
./run_tests.sh --unit --open                       # Юнит-тесты Kotlin + проверки релиза + HTML-отчет
./scripts/build_apk.sh debug                       # Сборка debug APK -> dist/JWVideo-debug.apk
./scripts/build_apk.sh release                     # Сборка подписанных AAB + APK -> dist/
```

### Хранилище секретов macOS Keychain (`scripts/secrets.sh`):
```bash
../scripts/secrets.sh status                       # Проверить секреты в связке ключей pl.sergiuszmalcew.jwvideo
../scripts/secrets.sh import-local                 # Импортировать keystore + ключ Google Play в macOS Keychain
```

### Дополнительные npm-команды раннера:
```bash
npm test                                           # JVM-тесты Kotlin + проверки релиза Google Play
npm run play:status                                # Статус Google Play Console
npm run play:publish                               # Релиз в Google Play с автоинкрементом
npm run tv:connect -- 192.168.1.60                 # Подключиться к Chromecast по ADB
npm run tv:deploy -- 192.168.1.60                  # Собрать, установить и запустить на Chromecast
npm run tv:emulator                                # Запустить в эмуляторе Google TV / Android TV
npm run store:prepare                              # Проверить ассеты/манифест и собрать релиз .aab/.apk
```

## Подготовка к публикации в Google Play Store
- [CHANGELOG.txt](CHANGELOG.txt) — источник заметок о выпуске `[ru]` / `[en]` для Google Play
- [version.properties](version.properties) — единый источник версии (`VERSION_MAJOR/MINOR/PATCH`, `VERSION_CODE`, `RELEASE_DATE`)
- [store/DEPLOY_AND_PUBLISH.md](store/DEPLOY_AND_PUBLISH.md) — Developer Mode на Chromecast, ADB-деплой, keystore и публикация Android TV в Google Play Console
- [store/metadata.md](store/metadata.md) — описания на RU / EN / UK и ответы для Data Safety / Content Rating
- [store/privacy-policy.md](store/privacy-policy.md) — политика конфиденциальности
- `store/icons/` — `app-icon-512x512.png`, `feature-graphic-1024x500.png`, `tv-banner-1280x720.png`
- `store/screenshots/` — 4 скриншота `1920×1080` JPG
