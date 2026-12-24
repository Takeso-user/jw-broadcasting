import {
  QUALITY_STORAGE_KEY,
  allSettled,
  clearApiCache,
  fetchCategory,
  fetchHomeData,
  fetchLanguages,
  filterPlayableVideos,
  formatDuration,
  getBestImage,
  sortLanguagesWithPopular,
} from "./api.js";
import {
  detectDefaultJwLangCode,
  getFallbackLangName,
  getQualityOptions,
  t,
} from "./i18n.js";
import { TVNavigation } from "./navigation.js";
import { StreamingPlayer } from "./player.js";

const LANG_STORAGE_KEY = "jw_tv_lang";

class JWVideoTVApp {
  constructor() {
    this.langCode = localStorage.getItem(LANG_STORAGE_KEY) || detectDefaultJwLangCode();
    this.languages = [];
    this.homeData = null;

    // Navigation history stack: [{ type: "home" } | { type: "category", key, title, breadcrumb }]
    this.viewStack = [];
    this.activeModal = null; // "language" | "quality" | null
    this.lastFocusBeforeModal = null;
    this.lastFocusBeforePlayer = null;
    this.renderToken = 0;

    this.topbar = document.getElementById("topbar");
    this.topNav = document.getElementById("top-nav");
    this.backBtn = document.getElementById("nav-back-btn");
    this.navHomeBtn = document.getElementById("nav-home-btn");
    this.navLatestBtn = document.getElementById("nav-latest-btn");
    this.navCategoriesBtn = document.getElementById("nav-categories-btn");
    this.navQualityBtn = document.getElementById("nav-quality-btn");
    this.navLangBtn = document.getElementById("nav-lang-btn");
    this.contentRoot = document.getElementById("app-content");
    this.offlineBanner = document.getElementById("offline-banner");
    this.offlineBannerText = document.getElementById("offline-banner-text");
    this.modalOverlay = document.getElementById("modal-overlay");
    this.modalBox = document.getElementById("modal-box");
    this.modalTitle = document.getElementById("modal-title");
    this.modalCloseBtn = document.getElementById("modal-close-btn");
    this.modalSearchWrap = document.getElementById("modal-search-wrap");
    this.modalSearchInput = document.getElementById("modal-search-input");
    this.modalList = document.getElementById("modal-list");
    this.playerRoot = document.getElementById("player-root");

    this.nav = new TVNavigation({
      onBack: () => this.handleBack(),
      onMediaKey: (action) => this.player.handleMediaKey(action),
    });

    this.player = new StreamingPlayer({
      root: this.playerRoot,
      navigation: this.nav,
      getLanguages: () => this.languages,
      getAppLangCode: () => this.langCode,
      onClose: () => this._onPlayerClosed(),
    });
  }

  _t(key, params) {
    return t(this.langCode, key, params);
  }

  _applyStaticLocale() {
    if (document.documentElement) {
      document.documentElement.lang = this._t("htmlLang");
    }
    this.backBtn.setAttribute("aria-label", this._t("navBack"));
    if (this.topNav) this.topNav.setAttribute("aria-label", this._t("navSections"));
    this.navHomeBtn.textContent = this._t("navHome");
    this.navLatestBtn.textContent = this._t("navLatest");
    this.navCategoriesBtn.textContent = this._t("navCategories");
    this.navQualityBtn.setAttribute("aria-label", this._t("navQualityAria"));
    this.navLangBtn.setAttribute("aria-label", this._t("navLangAria"));
    if (this.offlineBannerText) {
      this.offlineBannerText.textContent = this._t("offlineBanner");
    }
    this.modalCloseBtn.setAttribute("aria-label", this._t("modalCloseAria"));
    this.modalSearchInput.placeholder = this._t("modalLangSearchPlaceholder");
    this.playerRoot.setAttribute("aria-label", this._t("playerAria"));
    this._updateQualityButton();
    this._updateLangButton();
    this.player.applyLocale();
  }

  async init() {
    this.nav.init();
    this._bindTopbar();
    this._bindModal();
    this._bindNetworkEvents();
    this._applyStaticLocale();

    this._renderLoading(this._t("connectingApp"));

    // Load languages in parallel with home catalog
    const langsPromise = fetchLanguages(this.langCode)
      .then((list) => {
        this.languages = list;
        this._updateLangButton();
      })
      .catch((err) => {
        console.warn("Failed to load languages list:", err);
      });

    await this.navigateToHome({ replace: true });
    await langsPromise;
  }

