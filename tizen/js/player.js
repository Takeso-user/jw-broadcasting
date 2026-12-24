import {
  QUALITY_STORAGE_KEY,
  fetchMediaItem,
  formatDuration,
  getBestImage,
  getSubtitleUrl,
  getVideoStreams,
  pickStreamByQuality,
  sortLanguagesWithPopular,
} from "./api.js";
import { t } from "./i18n.js";

const SPEEDS = [0.75, 1, 1.25, 1.5, 2];
const SUBTITLES_STORAGE_KEY = "jw_tv_subtitles";

export class StreamingPlayer {
  constructor({ root, navigation, getLanguages, getAppLangCode, onClose }) {
    this.root = root;
    this.nav = navigation;
    this.getLanguages = getLanguages;
    this.getAppLangCode = getAppLangCode;
    this.onClose = onClose;

    this.playlist = [];
    this.currentIndex = 0;
    this.currentMedia = null;
    this.currentLangCode = (typeof getAppLangCode === "function" && getAppLangCode()) || "E";
    this.streams = [];
    this.activeStream = null;
    this.preferredQuality = localStorage.getItem(QUALITY_STORAGE_KEY) || "auto";
    this.subtitlesEnabled = localStorage.getItem(SUBTITLES_STORAGE_KEY) === "1";
    this.subtitleBlobUrl = null;
    this.playbackRate = 1;

    this.isOpen = false;
    this.hudVisible = true;
    this.activeDrawer = null; // "quality" | "language" | "speed" | "playlist" | null
    this.hudTimer = null;
    this.toastTimer = null;
    this.loadRequestId = 0;

    this._buildDOM();
    this._bindVideoEvents();
  }

  _uiLang() {
    return (typeof this.getAppLangCode === "function" && this.getAppLangCode()) || this.currentLangCode || "E";
  }

  _t(key, params) {
    return t(this._uiLang(), key, params);
  }

  applyLocale() {
    const q = (sel) => (this.root && typeof this.root.querySelector === "function" ? this.root.querySelector(sel) : null);
    const setText = (sel, val) => {
      const el = q(sel);
      if (el) el.textContent = val;
    };
    const setAttr = (sel, attr, val) => {
      const el = q(sel);
      if (el && typeof el.setAttribute === "function") el.setAttribute(attr, val);
    };

    setAttr("#hud-back-btn", "aria-label", this._t("navBack"));
    setText("#hud-back-label", this._t("navBack"));
    setText("#player-retry-btn", this._t("retry"));
    setText("#player-exit-err-btn", this._t("navBack"));
    setAttr("#timeline-bar", "aria-label", this._t("playerSeekAria"));

    setAttr("#btn-prev", "title", this._t("playerPrevTitle"));
    setText("#prev-label", this._t("playerPrev"));
    setAttr("#btn-rewind", "title", this._t("playerRewindTitle"));
    setText("#rewind-label", this._t("playerRewind"));
    setAttr("#btn-play-pause", "title", this._t("playerPlayPauseTitle"));
    setAttr("#btn-forward", "title", this._t("playerForwardTitle"));
    setText("#forward-label", this._t("playerForward"));
    setAttr("#btn-next", "title", this._t("playerNextTitle"));
    setText("#next-label", this._t("playerNext"));

    setAttr("#btn-mute", "title", this._t("playerMuteTitle"));
    setAttr("#btn-subtitles", "title", this._t("playerSubtitlesTitle"));
    setAttr("#btn-speed", "title", this._t("playerSpeedTitle"));
    setText("#speed-label", this._t("playerSpeed"));
    setAttr("#btn-quality", "title", this._t("playerQualityTitle"));
    setAttr("#btn-video-lang", "title", this._t("playerLangTitle"));
    setText("#video-lang-label", this._t("playerLang"));
    setAttr("#btn-playlist", "title", this._t("playerQueueTitle"));

    this._updateMuteUI();
    this._updateQualityUI();
    if (this.playlistLabel) {
      this.playlistLabel.textContent =
        this.playlist.length > 1
          ? this._t("playerQueueCount", { count: this.playlist.length })
          : this._t("playerQueue");
    }
  }

