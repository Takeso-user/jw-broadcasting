# Google Play Console — Store Listing Metadata (JW Video for Chromecast / Android TV)

Готовые тексты, ответы для разделов Data Safety / Content Rating и QA-инструкции для публикации в [Google Play Console](https://play.google.com/console).

---

## Общие параметры приложения

- **App Name (`<= 30` симв.):** `JW Video`
- **Application ID (`applicationId`):** `pl.sergiuszmalcew.jwvideo`
- **Version:** `1.0.0` (`versionCode: 1`)
- **Form Factor:** **Android TV** (Chromecast with Google TV HD / 4K, Google TV Streamer, Android TV 7.0+)
- **Category:** `Video Players & Editors` (`VIDEO_PLAYERS`)
- **Age / Content Rating:** `Everyone` / `PEGI 3`
- **Price:** `Free` (бесплатно, без встроенных покупок и рекламы)
- **App Access / Login:** All functionality is available without special access (учётная запись не требуется)
- **Website:** `https://takeso-user.github.io/jw-broadcasting/`
- **Privacy Policy:** `https://takeso-user.github.io/jw-broadcasting/privacy-policy.html`

---

## Локализация: Русский (`ru-RU`)

### Краткое описание (Short Description, до 80 символов)
Стриминг видеотеки на Chromecast и Google TV — язык, качество, субтитры.

### Полное описание (Full Description)
**JW Video** — минималистичное нативное приложение для Chromecast with Google TV и Android TV, созданное для комфортного онлайн-просмотра свободнодоступной видеотеки с пульта.

**Основные возможности:**
- **Исключительно стриминг:** мгновенное воспроизведение видео из сети без сохранения файлов в память Chromecast.
- **Полная структура каталога:** Избранное, Новые видео, все категории и вложенные разделы, непрерывный просмотр («Начать просмотр»), «Воспроизвести все» и случайный порядок.
- **Плеер на ExoPlayer:** пауза/воспроизведение, перемотка `-5с` / `+15с` и по полосе прогресса, переключение видео в очереди, скорость воспроизведения (`0.75×`–`2×`), управление звуком.
- **Выбор качества, языка и субтитров:** переключение разрешения (`Авто`, `720p`, `480p`, `360p`, `240p`), переключение языка всей видеотеки или конкретного видео прямо во время просмотра с сохранением позиции, а также WebVTT-субтитры.
- **Оптимизировано для пульта Chromecast:** D-Pad навигация с чётким белым фокусом, поддержка кнопки `Back` и аппаратных медиа-клавиш.

---

## Локализация: English (`en-US`)

### Short Description (max 80 chars)
Minimalist video streaming for Chromecast & Google TV: quality & subtitles.

### Full Description
**JW Video** is a clean, native Android TV / Google TV streaming application designed specifically for Chromecast with Google TV, bringing a fast, remote-friendly big-screen viewing experience.

**Key Features:**
- **Pure Online Streaming:** Stream publicly available videos directly over HTTPS with no local file downloads.
- **Complete Structured Catalog:** Browse Featured spotlights, Latest Videos, and all categories and subcategories, with Watch Now, Play All, and Shuffle modes.
- **Native Media3 ExoPlayer:** Play/Pause, `-5s` / `+15s` skip and timeline seeking, Next/Previous track with auto-advance, playback speed (`0.75×`–`2×`), mute control, and an in-player playlist queue.
- **Language, Quality & Subtitles:** Switch streaming resolution (`Auto`, `720p`, `480p`, `360p`, `240p`) or switch the language of the catalog or active video seamlessly without losing your playback position, plus optional WebVTT subtitles.
- **Chromecast Remote First:** Designed for 10-foot D-Pad navigation with high-contrast focus indicators, step-by-step Back handling, and hardware media keys.

---

## Локализация: Українська (`uk`)

### Короткий опис (Short Description, до 80 символів)
Мінімалістичний стрімінг відео для Chromecast та Google TV з субтитрами.

### Повний опис (Full Description)
**JW Video** — нативний застосунок для Chromecast with Google TV та Android TV для зручного онлайн-перегляду вільнодоступної відеотеки на великому екрані.

**Основні можливості:**
- **Лише стрімінг:** пряме відтворення відео з мережі без завантаження файлів у пам'ять пристрою.
- **Зручна структура:** Вибране, Нові відео, усі категорії та підкатегорії, режими «Відтворити все» та «У випадковому порядку».
- **Плеєр на ExoPlayer:** пауза/відтворення, перемотування `-5с` / `+15с` та по шкалі часу, черга відео, швидкість (`0.75×`–`2×`), субтитри WebVTT.
- **Вибір якості та мови:** миттєве перемикання роздільної здатності (`Авто`, `720p`, `480p`, `360p`, `240p`) і мови інтерфейсу або окремого відео зі збереженням позиції відтворення.

---

## Ответы для Google Play Console (Declarations)

- **Data Safety:**
  - *Does your app collect or share any of the required user data types?* **No**
- **Advertising ID:** **No, my app does not use advertising ID**
- **App Access:** All functionality is available without special access (no login required)
- **Ads:** No, my app does not contain ads
- **Target Audience:** `13-15`, `16-17`, `18 and over` (or `Everyone` without child-directed appeal)
- **Release type for TV:** Opt-in to **Android TV** under *Setup → Advanced settings → Form factors → Add form factor → Android TV* and upload `store/icons/tv-banner-1280x720.png` + `store/screenshots/*.jpg` in the Android TV store listing section.