  _bindTopbar() {
    this.backBtn.addEventListener("click", () => this.handleBack());
    this.navHomeBtn.addEventListener("click", () => this.navigateToHome({ replace: true }));
    this.navLatestBtn.addEventListener("click", () => {
      this.navigateToCategory("LatestVideos", this._t("navLatest"));
    });
    this.navCategoriesBtn.addEventListener("click", () => {
      const current = this.viewStack[this.viewStack.length - 1];
      if (current && current.type === "home") {
        const section = document.getElementById("section-categories");
        if (section) {
          const firstCard = section.querySelector("[data-focusable]");
          if (firstCard) this.nav.focus(firstCard);
        }
      } else {
        this.navigateToHome({ replace: true }).then(() => {
          const section = document.getElementById("section-categories");
          const firstCard = section ? section.querySelector("[data-focusable]") : null;
          if (firstCard) this.nav.focus(firstCard);
        });
      }
    });
    this.navQualityBtn.addEventListener("click", () => this.openQualityModal());
    this.navLangBtn.addEventListener("click", () => this.openLanguageModal());
  }

  _bindNetworkEvents() {
    const syncNetworkState = () => {
      const offline = navigator.onLine === false;
      if (this.offlineBanner) {
        this.offlineBanner.hidden = !offline;
      }
    };
    window.addEventListener("offline", syncNetworkState);
    window.addEventListener("online", () => {
      syncNetworkState();
      // If currently showing an error screen, auto-retry when network returns
      const retryBtn = this.contentRoot.querySelector("#retry-view-btn");
      if (retryBtn) retryBtn.click();
    });
    syncNetworkState();
  }

  _bindModal() {
    this.modalCloseBtn.addEventListener("click", () => this.closeModal());
    this.modalOverlay.addEventListener("click", (e) => {
      if (e.target === this.modalOverlay) this.closeModal();
    });
    this.modalSearchInput.addEventListener("input", () => {
      if (this.activeModal === "language") {
        this._renderLanguageItems(this.modalSearchInput.value);
      }
    });
  }

  _getCurrentLanguageName() {
    const found = this.languages.find((l) => l.code === this.langCode);
    const raw = found ? found.vernacular || found.name || this.langCode : getFallbackLangName(this.langCode);
    return raw ? raw.charAt(0).toUpperCase() + raw.slice(1) : raw;
  }

  _updateLangButton() {
    const label = this._getCurrentLanguageName();
    this.navLangBtn.querySelector(".btn-text").textContent = label;
  }

  _updateQualityButton() {
    const pref = localStorage.getItem(QUALITY_STORAGE_KEY) || "auto";
    const options = getQualityOptions(this.langCode);
    const opt = options.find((o) => o.value === pref) || options[0];
    this.navQualityBtn.querySelector(".btn-text").textContent = opt.label;
  }

  _updateTopbarState() {
    const current = this.viewStack[this.viewStack.length - 1];
    const isHome = !current || current.type === "home";
    this.backBtn.hidden = isHome;
    this.navHomeBtn.classList.toggle("is-active", isHome);
    this.navLatestBtn.classList.toggle("is-active", Boolean(current && current.key === "LatestVideos"));
  }

  _saveCurrentViewFocus() {
    const current = this.viewStack[this.viewStack.length - 1];
    if (!current) return;
    current.scrollTop = this.contentRoot.scrollTop;
    const active = this.nav.currentFocused || document.activeElement;
    if (active && this.contentRoot.contains(active) && active.dataset.focusId) {
      current.focusId = active.dataset.focusId;
    }
  }

  async navigateToHome({ replace = false } = {}) {
    if (!replace) this._saveCurrentViewFocus();
    const view = { type: "home", title: this._t("navHome"), scrollTop: 0, focusId: null };
    if (replace) {
      this.viewStack = [view];
    } else {
      this.viewStack.push(view);
    }
    this._updateTopbarState();
    await this._renderHome(view);
  }

  async navigateToCategory(key, title = "") {
    this._saveCurrentViewFocus();
    const prev = this.viewStack[this.viewStack.length - 1];
    const breadcrumb = prev && prev.breadcrumb
      ? [...prev.breadcrumb, { key: prev.key, title: prev.title }]
      : [{ key: null, title: this._t("navHome") }];

    const view = {
      type: "category",
      key,
      title: title || key,
      breadcrumb,
      scrollTop: 0,
      focusId: null,
    };
    this.viewStack.push(view);
    this._updateTopbarState();
    await this._renderCategory(view);
  }

  async handleBack() {
    if (this.player.isOpen) {
      this.player.close();
      return;
    }
    if (this.activeModal) {
      this.closeModal();
      return;
    }
    if (this.viewStack.length > 1) {
      this.viewStack.pop();
      const target = this.viewStack[this.viewStack.length - 1];
      this._updateTopbarState();
      if (target.type === "home") {
        await this._renderHome(target, { restore: true });
      } else {
        await this._renderCategory(target, { restore: true });
      }
      return;
    }
    // On Home: if scrolled down, return to top; otherwise show Samsung TV Exit Confirmation modal
    if (this.contentRoot.scrollTop > 40) {
      this.contentRoot.scrollTo({ top: 0, behavior: "smooth" });
      this.nav.focusFirst(this.contentRoot);
      return;
    }
    this.openExitModal();
  }

