(function () {
  var LANG_KEY = "jw_video_site_lang";
  var I18N = {
    ru: {
      title: "JW Video — Стриминг видео для Android, Chromecast и Smart TV",
      navTesting: "Тестирование",
      navFeatures: "Возможности",
      navScreenshots: "Скриншоты",
      navChangelog: "Изменения",
      navPrivacy: "Приватность",
      heroBadge: "Alpha 1.2.0 (build 5) • Android, Chromecast и Samsung TV • Без рекламы",
      heroTitle: "Минималистичный стриминг для телефона и большого экрана",
      heroSubtitle: "Смотрите свободнодоступную видеотеку на смартфонах, планшетах Android, Chromecast with Google TV и Samsung Smart TV — без регистрации, без рекламы и без трекеров.",
      ctaOptInSub: "ЗАКРЫТОЕ ТЕСТИРОВАНИЕ",
      ctaOptInMain: "Вступить в Google Play Alpha",
      ctaInstallSub: "УСТАНОВИТЬ ИЗ",
      ctaInstallMain: "Google Play",
      pillFree: "✨ 100% бесплатно",
      pillLangs: "🌐 1000+ языков и субтитры",
      pillTouch: "📱 Смартфон + TV интерфейс",
      pillPrivacy: "🛡 Без рекламы и трекеров",
      statLangsVal: "1000+",
      statLangsLbl: "Языков каталога и видео",
      statResLbl: "Адаптивное качество",
      statAdsLbl: "Рекламы и трекеров",
      statPriceVal: "Free",
      statPriceLbl: "Без подписок и логина",
      testingBadge: "ТЕСТОВЫЕ СБОРКИ",
      testingTitle: "Присоединяйтесь к тестированию",
      testingSubtitle: "Используйте ссылки ниже для установки актуальной тестовой сборки. Для закрытого теста Google Play нужен Google-аккаунт из списка тестировщиков.",
      gpCardTitle: "Google Play — Android & Chromecast",
      gpCardMeta: "Смартфоны, планшеты, Android TV • v1.2.0 (build 5)",
      gpStatus: "Alpha активно",
      gpCardDesc: "Единое нативное приложение: сенсорный интерфейс с нижней панелью на телефоне и 10-foot D-Pad навигация на Chromecast / Android TV.",
      gpStep1: "Откройте ссылку приглашения Google Play и нажмите «Стать тестировщиком».",
      gpStep2: "Перейдите на страницу приложения в Google Play и нажмите «Установить» (на телефоне или удалённо на Chromecast).",
      gpStep3: "Если вы ещё не в списке тестеров, отправьте свой Gmail разработчику.",
      gpBtnOptIn: "Принять приглашение (Alpha)",
      gpBtnStore: "Открыть в Google Play",
      gpRequestNote: "Нет доступа к тесту? <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Alpha%20Test\">Запросить приглашение по email</a>",
      tzCardTitle: "Samsung Smart TV (Tizen)",
      tzCardMeta: "Модели Tizen 5.5+ • v1.0.1",
      tzStatus: "На проверке · v1.0.1",
      tzCardDesc: "Нативная сборка для телевизоров Samsung с мгновенной навигацией пультом, поддержкой WebVTT-субтитров и переключением языка на лету.",
      tzStep1: "Версия 1.0.1 (с мультиязычным интерфейсом и исправлениями после замечаний ревью) отправлена на модерацию в Samsung Apps TV Seller Office.",
      tzStep2: "После публикации ссылка на Samsung Store появится на этой странице.",
      tzStep3: "Исходный код, документация и скрипты локальной установки на ТВ доступны в репозитории GitHub.",
      tzBtnRepo: "Исходный код на GitHub",
      tzNote: "Вопросы и отзывы о тестировании: <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Feedback\">kensai.takeso@gmail.com</a>",
      featuresBadge: "ВОЗМОЖНОСТИ",
      featuresTitle: "Создано для комфортного просмотра",
      featuresSubtitle: "Ничего лишнего — только быстрый доступ к каталогу, плавное воспроизведение и уважение к вашей приватности.",
      f1Title: "Только онлайн-стриминг",
      f1Desc: "Прямое HTTPS-воспроизведение на Media3 ExoPlayer с выбором качества (Авто, 720p, 480p, 360p, 240p) — без скачивания файлов в память.",
      f2Title: "1000+ языков и WebVTT",
      f2Desc: "Переключайте язык всей видеотеки или конкретного видео прямо во время воспроизведения с сохранением позиции и субтитрами WebVTT.",
      f3Title: "Адаптивный интерфейс",
      f3Desc: "Нижняя панель навигации и сетка в 2 колонки на смартфонах, 3–4 колонки на планшетах и удобный 10-foot UI с пультом на TV.",
      f4Title: "Удобный плеер",
      f4Desc: "Перемотка касанием и перетаскиванием по таймлайну, кнопка поворота в полный экран, скорость 0.75×–2× и очередь видео.",
      f5Title: "Создано для пульта",
      f5Desc: "Чёткий белый фокус, предсказуемая D-Pad навигация без смещения, пошаговый Back и поддержка аппаратных медиа-клавиш.",
      f6Title: "Приватность по умолчанию",
      f6Desc: "Без аккаунтов, рекламных идентификаторов и аналитики. Локально хранятся только настройки языка, качества и субтитров.",
      shotsBadge: "СКРИНШОТЫ",
      shotsTitle: "Как выглядит приложение",
      shotsSubtitle: "Нажмите на любой снимок, чтобы открыть его в полном размере.",
      tabPhone: "Смартфон",
      tabTv: "Chromecast & TV",
      pCap1: "Главный экран и навигация",
      pCap2: "Новые видео (2 колонки)",
      pCap3: "Выбор языка с поиском",
      pCap4: "Сенсорный видеоплеер",
      tCap1: "Главный экран на TV",
      tCap2: "Категории и ряды видео",
      tCap3: "Плеер с HUD для пульта",
      tCap4: "Переключение языка на TV",
      clBadge: "ИСТОРИЯ ОБНОВЛЕНИЙ",
      clTitle: "Ченджлог по версиям",
      clSubtitle: "Актуальные изменения тестовых сборок Android / Chromecast.",
      buildWord: "сборка",
      legalTitle: "Политика конфиденциальности",
      legalDesc: "JW Video не собирает, не хранит и не передаёт персональные данные пользователей. Подробнее о локальных настройках и сетевых запросах — в документе политики конфиденциальности.",
      legalBtn: "Открыть политику конфиденциальности",
      footerDev: "Разработчик: Serhii Maltsev · Пакет:"
    },
    en: {
      title: "JW Video — Video Streaming for Android, Chromecast & Smart TV",
      navTesting: "Testing",
      navFeatures: "Features",
      navScreenshots: "Screenshots",
      navChangelog: "Changelog",
      navPrivacy: "Privacy",
      heroBadge: "Alpha 1.2.0 (build 5) • Android, Chromecast & Samsung TV • Ad-Free",
      heroTitle: "Minimalist streaming for your phone and big screen",
      heroSubtitle: "Browse and watch publicly available videos on Android smartphones, tablets, Chromecast with Google TV, and Samsung Smart TV — zero login, zero ads, zero tracking.",
      ctaOptInSub: "CLOSED TESTING",
      ctaOptInMain: "Join Google Play Alpha",
      ctaInstallSub: "GET IT ON",
      ctaInstallMain: "Google Play",
      pillFree: "✨ 100% Free",
      pillLangs: "🌐 1000+ languages & subtitles",
      pillTouch: "📱 Phone + TV experience",
      pillPrivacy: "🛡 No ads or trackers",
      statLangsVal: "1000+",
      statLangsLbl: "Catalog & video languages",
      statResLbl: "Adaptive quality",
      statAdsLbl: "Ads & trackers",
      statPriceVal: "Free",
      statPriceLbl: "No subscriptions or login",
      testingBadge: "TEST BUILDS",
      testingTitle: "Join the testing program",
      testingSubtitle: "Use the links below to install the latest test build. Google Play closed testing requires a Google account added to the tester list.",
      gpCardTitle: "Google Play — Android & Chromecast",
      gpCardMeta: "Phones, tablets, Android TV • v1.2.0 (build 5)",
      gpStatus: "Alpha live",
      gpCardDesc: "One universal native app: touch-first UI with a bottom navigation bar on phones and full 10-foot D-Pad navigation on Chromecast / Android TV.",
      gpStep1: "Open the Google Play opt-in link and tap “Become a tester”.",
      gpStep2: "Open the store listing and tap “Install” (on your phone or remotely on Chromecast).",
      gpStep3: "If you are not on the tester list yet, send your Gmail address to the developer.",
      gpBtnOptIn: "Accept Alpha Invite",
      gpBtnStore: "Open in Google Play",
      gpRequestNote: "No access yet? <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Alpha%20Test\">Request a tester invite by email</a>",
      tzCardTitle: "Samsung Smart TV (Tizen)",
      tzCardMeta: "Tizen 5.5+ TVs • v1.0.1",
      tzStatus: "In Review · v1.0.1",
      tzCardDesc: "Native Samsung TV build with fast remote navigation, soft WebVTT subtitles, and mid-playback language switching.",
      tzStep1: "Version 1.0.1 (with multi-language UI localization and review fixes) has been submitted to Samsung Apps TV Seller Office.",
      tzStep2: "Once approved, the direct Samsung Store link will appear right here.",
      tzStep3: "Source code, docs, and local TV deployment scripts are available on GitHub.",
      tzBtnRepo: "View Source on GitHub",
      tzNote: "Testing feedback or questions: <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Feedback\">kensai.takeso@gmail.com</a>",
      featuresBadge: "FEATURES",
      featuresTitle: "Built for comfortable viewing",
      featuresSubtitle: "Nothing distracting — just fast catalog browsing, smooth playback, and respect for your privacy.",
      f1Title: "Pure Online Streaming",
      f1Desc: "Direct HTTPS playback powered by Media3 ExoPlayer with selectable quality (Auto, 720p, 480p, 360p, 240p) and no local file downloads.",
      f2Title: "1000+ Languages & WebVTT",
      f2Desc: "Switch the entire catalog language or the active video's language mid-playback without losing your timestamp, plus soft WebVTT subtitles.",
      f3Title: "Adaptive Layout",
      f3Desc: "Bottom navigation and 2-column grids on phones, 3–4 columns on tablets, and a high-contrast 10-foot UI on Android TV.",
      f4Title: "Touch-Friendly Player",
      f4Desc: "Tap and drag timeline scrubbing, fullscreen orientation toggle, playback speed (0.75×–2×), and an in-player queue.",
      f5Title: "Remote-First on TV",
      f5Desc: "Crisp focus states, stable D-Pad navigation without drift, step-by-step Back handling, and hardware media transport keys.",
      f6Title: "Private by Design",
      f6Desc: "No user accounts, no advertising IDs, and no analytics SDKs. Only language, quality, and subtitle preferences are stored locally.",
      shotsBadge: "SCREENSHOTS",
      shotsTitle: "App preview",
      shotsSubtitle: "Click any screenshot to inspect it in full size.",
      tabPhone: "Phone",
      tabTv: "Chromecast & TV",
      pCap1: "Home screen & bottom nav",
      pCap2: "Latest videos (2-column grid)",
      pCap3: "Language picker with search",
      pCap4: "Touch video player",
      tCap1: "Home screen on TV",
      tCap2: "Categories & video rails",
      tCap3: "Remote-friendly player HUD",
      tCap4: "Language selector on TV",
      clBadge: "RELEASE HISTORY",
      clTitle: "Version changelog",
      clSubtitle: "Recent updates for Android / Chromecast test builds.",
      buildWord: "build",
      legalTitle: "Privacy Policy",
      legalDesc: "JW Video does not collect, store, or transmit personal user data. Read the full details on local preferences and network requests in our Privacy Policy.",
      legalBtn: "Read Privacy Policy",
      footerDev: "Developer: Serhii Maltsev · Package:"
    },
    pl: {
      title: "JW Video — Streaming wideo dla Android, Chromecast i Smart TV",
      navTesting: "Testy",
      navFeatures: "Funkcje",
      navScreenshots: "Zrzuty ekranu",
      navChangelog: "Zmiany",
      navPrivacy: "Prywatność",
      heroBadge: "Alpha 1.2.0 (build 5) • Android, Chromecast i Samsung TV • Bez reklam",
      heroTitle: "Minimalistyczny streaming na telefon i duży ekran",
      heroSubtitle: "Oglądaj publicznie dostępne materiały wideo na smartfonach i tabletach Android, Chromecast with Google TV oraz Samsung Smart TV — bez logowania, reklam i śledzenia.",
      ctaOptInSub: "TESTY ZAMKNIĘTE",
      ctaOptInMain: "Dołącz do Google Play Alpha",
      ctaInstallSub: "ZAINSTALUJ Z",
      ctaInstallMain: "Google Play",
      pillFree: "✨ 100% za darmo",
      pillLangs: "🌐 1000+ języków i napisy",
      pillTouch: "📱 Telefon + TV",
      pillPrivacy: "🛡 Bez reklam i trackerów",
      statLangsVal: "1000+",
      statLangsLbl: "Języków katalogu i wideo",
      statResLbl: "Adaptacyjna jakość",
      statAdsLbl: "Reklam i trackerów",
      statPriceVal: "Free",
      statPriceLbl: "Bez subskrypcji i konta",
      testingBadge: "WERSJE TESTOWE",
      testingTitle: "Dołącz do testów aplikacji",
      testingSubtitle: "Skorzystaj z poniższych linków, aby zainstalować najnowszą wersję testową. Zamknięte testy Google Play wymagają konta Google z listy testerów.",
      gpCardTitle: "Google Play — Android & Chromecast",
      gpCardMeta: "Telefony, tablety, Android TV • v1.2.0 (build 5)",
      gpStatus: "Alpha aktywne",
      gpCardDesc: "Jedna natywna aplikacja: wygodny interfejs dotykowy na telefonach oraz nawigacja D-Pad dla pilota na Chromecast / Android TV.",
      gpStep1: "Otwórz link zaproszenia Google Play i kliknij „Zostań testerem”.",
      gpStep2: "Przejdź do strony aplikacji i kliknij „Zainstaluj” (na telefonie lub zdalnie na Chromecast).",
      gpStep3: "Jeśli nie masz jeszcze dostępu, wyślij swój adres Gmail do autora.",
      gpBtnOptIn: "Przyjmij zaproszenie (Alpha)",
      gpBtnStore: "Otwórz w Google Play",
      gpRequestNote: "Nie masz dostępu? <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Alpha%20Test\">Poproś o zaproszenie e-mailem</a>",
      tzCardTitle: "Samsung Smart TV (Tizen)",
      tzCardMeta: "Telewizory Tizen 5.5+ • v1.0.1",
      tzStatus: "Weryfikacja · v1.0.1",
      tzCardDesc: "Natywna wersja dla telewizorów Samsung z szybką nawigacją pilotem, napisami WebVTT i zmianą języka w trakcie odtwarzania.",
      tzStep1: "Wersja 1.0.1 (z wielojęzycznym interfejsem i poprawkami po weryfikacji) została wysłana do Samsung Apps TV Seller Office.",
      tzStep2: "Po akceptacji pojawi się tutaj bezpośredni link do Samsung Store.",
      tzStep3: "Kod źródłowy i instrukcje lokalnej instalacji dostępne są na GitHubie.",
      tzBtnRepo: "Kod źródłowy na GitHubie",
      tzNote: "Uwagi i kontakt w sprawie testów: <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Feedback\">kensai.takeso@gmail.com</a>",
      featuresBadge: "FUNKCJE",
      featuresTitle: "Zaprojektowana do wygodnego oglądania",
      featuresSubtitle: "Bez zbędnych elementów — szybkie przeglądanie katalogu, płynne odtwarzanie i pełna prywatność.",
      f1Title: "Wyłącznie streaming online",
      f1Desc: "Bezpośrednie odtwarzanie HTTPS przez Media3 ExoPlayer z wyborem jakości (Auto, 720p, 480p, 360p, 240p) bez pobierania plików.",
      f2Title: "1000+ języków i WebVTT",
      f2Desc: "Zmieniaj język całego katalogu lub aktualnego filmu bez utraty pozycji odtwarzania, wraz z napisami WebVTT.",
      f3Title: "Adaptacyjny interfejs",
      f3Desc: "Dolny pasek nawigacji i 2 kolumny na telefonach, 3–4 kolumny na tabletach oraz przejrzysty interfejs TV.",
      f4Title: "Wygodny odtwarzacz",
      f4Desc: "Przewijanie dotykiem na osi czasu, przycisk obrotu do pełnego ekranu, prędkość 0.75×–2× oraz kolejka wideo.",
      f5Title: "Stworzona pod pilota",
      f5Desc: "Wyraźny fokus, stabilna nawigacja D-Pad, obsługa przycisku Back oraz klawiszy multimedialnych.",
      f6Title: "Prywatność w standardzie",
      f6Desc: "Bez kont użytkowników, reklam i analityki. Lokalnie zapisywane są tylko ustawienia języka, jakości i napisów.",
      shotsBadge: "Zrzuty ekranu",
      shotsTitle: "Podgląd aplikacji",
      shotsSubtitle: "Kliknij dowolny zrzut ekranu, aby otworzyć go w pełnym rozmiarze.",
      tabPhone: "Telefon",
      tabTv: "Chromecast & TV",
      pCap1: "Ekran główny i nawigacja",
      pCap2: "Najnowsze filmy (2 kolumny)",
      pCap3: "Wybór języka z wyszukiwaniem",
      pCap4: "Dotykowy odtwarzacz wideo",
      tCap1: "Ekran główny na TV",
      tCap2: "Kategorie i listy wideo",
      tCap3: "Odtwarzacz z HUD dla pilota",
      tCap4: "Wybór języka na TV",
      clBadge: "HISTORIA ZMIAN",
      clTitle: "Lista zmian według wersji",
      clSubtitle: "Najnowsze aktualizacje wersji testowych Android / Chromecast.",
      buildWord: "build",
      legalTitle: "Polityka prywatności",
      legalDesc: "JW Video nie zbiera, nie przechowuje ani nie przesyła danych osobowych. Szczegóły dotyczące ustawień lokalnych i połączeń sieciowych znajdziesz w polityce prywatności.",
      legalBtn: "Otwórz politykę prywatności",
      footerDev: "Autor: Serhii Maltsev · Pakiet:"
    },
    uk: {
      title: "JW Video — Стрімінг відео для Android, Chromecast і Smart TV",
      navTesting: "Тестування",
      navFeatures: "Можливості",
      navScreenshots: "Скріншоти",
      navChangelog: "Зміни",
      navPrivacy: "Приватність",
      heroBadge: "Alpha 1.2.0 (build 5) • Android, Chromecast і Samsung TV • Без реклами",
      heroTitle: "Мінімалістичний стрімінг для телефону та великого екрана",
      heroSubtitle: "Дивіться вільнодоступну відеотеку на смартфонах, планшетах Android, Chromecast with Google TV та Samsung Smart TV — без реєстрації, реклами й трекерів.",
      ctaOptInSub: "ЗАКРИТЕ ТЕСТУВАННЯ",
      ctaOptInMain: "Приєднатися до Google Play Alpha",
      ctaInstallSub: "ВСТАНОВИТИ З",
      ctaInstallMain: "Google Play",
      pillFree: "✨ 100% безкоштовно",
      pillLangs: "🌐 1000+ мов і субтитри",
      pillTouch: "📱 Смартфон + TV інтерфейс",
      pillPrivacy: "🛡 Без реклами й трекерів",
      statLangsVal: "1000+",
      statLangsLbl: "Мов каталогу та відео",
      statResLbl: "Адаптивна якість",
      statAdsLbl: "Реклами й трекерів",
      statPriceVal: "Free",
      statPriceLbl: "Без підписок і логіна",
      testingBadge: "ТЕСТОВІ ЗБІРКИ",
      testingTitle: "Приєднуйтеся до тестування",
      testingSubtitle: "Використовуйте посилання нижче для встановлення актуальної тестової збірки. Для закритого тесту Google Play потрібен Google-акаунт зі списку тестувальників.",
      gpCardTitle: "Google Play — Android & Chromecast",
      gpCardMeta: "Смартфони, планшети, Android TV • v1.2.0 (build 5)",
      gpStatus: "Alpha активне",
      gpCardDesc: "Єдиний нативний застосунок: сенсорний інтерфейс із нижньою панеллю на телефоні та 10-foot D-Pad навігація на Chromecast / Android TV.",
      gpStep1: "Відкрийте посилання запрошення Google Play і натисніть «Стати тестувальником».",
      gpStep2: "Перейдіть на сторінку застосунку в Google Play і натисніть «Встановити» (на телефоні або віддалено на Chromecast).",
      gpStep3: "Якщо вас ще немає у списку тестувальників, надішліть свій Gmail розробнику.",
      gpBtnOptIn: "Прийняти запрошення (Alpha)",
      gpBtnStore: "Відкрити в Google Play",
      gpRequestNote: "Немає доступу до тесту? <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Alpha%20Test\">Запросити доступ через email</a>",
      tzCardTitle: "Samsung Smart TV (Tizen)",
      tzCardMeta: "Моделі Tizen 5.5+ • v1.0.1",
      tzStatus: "На перевірці · v1.0.1",
      tzCardDesc: "Нативна збірка для телевізорів Samsung зі швидкою навігацією пультом, підтримкою субтитрів WebVTT і зміною мови під час перегляду.",
      tzStep1: "Версія 1.0.1 (з багатомовним інтерфейсом і виправленнями після перевірки) відправлена на модерацію до Samsung Apps TV Seller Office.",
      tzStep2: "Після публікації посилання на Samsung Store з'явиться на цій сторінці.",
      tzStep3: "Вихідний код, документація та скрипти локальної установки доступні на GitHub.",
      tzBtnRepo: "Вихідний код на GitHub",
      tzNote: "Питання та відгуки щодо тестування: <a href=\"mailto:kensai.takeso@gmail.com?subject=JW%20Video%20Feedback\">kensai.takeso@gmail.com</a>",
      featuresBadge: "МОЖЛИВОСТІ",
      featuresTitle: "Створено для зручного перегляду",
      featuresSubtitle: "Нічого зайвого — лише швидкий доступ до каталогу, плавне відтворення та повага до приватності.",
      f1Title: "Лише онлайн-стрімінг",
      f1Desc: "Пряме HTTPS-відтворення через Media3 ExoPlayer з вибором якості (Авто, 720p, 480p, 360p, 240p) без завантаження файлів у пам'ять.",
      f2Title: "1000+ мов і WebVTT",
      f2Desc: "Перемикайте мову всієї відеотеки або конкретного відео прямо під час перегляду зі збереженням позиції та субтитрами WebVTT.",
      f3Title: "Адаптивний інтерфейс",
      f3Desc: "Нижня панель навігації та 2 колонки на смартфонах, 3–4 колонки на планшетах і зручний 10-foot UI з пультом на TV.",
      f4Title: "Зручний плеєр",
      f4Desc: "Перемотування дотиком і перетягуванням по таймлайну, кнопка повороту на весь екран, швидкість 0.75×–2× та черга відео.",
      f5Title: "Створено для пульта",
      f5Desc: "Чіткий фокус, стабільна D-Pad навігація, покроковий Back та підтримка апаратних медіаклавіш.",
      f6Title: "Приватність за замовчуванням",
      f6Desc: "Без акаунтів, рекламних ідентифікаторів та аналітики. Локально зберігаються лише налаштування мови, якості та субтитрів.",
      shotsBadge: "СКРІНШОТИ",
      shotsTitle: "Як виглядає застосунок",
      shotsSubtitle: "Натисніть на будь-який знімок, щоб відкрити його у повному розмірі.",
      tabPhone: "Смартфон",
      tabTv: "Chromecast & TV",
      pCap1: "Головний екран і навігація",
      pCap2: "Нові відео (2 колонки)",
      pCap3: "Вибір мови з пошуком",
      pCap4: "Сенсорний відеоплеєр",
      tCap1: "Головний екран на TV",
      tCap2: "Категорії та ряди відео",
      tCap3: "Плеєр з HUD для пульта",
      tCap4: "Перемикання мови на TV",
      clBadge: "ІСТОРІЯ ОНОВЛЕНЬ",
      clTitle: "Ченджлог за версіями",
      clSubtitle: "Актуальні зміни тестових збірок Android / Chromecast.",
      buildWord: "збірка",
      legalTitle: "Політика конфіденційності",
      legalDesc: "JW Video не збирає, не зберігає і не передає персональні дані користувачів. Детальніше про локальні налаштування та мережеві запити — у політиці конфіденційності.",
      legalBtn: "Відкрити політику конфіденційності",
      footerDev: "Розробник: Serhii Maltsev · Пакет:"
    }
  };

  function detectLang() {
    try {
      var saved = localStorage.getItem(LANG_KEY);
      if (saved && I18N[saved]) return saved;
    } catch (_) {}
    var nav = (navigator.language || "ru").slice(0, 2).toLowerCase();
    return I18N[nav] ? nav : "ru";
  }

  var currentLang = detectLang();

  function applyTranslations(lang) {
    var dict = I18N[lang] || I18N.ru;
    document.documentElement.lang = lang;
    document.title = dict.title;

    document.querySelectorAll("[data-i18n]").forEach(function (el) {
      var key = el.getAttribute("data-i18n");
      if (dict[key]) el.textContent = dict[key];
    });

    document.querySelectorAll("[data-i18n-html]").forEach(function (el) {
      var key = el.getAttribute("data-i18n-html");
      if (dict[key]) el.innerHTML = dict[key];
    });

    document.querySelectorAll(".lang-btn").forEach(function (btn) {
      btn.classList.toggle("active", btn.getAttribute("data-lang") === lang);
    });

    renderChangelog(lang, dict);
  }

  function renderChangelog(lang, dict) {
    var listEl = document.getElementById("changelog-list");
    if (!listEl) return;
    var entries = (window.JW_VIDEO_CHANGELOGS && window.JW_VIDEO_CHANGELOGS.chromecast) || [];
    listEl.innerHTML = entries
      .map(function (entry) {
        var list = entry[lang] || (lang === "uk" ? entry.ru : entry.en) || entry.en || [];
        var itemsHtml = list
          .map(function (item) {
            return "<li>" + item + "</li>";
          })
          .join("");
        return (
          '<article class="changelog-card">' +
          '<div class="changelog-meta">' +
          '<div><span class="changelog-ver">v' + entry.version + "</span>" +
          '<span class="changelog-build">' + dict.buildWord + " " + entry.build + "</span></div>" +
          '<span class="changelog-date">' + entry.date + "</span>" +
          "</div>" +
          '<ul class="changelog-items">' + itemsHtml + "</ul>" +
          "</article>"
        );
      })
      .join("");
  }

  document.querySelectorAll(".lang-btn").forEach(function (btn) {
    btn.addEventListener("click", function () {
      var next = btn.getAttribute("data-lang");
      if (!I18N[next]) return;
      currentLang = next;
      try {
        localStorage.setItem(LANG_KEY, next);
      } catch (_) {}
      applyTranslations(next);
    });
  });

  // Screenshot gallery switcher
  var phoneGrid = document.getElementById("gallery-phone");
  var tvGrid = document.getElementById("gallery-tv");
  document.querySelectorAll(".gallery-tab").forEach(function (tab) {
    tab.addEventListener("click", function () {
      var target = tab.getAttribute("data-gallery");
      document.querySelectorAll(".gallery-tab").forEach(function (t) {
        t.classList.toggle("active", t === tab);
      });
      if (phoneGrid && tvGrid) {
        phoneGrid.classList.toggle("is-hidden", target !== "phone");
        tvGrid.classList.toggle("is-hidden", target !== "tv");
      }
    });
  });

  // Lightbox viewer
  var lightbox = document.getElementById("lightbox");
  var lightboxImg = document.getElementById("lightbox-img");
  var lightboxCap = document.getElementById("lightbox-caption");
  var lightboxClose = document.getElementById("lightbox-close");

  function closeLightbox() {
    if (lightbox) lightbox.classList.add("is-hidden");
  }

  document.querySelectorAll(".shot-card").forEach(function (card) {
    card.addEventListener("click", function () {
      var img = card.querySelector("img");
      var cap = card.querySelector("figcaption");
      if (!img || !lightbox || !lightboxImg) return;
      lightboxImg.src = img.getAttribute("src");
      lightboxImg.alt = img.getAttribute("alt") || "";
      if (lightboxCap) lightboxCap.textContent = cap ? cap.textContent : "";
      lightbox.classList.remove("is-hidden");
    });
  });

  if (lightboxClose) lightboxClose.addEventListener("click", closeLightbox);
  if (lightbox) {
    lightbox.addEventListener("click", function (e) {
      if (e.target === lightbox) closeLightbox();
    });
  }
  document.addEventListener("keydown", function (e) {
    if (e.key === "Escape") closeLightbox();
  });

  applyTranslations(currentLang);
})();
