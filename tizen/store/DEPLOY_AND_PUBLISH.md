# Запуск на вашем Samsung Smart TV и публикация в Samsung Apps TV Seller Office

## Часть 1. Подготовка Tizen Studio и сертификата (один раз)

1. Откройте **Tizen Studio → Package Manager**:
   - Вкладка **Extension SDK → Extras**: установите **TV Extensions** и **Samsung Certificate Extension**.
   - Вкладка **Main SDK → Tizen SDK tools**: убедитесь, что установлены CLI-инструменты (`tizen`, `sdb`).
2. Включите **Developer Mode** на вашем Samsung Smart TV:
   - Телевизор и Mac должны быть в одной Wi-Fi / LAN сети.
   - Откройте на ТВ раздел **Apps** → нажмите на пульте цифры **`1` `2` `3` `4` `5`**.
   - В появившемся окне включите **Developer Mode = On** и введите **IP-адрес вашего Mac** (посмотреть: `ipconfig getifaddr en0`).
   - Перезагрузите телевизор (выключите/включите или удерживайте кнопку питания на пульте).
3. Подключитесь к ТВ и получите его **DUID** (уникальный ID телевизора):
   ```bash
   npm run tv:connect -- 192.168.1.XX
   npm run tv:duid -- 192.168.1.XX
   ```
   Скопируйте значение `duid` из вывода.
4. Создайте **Samsung Certificate Profile** в **Tizen Studio → Certificate Manager**:
   - Нажмите `+` → выберите **Samsung** → **TV**.
   - Задайте имя профиля (например, `MySamsungTVProfile`).
   - Создайте **Author Certificate** → войдите через ваш **Samsung Developer аккаунт (через Google)**.
   - Создайте **Distributor Certificate** → выберите уровень `Public`, добавьте **DUID вашего телевизора** (для установки на свой ТВ) и завершите создание.
5. (Опционально) Сохраните IP телевизора и имя профиля в локальном конфиге `runner/config.local.json` (файл в `.gitignore`):
   ```json
   {
     "tvIp": "192.168.1.XX",
     "certProfile": "MySamsungTVProfile"
   }
   ```

---

## Часть 2. Запуск и проверка на вашем телевизоре одной командой

```bash
npm run tv:deploy -- 192.168.1.XX --profile MySamsungTVProfile
```
*(Если создан `runner/config.local.json`, достаточно просто `npm run tv:deploy`.)*

Команда автоматически:
1. Соберёт чистую production-версию в `dist/app/` (без `runner/`, `tests/`, `store/`).
2. Подпишет и упакует `dist/JWVideo.wgt`.
3. Подключится к телевизору через `sdb`, установит `.wgt` и запустит **JW Video** на экране ТВ.

### Чек-лист проверки на реальном телевизоре перед публикацией
- [ ] Главный экран, «Избранное», «Новые видео» и все 14+ категорий открываются и прокручиваются с пульта.
- [ ] Потоковое видео запускается, работают пауза, `-5с` / `+15с`, перемотка по полосе, субтитры `CC`, скорость, смена качества (`720p` ↔ `480p`) и смена языка видео с сохранением таймкода.
- [ ] Кнопка `Back / Return` на вложенных экранах возвращает назад, в плеере закрывает меню → выходит из плеера, а на Главном экране показывает диалог **«Выйти из JW Video?»** и при выборе «Выйти» корректно закрывает приложение.
- [ ] При отключении Wi-Fi на ТВ отображается аккуратное уведомление о потере сети без зависания.

---

## Часть 3. Подготовка и публикация в Samsung Apps TV Seller Office

> **Важно про автоматическую загрузку в Store:** Samsung не предоставляет публичного REST API или CLI для прямой загрузки `.wgt` в TV Seller Office (портал защищён Samsung/Google OAuth + 2FA + CAPTCHA). Поэтому раннер полностью автоматизирует сборку, подпись, проверку всех ассетов и открывает портал, а финальную загрузку `.wgt` нужно выполнить в браузере.

1. Запустите предпубликационную проверку и сборку релиза:
   ```bash
   npm test
   npm run store:prepare
   ```
   Скрипт проверит `config.xml`, размеры и вес всех иконок и скриншотов, наличие текстов/политики и соберёт `dist/JWVideo.wgt`.
2. Откройте [Samsung Apps TV Seller Office](https://seller.samsungapps.com/) (или `npm run store:open`) и войдите через ваш Samsung Developer аккаунт (Google).
3. Создайте новое приложение (**Applications → Add New Application**) и загрузите подготовленные материалы:
   - **Package:** `dist/JWVideo.wgt`
   - **App Icon (512×423 PNG):** `store/icons/icon-512x423.png`
   - **App Icon Foreground (1920×1080 RGBA PNG):** `store/icons/icon-1920x1080-fg.png`
   - **App Icon Background (1920×1080 RGB PNG):** `store/icons/icon-1920x1080-bg.png`
   - **Screenshots (4× 1920×1080 JPG < 500 KB):** `store/screenshots/01-home.jpg` … `04-languages.jpg`
   - **Descriptions & QA Test Notes:** скопируйте из `store/metadata.md`
   - **Privacy Policy URL:** опубликуйте `store/privacy-policy.md` (например, на GitHub Pages) и укажите ссылку.
4. Выберите целевые модельные годы ТВ (2020+ / Tizen 5.5+) и страны распространения, затем отправьте на проверку Samsung QA (**Submit**).

### Важное замечание по модерации контента (Third-Party Content Rights)
При публикации в публичном **Samsung Apps TV Store** команда проверки Samsung обычно запрашивает **документальное подтверждение прав (Content Authorization Letter)** на распространение видеоконтента, размещённого на стороннем домене (`jw.org` / `jw-cdn.org`).
- Для **личного использования на своём телевизоре** (через Developer Mode и `npm run tv:deploy`) никакие разрешения и модерация Store не требуются — приложение работает сразу.
- Для **публичного релиза в Store** учитывайте, что Samsung QA может запросить официальное письменное разрешение правообладателя на публикацию стороннего клиента.
