package it.fast4x.androidyoutubeplayer.core.player.views

/**
 * Bridge between the settings controls rendered inside the YouTube embed iframe and the host
 * [WebViewYouTubePlayer].
 *
 * The embed lives on `https://www.youtube.com`, a different origin from the wrapper page
 * (`https://youtube.com`), so the wrapper cannot inspect its DOM. The tracker script is injected
 * into every matching frame with `WebViewCompat.addDocumentStartJavaScript` (top-level documents,
 * e.g. the quality-seed page, bail out on their own) and reports, through a
 * `WebViewCompat.addWebMessageListener` channel, the screen rects of the player's native settings
 * gear and of any open settings menu/sub-panel. Those are the only regions where the custom UI is
 * bypassed; everything else in the iframe stays blocked as before.
 */
internal object WebViewSettingsBridge {
  /** Origin of the embed iframe created by the IFrame Player API. */
  const val EMBED_ORIGIN = "https://www.youtube.com"

  /** Name of the injected JS object used to send rect reports to native code. */
  const val JS_OBJECT_NAME = "AYPSettingsBridge"

  /** Reports older than this are discarded (the tracker sends a heartbeat every second). */
  const val STALE_AFTER_MS = 3500L

  /**
   * CSS injected into the embed iframe so that, when native controls are enabled to obtain the
   * settings gear, every other YouTube control stays hidden. The gear itself is hidden by default
   * and shown (class `ayp-settings-gear-visible` on `<html>`) only when the host notifies a tap on
   * the player surface or while a settings menu is open. `visibility` is used (instead of `display`)
   * so the layout and YouTube's own handlers/menus keep working; a hidden ancestor can still be
   * overridden by a visible descendant.
   */
  private const val SETTINGS_CSS =
    ".ytPlayerControlsContainerHost *, .ytp-chrome-top *, .ytp-chrome-bottom * { visibility: hidden !important; } " +
      ".ytp-autohide .ytp-chrome-top, .ytp-autohide .ytp-chrome-bottom { visibility: visible !important; opacity: 1 !important; } " +
      ".player-settings-icon, .ytp-settings-button { visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; } " +
      "html.ayp-settings-gear-visible .player-settings-icon, html.ayp-settings-gear-visible .player-settings-icon *, " +
      "html.ayp-settings-gear-visible .ytp-settings-button, html.ayp-settings-gear-visible .ytp-settings-button * " +
      "{ visibility: visible !important; opacity: 1 !important; pointer-events: auto !important; } " +
      "html.ayp-settings-gear-visible .player-settings-icon, html.ayp-settings-gear-visible .ytp-settings-button { display: flex !important; } " +
      "[role=\"menu\"], variable-speed-controller-view-model, .ytwVariableSpeedControllerViewModelHost, " +
      ".ytp-settings-menu { visibility: visible !important; opacity: 1 !important; pointer-events: auto !important; }"

