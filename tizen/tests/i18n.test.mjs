import { describe, it } from "node:test";
import assert from "node:assert/strict";

import {
  detectDefaultJwLangCode,
  getFallbackLangName,
  getQualityOptions,
  resolveUiLocale,
  t,
} from "../js/i18n.js";

describe("i18n.js UI localization", () => {
  it("detects default JW language code with English fallback", () => {
    assert.equal(detectDefaultJwLangCode("en-US"), "E");
    assert.equal(detectDefaultJwLangCode("es-ES"), "E");
    assert.equal(detectDefaultJwLangCode(""), "E");
    assert.equal(detectDefaultJwLangCode("ru-RU"), "U");
    assert.equal(detectDefaultJwLangCode("uk-UA"), "K");
    assert.equal(detectDefaultJwLangCode("pl-PL"), "P");
  });

  it("maps JW language codes to EN/RU/UK/PL locales with English fallback", () => {
    assert.equal(resolveUiLocale("E"), "en");
    assert.equal(resolveUiLocale("U"), "ru");
    assert.equal(resolveUiLocale("RSL"), "ru");
    assert.equal(resolveUiLocale("K"), "uk");
    assert.equal(resolveUiLocale("P"), "pl");
    assert.equal(resolveUiLocale("S"), "en");
    assert.equal(resolveUiLocale("F"), "en");
  });

  it("translates strings and interpolates parameters across locales", () => {
    assert.equal(t("E", "navHome"), "Home");
    assert.equal(t("U", "navHome"), "Главная");
    assert.equal(t("K", "navHome"), "Головна");
    assert.equal(t("P", "navHome"), "Główna");
    assert.equal(t("S", "navHome"), "Home");

    assert.equal(t("E", "loadMore", { loaded: 20, total: 50 }), "Load more (20 of 50)");
    assert.equal(t("U", "loadMore", { loaded: 20, total: 50 }), "Загрузить ещё (20 из 50)");
    assert.equal(getFallbackLangName("E"), "English");
    assert.equal(getQualityOptions("E")[0].label, "Auto");
    assert.equal(getQualityOptions("U")[0].label, "Авто");
  });
});
