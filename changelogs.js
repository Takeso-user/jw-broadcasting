/**
 * Complete release history for JW Video
 * Source:
 *  - chromecast/CHANGELOG.txt (Google Play — Chromecast with Google TV / Android TV)
 */
window.JW_VIDEO_CHANGELOGS = {
  chromecast: [
    {
      version: "1.2.0",
      build: 5,
      date: "2026-12-24",
      ru: [
        "Добавлена поддержка Google Cast (Chromecast) на смартфонах и планшетах Android: трансляция видео и субтитров WebVTT на ТВ прямо из плеера и верхней панели.",
        "Исправлена навигация пультом (D-Pad) во всех списках на Android TV — в очереди видео (включая длинные плейлисты), выборе языка, качества и скорости.",
        "Добавлены автоматические UI-тесты навигации для всех списков приложения."
      ],
      en: [
        "Added Google Cast (Chromecast) support on Android phones and tablets: cast videos and WebVTT subtitles to TV directly from the player and top bar.",
        "Fixed D-Pad remote navigation across all Android TV lists — video queue (including long playlists), language picker, quality, and speed drawers.",
        "Added automated Compose UI navigation tests covering every list in the app."
      ]
    },
    {
      version: "1.1.0",
      build: 4,
      date: "2026-12-19",
      ru: [
        "Добавлена полная поддержка смартфонов и планшетов Android (портретный и альбомный режимы) в едином приложении с Android TV / Chromecast.",
        "Адаптивный интерфейс каталога: нижняя панель навигации и 2 колонки на смартфонах, 3–4 колонки на планшетах и полная поддержка пульта на TV.",
        "Сенсорный видеоплеер: перемотка касанием и перетаскиванием, кнопка поворота в полноэкранный режим, нижние панели настроек."
      ],
      en: [
        "Added full Android smartphone and tablet support (portrait and landscape) alongside Android TV / Chromecast in a single app.",
        "Adaptive catalog UI: bottom navigation bar and 2-column grids on phones, 3–4 columns on tablets, and full D-Pad experience preserved on TV.",
        "Touch-friendly video player: tap and drag timeline scrubbing, fullscreen orientation toggle, adaptive aspect ratio, and mobile bottom sheets."
      ]
    },
    {
      version: "1.0.2",
      build: 3,
      date: "2026-12-18",
      ru: [
        "Добавлена поддержка deep link (jwvideo://open) для прямого запуска приложения на Chromecast через Android TV Remote, Home Assistant и автоматизации умного дома."
      ],
      en: [
        "Added deep link support (jwvideo://open) to launch the app directly on Chromecast via Android TV Remote, Home Assistant, and smart home automations."
      ]
    },
    {
      version: "1.0.1",
      build: 2,
      date: "2026-12-17",
      ru: [
        "Исправлена навигация пультом (D-Pad): фокус больше не уходит в сторону при переходе вверх/вниз между рядами видео.",
        "Сохранена корректная точка входа при прокрутке горизонтальных лент и улучшена работа фокуса в плеере и меню.",
        "В шапке приложения добавлено отображение версии, номера сборки и даты релиза."
      ],
      en: [
        "Fixed D-Pad remote navigation: eliminated vertical Up/Down focus drift across video rows and catalog grids.",
        "Preserved stable focus entry on horizontally scrolled rails and improved focus propagation in player and modals.",
        "Added app version, build number, and release date display in the top bar for testers."
      ]
    },
    {
      version: "1.0.0",
      build: 1,
      date: "2026-12-16",
      ru: [
        "Первый выпуск JW Video для Chromecast с Google TV / Android TV.",
        "Поддержка пульта ДУ (D-Pad навигация, воспроизведение/пауза, перемотка, выбор языка и качества)."
      ],
      en: [
        "Initial release of JW Video for Chromecast with Google TV / Android TV.",
        "Full D-Pad remote control navigation, language selector, adaptive HLS streaming, and playback position memory."
      ]
    }
  ]
};
