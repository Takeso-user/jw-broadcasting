# JW Video — Smart TV & Chromecast

Минималистичное TV-приложение для онлайн-стриминга свободнодоступной видеотеки на большом экране без авторизации и скачивания файлов.

## Платформы

- **[tizen/](tizen/README.md)** — веб-приложение для **Samsung Smart TV (Tizen 5.5+)** с упаковкой в `.wgt`, эмулятором 51" ТВ, деплоем через `sdb`/`tizen` и публикацией в Samsung Apps TV Seller Office.
- **[chromecast/](chromecast/README.md)** — нативное приложение для **Chromecast with Google TV / Android TV** (Kotlin + Jetpack Compose + Media3 ExoPlayer) со сборкой `.aab`/`.apk`, деплоем по ADB и публикацией в Google Play Console (Android TV).

## Быстрый старт

### Samsung Smart TV (Tizen)
```bash
cd tizen
npm test
npm start
```

### Chromecast with Google TV (Android TV)
```bash
cd chromecast
npm test
npm run store:prepare
npm run tv:deploy -- <CHROMECAST_IP>
```