  /**
   * Runs inside the embed iframe. Finds the settings gear and the visible settings overlays
   * (`role=menu` covers the main menu, quality list, subtitles list and "more options"; the speed
   * controller is a custom element without a role) and posts their CSS-pixel rects, relative to
   * the iframe viewport, as JSON: `{ f: frameId, w: innerWidth, h: innerHeight, g: rect|null, m: rect[] }`.
   * No `$` characters are used so the script can be embedded verbatim in a Kotlin raw string.
   */
  val TRACKER_JS = """
    (function () {
      'use strict';
      var isTop = false;
      try { isTop = (window.top === window); } catch (e) { isTop = true; }
      if (isTop) return;

      var BRIDGE_NAME = 'AYPSettingsBridge';
      var GEAR_SELECTOR = '.player-settings-icon, .ytp-settings-button';
      var OVERLAY_SELECTOR = '[role="menu"], variable-speed-controller-view-model, .ytwVariableSpeedControllerViewModelHost, .ytp-settings-menu';
      var STYLE_ID = 'ayp-settings-style';
      var GEAR_SHOW_CLASS = 'ayp-settings-gear-visible';
      var GEAR_SHOW_MS = 4000;
      var SETTINGS_CSS = '${SETTINGS_CSS}';
      var frameId = Math.random().toString(36).slice(2) + Date.now().toString(36);
      var lastPayload = '';
      var lastSentAt = 0;
      var lastShadowScanAt = 0;
      var shadowAcc = { gears: [], overlays: [] };
      var deckActive = true;
      var gearVisibleUntil = 0;

      function setGearClass(show) {
        try {
          if (show) document.documentElement.classList.add(GEAR_SHOW_CLASS);
          else document.documentElement.classList.remove(GEAR_SHOW_CLASS);
        } catch (e) {}
      }

      function revealGear() {
        gearVisibleUntil = Date.now() + GEAR_SHOW_MS;
        setGearClass(true);
      }

      try {
        window.addEventListener('message', function (ev) {
          try {
            if (ev.origin !== 'https://youtube.com' && ev.origin !== 'https://www.youtube.com') return;
            var d = ev.data;
            if (typeof d === 'string') {
              if (d.charAt(0) !== '{') return;
              d = JSON.parse(d);
            }
            if (d && d.aypSettingsShowGear === true) {
              if (deckActive) revealGear();
              return;
            }
            if (d && typeof d.aypSettingsActive === 'boolean') {
              deckActive = d.aypSettingsActive;
              if (!deckActive) setGearClass(false);
            }
          } catch (e) {}
        });
      } catch (e) {}

      function ensureStyle() {
        try {
          if (document.getElementById(STYLE_ID)) return;
          var target = document.head || document.documentElement;
          if (!target) return;
          var style = document.createElement('style');
          style.id = STYLE_ID;
          style.textContent = SETTINGS_CSS;
          target.appendChild(style);
        } catch (e) {}
      }
      ensureStyle();
      try { document.addEventListener('DOMContentLoaded', ensureStyle); } catch (e) {}

      function isVisible(el) {
        try {
          if (typeof el.checkVisibility === 'function') {
            if (!el.checkVisibility({ checkOpacity: true, checkVisibilityCSS: true })) return false;
          }
          var cs = getComputedStyle(el);
          if (cs.display === 'none' || cs.visibility === 'hidden') return false;
          if (parseFloat(cs.opacity || '1') < 0.05) return false;
          if (cs.pointerEvents === 'none') return false;
          var r = el.getBoundingClientRect();
          return r.width > 1 && r.height > 1;
        } catch (e) {
          return false;
        }
      }

      function rectOf(el) {
        var r = el.getBoundingClientRect();
        return [
          Math.round(r.left * 100) / 100,
          Math.round(r.top * 100) / 100,
          Math.round(r.width * 100) / 100,
          Math.round(r.height * 100) / 100
        ];
      }

      function scanRoot(root, acc) {
        var i;
        try {
          var gears = root.querySelectorAll(GEAR_SELECTOR);
          for (i = 0; i < gears.length; i++) acc.gears.push(gears[i]);
          var overlays = root.querySelectorAll(OVERLAY_SELECTOR);
          for (i = 0; i < overlays.length; i++) acc.overlays.push(overlays[i]);
        } catch (e) {}
      }

      function scanShadowRoots(root, acc, depth) {
        if (depth > 8) return;
        var all;
        try { all = root.querySelectorAll('*'); } catch (e) { return; }
        for (var i = 0; i < all.length; i++) {
          var el = all[i];
          var sr = null;
          try { sr = el.shadowRoot; } catch (e) {}
          if (sr) {
            scanRoot(sr, acc);
            scanShadowRoots(sr, acc, depth + 1);
          }
        }
      }

      function tick() {
        try {
          ensureStyle();
          var bridge = window[BRIDGE_NAME];
          if (!bridge || typeof bridge.postMessage !== 'function') return;
          var w = window.innerWidth || 0;
          var h = window.innerHeight || 0;
          if (w <= 0 || h <= 0) return;

          var now = Date.now();
          var gear = null;
          var overlays = [];
          var acc = { gears: [], overlays: [] };
          var i;
          if (deckActive) {
            scanRoot(document, acc);
            if (now - lastShadowScanAt >= 1000) {
              lastShadowScanAt = now;
              shadowAcc = { gears: [], overlays: [] };
              scanShadowRoots(document, shadowAcc, 0);
            }
            for (i = 0; i < shadowAcc.gears.length; i++) acc.gears.push(shadowAcc.gears[i]);
            for (i = 0; i < shadowAcc.overlays.length; i++) acc.overlays.push(shadowAcc.overlays[i]);

            for (i = 0; i < acc.overlays.length; i++) {
              if (isVisible(acc.overlays[i])) overlays.push(rectOf(acc.overlays[i]));
            }
            if (overlays.length > 0) gearVisibleUntil = now + GEAR_SHOW_MS;
          }

          var showGear = deckActive && (now < gearVisibleUntil || overlays.length > 0);
          setGearClass(showGear);
          if (showGear) {
            for (i = 0; i < acc.gears.length; i++) {
              if (isVisible(acc.gears[i])) { gear = rectOf(acc.gears[i]); break; }
            }
          }

          var payload = JSON.stringify({ f: frameId, w: w, h: h, g: gear, m: overlays, a: deckActive });
          if (payload !== lastPayload || now - lastSentAt >= 1000) {
            lastPayload = payload;
            lastSentAt = now;
            bridge.postMessage(payload);
          }
        } catch (e) {}
      }

      setInterval(tick, 300);
      tick();
    })();
  """.trimIndent()
}