  openExitModal() {
    this.lastFocusBeforeModal = this.nav.currentFocused || document.activeElement;
    this.activeModal = "exit";
    this.modalTitle.textContent = this._t("exitTitle");
    this.modalSearchWrap.hidden = true;
    this.modalList.innerHTML = `
      <div class="modal-confirm-body">
        <p class="modal-confirm-text">${this._escape(this._t("exitConfirmText"))}</p>
        <div class="modal-confirm-actions" data-row>
          <button type="button" class="pill-btn" id="exit-cancel-btn" data-focusable>${this._escape(this._t("stay"))}</button>
          <button type="button" class="pill-btn primary" id="exit-confirm-btn" data-focusable>${this._escape(this._t("exit"))}</button>
        </div>
      </div>
    `;

    const cancelBtn = this.modalList.querySelector("#exit-cancel-btn");
    const confirmBtn = this.modalList.querySelector("#exit-confirm-btn");

    cancelBtn.addEventListener("click", () => this.closeModal());
    confirmBtn.addEventListener("click", () => {
      this.closeModal();
      try {
        if (window.tizen && window.tizen.application) {
          window.tizen.application.getCurrentApplication().exit();
        }
      } catch (e) {
        // Browser fallback when not running on physical Tizen TV
      }
    });

    this.modalOverlay.hidden = false;
    this.nav.setScope(this.modalBox);
    this.nav.focus(cancelBtn, { scroll: false });
  }

  _renderLoading(message = null) {
    const label = message || this._t("loadingGeneric");
    this.contentRoot.innerHTML = `
      <div class="state-screen">
        <div class="spinner-ring"></div>
        <p class="state-text">${this._escape(label)}</p>
      </div>
    `;
  }

  _renderError(message, onRetry) {
    this.contentRoot.innerHTML = `
      <div class="state-screen">
        <p class="state-title">${this._escape(this._t("errorTitle"))}</p>
        <p class="state-text">${this._escape(message)}</p>
        <button type="button" class="pill-btn primary" id="retry-view-btn" data-focusable>${this._escape(this._t("retry"))}</button>
      </div>
    `;
    const btn = this.contentRoot.querySelector("#retry-view-btn");
    btn.addEventListener("click", onRetry);
    this.nav.focus(btn, { scroll: false });
  }

  async _renderHome(view, { restore = false } = {}) {
    const token = ++this.renderToken;
    this._renderLoading(this._t("loadingCatalog"));

    try {
      const data = await fetchHomeData(this.langCode);
      if (token !== this.renderToken) return;
      this.homeData = data;

      const frag = document.createDocumentFragment();

      // 1. Hero Spotlight (FeaturedLibraryVideos)
      const featured = data.featuredVideos[0] || data.latestVideos[0];
      const featuredTitle = (data.featuredCategory && data.featuredCategory.name) || this._t("featuredEyebrow");
      const latestTitle = (data.latestCategory && data.latestCategory.name) || this._t("navLatest");
      if (featured) {
        const watchAllQueue = this._dedupeMedia([...data.featuredVideos, ...data.latestVideos]);
        const hero = this._buildHeroSection({
          eyebrow: featuredTitle,
          media: featured,
          primaryLabel: this._t("heroWatch"),
          onPrimary: () => this.openPlayer(watchAllQueue, 0, featuredTitle),
          secondaryLabel: this._t("heroWatchNow"),
          onSecondary: () => this.openPlayer(this._shuffle(watchAllQueue), 0, this._t("continuousPlay")),
        });
        frag.appendChild(hero);
      }

      // 2. Latest Videos Rail
      if (data.latestVideos.length) {
        const latestRail = this._buildVideoRailSection({
          id: "section-latest",
          title: latestTitle,
          count: data.latestVideos.length,
          videos: data.latestVideos.slice(0, 18),
          onPlayVideo: (idx) => this.openPlayer(data.latestVideos, idx, latestTitle),
          onPlayAll: () => this.openPlayer(data.latestVideos, 0, latestTitle),
          onShuffle: () =>
            this.openPlayer(this._shuffle(data.latestVideos), 0, `${latestTitle} · ${this._t("shuffleSuffix")}`),
          onSeeAll: () => this.navigateToCategory("LatestVideos", latestTitle),
        });
        frag.appendChild(latestRail);
      }

      // 3. Video Categories Grid (VideoOnDemand)
      if (data.categories.length) {
        const catSection = document.createElement("section");
        catSection.className = "tv-section";
        catSection.id = "section-categories";
        catSection.innerHTML = `
          <div class="section-header">
            <div class="section-title-wrap">
              <h2 class="section-title">${this._escape(this._t("videoCategories"))}</h2>
              <span class="section-count">${data.categories.length}</span>
            </div>
          </div>
          <div class="category-grid" data-nav-section data-grid="4"></div>
        `;
        const grid = catSection.querySelector(".category-grid");
        data.categories.forEach((cat) => {
          grid.appendChild(this._buildCategoryCard(cat));
        });
        frag.appendChild(catSection);
      }

      this.contentRoot.innerHTML = "";
      this.contentRoot.appendChild(frag);
      this._restoreOrFocus(view, restore);
    } catch (err) {
      if (token !== this.renderToken) return;
      this._renderError(err.message || this._t("errorConnect"), () => {
        clearApiCache();
        this._renderHome(view);
      });
    }
  }

