/**
 * Complete release history for JW Video
 * Source:
 *  - chromecast/CHANGELOG.txt (Google Play — Chromecast with Google TV / Android TV)
 */
window.JW_VIDEO_CHANGELOGS = {
  chromecast: [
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
