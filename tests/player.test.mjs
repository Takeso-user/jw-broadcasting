import { describe, it, beforeEach, afterEach } from "node:test";
import assert from "node:assert/strict";

import { StreamingPlayer } from "../js/player.js";

function makeNode(tag = "div") {
  const listeners = new Map();
  const children = [];
  const classSet = new Set();
  const attrs = new Map();

  const node = {
    tagName: tag.toUpperCase(),
    id: "",
    className: "",
    textContent: "",
    hidden: false,
    disabled: false,
    dataset: {},
    style: {},
    children,
    _listeners: listeners,
    classList: {
      add: (c) => classSet.add(c),
      remove: (c) => classSet.delete(c),
      contains: (c) => classSet.has(c),
      toggle: (c, force) => {
        if (force === undefined) {
          if (classSet.has(c)) classSet.delete(c);
          else classSet.add(c);
        } else if (force) classSet.add(c);
        else classSet.delete(c);
      },
    },
    addEventListener(type, fn) {
      if (!listeners.has(type)) listeners.set(type, []);
      listeners.get(type).push(fn);
    },
    dispatch(type, evt = {}) {
      for (const fn of listeners.get(type) || []) fn(evt);
    },
    setAttribute(k, v) {
      attrs.set(k, v);
    },
    getAttribute(k) {
      return attrs.get(k);
    },
    removeAttribute(k) {
      attrs.delete(k);
    },
    appendChild(child) {
      children.push(child);
      return child;
    },
    querySelector(sel) {
      if (sel.startsWith(".")) {
        const cls = sel.slice(1);
        return children.find((c) => c.classList.contains(cls)) || null;
      }
      return children[0] || null;
    },
    querySelectorAll() {
      return [];
    },
    getBoundingClientRect() {
      return { left: 0, width: 1000 };
    },
    remove() {},
  };

  if (tag === "video") {
    node.paused = true;
    node.muted = false;
    node.volume = 1;
    node.currentTime = 0;
    node.duration = 120;
    node.playbackRate = 1;
    node.src = "";
    node.poster = "";
    node.buffered = { length: 0 };
    node.textTracks = [];
    node.play = async () => {
      node.paused = false;
    };
    node.pause = () => {
      node.paused = true;
    };
    node.load = () => {};
  }

  return node;
}

function createFakeRoot() {
  const byId = new Map();
  const ids = [
    "player-stage",
    "tv-video",
    "player-spinner",
    "player-spinner-text",
    "player-error",
    "player-error-msg",
    "player-retry-btn",
    "player-exit-err-btn",
    "player-toast",
    "player-hud",
    "player-drawer",
    "drawer-title",
    "drawer-content",
    "hud-meta",
    "hud-title",
    "hud-lang-badge",
    "hud-quality-badge",
    "hud-cc-badge",
    "time-current",
    "time-duration",
    "timeline-bar",
    "timeline-buffered",
    "timeline-progress",
    "timeline-thumb",
    "hud-back-btn",
    "btn-prev",
    "btn-rewind",
    "btn-play-pause",
    "play-pause-icon",
    "btn-forward",
    "btn-next",
    "btn-mute",
    "mute-icon",
    "mute-label",
    "btn-subtitles",
    "cc-label",
    "btn-speed",
    "speed-icon",
    "btn-quality",
    "quality-label",
    "btn-video-lang",
    "btn-playlist",
    "playlist-label",
    "drawer-close-btn",
  ];

  for (const id of ids) {
    byId.set(id, makeNode(id === "tv-video" ? "video" : "div"));
  }

  return {
    hidden: true,
    innerHTML: "",
    querySelector(sel) {
      if (sel.startsWith("#")) return byId.get(sel.slice(1)) || null;
      return null;
    },
    _byId: byId,
  };
}