  async _renderCategory(view, { restore = false } = {}) {
    const token = ++this.renderToken;
    this._renderLoading(this._t("loadingCategory", { title: view.title }));

    try {
      // First fetch category structure (if container, mediaLimit=0 keeps initial load fast;
      // if ondemand leaf, fetch full media)
      let res = await fetchCategory(this.langCode, view.key, { detailed: 1 });
      if (token !== this.renderToken) return;

      const cat = res.category;
      if (!cat) throw new Error(this._t("errorCategoryNotFound"));
      view.title = cat.name || view.title;

      const isContainer = cat.type === "container" && Array.isArray(cat.subcategories) && cat.subcategories.length > 0;

      if (isContainer) {
        await this._renderContainerCategory(view, cat, token, restore);
      } else {
        await this._renderLeafCategory(view, cat, res.pagination, token, restore);
      }
    } catch (err) {
      if (token !== this.renderToken) return;
      this._renderError(err.message || this._t("errorLoadCategory"), () => {
        this._renderCategory(view);
      });
    }
  }

  async _renderContainerCategory(view, cat, token, restore) {
    const visibleSubs = (cat.subcategories || []).filter(
      (s) => !(s.tags || []).includes("WebExclude")
    );

    const frag = document.createDocumentFragment();

    // Category header + breadcrumb + actions
    const header = document.createElement("section");
    header.className = "cat-header";
    header.dataset.scrollTop = "1";
    const crumbsHtml = (view.breadcrumb || [])
      .map((c) => `<span>${this._escape(c.title)}</span>`)
      .join('<span class="crumb-sep">›</span>');
    header.innerHTML = `
      <div class="breadcrumbs">${crumbsHtml}<span class="crumb-sep">›</span><span class="crumb-current">${this._escape(cat.name)}</span></div>
      <div class="cat-header-row">
        <div>
          <h1 class="cat-title">${this._escape(cat.name)}</h1>
          ${cat.description ? `<p class="cat-desc">${this._escape(cat.description)}</p>` : ""}
        </div>
        <div class="cat-actions" id="container-actions" data-row data-nav-section></div>
      </div>
    `;
    frag.appendChild(header);

    const featuredSlot = document.createElement("div");
    featuredSlot.id = "container-featured-slot";
    frag.appendChild(featuredSlot);

    const nestedContainers = visibleSubs.filter((s) => s.type === "container");
    const onDemandSubs = visibleSubs.filter((s) => s.type !== "container");

    if (nestedContainers.length) {
      const subSection = document.createElement("section");
      subSection.className = "tv-section";
      subSection.innerHTML = `
        <div class="section-header">
          <div class="section-title-wrap">
            <h2 class="section-title">${this._escape(this._t("sections"))}</h2>
            <span class="section-count">${nestedContainers.length}</span>
          </div>
        </div>
        <div class="category-grid" data-nav-section data-grid="4"></div>
      `;
      const grid = subSection.querySelector(".category-grid");
      nestedContainers.forEach((sub) => grid.appendChild(this._buildCategoryCard(sub)));
      frag.appendChild(subSection);
    }

    const railsContainer = document.createElement("div");
    railsContainer.className = "rails-stack";
    frag.appendChild(railsContainer);

    this.contentRoot.innerHTML = "";
    this.contentRoot.appendChild(frag);

    // Fetch on-demand subcategories in controlled batches
    const loadedSubResults = [];
    const batchSize = 4;
    for (let i = 0; i < onDemandSubs.length; i += batchSize) {
      const batch = onDemandSubs.slice(i, i + batchSize);
      const settled = await allSettled(
        batch.map((sub) => fetchCategory(this.langCode, sub.key, { detailed: 1 }))
      );
      if (token !== this.renderToken) return;

      settled.forEach((result, idx) => {
        if (result.status !== "fulfilled" || !result.value || !result.value.category) return;
        const subCat = result.value.category;
        const videos = filterPlayableVideos(subCat.media || []);
        if (!videos.length) return;
        loadedSubResults.push({ subMeta: batch[idx], subCat, videos });
      });
    }

    if (token !== this.renderToken) return;

    const allCategoryVideos = [];

    for (const { subCat, videos } of loadedSubResults) {
      const isFeaturedSub =
        subCat.key.endsWith("Featured") ||
        (subCat.tags || []).includes("Featured") ||
        (subCat.tags || []).includes("WebFeatured");

      if (isFeaturedSub && featuredSlot.childElementCount === 0) {
        const hero = this._buildHeroSection({
          eyebrow: subCat.name || this._t("featuredEyebrow"),
          media: videos[0],
          compact: true,
          primaryLabel: this._t("heroWatch"),
          onPrimary: () => this.openPlayer(videos, 0, subCat.name || cat.name),
          secondaryLabel: videos.length > 1 ? this._t("allFeatured", { count: videos.length }) : null,
          onSecondary: videos.length > 1 ? () => this.navigateToCategory(subCat.key, subCat.name) : null,
        });
        featuredSlot.appendChild(hero);
      } else {
        allCategoryVideos.push(...videos);
        const rail = this._buildVideoRailSection({
          id: `rail-${subCat.key}`,
          title: subCat.name,
          count: videos.length,
          videos: videos.slice(0, 20),
          onPlayVideo: (idx) => this.openPlayer(videos, idx, subCat.name),
          onPlayAll: () => this.openPlayer(videos, 0, subCat.name),
          onShuffle: () =>
            this.openPlayer(this._shuffle(videos), 0, `${subCat.name} · ${this._t("shuffleSuffix")}`),
          onSeeAll: () => this.navigateToCategory(subCat.key, subCat.name),
        });
        railsContainer.appendChild(rail);
      }
    }

    // Add Play All / Shuffle for entire container category
    const combinedQueue = this._dedupeMedia(allCategoryVideos);
    if (combinedQueue.length) {
      const actionsWrap = header.querySelector("#container-actions");
      actionsWrap.appendChild(
        this._makePillBtn(this._t("playAll"), true, () =>
          this.openPlayer(combinedQueue, 0, cat.name)
        )
      );
      actionsWrap.appendChild(
        this._makePillBtn(this._t("shuffle"), false, () =>
          this.openPlayer(this._shuffle(combinedQueue), 0, `${cat.name} · ${this._t("shuffleSuffix")}`)
        )
      );
    }

    if (!nestedContainers.length && !loadedSubResults.length) {
      railsContainer.innerHTML = `<div class="empty-msg">${this._escape(this._t("emptyCategory"))}</div>`;
    }

    this._restoreOrFocus(view, restore);
  }

