import { describe, it, beforeEach, afterEach } from "node:test";
import assert from "node:assert/strict";

import {
  clearApiCache,
  fetchCategory,
  fetchHomeData,
  fetchLanguages,
  fetchMediaItem,
  filterPlayableVideos,
  formatDuration,
  getBestImage,
  getSubtitleUrl,
  getVideoStreams,
  pickStreamByQuality,
  sortLanguagesWithPopular,
} from "../js/api.js";

describe("api.js pure helpers", () => {
  it("formatDuration formats seconds, minutes, and hours cleanly", () => {
    assert.equal(formatDuration(0), "0:00");
    assert.equal(formatDuration(5), "0:05");
    assert.equal(formatDuration(65), "1:05");
    assert.equal(formatDuration(3661), "1:01:01");
    assert.equal(formatDuration(-10), "0:00");
    assert.equal(formatDuration(Number.NaN), "0:00");
  });

  it("filterPlayableVideos removes null and non-video items", () => {
    const items = [
      { title: "A", type: "video" },
      { title: "B", type: "audio" },
      null,
      { title: "C" },
    ];
    const filtered = filterPlayableVideos(items);
    assert.deepEqual(
      filtered.map((x) => x.title),
      ["A", "C"]
    );
  });

  it("getBestImage respects hero vs card preference and size fallbacks", () => {
    const images = {
      wss: { sm: "https://img/wss-sm.jpg", lg: "https://img/wss-lg.jpg" },
      pnr: { xl: "https://img/pnr-xl.jpg" },
      sqr: { lg: "https://img/sqr-lg.jpg" },
    };
    assert.equal(getBestImage(images, true), "https://img/pnr-xl.jpg");
    // Cards prefer lightweight sm/md thumbnails for fast TV rendering
    assert.equal(getBestImage(images, false), "https://img/wss-sm.jpg");
    assert.equal(getBestImage({ sqr: { sm: "https://img/only.jpg" } }, true), "https://img/only.jpg");
    assert.equal(getBestImage(null), null);
    assert.equal(getBestImage({}), null);
  });

  it("getVideoStreams deduplicates by resolution, prefers non-burned subtitles, sorts descending", () => {
    const media = {
      files: [
        { progressiveDownloadURL: "https://cdn/240.mp4", label: "240p", frameHeight: 240, mimetype: "video/mp4" },
        { progressiveDownloadURL: "https://cdn/720-sub.mp4", label: "720p", frameHeight: 720, subtitled: true, mimetype: "video/mp4" },
        { progressiveDownloadURL: "https://cdn/720-clean.mp4", label: "720p", frameHeight: 720, subtitled: false, mimetype: "video/mp4" },
        { progressiveDownloadURL: "https://cdn/480.mp4", label: "480p", frameHeight: 480, mimetype: "video/mp4" },
        { progressiveDownloadURL: "https://cdn/audio.mp3", label: "MP3", mimetype: "audio/mpeg" },
      ],
    };

    const streams = getVideoStreams(media);
    assert.deepEqual(
      streams.map((s) => s.label),
      ["720p", "480p", "240p"]
    );
    assert.equal(streams[0].progressiveDownloadURL, "https://cdn/720-clean.mp4");
  });

  it("getSubtitleUrl prefers selected stream VTT and falls back to sibling files", () => {
    const media = {
      files: [
        { label: "720p", progressiveDownloadURL: "https://cdn/720.mp4" },
        { label: "480p", progressiveDownloadURL: "https://cdn/480.mp4", subtitles: { url: "https://cdn/subs.vtt" } },
      ],
    };
    assert.equal(getSubtitleUrl(media, media.files[0]), "https://cdn/subs.vtt");
    assert.equal(
      getSubtitleUrl(media, { subtitles: { url: "https://cdn/custom.vtt" } }),
      "https://cdn/custom.vtt"
    );
    assert.equal(getSubtitleUrl({ files: [] }), null);
  });

  it("pickStreamByQuality chooses auto (highest), exact match, or closest resolution", () => {
    const streams = [
      { label: "720p", frameHeight: 720 },
      { label: "480p", frameHeight: 480 },
      { label: "360p", frameHeight: 360 },
    ];
    assert.equal(pickStreamByQuality(streams, "auto").label, "720p");
    assert.equal(pickStreamByQuality(streams, "480p").label, "480p");
    assert.equal(pickStreamByQuality(streams, "1080p").label, "720p");
    assert.equal(pickStreamByQuality(streams, "240p").label, "360p");
    assert.equal(pickStreamByQuality([], "auto"), null);
  });

  it("sortLanguagesWithPopular pins popular languages first without duplicates", () => {
    const langs = [
      { code: "Z", vernacular: "Zulu", name: "Zulu" },
      { code: "E", vernacular: "English", name: "English" },
      { code: "U", vernacular: "Русский", name: "Russian" },
      { code: "A", vernacular: "العربية", name: "Arabic" },
    ];
    const { popular, rest, all } = sortLanguagesWithPopular(langs);
    assert.deepEqual(
      popular.map((l) => l.code),
      ["U", "E"]
    );
    assert.equal(rest.length, 2);
    assert.equal(all.length, 4);
  });
});