  _buildDOM() {
    this.root.innerHTML = `
      <div class="player-stage" id="player-stage">
        <video id="tv-video" class="player-video" playsinline preload="auto"></video>

        <div id="player-spinner" class="player-spinner" hidden>
          <div class="spinner-ring"></div>
          <span id="player-spinner-text">${this._t("playerConnecting")}</span>
        </div>

        <div id="player-error" class="player-error" hidden>
          <p id="player-error-msg">${this._t("playerErrorDefault")}</p>
          <div class="player-error-actions">
            <button type="button" class="pill-btn primary" id="player-retry-btn" data-focusable>${this._t("retry")}</button>
            <button type="button" class="pill-btn" id="player-exit-err-btn" data-focusable>${this._t("navBack")}</button>
          </div>
        </div>

        <div id="player-toast" class="player-toast" hidden></div>

        <div id="player-hud" class="player-hud">
          <div class="hud-top" data-row data-nav-section>
            <button type="button" class="hud-back-btn" id="hud-back-btn" data-focusable aria-label="${this._t("navBack")}">
              <span class="icon">←</span>
              <span id="hud-back-label">${this._t("navBack")}</span>
            </button>
            <div class="hud-title-group">
              <p class="hud-meta" id="hud-meta"></p>
              <h2 class="hud-title" id="hud-title"></h2>
            </div>
            <div class="hud-badges">
              <span class="hud-badge" id="hud-lang-badge">English</span>
              <span class="hud-badge accent" id="hud-quality-badge">HD</span>
              <span class="hud-badge" id="hud-cc-badge" hidden>CC</span>
            </div>
          </div>

          <div class="hud-bottom">
            <div class="timeline-row" data-nav-section>
              <span class="time-label" id="time-current">0:00</span>
              <div
                id="timeline-bar"
                class="timeline-bar"
                role="slider"
                tabindex="0"
                data-focusable
                aria-label="${this._t("playerSeekAria")}"
                aria-valuemin="0"
                aria-valuemax="100"
                aria-valuenow="0"
              >
                <div class="timeline-track">
                  <div class="timeline-buffered" id="timeline-buffered"></div>
                  <div class="timeline-progress" id="timeline-progress"></div>
                  <div class="timeline-thumb" id="timeline-thumb"></div>
                </div>
              </div>
              <span class="time-label" id="time-duration">0:00</span>
            </div>

            <div class="controls-bar" data-row data-nav-section>
              <div class="controls-group">
                <button type="button" class="ctrl-btn" id="btn-prev" data-focusable title="${this._t("playerPrevTitle")}">
                  <span class="ctrl-icon">⏮</span>
                  <span class="ctrl-label" id="prev-label">${this._t("playerPrev")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-rewind" data-focusable title="${this._t("playerRewindTitle")}">
                  <span class="ctrl-icon">↺</span>
                  <span class="ctrl-label" id="rewind-label">${this._t("playerRewind")}</span>
                </button>
                <button type="button" class="ctrl-btn play-main" id="btn-play-pause" data-focusable title="${this._t("playerPlayPauseTitle")}">
                  <span class="ctrl-icon" id="play-pause-icon">⏸</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-forward" data-focusable title="${this._t("playerForwardTitle")}">
                  <span class="ctrl-icon">↻</span>
                  <span class="ctrl-label" id="forward-label">${this._t("playerForward")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-next" data-focusable title="${this._t("playerNextTitle")}">
                  <span class="ctrl-icon">⏭</span>
                  <span class="ctrl-label" id="next-label">${this._t("playerNext")}</span>
                </button>
              </div>

              <div class="controls-group">
                <button type="button" class="ctrl-btn" id="btn-mute" data-focusable title="${this._t("playerMuteTitle")}">
                  <span class="ctrl-icon" id="mute-icon">🔊</span>
                  <span class="ctrl-label" id="mute-label">${this._t("playerSound")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-subtitles" data-focusable title="${this._t("playerSubtitlesTitle")}">
                  <span class="ctrl-icon">CC</span>
                  <span class="ctrl-label" id="cc-label">${this._t("playerCcOff")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-speed" data-focusable title="${this._t("playerSpeedTitle")}">
                  <span class="ctrl-icon" id="speed-icon">1×</span>
                  <span class="ctrl-label" id="speed-label">${this._t("playerSpeed")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-quality" data-focusable title="${this._t("playerQualityTitle")}">
                  <span class="ctrl-icon">HD</span>
                  <span class="ctrl-label" id="quality-label">${this._t("qualityAuto")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-video-lang" data-focusable title="${this._t("playerLangTitle")}">
                  <span class="ctrl-icon">🌐</span>
                  <span class="ctrl-label" id="video-lang-label">${this._t("playerLang")}</span>
                </button>
                <button type="button" class="ctrl-btn" id="btn-playlist" data-focusable title="${this._t("playerQueueTitle")}">
                  <span class="ctrl-icon">☰</span>
                  <span class="ctrl-label" id="playlist-label">${this._t("playerQueue")}</span>
                </button>
              </div>
            </div>
          </div>
        </div>

        <aside id="player-drawer" class="player-drawer" hidden>
          <div class="drawer-header">
            <h3 id="drawer-title">${this._t("playerSettings")}</h3>
            <button type="button" class="drawer-close-btn" id="drawer-close-btn" data-focusable>✕</button>
          </div>
          <div id="drawer-content" class="drawer-content" data-scroll-container></div>
        </aside>
      </div>
    `;

    this.stage = this.root.querySelector("#player-stage");
    this.video = this.root.querySelector("#tv-video");
    this.spinner = this.root.querySelector("#player-spinner");
    this.spinnerText = this.root.querySelector("#player-spinner-text");
    this.errorBox = this.root.querySelector("#player-error");
    this.errorMsg = this.root.querySelector("#player-error-msg");
    this.toast = this.root.querySelector("#player-toast");
    this.hud = this.root.querySelector("#player-hud");
    this.drawer = this.root.querySelector("#player-drawer");
    this.drawerTitle = this.root.querySelector("#drawer-title");
    this.drawerContent = this.root.querySelector("#drawer-content");

    this.hudMeta = this.root.querySelector("#hud-meta");
    this.hudTitle = this.root.querySelector("#hud-title");
    this.hudLangBadge = this.root.querySelector("#hud-lang-badge");
    this.hudQualityBadge = this.root.querySelector("#hud-quality-badge");
    this.hudCcBadge = this.root.querySelector("#hud-cc-badge");

    this.timeCurrent = this.root.querySelector("#time-current");
    this.timeDuration = this.root.querySelector("#time-duration");
    this.timelineBar = this.root.querySelector("#timeline-bar");
    this.timelineBuffered = this.root.querySelector("#timeline-buffered");
    this.timelineProgress = this.root.querySelector("#timeline-progress");
    this.timelineThumb = this.root.querySelector("#timeline-thumb");

    this.btnBack = this.root.querySelector("#hud-back-btn");
    this.btnPrev = this.root.querySelector("#btn-prev");
    this.btnRewind = this.root.querySelector("#btn-rewind");
    this.btnPlayPause = this.root.querySelector("#btn-play-pause");
    this.playPauseIcon = this.root.querySelector("#play-pause-icon");
    this.btnForward = this.root.querySelector("#btn-forward");
    this.btnNext = this.root.querySelector("#btn-next");
    this.btnMute = this.root.querySelector("#btn-mute");
    this.muteIcon = this.root.querySelector("#mute-icon");
    this.muteLabel = this.root.querySelector("#mute-label");
    this.btnSubtitles = this.root.querySelector("#btn-subtitles");
    this.ccLabel = this.root.querySelector("#cc-label");
    this.btnSpeed = this.root.querySelector("#btn-speed");
    this.speedIcon = this.root.querySelector("#speed-icon");
    this.btnQuality = this.root.querySelector("#btn-quality");
    this.qualityLabel = this.root.querySelector("#quality-label");
    this.btnVideoLang = this.root.querySelector("#btn-video-lang");
    this.btnPlaylist = this.root.querySelector("#btn-playlist");
    this.playlistLabel = this.root.querySelector("#playlist-label");
    this.drawerCloseBtn = this.root.querySelector("#drawer-close-btn");

    this._bindControlEvents();
  }