  async _renderLeafCategory(view, cat, pagination, token, restore) {
    let videos = filterPlayableVideos(cat.media || []);
    const totalCount = (pagination && pagination.totalCount) || videos.length;

    const frag = document.createDocumentFragment();
    const header = document.createElement("section");
    header.className = "cat-header";
    header.dataset.scrollTop = "1";
    const crumbsHtml = (view.breadcrumb || [])
      .map((c) => `<span>${this._escape(c.title)}</span>`)
      .join('<span class="crumb-sep">›</span>');

    header.innerHTML = `
      <div class="breadcrumbs">${crumbsHtml}<span class="crumb-sep">›</span><span class="crumb-current">${this._escape(cat.name)}</span></div>
      <div class="cat-header-row">
        <div>
          <h1 class="cat-title">${this._escape(cat.name)} <span class="cat-count">${totalCount}</span></h1>
          ${cat.description ? `<p class="cat-desc">${this._escape(cat.description)}</p>` : ""}
        </div>
        <div class="cat-actions" id="leaf-actions" data-row data-nav-section></div>
      </div>
    `;
    frag.appendChild(header);

    const actionsWrap = header.querySelector("#leaf-actions");
    if (videos.length) {
      actionsWrap.appendChild(
        this._makePillBtn(this._t("playAll"), true, () => this.openPlayer(videos, 0, cat.name))
      );
      actionsWrap.appendChild(
        this._makePillBtn(this._t("shuffle"), false, () =>
          this.openPlayer(this._shuffle(videos), 0, `${cat.name} · ${this._t("shuffleSuffix")}`)
        )
      );
    }

    const gridSection = document.createElement("section");
    gridSection.className = "tv-section";
    const grid = document.createElement("div");
    grid.className = "video-grid";
    grid.dataset.navSection = "";
    grid.dataset.grid = "4";
    gridSection.appendChild(grid);

    const appendCards = (items, startIdx) => {
      items.forEach((media, i) => {
        const index = startIdx + i;
        grid.appendChild(
          this._buildVideoCard(media, {
            focusId: `leaf-${cat.key}-${index}`,
            onClick: () => this.openPlayer(videos, index, cat.name),
          })
        );
      });
    };

    if (videos.length) {
      appendCards(videos, 0);
    } else {
      gridSection.innerHTML = `<div class="empty-msg">${this._escape(this._t("emptyLeaf"))}</div>`;
    }

    // Load more support if paginated
    if (pagination && videos.length < pagination.totalCount) {
      const moreWrap = document.createElement("div");
      moreWrap.className = "load-more-wrap";
      moreWrap.dataset.navSection = "";
      const moreBtn = this._makePillBtn(
        this._t("loadMore", { loaded: videos.length, total: pagination.totalCount }),
        false,
        async () => {
          moreBtn.disabled = true;
          moreBtn.textContent = this._t("loadingGeneric");
          try {
            const nextRes = await fetchCategory(this.langCode, view.key, {
              detailed: 1,
              offset: videos.length,
            });
            if (token !== this.renderToken) return;
            const nextBatch = filterPlayableVideos((nextRes.category && nextRes.category.media) || []);
            const prevLen = videos.length;
            videos = [...videos, ...nextBatch];
            appendCards(nextBatch, prevLen);
            const nextTotal = (nextRes.pagination && nextRes.pagination.totalCount) || videos.length;
            if (!nextBatch.length || videos.length >= nextTotal) {
              moreWrap.remove();
            } else {
              moreBtn.disabled = false;
              moreBtn.textContent = this._t("loadMore", { loaded: videos.length, total: nextTotal });
            }
          } catch (e) {
            moreBtn.disabled = false;
            moreBtn.textContent = this._t("retryLoad");
          }
        }
      );
      moreWrap.appendChild(moreBtn);
      gridSection.appendChild(moreWrap);
    }

    frag.appendChild(gridSection);
    this.contentRoot.innerHTML = "";
    this.contentRoot.appendChild(frag);
    this._restoreOrFocus(view, restore);
  }