describe("api.js network layer (mocked fetch)", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    clearApiCache();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    clearApiCache();
  });

  it("attaches JWT Authorization header and caches responses", async () => {
    const calls = [];
    globalThis.fetch = async (url, opts = {}) => {
      calls.push({ url, opts });
      if (url.includes("jworg.jwt")) {
        return { ok: true, status: 200, text: async () => "mock-jwt-token" };
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({ languages: [{ code: "U", vernacular: "Русский" }] }),
      };
    };

    const first = await fetchLanguages("U");
    const second = await fetchLanguages("U");

    assert.equal(first.length, 1);
    assert.equal(second.length, 1);
    const apiCalls = calls.filter((c) => c.url.includes("/languages/U/all"));
    assert.equal(apiCalls.length, 1, "Second call should hit cache");
    assert.equal(apiCalls[0].opts.headers.Authorization, "Bearer mock-jwt-token");
  });

  it("fetchHomeData succeeds even when one of the three endpoints fails", async () => {
    globalThis.fetch = async (url) => {
      if (url.includes("jworg.jwt")) {
        return { ok: true, status: 200, text: async () => "tok" };
      }
      if (url.includes("FeaturedLibraryVideos")) {
        return { ok: false, status: 503 };
      }
      if (url.includes("LatestVideos")) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            category: { name: "Новые видео", media: [{ title: "Video 1", type: "video" }] },
          }),
        };
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({
          category: {
            subcategories: [
              { key: "VODStudio", name: "Студия", tags: [] },
              { key: "Hidden", name: "Hidden", tags: ["WebExclude"] },
            ],
          },
        }),
      };
    };

    const home = await fetchHomeData("U");
    assert.equal(home.featuredVideos.length, 0);
    assert.equal(home.latestVideos.length, 1);
    assert.deepEqual(
      home.categories.map((c) => c.key),
      ["VODStudio"]
    );
  });

  it("fetchCategory and fetchMediaItem pass expected parameters and parse payloads", async () => {
    const requestedUrls = [];
    globalThis.fetch = async (url) => {
      requestedUrls.push(url);
      if (url.includes("jworg.jwt")) {
        return { ok: true, status: 200, text: async () => "tok" };
      }
      if (url.includes("/media-items/")) {
        return {
          ok: true,
          status: 200,
          json: async () => ({ media: [{ title: "Item Title", files: [] }] }),
        };
      }
      return {
        ok: true,
        status: 200,
        json: async () => ({
          category: { key: "VODMovies", name: "Фильмы", media: [] },
          pagination: { totalCount: 40, offset: 20, limit: 20 },
        }),
      };
    };

    const catRes = await fetchCategory("U", "VODMovies", { offset: 20, mediaLimit: 10 });
    assert.equal(catRes.category.key, "VODMovies");
    assert.equal(catRes.pagination.totalCount, 40);
    assert.ok(requestedUrls.some((u) => u.includes("offset=20") && u.includes("mediaLimit=10")));

    const itemRes = await fetchMediaItem("E", "pub-test_1_VIDEO");
    assert.equal(itemRes.media.title, "Item Title");
    assert.ok(requestedUrls.some((u) => u.includes("/media-items/E/pub-test_1_VIDEO")));
  });
});