  _bindControlEvents() {
    this.btnBack.addEventListener("click", () => this.close());
    this.root.querySelector("#player-exit-err-btn").addEventListener("click", () => this.close());
    this.root.querySelector("#player-retry-btn").addEventListener("click", () => {
      this._loadPlaylistIndex(this.currentIndex, { resumeTime: this.video.currentTime || 0 });
    });

    this.btnPlayPause.addEventListener("click", () => this.togglePlayPause());
    this.btnRewind.addEventListener("click", () => this.seekBy(-5));
    this.btnForward.addEventListener("click", () => this.seekBy(15));
    this.btnPrev.addEventListener("click", () => this.playPrevious());
    this.btnNext.addEventListener("click", () => this.playNext());
    this.btnMute.addEventListener("click", () => this.toggleMute());
    this.btnSubtitles.addEventListener("click", () => this.toggleSubtitles());
    this.btnSpeed.addEventListener("click", () => this.openDrawer("speed"));
    this.btnQuality.addEventListener("click", () => this.openDrawer("quality"));
    this.btnVideoLang.addEventListener("click", () => this.openDrawer("language"));
    this.btnPlaylist.addEventListener("click", () => this.openDrawer("playlist"));
    this.drawerCloseBtn.addEventListener("click", () => this.closeDrawer());

    this.timelineBar.addEventListener("click", (e) => {
      if (!Number.isFinite(this.video.duration) || this.video.duration <= 0) return;
      const rect = this.timelineBar.getBoundingClientRect();
      const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
      this.video.currentTime = ratio * this.video.duration;
      this._updateProgressUI();
      this.showHud();
    });

    this.stage.addEventListener("mousemove", () => {
      if (this.isOpen) this.showHud();
    });

    this.video.addEventListener("click", () => {
      if (this.activeDrawer) {
        this.closeDrawer();
      } else {
        this.togglePlayPause();
      }
    });
  }