describe("StreamingPlayer controls, seeking, quality, and remote shortcuts", () => {
  let savedLocalStorage;
  let savedDocument;
  let store;

  beforeEach(() => {
    savedLocalStorage = globalThis.localStorage;
    savedDocument = globalThis.document;
    store = new Map();
    globalThis.localStorage = {
      getItem: (k) => (store.has(k) ? store.get(k) : null),
      setItem: (k, v) => store.set(k, String(v)),
    };
    globalThis.document = {
      activeElement: null,
      createElement: (tag) => makeNode(tag),
    };
  });

  afterEach(() => {
    globalThis.localStorage = savedLocalStorage;
    globalThis.document = savedDocument;
  });

  function createPlayer(onClose = () => {}) {
    const root = createFakeRoot();
    const nav = {
      scope: null,
      handler: null,
      focused: null,
      setScope(el) {
        this.scope = el;
      },
      setCustomKeyHandler(fn) {
        this.handler = fn;
      },
      focus(el) {
        this.focused = el;
      },
    };
    const player = new StreamingPlayer({
      root,
      navigation: nav,
      getLanguages: () => [
        { code: "U", vernacular: "Русский", name: "Russian" },
        { code: "E", vernacular: "English", name: "English" },
      ],
      getAppLangCode: () => "U",
      onClose,
    });
    return { player, root, nav };
  }

  it("opens a playlist, streams highest quality by default, and supports seek/mute/playPause", async () => {
    const { player } = createPlayer();
    const playlist = [
      {
        title: "First Video",
        duration: 120,
        availableLanguages: ["U", "E"],
        files: [
          { label: "360p", frameHeight: 360, progressiveDownloadURL: "https://cdn/360.mp4", mimetype: "video/mp4" },
          { label: "720p", frameHeight: 720, progressiveDownloadURL: "https://cdn/720.mp4", mimetype: "video/mp4" },
        ],
      },
      {
        title: "Second Video",
        duration: 90,
        availableLanguages: ["U"],
        files: [
          { label: "480p", frameHeight: 480, progressiveDownloadURL: "https://cdn/2-480.mp4", mimetype: "video/mp4" },
        ],
      },
    ];

    await player.open({ playlist, startIndex: 0, langCode: "U", contextTitle: "Test" });

    assert.equal(player.isOpen, true);
    assert.equal(player.activeStream.label, "720p");
    assert.equal(player.video.src, "https://cdn/720.mp4");

    player.seekBy(15);
    assert.equal(player.video.currentTime, 15);
    player.seekBy(-5);
    assert.equal(player.video.currentTime, 10);

    player.toggleMute();
    assert.equal(player.video.muted, true);

    await player.playNext();
    assert.equal(player.currentIndex, 1);
    assert.equal(player.video.src, "https://cdn/2-480.mp4");

    player.close();
    assert.equal(player.isOpen, false);
  });

  it("handles Back key step-by-step: closes drawer -> hides HUD -> exits player", async () => {
    let closed = false;
    const { player, nav } = createPlayer(() => {
      closed = true;
    });

    await player.open({
      playlist: [
        {
          title: "Clip",
          duration: 60,
          availableLanguages: ["U"],
          files: [{ label: "720p", frameHeight: 720, progressiveDownloadURL: "https://cdn/clip.mp4" }],
        },
      ],
      startIndex: 0,
      langCode: "U",
    });

    player.openDrawer("quality");
    assert.equal(player.activeDrawer, "quality");
    assert.equal(player.hudVisible, true);

    // 1st Back closes the drawer only (HUD stays visible)
    nav.handler({ key: "Escape", keyCode: 10009, preventDefault() {} });
    assert.equal(player.activeDrawer, null);
    assert.equal(player.hudVisible, true);
    assert.equal(player.isOpen, true);
    assert.equal(closed, false);

    // 2nd Back hides HUD and leaves clean full-screen video
    nav.handler({ key: "Escape", keyCode: 10009, preventDefault() {} });
    assert.equal(player.hudVisible, false);
    assert.equal(player.isOpen, true);
    assert.equal(closed, false);

    // 3rd Back (on clean video) exits the player
    nav.handler({ key: "Escape", keyCode: 10009, preventDefault() {} });
    assert.equal(player.isOpen, false);
    assert.equal(closed, true);
  });
});
