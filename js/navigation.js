const FOCUSABLE_SELECTOR = "[data-focusable]:not([disabled]):not([hidden])";

export class TVNavigation {
  constructor({ onBack, onMediaKey } = {}) {
    this.onBack = onBack || (() => {});
    this.onMediaKey = onMediaKey || (() => {});
    this.scopeElement = null;
    this.currentFocused = null;
    this.customKeyHandler = null;

    this._handleKeyDown = this._handleKeyDown.bind(this);
    this._handleFocusIn = this._handleFocusIn.bind(this);
  }

  init() {
    this._registerTizenKeys();
    window.addEventListener("keydown", this._handleKeyDown);
    document.addEventListener("focusin", this._handleFocusIn);
  }

  _registerTizenKeys() {
    const tvInput = window.tizen && window.tizen.tvinputdevice;
    if (!tvInput) return;

    const keys = [
      "Back",
      "MediaPlayPause",
      "MediaPlay",
      "MediaPause",
      "MediaStop",
      "MediaFastForward",
      "MediaRewind",
      "MediaTrackPrevious",
      "MediaTrackNext",
    ];

    if (typeof tvInput.registerKeyBatch === "function") {
      try {
        tvInput.registerKeyBatch(keys);
        return;
      } catch {
        // Fallback to single registration
      }
    }

    for (const key of keys) {
      try {
        tvInput.registerKey(key);
      } catch {
        // Ignore unsupported key on older TVs
      }
    }
  }

  setScope(element) {
    this.scopeElement = element || null;
  }

  setCustomKeyHandler(handler) {
    this.customKeyHandler = handler || null;
  }

  getFocusables(root = null) {
    const container = root || this.scopeElement || document;
    const nodes = Array.from(container.querySelectorAll(FOCUSABLE_SELECTOR));
    return nodes.filter((el) => {
      if (el.offsetParent === null && getComputedStyle(el).position !== "fixed") {
        return false;
      }
      const rect = el.getBoundingClientRect();
      return rect.width > 0 && rect.height > 0;
    });
  }

  focus(el, { scroll = true } = {}) {
    if (!el) return false;
    if (this.currentFocused && this.currentFocused !== el && this.currentFocused.classList) {
      this.currentFocused.classList.remove("is-tv-focused");
    }
    this.currentFocused = el;
    if (el.classList) el.classList.add("is-tv-focused");
    el.focus({ preventScroll: true });
    if (scroll) {
      this._scrollIntoViewSmooth(el);
    }
    return true;
  }

  focusFirst(root = null) {
    const list = this.getFocusables(root);
    if (list.length > 0) {
      return this.focus(list[0], { scroll: false });
    }
    return false;
  }

  _handleFocusIn(event) {
    const target = event.target;
    if (target && typeof target.matches === "function" && target.matches(FOCUSABLE_SELECTOR)) {
      if (this.currentFocused && this.currentFocused !== target && this.currentFocused.classList) {
        this.currentFocused.classList.remove("is-tv-focused");
      }
      this.currentFocused = target;
      if (target.classList) target.classList.add("is-tv-focused");
    }
  }

  _scrollIntoViewSmooth(el) {
    // Scroll horizontal rail container if inside one
    const rail = el.closest("[data-rail]");
    if (rail) {
      const railRect = rail.getBoundingClientRect();
      const elRect = el.getBoundingClientRect();
      const pad = 64;
      if (elRect.left < railRect.left + pad) {
        rail.scrollBy({ left: elRect.left - railRect.left - pad, behavior: "smooth" });
      } else if (elRect.right > railRect.right - pad) {
        rail.scrollBy({ left: elRect.right - railRect.right + pad, behavior: "smooth" });
      }
    }

    // Scroll vertical scroll container if inside one
    const scroller = el.closest("[data-scroll-container]");
    if (scroller) {
      const sRect = scroller.getBoundingClientRect();
      const elRect = el.getBoundingClientRect();
      const topPad = 110;
      const bottomPad = 90;
      if (elRect.top < sRect.top + topPad) {
        scroller.scrollBy({ top: elRect.top - sRect.top - topPad, behavior: "smooth" });
      } else if (elRect.bottom > sRect.bottom - bottomPad) {
        scroller.scrollBy({ top: elRect.bottom - sRect.bottom + bottomPad, behavior: "smooth" });
      }
    }
  }