  _bindVideoEvents() {
    this.video.addEventListener("loadstart", () => {
      this._setSpinner(true, this._t("playerLoadingStream"));
    });

    this.video.addEventListener("waiting", () => {
      this._setSpinner(true, this._t("playerBuffering"));
    });

    this.video.addEventListener("canplay", () => {
      this._setSpinner(false);
    });

    this.video.addEventListener("playing", () => {
      this._setSpinner(false);
      this.errorBox.hidden = true;
      this._updatePlayPauseUI();
      this._scheduleHudHide();
    });

    this.video.addEventListener("pause", () => {
      this._updatePlayPauseUI();
      this.showHud({ keepOpen: true });
    });

    this.video.addEventListener("timeupdate", () => this._updateProgressUI());
    this.video.addEventListener("progress", () => this._updateBufferedUI());
    this.video.addEventListener("loadedmetadata", () => {
      this._updateProgressUI();
      this.video.playbackRate = this.playbackRate;
    });

    this.video.addEventListener("volumechange", () => this._updateMuteUI());

    this.video.addEventListener("ended", () => {
      if (this.currentIndex < this.playlist.length - 1) {
        this.showToast(this._t("toastNextVideo"));
        this.playNext();
      } else {
        this.showHud({ keepOpen: true });
        this._updatePlayPauseUI();
      }
    });

    this.video.addEventListener("error", () => {
      if (!this.isOpen) return;
      this._setSpinner(false);
      this.errorMsg.textContent = this._t("playerErrorPlayback");
      this.errorBox.hidden = false;
      this.showHud({ keepOpen: true });
      this.nav.focus(this.root.querySelector("#player-retry-btn"));
    });
  }

  async open({ playlist, startIndex = 0, langCode, contextTitle = "" }) {
    this.playlist = Array.isArray(playlist) && playlist.length ? playlist : [];
    this.currentIndex = Math.max(0, Math.min(startIndex, this.playlist.length - 1));
    this.currentLangCode = langCode || this.getAppLangCode();
    this.contextTitle = contextTitle;
    this.isOpen = true;
    this.applyLocale();

    this.root.hidden = false;
    this.closeDrawer({ restoreFocus: false });
    this.nav.setScope(this.root);
    this.nav.setCustomKeyHandler((e) => this._handleKey(e));

    this.showHud({ keepOpen: true });
    await this._loadPlaylistIndex(this.currentIndex);
    this.nav.focus(this.btnPlayPause, { scroll: false });
  }

  close() {
    if (!this.isOpen) return;
    this.isOpen = false;
    this.loadRequestId++;
    clearTimeout(this.hudTimer);
    clearTimeout(this.toastTimer);

    this.video.pause();
    this.video.removeAttribute("src");
    this.video.load();
    this._clearSubtitlesTrack();

    this.closeDrawer({ restoreFocus: false });
    this.errorBox.hidden = true;
    this._setSpinner(false);
    this.root.hidden = true;
    this.nav.setCustomKeyHandler(null);

    if (typeof this.onClose === "function") this.onClose();
  }

  async _loadPlaylistIndex(index, { langCode = null, resumeTime = 0, shouldPlay = true } = {}) {
    if (index < 0 || index >= this.playlist.length) return;
    this.currentIndex = index;
    const reqId = ++this.loadRequestId;
    const targetLang = langCode || this.currentLangCode;

    let item = this.playlist[index];
    this.errorBox.hidden = true;
    this._setSpinner(true, this._t("playerPreparing"));
    this._updateNavButtons();

    try {
      const naturalKey = item.languageAgnosticNaturalKey || item.naturalKey;
      const needsFetch =
        !(item.files && item.files.length) ||
        !(item.availableLanguages && item.availableLanguages.length) ||
        (langCode && langCode !== item._loadedLangCode);

      if (needsFetch && naturalKey) {
        const { media } = await fetchMediaItem(targetLang, naturalKey);
        if (reqId !== this.loadRequestId) return;
        if (media) {
          item = { ...media, _loadedLangCode: targetLang };
          // Only overwrite playlist item if same language as current catalog
          if (!langCode || langCode === this.getAppLangCode()) {
            this.playlist[index] = item;
          }
        }
      }

      this.currentMedia = item;
      this.currentLangCode = targetLang;
      this.streams = getVideoStreams(item);

      if (!this.streams.length) {
        throw new Error(this._t("playerNoStreams"));
      }

      this.activeStream = pickStreamByQuality(this.streams, this.preferredQuality);
      this._updateHeaderUI();
      this._startStream(this.activeStream, { resumeTime, shouldPlay });
      await this._syncSubtitles();
    } catch (err) {
      if (reqId !== this.loadRequestId) return;
      this._setSpinner(false);
      this.errorMsg.textContent = err.message || this._t("playerLoadFailed");
      this.errorBox.hidden = false;
      this.showHud({ keepOpen: true });
      this.nav.focus(this.root.querySelector("#player-retry-btn"));
    }
  }

