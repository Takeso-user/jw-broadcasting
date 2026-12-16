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

  _isVisible(el) {
    if (!el || el.disabled || el.hidden) return false;
    if (typeof el.offsetWidth === "number" || typeof el.offsetHeight === "number") {
      if (el.offsetWidth > 0 || el.offsetHeight > 0) return true;
      if (el.offsetParent === null) return false;
    }
    if (typeof el.getBoundingClientRect === "function") {
      const rect = el.getBoundingClientRect();
      return rect.width > 0 && rect.height > 0;
    }
    return true;
  }

  getFocusables(root = null) {
    const container = root || this.scopeElement || document;
    const nodes = Array.from(container.querySelectorAll(FOCUSABLE_SELECTOR));
    return nodes.filter((el) => this._isVisible(el));
  }

  focus(el, { scroll = true } = {}) {
    if (!el) return false;
    const prev = this.currentFocused;
    if (prev && prev !== el && prev.classList) {
      prev.classList.remove("is-tv-focused");
    }

    this.currentFocused = el;
    if (el.classList) {
      el.classList.add("is-tv-focused");
    }

    // Critical Tizen 5.5 optimization: avoid calling native el.focus() on <button> tiles,
    // which triggers Tizen WebEngine's IME/accessibility IPC and stalls rendering.
    // Only use native DOM focus for <input> text fields.
    if (el.tagName === "INPUT") {
      if (typeof el.focus === "function") el.focus({ preventScroll: true });
    } else if (
      document.activeElement &&
      document.activeElement.tagName === "INPUT" &&
      typeof document.activeElement.blur === "function"
    ) {
      document.activeElement.blur();
    }

    if (scroll) {
      this._scrollIntoViewFast(el);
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

  _scrollIntoViewFast(el) {
    if (typeof el.closest !== "function") return;

    // 1. Horizontal rail scroll using lightweight offsetLeft / clientWidth (avoids full rect layout)
    const rail = el.closest("[data-rail]");
    if (rail && typeof el.offsetLeft === "number" && typeof rail.clientWidth === "number" && rail.clientWidth > 0) {
      const pad = 48;
      const elLeft = el.offsetLeft;
      const elRight = elLeft + (el.offsetWidth || 0);
      if (elLeft < rail.scrollLeft + pad) {
        rail.scrollLeft = Math.max(0, elLeft - pad);
      } else if (elRight > rail.scrollLeft + rail.clientWidth - pad) {
        rail.scrollLeft = elRight - rail.clientWidth + pad;
      }
    }

    // 2. Vertical container scroll
    const scroller = el.closest("[data-scroll-container]");
    if (!scroller || typeof scroller.getBoundingClientRect !== "function") return;

    // Topmost hero / category header always scrolls all the way to top so artwork is 100% visible
    if (el.closest("[data-scroll-top]")) {
      if (scroller.scrollTop !== 0) scroller.scrollTop = 0;
      return;
    }

    const sRect = scroller.getBoundingClientRect();
    const elRect = el.getBoundingClientRect();
    const topPad = 48;
    const bottomPad = 64;

    let targetTop = elRect.top;
    const tvSection = el.closest(".tv-section");
    if (tvSection) {
      const header = tvSection.querySelector(".section-header");
      if (header && typeof header.getBoundingClientRect === "function") {
        const hRect = header.getBoundingClientRect();
        if (elRect.top - hRect.bottom < 140) {
          targetTop = Math.min(targetTop, hRect.top);
        }
      }
    }

    if (targetTop < sRect.top + topPad) {
      scroller.scrollTop += targetTop - sRect.top - topPad;
    } else if (elRect.bottom > sRect.bottom - bottomPad) {
      scroller.scrollTop += elRect.bottom - sRect.bottom + bottomPad;
    }
  }

  _handleKeyDown(event) {
    const key = event.key;
    const code = event.keyCode;

    const isInput = Boolean(document.activeElement && document.activeElement.tagName === "INPUT");
    if (isInput && key !== "Escape" && key !== "ArrowDown" && key !== "ArrowUp" && code !== 10009) {
      return;
    }

    if (this.customKeyHandler) {
      const handled = this.customKeyHandler(event);
      if (handled === true) return;
    }

    const mediaAction = this._mapMediaKey(key, code);
    if (mediaAction) {
      event.preventDefault();
      this.onMediaKey(mediaAction, event);
      return;
    }

    if (code === 10009 || key === "Escape" || key === "XF86Back" || (key === "Backspace" && !isInput)) {
      event.preventDefault();
      this.onBack(event);
      return;
    }

    if (key === "ArrowUp" || key === "ArrowDown" || key === "ArrowLeft" || key === "ArrowRight") {
      event.preventDefault();
      this.move(key);
      return;
    }

    if (key === "Enter" || key === " ") {
      const active = this.currentFocused || document.activeElement;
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

  _getGridColumns(gridEl) {
    const raw = gridEl && gridEl.dataset ? Number(gridEl.dataset.grid) : 0;
    if (raw > 0) {
      // At 720p breakpoint (<=1400px), 4-column TV grids collapse to 3 columns
      if (raw === 4 && typeof window !== "undefined" && window.innerWidth && window.innerWidth <= 1400) {
        return 3;
      }
      return raw;
    }
    return 0;
  }

  _pickClosestHorizontal(fromRect, candidates) {
    const fromCx = fromRect.left + fromRect.width / 2;
    let best = candidates[0];
    let bestDist = Infinity;
    for (const c of candidates) {
      const r = c.getBoundingClientRect();
      const cx = r.left + r.width / 2;
      const d = Math.abs(cx - fromCx);
      if (d < bestDist) {
        bestDist = d;
        best = c;
      }
    }
    return best;
  }

  _findSpatialNeighbor(current, direction, candidates) {
    const fromRect = current.getBoundingClientRect();
    const fromCx = fromRect.left + fromRect.width / 2;
    const fromCy = fromRect.top + fromRect.height / 2;

    let best = null;
    let bestScore = Infinity;

    for (const candidate of candidates) {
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

      let overlapBonus = 1;
      if (direction === "ArrowLeft" || direction === "ArrowRight") {
        const overlapY = Math.min(fromRect.bottom, rect.bottom) - Math.max(fromRect.top, rect.top);
        if (overlapY > 0) overlapBonus = 0.25;
        else continue;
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
    return best;
  }

  _stepToAdjacentSection(scope, current, currentSection, direction) {
    if (!currentSection || typeof scope.querySelectorAll !== "function") return false;
    const allSections = Array.from(scope.querySelectorAll("[data-nav-section]")).filter((sec) =>
      this._isVisible(sec)
    );
    const secIdx = allSections.indexOf(currentSection);
    if (secIdx === -1) return false;

    const step = direction === "ArrowDown" ? 1 : -1;
    for (let i = secIdx + step; i >= 0 && i < allSections.length; i += step) {
      const targetSec = allSections[i];
      const targetItems = this.getFocusables(targetSec);
      if (!targetItems.length) continue;

      if (targetItems.length === 1) {
        this.focus(targetItems[0]);
        return true;
      }

      // Fast path for entering a [data-grid] without scanning all rects
      const cols = this._getGridColumns(targetSec);
      if (cols > 0) {
        const edgeRow =
          direction === "ArrowDown"
            ? targetItems.slice(0, cols)
            : targetItems.slice(Math.floor((targetItems.length - 1) / cols) * cols);
        const target = this._pickClosestHorizontal(current.getBoundingClientRect(), edgeRow);
        this.focus(target);
        return true;
      }

      const fromRect = current.getBoundingClientRect();
      const target = this._pickEdgeRowCandidate(fromRect, targetItems, direction);
      if (target) {
        this.focus(target);
        return true;
      }
    }
    return true; // At boundary of outermost section
  }

  move(direction) {
    const scope = this.scopeElement || document;
    let current = this.currentFocused;

    if (!current || !this._isVisible(current)) {
      const first = this.getFocusables(scope)[0];
      if (first) this.focus(first);
      return;
    }

    // 1. O(1) fast path for [data-grid] (category grid, video grid, modal language grid) — ZERO getBoundingClientRect!
    if (typeof current.closest === "function") {
      const grid = current.closest("[data-grid]");
      if (grid) {
        const cols = this._getGridColumns(grid);
        if (cols > 0) {
          const items = this.getFocusables(grid);
          const idx = items.indexOf(current);
          if (idx !== -1) {
            if (direction === "ArrowRight") {
              if (idx + 1 < items.length && (idx + 1) % cols !== 0) {
                this.focus(items[idx + 1]);
              }
              return;
            }
            if (direction === "ArrowLeft") {
              if (idx > 0 && idx % cols !== 0) {
                this.focus(items[idx - 1]);
              }
              return;
            }
            if (direction === "ArrowDown") {
              const nextIdx = idx + cols;
              if (nextIdx < items.length) {
                this.focus(items[nextIdx]);
                return;
              }
              // Last row of grid -> step to next section (e.g. Load More)
              const sec = current.closest("[data-nav-section]");
              if (sec) this._stepToAdjacentSection(scope, current, sec, direction);
              return;
            }
            if (direction === "ArrowUp") {
              const prevIdx = idx - cols;
              if (prevIdx >= 0) {
                this.focus(items[prevIdx]);
                return;
              }
              // First row of grid -> step to previous section (or search input in modal)
              const sec = current.closest("[data-nav-section]");
              if (sec && this._stepToAdjacentSection(scope, current, sec, direction)) {
                return;
              }
            }
          }
        }
      }
    }

    // 2. O(1) linear Left/Right inside [data-rail] or [data-row] — ZERO getBoundingClientRect!
    if (
      typeof current.closest === "function" &&
      (direction === "ArrowLeft" || direction === "ArrowRight")
    ) {
      const rowContainer = current.closest("[data-rail], [data-row]");
      if (rowContainer) {
        const rowItems = this.getFocusables(rowContainer);
        const idx = rowItems.indexOf(current);
        if (idx !== -1) {
          const nextIdx = direction === "ArrowRight" ? idx + 1 : idx - 1;
          if (nextIdx >= 0 && nextIdx < rowItems.length) {
            this.focus(rowItems[nextIdx]);
          }
          return;
        }
      }
    }

    // 3. Section-aware Up/Down stepping across [data-nav-section] bands
    if (
      typeof current.closest === "function" &&
      (direction === "ArrowUp" || direction === "ArrowDown")
    ) {
      const currentSection = current.closest("[data-nav-section]");
      if (currentSection && typeof scope.querySelectorAll === "function") {
        // Skip intra-section spatial scan if currentSection is a single horizontal row/rail
        const isSingleRow =
          (currentSection.dataset && ("rail" in currentSection.dataset || "row" in currentSection.dataset)) ||
          Boolean(current.closest("[data-rail], [data-row]") === currentSection);

        if (!isSingleRow) {
          const sameSectionItems = this.getFocusables(currentSection);
          if (sameSectionItems.length > 1) {
            const insideNext = this._findSpatialNeighbor(current, direction, sameSectionItems);
            if (insideNext) {
              this.focus(insideNext);
              return;
            }
          }
        }

        if (this._stepToAdjacentSection(scope, current, currentSection, direction)) {
          return;
        }
      }
    }

    // 4. Fallback spatial navigation across all focusables in scope
    const focusables = this.getFocusables(scope);
    if (!focusables.length) return;

    if (!focusables.includes(current)) {
      this.focus(focusables[0]);
      return;
    }

    const best = this._findSpatialNeighbor(current, direction, focusables);
    if (best) {
      this.focus(best);
    }
  }

  _pickEdgeRowCandidate(fromRect, targetItems, direction) {
    if (targetItems.length === 1) return targetItems[0];
    const rects = targetItems.map((el) => ({ el, rect: el.getBoundingClientRect() }));
    let edgeY = direction === "ArrowDown" ? Infinity : -Infinity;
    for (const item of rects) {
      if (direction === "ArrowDown" && item.rect.top < edgeY) edgeY = item.rect.top;
      if (direction === "ArrowUp" && item.rect.top > edgeY) edgeY = item.rect.top;
    }
    const edgeRow = rects
      .filter((item) => Math.abs(item.rect.top - edgeY) < 40)
      .map((item) => item.el);
    return this._pickClosestHorizontal(fromRect, edgeRow.length ? edgeRow : targetItems);
  }
}
