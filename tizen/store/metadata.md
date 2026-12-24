# Samsung Apps TV Seller Office — Store Listing Metadata (JW Video)

Готовые тексты, параметры публикации и сценарий проверки QA для копирования в [Samsung Apps TV Seller Office](https://seller.samsungapps.com/).

---

## Общие параметры приложения

- **Application Name (единое для всех языков):** `JW Video`
- **Package ID (`config.xml`):** `videotek01`
- **Application ID (`config.xml`):** `videotek01.JWVideo`
- **Version:** `1.0.1`
- **Category:** `Video` (подкатегория: `Education` / `Lifestyle`)
- **Age Rating:** `All` (`0+` / `Everyone`)
- **Price:** `Free` (бесплатно, без встроенных покупок и рекламы)
- **Account / Login Required:** `No` (учётная запись не требуется)
- **Internet Connection Required:** `Yes` (исключительно онлайн-стриминг)
- **Supported Input Devices:** Samsung Smart Remote / Standard TV Remote (D-Pad, OK/Enter, Return/Back, Media Play/Pause/Rewind/FastForward)
- **Required Tizen Version:** `5.5` и выше (Samsung Smart TV 2020+)

---

## Локализация: Русский (`ru`)

### Краткое описание (Short Description)
Удобный минималистичный стриминг свободнодоступных видео с пульта Smart TV — выбор языка, качества и субтитров.

### Полное описание (Full Description)
**JW Video** — минималистичное приложение для Samsung Smart TV, созданное для комфортного онлайн-просмотра свободнодоступной видеотеки на большом экране.

**Основные возможности:**
- **Исключительно стриминг:** мгновенное воспроизведение видео из сети без сохранения файлов в память телевизора.
- **Полная структура каталога:** Избранное, Новые видео, все основные категории и вложенные разделы, непрерывный просмотр («Начать просмотр»), «Воспроизвести все» и случайный порядок.
- **Гибкий плеер для ТВ:** пауза/воспроизведение, перемотка `-5с` / `+15с` и по полосе прогресса, переключение между видео в очереди, скорость воспроизведения (`0.75×`–`2×`), управление звуком.
- **Выбор качества и языка:** переключение разрешения (`Авто`, `720p`, `480p`, `360p`, `240p`), переключение языка всей видеотеки или конкретного видео прямо во время просмотра с сохранением позиции, а также WebVTT-субтитры.
- **Навигация с пульта:** интерфейс оптимизирован под 10-футовый просмотр и полностью управляется стрелками, кнопками `OK`, `Back` и медиа-клавишами пульта Samsung Smart Remote.

---

## Локализация: English (`en`)

### Short Description
Minimalist Smart TV streaming player for browsing and watching publicly available videos with remote control, language, quality, and subtitle selection.

### Full Description
**JW Video** is a clean, minimalist streaming application designed specifically for Samsung Smart TVs, bringing a large-screen, remote-friendly viewing experience.

**Key Features:**
- **Pure Online Streaming:** Stream videos directly over the network with no local file downloads.
- **Complete Structured Catalog:** Browse Featured spotlights, Latest Videos, and all categories and subcategories, with Watch Now, Play All, and Shuffle modes.
- **TV-First Video Player:** Play/Pause, `-5s` / `+15s` skip and timeline scrubbing, Next/Previous track with auto-advance, playback speed (`0.75×`–`2×`), mute control, and an in-player playlist queue.
- **Language, Quality & Subtitles:** Switch streaming resolution (`Auto`, `720p`, `480p`, `360p`, `240p`) or switch the language of the catalog or active video seamlessly without losing your playback position, plus optional WebVTT subtitles.
- **10-Foot Remote Navigation:** Engineered for effortless navigation using Samsung Smart Remote directional keys, `OK`, `Return/Back`, and media transport buttons.

---

## Локализация: Українська (`uk`)

### Короткий опис (Short Description)
Мінімалістичний стрімінг вільнодоступних відео на Smart TV — навігація з пульта, вибір мови, якості та субтитрів.

### Повний опис (Full Description)
**JW Video** — стильний мінімалістичний застосунок для Samsung Smart TV для зручного онлайн-перегляду вільнодоступної відеотеки на великому екрані.

**Основні можливості:**
- **Лише стрімінг:** пряме відтворення відео з мережі без завантаження файлів на телевізор.
- **Зручна структура:** Вибране, Нові відео, усі категорії та підкатегорії, режими «Відтворити все» та «У випадковому порядку».
- **Повноцінний ТВ-плеєр:** пауза/відтворення, перемотування `-5с` / `+15с` та по шкалі часу, перемикання між відео в черзі, швидкість (`0.75×`–`2×`), субтитри WebVTT.
- **Вибір якості та мови:** миттєве перемикання роздільної здатності (`Авто`, `720p`, `480p`, `360p`, `240p`) і мови інтерфейсу або окремого відео зі збереженням позиції відтворення.

---

## Тест-сценарий для QA Samsung (UI / Feature Test Notes)

1. **Запуск:** Приложение не требует авторизации и сразу открывает главный экран с разделами «Избранное», «Новые видео» и «Категории».
2. **Навигация пультом:**
   - Стрелки `▲ ▼ ◀ ▶` перемещают видимый фокус по верхней панели, карточкам видео и категориям.
   - `OK / Enter` открывает категорию или запускает стриминг видео.
   - `Return / Back` возвращает на предыдущий экран; в плеере сначала закрывает открытое меню (Качество/Язык/Скорость/Список), затем выходит из плеера; на главном экране открывает диалог подтверждения выхода (`Выйти из JW Video?` → `Остаться` / `Выйти`).
3. **Плеер:**
   - Во время воспроизведения панель управления автоматически скрывается через 4.5 секунды и появляется при нажатии любой кнопки пульта.
   - Кнопки `Качество`, `Язык`, `Скорость`, `CC` (субтитры) и `Список` управляются полностью с пульта.
   - Поддерживаются аппаратные медиа-клавиши `MediaPlayPause`, `MediaRewind`, `MediaFastForward`, `MediaStop`.
4. **Потеря сети:** При отключении сети отображается уведомление о потере соединения и кнопка «Повторить» без зависания и аварийного завершения.