  _startStream(stream, { resumeTime = 0, shouldPlay = true } = {}) {
    if (!stream || !stream.progressiveDownloadURL) return;
    const poster = getBestImage(this.currentMedia && this.currentMedia.images, true);
    if (poster) {
      this.video.poster = poster;
    }

    this.video.src = stream.progressiveDownloadURL;
    this.video.load();

    const onMeta = () => {
      if (resumeTime > 0 && Number.isFinite(this.video.duration)) {
        this.video.currentTime = Math.min(resumeTime, Math.max(0, this.video.duration - 1));
      }
      this.video.playbackRate = this.playbackRate;
      if (shouldPlay) {
        this.video.play().catch(() => {
          this.showHud({ keepOpen: true });
          this._updatePlayPauseUI();
        });
      }
    };

    this.video.addEventListener("loadedmetadata", onMeta, { once: true });
    this._updateQualityUI();
  }

  async _syncSubtitles() {
    this._clearSubtitlesTrack();
    const vttUrl = getSubtitleUrl(this.currentMedia, this.activeStream);

    this.btnSubtitles.disabled = !vttUrl;
    this.btnSubtitles.classList.toggle("is-active", Boolean(vttUrl && this.subtitlesEnabled));
    this.ccLabel.textContent = !vttUrl
      ? this._t("playerCcNone")
      : this.subtitlesEnabled
        ? this._t("playerCcOn")
        : this._t("playerCcOff");
    this.hudCcBadge.hidden = !(vttUrl && this.subtitlesEnabled);

    if (!vttUrl || !this.subtitlesEnabled) return;

    try {
      const res = await fetch(vttUrl);
      if (!res.ok) throw new Error(`VTT HTTP ${res.status}`);
      const vttText = await res.text();
      const blob = new Blob([vttText], { type: "text/vtt;charset=utf-8" });
      this.subtitleBlobUrl = URL.createObjectURL(blob);

      const track = document.createElement("track");
      track.kind = "subtitles";
      track.label = this._getLanguageLabel(this.currentLangCode);
      track.srclang = this.currentLangCode;
      track.src = this.subtitleBlobUrl;
      track.default = true;
      this.video.appendChild(track);

      if (this.video.textTracks[0]) {
        this.video.textTracks[0].mode = "showing";
      }
    } catch (err) {
      console.warn("Subtitles failed to load:", err);
      this.showToast(this._t("toastSubtitlesUnavailable"));
    }
  }

  _clearSubtitlesTrack() {
    const tracks = this.video.querySelectorAll("track");
    tracks.forEach((t) => t.remove());
    if (this.subtitleBlobUrl) {
      URL.revokeObjectURL(this.subtitleBlobUrl);
      this.subtitleBlobUrl = null;
    }
  }

  _getLanguageLabel(code) {
    const all = this.getLanguages() || [];
    const found = all.find((l) => l.code === code);
    if (!found) return code;
    return found.vernacular || found.name || code;
  }

  _updateHeaderUI() {
    const m = this.currentMedia;
    this.hudTitle.textContent = (m && m.title) || "";
    const pos = this.playlist.length > 1 ? `${this.currentIndex + 1} / ${this.playlist.length}` : "";
    const metaParts = [this.contextTitle, pos].filter(Boolean);
    this.hudMeta.textContent = metaParts.join("  ·  ");
    this.hudLangBadge.textContent = this._getLanguageLabel(this.currentLangCode);
    this.playlistLabel.textContent =
      this.playlist.length > 1
        ? this._t("playerQueueCount", { count: this.playlist.length })
        : this._t("playerQueue");
    this._updateQualityUI();
    this._updateNavButtons();
  }