  _handleKeyDown(event) {
    const key = event.key;
    const code = event.keyCode;

    // Allow typing inside text inputs (e.g., language filter) except Escape / ArrowUp / ArrowDown
    const isInput = Boolean(document.activeElement && document.activeElement.tagName === "INPUT");
    if (isInput && key !== "Escape" && key !== "ArrowDown" && key !== "ArrowUp" && code !== 10009) {
      return;
    }

    if (this.customKeyHandler) {
      const handled = this.customKeyHandler(event);
      if (handled === true) return;
    }

    // Media keys (Tizen & standard)
    const mediaAction = this._mapMediaKey(key, code);
    if (mediaAction) {
      event.preventDefault();
      this.onMediaKey(mediaAction, event);
      return;
    }

    // Back key (Tizen 10009, Escape, Backspace when not typing)
    if (code === 10009 || key === "Escape" || key === "XF86Back" || (key === "Backspace" && !isInput)) {
      event.preventDefault();
      this.onBack(event);
      return;
    }

    // Directional navigation
    if (key === "ArrowUp" || key === "ArrowDown" || key === "ArrowLeft" || key === "ArrowRight") {
      event.preventDefault();
      this.move(key);
      return;
    }

    // Enter / OK
    if (key === "Enter" || key === " ") {
      const docActive = document.activeElement;
      const active =
        docActive && typeof docActive.matches === "function" && docActive.matches(FOCUSABLE_SELECTOR)
          ? docActive
          : this.currentFocused;
      if (active && typeof active.matches === "function" && active.matches(FOCUSABLE_SELECTOR)) {
        event.preventDefault();
        active.click();
      } else {
        event.preventDefault();
        this.focusFirst();
      }
    }
  }

  _mapMediaKey(key, keyCode) {
    if (key === "MediaPlayPause" || keyCode === 10252) return "playPause";
    if (key === "MediaPlay" || keyCode === 415) return "play";
    if (key === "MediaPause" || keyCode === 19) return "pause";
    if (key === "MediaStop" || keyCode === 413) return "stop";
    if (key === "MediaFastForward" || keyCode === 417) return "fastForward";
    if (key === "MediaRewind" || keyCode === 412) return "rewind";
    if (key === "MediaTrackNext" || keyCode === 10233) return "next";
    if (key === "MediaTrackPrevious" || keyCode === 10232) return "prev";
    return null;
  }

  move(direction) {
    const focusables = this.getFocusables();
    if (!focusables.length) return;

    let current = document.activeElement;
    if (!current || !focusables.includes(current)) {
      current = this.currentFocused && focusables.includes(this.currentFocused)
        ? this.currentFocused
        : focusables[0];
      this.focus(current);
      return;
    }

    // Fast path for horizontal rail left/right so carousel order is always exact
    const rail = current.closest("[data-rail]");
    if (rail && (direction === "ArrowLeft" || direction === "ArrowRight")) {
      const railItems = focusables.filter((el) => el.closest("[data-rail]") === rail);
      const idx = railItems.indexOf(current);
      if (idx !== -1) {
        const nextIdx = direction === "ArrowRight" ? idx + 1 : idx - 1;
        if (nextIdx >= 0 && nextIdx < railItems.length) {
          this.focus(railItems[nextIdx]);
          return;
        }
        return; // At rail edge
      }
    }

    const fromRect = current.getBoundingClientRect();
    const fromCx = fromRect.left + fromRect.width / 2;
    const fromCy = fromRect.top + fromRect.height / 2;

    let best = null;
    let bestScore = Infinity;

    for (const candidate of focusables) {
      if (candidate === current) continue;
      const rect = candidate.getBoundingClientRect();
      const cx = rect.left + rect.width / 2;
      const cy = rect.top + rect.height / 2;

      const dx = cx - fromCx;
      const dy = cy - fromCy;

      let primary = 0;
      let secondary = 0;

      if (direction === "ArrowRight") {
        if (dx <= 8) continue;
        primary = dx;
        secondary = Math.abs(dy);
      } else if (direction === "ArrowLeft") {
        if (dx >= -8) continue;
        primary = -dx;
        secondary = Math.abs(dy);
      } else if (direction === "ArrowDown") {
        if (dy <= 8) continue;
        primary = dy;
        secondary = Math.abs(dx);
      } else if (direction === "ArrowUp") {
        if (dy >= -8) continue;
        primary = -dy;
        secondary = Math.abs(dx);
      }

      // Strongly prefer elements aligned along the movement axis
      // Bonus for overlapping perpendicular ranges (same row for L/R, same column for U/D)
      let overlapBonus = 1;
      if (direction === "ArrowLeft" || direction === "ArrowRight") {
        const overlapY = Math.min(fromRect.bottom, rect.bottom) - Math.max(fromRect.top, rect.top);
        if (overlapY > 0) overlapBonus = 0.35;
        else if (secondary > fromRect.height * 1.4) continue;
      } else {
        const overlapX = Math.min(fromRect.right, rect.right) - Math.max(fromRect.left, rect.left);
        if (overlapX > 0) overlapBonus = 0.45;
      }

      const score = primary + secondary * 2.4 * overlapBonus;
      if (score < bestScore) {
        bestScore = score;
        best = candidate;
      }
    }

    if (best) {
      this.focus(best);
    }
  }
}