  _buildHeroSection({ eyebrow, media, compact = false, primaryLabel, onPrimary, secondaryLabel, onSecondary }) {
    const section = document.createElement("section");
    section.className = `hero-banner${compact ? " is-compact" : ""}`;
    section.dataset.navSection = "";
    section.dataset.scrollTop = "1";
    const imgUrl = getBestImage(media.images, true);
    const dur = media.durationFormattedHHMM || formatDuration(media.duration);

    section.innerHTML = `
      <div class="hero-backdrop">
        ${imgUrl ? `<img src="${imgUrl}" alt="">` : ""}
        <div class="hero-scrim"></div>
      </div>
      <div class="hero-content">
        <span class="hero-eyebrow">${this._escape(eyebrow)}</span>
        <h1 class="hero-title">${this._escape(media.title || "")}</h1>
        <div class="hero-meta">
          <span class="hero-chip">${this._escape(this._t("streamingHd"))}</span>
          ${dur ? `<span class="hero-chip">${this._escape(dur)}</span>` : ""}
          ${media.availableLanguages && media.availableLanguages.length ? `<span class="hero-chip">${this._escape(this._t("langsCount", { count: media.availableLanguages.length }))}</span>` : ""}
        </div>
        <div class="hero-actions" data-row></div>
      </div>
    `;

    const actions = section.querySelector(".hero-actions");
    const primaryBtn = this._makePillBtn(primaryLabel, true, onPrimary);
    primaryBtn.dataset.focusId = `hero-primary-${media.languageAgnosticNaturalKey || media.guid || "main"}`;
    actions.appendChild(primaryBtn);

    if (secondaryLabel && onSecondary) {
      const secBtn = this._makePillBtn(secondaryLabel, false, onSecondary);
      secBtn.dataset.focusId = `hero-secondary-${media.languageAgnosticNaturalKey || media.guid || "main"}`;
      actions.appendChild(secBtn);
    }

    return section;
  }

  _buildVideoRailSection({ id, title, count, videos, onPlayVideo, onPlayAll, onShuffle, onSeeAll }) {
    const section = document.createElement("section");
    section.className = "tv-section";
    if (id) section.id = id;

    section.innerHTML = `
      <div class="section-header">
        <div class="section-title-wrap">
          <h2 class="section-title">${this._escape(title)}</h2>
          <span class="section-count">${count}</span>
        </div>
        <div class="section-actions" data-row data-nav-section></div>
      </div>
      <div class="video-rail" data-rail data-nav-section></div>
    `;

    const actions = section.querySelector(".section-actions");
    if (onPlayAll) {
      const b = this._makeMiniBtn(this._t("railPlayAll"), onPlayAll);
      b.dataset.focusId = `${id}-playall`;
      actions.appendChild(b);
    }
    if (onShuffle) {
      const b = this._makeMiniBtn(this._t("railShuffle"), onShuffle);
      b.dataset.focusId = `${id}-shuffle`;
      actions.appendChild(b);
    }
    if (onSeeAll) {
      const b = this._makeMiniBtn(this._t("railSeeAll"), onSeeAll);
      b.dataset.focusId = `${id}-seeall`;
      actions.appendChild(b);
    }

    const rail = section.querySelector(".video-rail");
    videos.forEach((media, idx) => {
      rail.appendChild(
        this._buildVideoCard(media, {
          focusId: `${id}-card-${idx}`,
          onClick: () => onPlayVideo(idx),
        })
      );
    });

    if (onSeeAll) {
      const seeAllCard = document.createElement("button");
      seeAllCard.type = "button";
      seeAllCard.className = "see-all-card";
      seeAllCard.dataset.focusable = "";
      seeAllCard.dataset.focusId = `${id}-seeall-card`;
      seeAllCard.innerHTML = `
        <span class="see-all-arrow">→</span>
        <span class="see-all-label">${this._escape(this._t("seeAllLabel"))}</span>
        <span class="see-all-sub">${this._escape(this._t("videosCount", { count }))}</span>
      `;
      seeAllCard.addEventListener("click", onSeeAll);
      rail.appendChild(seeAllCard);
    }

    return section;
  }