  _updateQualityUI() {
    const label = (this.activeStream && this.activeStream.label) || "HD";
    this.hudQualityBadge.textContent = label;
    this.qualityLabel.textContent =
      this.preferredQuality === "auto" ? `${this._t("qualityAuto")} · ${label}` : label;
  }

  _updateNavButtons() {
    this.btnPrev.disabled = this.currentIndex <= 0;
    this.btnNext.disabled = this.currentIndex >= this.playlist.length - 1;
    this.btnPlaylist.disabled = this.playlist.length <= 1;
  }

  _updatePlayPauseUI() {
    const paused = this.video.paused;
    this.playPauseIcon.textContent = paused ? "▶" : "⏸";
  }

  _updateMuteUI() {
    const muted = this.video.muted || this.video.volume === 0;
    this.muteIcon.textContent = muted ? "🔇" : "🔊";
    this.muteLabel.textContent = muted ? this._t("playerMuted") : this._t("playerSound");
  }

  _updateProgressUI() {
    const dur = Number.isFinite(this.video.duration) && this.video.duration > 0
      ? this.video.duration
      : (this.currentMedia && this.currentMedia.duration) || 0;
    const cur = this.video.currentTime || 0;
    const pct = dur > 0 ? Math.min(100, (cur / dur) * 100) : 0;

    this.timeCurrent.textContent = formatDuration(cur);
    this.timeDuration.textContent = formatDuration(dur);
    this.timelineProgress.style.width = `${pct}%`;
    this.timelineThumb.style.left = `${pct}%`;
    this.timelineBar.setAttribute("aria-valuenow", String(Math.round(pct)));
  }

  _updateBufferedUI() {
    const dur = this.video.duration;
    if (!Number.isFinite(dur) || dur <= 0 || !this.video.buffered.length) return;
    const end = this.video.buffered.end(this.video.buffered.length - 1);
    const pct = Math.min(100, (end / dur) * 100);
    this.timelineBuffered.style.width = `${pct}%`;
  }

  _setSpinner(visible, text = "") {
    this.spinner.hidden = !visible;
    if (text) this.spinnerText.textContent = text;
  }

  showToast(message) {
    this.toast.textContent = message;
    this.toast.hidden = false;
    clearTimeout(this.toastTimer);
    this.toastTimer = setTimeout(() => {
      this.toast.hidden = true;
    }, 1600);
  }

  showHud({ keepOpen = false } = {}) {
    this.hudVisible = true;
    this.hud.classList.remove("is-hidden");
    clearTimeout(this.hudTimer);
    if (!keepOpen && !this.video.paused && !this.activeDrawer) {
      this._scheduleHudHide();
    }
  }

  hideHud({ force = false } = {}) {
    if (!force && this.video.paused) return;
    if (this.activeDrawer || !this.errorBox.hidden) return;
    clearTimeout(this.hudTimer);
    this.hudVisible = false;
    this.hud.classList.add("is-hidden");
  }

  _scheduleHudHide() {
    clearTimeout(this.hudTimer);
    this.hudTimer = setTimeout(() => this.hideHud(), 4500);
  }

  togglePlayPause() {
    if (this.video.paused) {
      this.video.play().catch(() => {});
      this.showToast(this._t("toastPlaying"));
    } else {
      this.video.pause();
      this.showToast(this._t("toastPaused"));
    }
    this.showHud();
  }

  seekBy(deltaSeconds) {
    if (!Number.isFinite(this.video.duration)) return;
    const next = Math.max(0, Math.min(this.video.duration, (this.video.currentTime || 0) + deltaSeconds));
    this.video.currentTime = next;
    this._updateProgressUI();
    this.showToast(
      deltaSeconds > 0
        ? this._t("toastSeekForward", { sec: deltaSeconds })
        : this._t("toastSeekBack", { sec: deltaSeconds })
    );
    this.showHud();
  }

  toggleMute() {
    this.video.muted = !this.video.muted;
    this.showToast(this.video.muted ? this._t("toastMuted") : this._t("toastUnmuted"));
    this.showHud();
  }

  async toggleSubtitles() {
    this.subtitlesEnabled = !this.subtitlesEnabled;
    localStorage.setItem(SUBTITLES_STORAGE_KEY, this.subtitlesEnabled ? "1" : "0");
    await this._syncSubtitles();
    this.showToast(this.subtitlesEnabled ? this._t("toastCcOn") : this._t("toastCcOff"));
    this.showHud();
  }

  playNext() {
    if (this.currentIndex < this.playlist.length - 1) {
      this._loadPlaylistIndex(this.currentIndex + 1);
    }
  }

