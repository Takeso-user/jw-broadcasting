# JW Video — Chromecast with Google TV (Android TV)

Нативное Android TV / Google TV приложение (Kotlin + Jetpack Compose + AndroidX Media3 ExoPlayer) для онлайн-стриминга свободнодоступной видеотеки на **Chromecast with Google TV (HD / 4K)** с управлением белым пультом Google TV.

## Возможности (100% паритет с версией для Tizen)
- **Исключительно стриминг**: потоковое воспроизведение через Media3 ExoPlayer без скачивания файлов на устройство.
- **Полный каталог**: Избранное, Новые видео, все категории и вложенные разделы, «Начать просмотр», «Воспроизвести все», «В случайном порядке», «Смотреть все» и пагинация («Загрузить ещё»).
- **Плеер для пульта Google TV**: Play/Pause, перемотка `-5с` / `+15с` и по шкале времени (`-10с` / `+10с`), предыдущее/следующее видео, автопереход по очереди, отключение звука, WebVTT-субтитры, скорость (`0.75×`–`2×`), качество (`Авто`, `720p`, `480p`, `360p`, `240p`), переключение языка конкретного видео с сохранением позиции и переключение языка всего каталога.
- **Надёжность для Google Play TV Review**: декларация `android.software.leanback` (`required="true"`), `touchscreen` (`required="false"`), баннер `320×180`, чёткий D-Pad фокус без утечки фокуса за пределы модалок/плеера, пошаговый `Back`, отслеживание сети и диалог подтверждения выхода.

## Команды раннера
```bash
npm test                                    # JVM-тесты Kotlin + проверки релиза Google Play
npm run keystore:init                       # создать локальный upload keystore (JKS)
npm run build:debug                         # собрать debug APK -> dist/JWVideo-debug.apk
npm run build:release                       # собрать подписанные .aab и .apk в dist/
npm run tv:connect -- 192.168.1.60          # подключиться к Chromecast по ADB
npm run tv:deploy -- 192.168.1.60           # собрать, установить и запустить на Chromecast
npm run store:prepare                       # проверить ассеты/манифест и собрать релиз .aab/.apk
npm run store:open                          # открыть Google Play Console
```

## Подготовка к публикации в Google Play Store
- [store/DEPLOY_AND_PUBLISH.md](store/DEPLOY_AND_PUBLISH.md) — Developer Mode на Chromecast, ADB-деплой, keystore и публикация Android TV в Google Play Console
- [store/metadata.md](store/metadata.md) — описания на RU / EN / UK и ответы для Data Safety / Content Rating
- [store/privacy-policy.md](store/privacy-policy.md) — политика конфиденциальности
- `store/icons/` — `app-icon-512x512.png`, `feature-graphic-1024x500.png`, `tv-banner-1280x720.png`
- `store/screenshots/` — 4 скриншота `1920×1080` JPG