  _buildVideoCard(media, { focusId, onClick }) {
    const card = document.createElement("button");
    card.type = "button";
    card.className = "video-card";
    card.dataset.focusable = "";
    if (focusId) card.dataset.focusId = focusId;

    const thumb = getBestImage(media.images, false);
    const dur = media.durationFormattedHHMM || formatDuration(media.duration);
    const fallbackTitle = this._t("videoFallback");

    card.innerHTML = `
      <div class="card-thumb">
        ${thumb ? `<img src="${thumb}" alt="" loading="lazy" decoding="async">` : `<div class="card-fallback">${this._escape(media.title || fallbackTitle)}</div>`}
        ${dur ? `<span class="card-duration">${this._escape(dur)}</span>` : ""}
      </div>
      <div class="card-body">
        <p class="card-title">${this._escape(media.title || fallbackTitle)}</p>
      </div>
    `;
    card.addEventListener("click", onClick);
    return card;
  }

  _buildCategoryCard(cat) {
    const card = document.createElement("button");
    card.type = "button";
    card.className = "category-card";
    card.dataset.focusable = "";
    card.dataset.focusId = `cat-${cat.key}`;

    const thumb = getBestImage(cat.images, false);
    card.innerHTML = `
      <div class="cat-card-bg">
        ${thumb ? `<img src="${thumb}" alt="" loading="lazy" decoding="async">` : ""}
        <div class="cat-card-scrim"></div>
      </div>
      <div class="cat-card-label">
        <span class="cat-card-title">${this._escape(cat.name || cat.key)}</span>
      </div>
    `;
    card.addEventListener("click", () => this.navigateToCategory(cat.key, cat.name));
    return card;
  }