  playPrevious() {
    if (this.video.currentTime > 5) {
      this.video.currentTime = 0;
      this.showToast(this._t("toastRestarted"));
      return;
    }
    if (this.currentIndex > 0) {
      this._loadPlaylistIndex(this.currentIndex - 1);
    }
  }

  handleMediaKey(action) {
    if (!this.isOpen) return;
    if (action === "playPause") this.togglePlayPause();
    else if (action === "play") this.video.play().catch(() => {});
    else if (action === "pause") this.video.pause();
    else if (action === "stop") this.close();
    else if (action === "fastForward") this.seekBy(15);
    else if (action === "rewind") this.seekBy(-5);
    else if (action === "next") this.playNext();
    else if (action === "prev") this.playPrevious();
  }

  openDrawer(type) {
    this.activeDrawer = type;
    this.drawer.hidden = false;
    this.drawerContent.innerHTML = "";
    this.showHud({ keepOpen: true });

    if (type === "quality") {
      this.drawerTitle.textContent = this._t("playerQualityDrawer");
      const topLabel = (this.streams[0] && this.streams[0].label) || "HD";
      const options = [
        {
          value: "auto",
          title: this._t("playerQualityAutomatic"),
          sub: this._t("playerQualityMax", { label: topLabel }),
        },
        ...this.streams.map((s) => ({
          value: s.label,
          title: s.label,
          sub: `${s.frameWidth || ""}×${s.frameHeight || ""}${s.bitRate ? ` · ${Math.round(s.bitRate)} ${this._t("playerKbps")}` : ""}`,
        })),
      ];

      options.forEach((opt) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "drawer-item";
        btn.dataset.focusable = "";
        const isCurrent = this.preferredQuality === opt.value;
        if (isCurrent) btn.classList.add("is-selected");
        btn.innerHTML = `
          <span class="drawer-item-main">${opt.title}</span>
          <span class="drawer-item-sub">${opt.sub}</span>
          ${isCurrent ? '<span class="drawer-check">✓</span>' : ""}
        `;
        btn.addEventListener("click", () => {
          this.preferredQuality = opt.value;
          localStorage.setItem(QUALITY_STORAGE_KEY, opt.value);
          const nextStream = pickStreamByQuality(this.streams, opt.value);
          const curUrl = this.activeStream ? this.activeStream.progressiveDownloadURL : null;
          if (nextStream && nextStream.progressiveDownloadURL !== curUrl) {
            const resumeTime = this.video.currentTime || 0;
            const shouldPlay = !this.video.paused;
            this.activeStream = nextStream;
            this._startStream(nextStream, { resumeTime, shouldPlay });
            this.showToast(this._t("toastQuality", { label: nextStream.label }));
          } else {
            this._updateQualityUI();
          }
          this.closeDrawer();
        });
        this.drawerContent.appendChild(btn);
      });
    } else if (type === "speed") {
      this.drawerTitle.textContent = this._t("playerSpeedDrawer");
      SPEEDS.forEach((spd) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "drawer-item";
        btn.dataset.focusable = "";
        const isCurrent = this.playbackRate === spd;
        if (isCurrent) btn.classList.add("is-selected");
        btn.innerHTML = `
          <span class="drawer-item-main">${spd === 1 ? this._t("playerSpeedNormal") : `${spd}×`}</span>
          ${isCurrent ? '<span class="drawer-check">✓</span>' : ""}
        `;
        btn.addEventListener("click", () => {
          this.playbackRate = spd;
          this.video.playbackRate = spd;
          this.speedIcon.textContent = `${spd}×`;
          this.showToast(this._t("toastSpeed", { speed: spd }));
          this.closeDrawer();
        });
        this.drawerContent.appendChild(btn);
      });
    } else if (type === "language") {
      this.drawerTitle.textContent = this._t("playerLangDrawer");
      const allLangs = this.getLanguages() || [];
      const availCodes = new Set(
        (this.currentMedia && this.currentMedia.availableLanguages) || [this.currentLangCode]
      );
      const filtered = allLangs.filter((l) => availCodes.has(l.code));
      const { all } = sortLanguagesWithPopular(filtered);
      const list = all.length ? all : [{ code: this.currentLangCode, vernacular: this._getLanguageLabel(this.currentLangCode), name: "" }];

      list.forEach((lang) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "drawer-item";
        btn.dataset.focusable = "";
        const isCurrent = lang.code === this.currentLangCode;
        if (isCurrent) btn.classList.add("is-selected");
        btn.innerHTML = `
          <span class="drawer-item-main">${lang.vernacular || lang.name || lang.code}</span>
          <span class="drawer-item-sub">${lang.name && lang.name !== lang.vernacular ? lang.name : lang.locale || lang.code}</span>
          ${isCurrent ? '<span class="drawer-check">✓</span>' : ""}
        `;
        btn.addEventListener("click", async () => {
          if (lang.code !== this.currentLangCode) {
            const resumeTime = this.video.currentTime || 0;
            const shouldPlay = !this.video.paused;
            this.closeDrawer();
            this.showToast(this._t("toastLanguage", { lang: lang.vernacular || lang.name }));
            await this._loadPlaylistIndex(this.currentIndex, {
              langCode: lang.code,
              resumeTime,
              shouldPlay,
            });
          } else {
            this.closeDrawer();
          }
        });
        this.drawerContent.appendChild(btn);
      });
    } else if (type === "playlist") {
      this.drawerTitle.textContent = this._t("playerQueueCount", { count: this.playlist.length });
      this.playlist.forEach((item, idx) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "drawer-item playlist-item";
        btn.dataset.focusable = "";
        const isCurrent = idx === this.currentIndex;
        if (isCurrent) btn.classList.add("is-selected");
        const thumb = getBestImage(item.images, false);
        const dur = item.durationFormattedHHMM || formatDuration(item.duration);
        btn.innerHTML = `
          <span class="pl-thumb">${thumb ? `<img src="${thumb}" alt="" loading="lazy">` : ""}</span>
          <span class="pl-info">
            <span class="drawer-item-main">${item.title || this._t("videoFallback")}</span>
            <span class="drawer-item-sub">${dur}</span>
          </span>
          ${isCurrent ? '<span class="drawer-check">▶</span>' : ""}
        `;
        btn.addEventListener("click", () => {
          this.closeDrawer();
          if (idx !== this.currentIndex) {
            this._loadPlaylistIndex(idx);
          }
        });
        this.drawerContent.appendChild(btn);
      });
    }

    this.nav.setScope(this.drawer);
    const selected = this.drawerContent.querySelector(".is-selected") || this.drawerContent.querySelector("[data-focusable]");
    this.nav.focus(selected || this.drawerCloseBtn);
  }

  closeDrawer({ restoreFocus = true } = {}) {
    if (!this.activeDrawer) return;
    const prevDrawer = this.activeDrawer;
    this.activeDrawer = null;
    this.drawer.hidden = true;
    this.nav.setScope(this.root);

    if (restoreFocus && this.isOpen) {
      const targetMap = {
        quality: this.btnQuality,
        speed: this.btnSpeed,
        language: this.btnVideoLang,
        playlist: this.btnPlaylist,
      };
      this.nav.focus(targetMap[prevDrawer] || this.btnPlayPause, { scroll: false });
      this.showHud();
    }
  }

  _handleKey(event) {
    if (!this.isOpen) return false;
    const key = event.key;
    const code = event.keyCode;

    // Back key: 1) close open drawer -> 2) hide HUD to clean video -> 3) exit player
    if (code === 10009 || key === "Escape" || key === "Backspace" || key === "XF86Back") {
      event.preventDefault();
      if (this.activeDrawer) {
        this.closeDrawer();
      } else if (this.hudVisible && this.errorBox.hidden) {
        this.hideHud({ force: true });
      } else {
        this.close();
      }
      return true;
    }

    // Drawer is open -> let default spatial navigation handle it inside drawer scope
    if (this.activeDrawer) {
      return false;
    }

    // When HUD is hidden, remote arrows perform direct playback actions
    if (!this.hudVisible) {
      if (key === "Enter" || key === " ") {
        event.preventDefault();
        this.togglePlayPause();
        this.nav.focus(this.btnPlayPause, { scroll: false });
        return true;
      }
      if (key === "ArrowLeft") {
        event.preventDefault();
        this.seekBy(-5);
        return true;
      }
      if (key === "ArrowRight") {
        event.preventDefault();
        this.seekBy(15);
        return true;
      }
      if (key === "ArrowUp" || key === "ArrowDown") {
        event.preventDefault();
        this.showHud();
        this.nav.focus(this.btnPlayPause, { scroll: false });
        return true;
      }
    }

    // Timeline scrubbing when timeline is focused
    if (this.nav.currentFocused === this.timelineBar || document.activeElement === this.timelineBar) {
      if (key === "ArrowLeft") {
        event.preventDefault();
        this.seekBy(-10);
        return true;
      }
      if (key === "ArrowRight") {
        event.preventDefault();
        this.seekBy(10);
        return true;
      }
      if (key === "Enter" || key === " ") {
        event.preventDefault();
        this.togglePlayPause();
        return true;
      }
    }

    // Any key keeps HUD alive
    this.showHud();
    return false;
  }
}
