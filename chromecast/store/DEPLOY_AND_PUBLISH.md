# Публикация и запуск JW Video на Chromecast with Google TV (белый пульт)

## 1. Подключение и установка по Wi-Fi (ADB) для проверки дома
На белом Chromecast with Google TV:
1. Откройте **Настройки (Settings)** → **Система (System)** → **О системе (About)**.
2. Нажмите **Сборка ОС Android TV (Android TV OS build)** **7 раз**, пока не появится сообщение «Вы стали разработчиком».
3. Вернитесь в **Настройки** → **Система** → **Для разработчиков (Developer options)** → включите **Отладка по USB / ADB (USB debugging)** и/или **Беспроводная отладка (Wireless debugging)**.
4. Узнайте IP-адрес Chromecast в **Настройки** → **Сеть и Интернет**.
5. На Mac выполните:
   ```bash
   cd chromecast
   npm run tv:deploy -- <IP_ВАШЕГО_CHROMECAST>
   ```
   При первом подключении подтвердите диалог «Разрешить отладку с этого компьютера» на экране ТВ с помощью белого пульта.

---

## 2. Генерация Upload Keystore и сборка подписанного релиза (`.aab`)
1. Создайте ключ подписи (сохраняется локально в `chromecast/keystore/`, добавлен в `.gitignore`):
   ```bash
   cd chromecast
   npm run keystore:init
   ```
2. Соберите подписанный Android App Bundle (`.aab`) для Google Play и `.apk` для проверки:
   ```bash
   npm run store:prepare
   ```
   Готовые файлы появятся в:
   - `chromecast/dist/JWVideo-release.aab` — загрузка в Google Play Console
   - `chromecast/dist/JWVideo-release.apk` — локальная проверка релизной сборки на Chromecast

---

## 3. Публикация в Google Play Console (Android TV / Chromecast)
1. Откройте [Google Play Console](https://play.google.com/console) (`npm run store:open`).
2. Нажмите **Create app**:
   - **App name:** `JW Video`
   - **Default language:** `English (United States)` или `Russian`
   - **App or game:** `App`
   - **Free or paid:** `Free`
3. Включите форм-фактор **Android TV**:
   - **Setup → Advanced settings → Form factors → + Add form factor → Android TV**.
   - Это обязательно, чтобы приложение стало доступно для поиска и установки прямо из магазина **Google Play на Chromecast with Google TV**!
4. Загрузите графику и тексты из `chromecast/store/`:
   - **App icon (512×512):** `store/icons/app-icon-512x512.png`
   - **Feature graphic (1024×500):** `store/icons/feature-graphic-1024x500.png`
   - **Android TV Banner (1280×720):** `store/icons/tv-banner-1280x720.png`
   - **Android TV Screenshots (1920×1080):** `store/screenshots/01-home.jpg` … `04-languages.jpg`
   - **Тексты (RU/EN/UK):** `store/metadata.md`
   - **Privacy Policy:** `https://takeso-user.github.io/jw-broadcasting/privacy-policy.html` (уже опубликовано через `docs/` на GitHub Pages) в **Policy → App content → Privacy policy**.
5. Загрузите `chromecast/dist/JWVideo-release.aab` в трек **Production** (или **Internal testing** для мгновенной установки на свой Chromecast через Play Store до публичного релиза) и отправьте на проверку Google Play Android TV Review.
