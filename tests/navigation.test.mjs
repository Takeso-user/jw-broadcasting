import { describe, it, beforeEach, afterEach } from "node:test";
import assert from "node:assert/strict";

import { TVNavigation } from "../js/navigation.js";

function createFakeElement(id, rect, { rail = null, tagName = "BUTTON" } = {}) {
  const classes = new Set();
  const el = {
    id,
    tagName,
    offsetParent: {},
    focused: false,
    clicked: false,
    _rect: rect,
    _rail: rail,
    classList: {
      add: (c) => classes.add(c),
      remove: (c) => classes.delete(c),
      contains: (c) => classes.has(c),
    },
    getBoundingClientRect() {
      return this._rect;
    },
    matches(sel) {
      return sel.includes("data-focusable");
    },
    closest(sel) {
      if (sel === "[data-rail]") return this._rail;
      return null;
    },
    focus() {
      this.focused = true;
      globalThis.document.activeElement = this;
    },
    click() {
      this.clicked = true;
    },
  };
  return el;
}

describe("TVNavigation (remote control & spatial focus)", () => {
  const listeners = new Map();
  let savedWindow;
  let savedDocument;
  let savedGetComputedStyle;

  beforeEach(() => {
    savedWindow = globalThis.window;
    savedDocument = globalThis.document;
    savedGetComputedStyle = globalThis.getComputedStyle;
    listeners.clear();

    globalThis.getComputedStyle = () => ({ position: "static" });
    globalThis.window = {
      addEventListener(type, fn) {
        listeners.set(`win:${type}`, fn);
      },
      tizen: {
        tvinputdevice: {
          registeredBatch: null,
          registerKeyBatch(keys) {
            this.registeredBatch = keys;
          },
          registerKey() {},
        },
      },
    };
    globalThis.document = {
      activeElement: null,
      _elements: [],
      addEventListener(type, fn) {
        listeners.set(`doc:${type}`, fn);
      },
      querySelectorAll() {
        return this._elements;
      },
    };
  });

  afterEach(() => {
    globalThis.window = savedWindow;
    globalThis.document = savedDocument;
    globalThis.getComputedStyle = savedGetComputedStyle;
  });

  it("registers Tizen TV remote keys on init", () => {
    const nav = new TVNavigation();
    nav.init();
    const batch = globalThis.window.tizen.tvinputdevice.registeredBatch;
    assert.ok(Array.isArray(batch));
    assert.ok(batch.includes("Back"));
    assert.ok(batch.includes("MediaPlayPause"));
    assert.ok(batch.includes("MediaFastForward"));
    assert.ok(batch.includes("MediaRewind"));
  });

  it("navigates spatially across a 2x2 grid using Arrow keys", () => {
    const tl = createFakeElement("tl", { left: 100, top: 100, right: 300, bottom: 200, width: 200, height: 100 });
    const tr = createFakeElement("tr", { left: 340, top: 100, right: 540, bottom: 200, width: 200, height: 100 });
    const bl = createFakeElement("bl", { left: 100, top: 260, right: 300, bottom: 360, width: 200, height: 100 });
    const br = createFakeElement("br", { left: 340, top: 260, right: 540, bottom: 360, width: 200, height: 100 });
    globalThis.document._elements = [tl, tr, bl, br];

    const nav = new TVNavigation();
    nav.init();
    nav.focus(tl, { scroll: false });

    nav.move("ArrowRight");
    assert.equal(globalThis.document.activeElement.id, "tr");
    assert.equal(tr.classList.contains("is-tv-focused"), true);
    assert.equal(tl.classList.contains("is-tv-focused"), false);

    nav.move("ArrowDown");
    assert.equal(globalThis.document.activeElement.id, "br");

    nav.move("ArrowLeft");
    assert.equal(globalThis.document.activeElement.id, "bl");

    nav.move("ArrowUp");
    assert.equal(globalThis.document.activeElement.id, "tl");
  });

  it("dispatches Back (Tizen keyCode 10009 & Escape) and Media keys to callbacks", () => {
    let backCalls = 0;
    const mediaActions = [];
    const nav = new TVNavigation({
      onBack: () => backCalls++,
      onMediaKey: (action) => mediaActions.push(action),
    });
    nav.init();

    const keydown = listeners.get("win:keydown");
    const fakeEvent = (props) => ({
      preventDefault() {
        this.prevented = true;
      },
      ...props,
    });

    keydown(fakeEvent({ key: "XF86Back", keyCode: 10009 }));
    keydown(fakeEvent({ key: "Escape", keyCode: 27 }));
    assert.equal(backCalls, 2);

    keydown(fakeEvent({ key: "MediaPlayPause", keyCode: 10252 }));
    keydown(fakeEvent({ key: "MediaFastForward", keyCode: 417 }));
    keydown(fakeEvent({ key: "MediaRewind", keyCode: 412 }));
    assert.deepEqual(mediaActions, ["playPause", "fastForward", "rewind"]);
  });

  it("clicks focused element on Enter key", () => {
    const btn = createFakeElement("play", { left: 10, top: 10, right: 110, bottom: 60, width: 100, height: 50 });
    globalThis.document._elements = [btn];
    const nav = new TVNavigation();
    nav.init();
    nav.focus(btn, { scroll: false });

    const keydown = listeners.get("win:keydown");
    keydown({ key: "Enter", keyCode: 13, preventDefault() {} });
    assert.equal(btn.clicked, true);
  });
});