  _makePillBtn(text, isPrimary, onClick) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `pill-btn${isPrimary ? " primary" : ""}`;
    btn.dataset.focusable = "";
    btn.textContent = text;
    btn.addEventListener("click", onClick);
    return btn;
  }

  _makeMiniBtn(text, onClick) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "mini-btn";
    btn.dataset.focusable = "";
    btn.textContent = text;
    btn.addEventListener("click", onClick);
    return btn;
  }

  _restoreOrFocus(view, restore) {
    if (restore) {
      this.contentRoot.scrollTop = view.scrollTop || 0;
      if (view.focusId) {
        const el = this.contentRoot.querySelector(`[data-focus-id="${CSS.escape(view.focusId)}"]`);
        if (el) {
          this.nav.focus(el, { scroll: false });
          return;
        }
      }
    } else {
      this.contentRoot.scrollTop = 0;
    }
    const first = this.contentRoot.querySelector("[data-focusable]");
    if (first) {
      this.nav.focus(first, { scroll: false });
    }
  }

  openPlayer(playlist, startIndex = 0, contextTitle = "") {
    if (!playlist || !playlist.length) return;
    this.lastFocusBeforePlayer = this.nav.currentFocused || document.activeElement;
    this.player.open({
      playlist,
      startIndex,
      langCode: this.langCode,
      contextTitle,
    });
  }

  _onPlayerClosed() {
    this.nav.setScope(null);
    if (this.lastFocusBeforePlayer && document.contains(this.lastFocusBeforePlayer)) {
      this.nav.focus(this.lastFocusBeforePlayer, { scroll: false });
    } else {
      this.nav.focusFirst(this.contentRoot);
    }
  }

  // ---- Modals (Global Language & Global Quality) ----

  openQualityModal() {
    this.lastFocusBeforeModal = this.nav.currentFocused || document.activeElement;
    this.activeModal = "quality";
    this.modalTitle.textContent = this._t("defaultQualityTitle");
    this.modalSearchWrap.hidden = true;
    this.modalList.innerHTML = "";

    const currentPref = localStorage.getItem(QUALITY_STORAGE_KEY) || "auto";
    getQualityOptions(this.langCode).forEach((opt) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `modal-item${currentPref === opt.value ? " is-selected" : ""}`;
      btn.dataset.focusable = "";
      btn.innerHTML = `
        <span class="modal-item-title">${this._escape(opt.label)}</span>
        <span class="modal-item-sub">${this._escape(opt.desc)}</span>
        ${currentPref === opt.value ? '<span class="modal-check">✓</span>' : ""}
      `;
      btn.addEventListener("click", () => {
        localStorage.setItem(QUALITY_STORAGE_KEY, opt.value);
        this.player.preferredQuality = opt.value;
        this._updateQualityButton();
        this.closeModal();
      });
      this.modalList.appendChild(btn);
    });

    this.modalOverlay.hidden = false;
    this.nav.setScope(this.modalBox);
    const sel = this.modalList.querySelector(".is-selected") || this.modalList.querySelector("[data-focusable]");
    this.nav.focus(sel || this.modalCloseBtn);
  }

  async openLanguageModal() {
    this.lastFocusBeforeModal = this.nav.currentFocused || document.activeElement;
    this.activeModal = "language";
    this.modalTitle.textContent = this._t("selectLanguageTitle");
    this.modalSearchWrap.hidden = false;
    this.modalSearchInput.value = "";
    this.modalList.innerHTML = `<div class="modal-loading">${this._escape(this._t("loadingLanguages"))}</div>`;

    this.modalOverlay.hidden = false;
    this.nav.setScope(this.modalBox);

    if (!this.languages.length) {
      try {
        this.languages = await fetchLanguages(this.langCode);
      } catch {
        this.languages = [
          { code: "E", vernacular: "English", name: "English", locale: "en" },
          { code: "U", vernacular: "Русский", name: "Russian", locale: "ru" },
          { code: "K", vernacular: "Українська", name: "Ukrainian", locale: "uk" },
          { code: "P", vernacular: "Polski", name: "Polish", locale: "pl" },
        ];
      }
    }

    this._renderLanguageItems("");
    const sel = this.modalList.querySelector(".is-selected") || this.modalList.querySelector("[data-focusable]");
    this.nav.focus(sel || this.modalSearchInput);
  }

  _renderLanguageItems(query = "") {
    const q = query.trim().toLowerCase();
    const { popular, rest } = sortLanguagesWithPopular(this.languages);
    const allOrdered = [...popular, ...rest];

    const matches = q
      ? allOrdered.filter((l) => {
          const v = (l.vernacular || "").toLowerCase();
          const n = (l.name || "").toLowerCase();
          const loc = (l.locale || "").toLowerCase();
          return v.includes(q) || n.includes(q) || loc.includes(q);
        })
      : allOrdered;

    // Render up to 120 items for instant TV rendering; user can search any of 1000+ languages
    const slice = matches.slice(0, 120);
    this.modalList.innerHTML = "";

    if (!slice.length) {
      this.modalList.innerHTML = `<div class="modal-loading">${this._escape(this._t("noLanguagesFound"))}</div>`;
      return;
    }

    slice.forEach((lang) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `modal-item${lang.code === this.langCode ? " is-selected" : ""}`;
      btn.dataset.focusable = "";
      btn.innerHTML = `
        <span class="modal-item-title">${this._escape(lang.vernacular || lang.name || lang.code)}</span>
        <span class="modal-item-sub">${this._escape(lang.name && lang.name !== lang.vernacular ? lang.name : lang.locale || lang.code)}</span>
        ${lang.code === this.langCode ? '<span class="modal-check">✓</span>' : ""}
      `;
      btn.addEventListener("click", async () => {
        const changed = lang.code !== this.langCode;
        this.langCode = lang.code;
        localStorage.setItem(LANG_STORAGE_KEY, lang.code);
        this._applyStaticLocale();
        this.closeModal();
        if (changed) {
          clearApiCache();
          // Refresh language names in new locale asynchronously
          fetchLanguages(this.langCode).then((l) => {
            this.languages = l;
            this._updateLangButton();
          }).catch(() => {});
          await this.navigateToHome({ replace: true });
        }
      });
      this.modalList.appendChild(btn);
    });
  }

  closeModal() {
    if (!this.activeModal) return;
    this.activeModal = null;
    this.modalOverlay.hidden = true;
    this.nav.setScope(null);
    if (this.lastFocusBeforeModal && document.contains(this.lastFocusBeforeModal)) {
      this.nav.focus(this.lastFocusBeforeModal, { scroll: false });
    } else {
      this.nav.focusFirst();
    }
  }

  _dedupeMedia(list) {
    const seen = new Set();
    const out = [];
    for (const item of list) {
      const key = item.languageAgnosticNaturalKey || item.guid || item.title;
      if (!key || seen.has(key)) continue;
      seen.add(key);
      out.push(item);
    }
    return out;
  }

  _shuffle(list) {
    const arr = [...list];
    for (let i = arr.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [arr[i], arr[j]] = [arr[j], arr[i]];
    }
    return arr;
  }

  _escape(str) {
    const value = str === null || str === undefined ? "" : String(str);
    return value
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }
}

const app = new JWVideoTVApp();
app.init();
