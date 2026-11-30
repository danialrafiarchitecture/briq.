package com.briq.cinema.player.vidy

import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.model.PlaybackSource

object VidyUrlBuilder {

    const val BASE_URL = "https://www.vidy.st"
    const val ACCENT_COLOR = "FBD102"

    fun buildEmbedUrl(source: PlaybackSource.VidyEmbed): String {
        val progress = source.resumeSec.coerceAtLeast(0L)
        val progressParam = if (progress > 0L) "&progress=$progress" else ""
        return when (source.mediaType) {
            MediaType.MOVIE ->
                "$BASE_URL/movie/${source.externalId}?color=$ACCENT_COLOR&autoplay=true$progressParam"

            MediaType.TV -> {
                val season = (source.season ?: 1).coerceAtLeast(1)
                val episode = (source.episode ?: 1).coerceAtLeast(1)
                "$BASE_URL/tv/${source.externalId}/$season/$episode" +
                    "?color=$ACCENT_COLOR&autoplay=true$progressParam" +
                    "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true"
            }

            MediaType.ANIME -> {
                val episode = (source.episode ?: 1).coerceAtLeast(1)
                "$BASE_URL/anime/${source.externalId}/$episode" +
                    "?color=$ACCENT_COLOR&autoplay=true$progressParam" +
                    "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true"
            }
        }
    }

    fun buildWrapperHtml(embedUrl: String): String {
        val safeUrl = escapeHtmlAttr(embedUrl)
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  overflow: hidden;
                  background-color: #000000;
                }
                #vidy-frame {
                  position: fixed;
                  inset: 0;
                  width: 100%;
                  height: 100%;
                  border: 0;
                  background-color: #000000;
                  object-fit: contain;
                  transform-origin: center center;
                  transition: transform 180ms ease-out;
                }
              </style>
            </head>
            <body>
              <iframe
                id="vidy-frame"
                src="$safeUrl"
                allow="encrypted-media; autoplay *; fullscreen *"
                allowfullscreen
                referrerpolicy="origin">
              </iframe>
              <script>
                (function() {
                  window.addEventListener("message", function(event) {
                    var frame = document.getElementById("vidy-frame");
                    var fromVidyFrame = !!(frame && frame.contentWindow && event.source === frame.contentWindow);
                    var origin = (event.origin || "").toLowerCase();
                    if (!fromVidyFrame && origin.indexOf("vidy.st") === -1) {
                      return;
                    }
                    var payload = null;
                    if (typeof event.data === "string") {
                      payload = event.data;
                    } else if (typeof event.data === "object" && event.data !== null) {
                      try {
                        payload = JSON.stringify(event.data);
                      } catch (e) {
                        return;
                      }
                    }
                    if (payload && window.BriqPlayerBridge && typeof window.BriqPlayerBridge.onMessage === "function") {
                      window.BriqPlayerBridge.onMessage(payload);
                    }
                  });

                  window.briqSetFraming = function(scale, objectFit) {
                    var frame = document.getElementById("vidy-frame");
                    if (!frame) return;
                    var numericScale = Number(scale);
                    if (!isFinite(numericScale) || numericScale <= 1.001) {
                      frame.style.objectFit = "contain";
                      frame.style.transform = "none";
                    } else {
                      frame.style.objectFit = objectFit || "contain";
                      frame.style.transform = "scale(" + numericScale + ")";
                    }
                  };

                  window.briqPostCommand = function(type, value) {
                    var frame = document.getElementById("vidy-frame");
                    if (!frame || !frame.contentWindow) return;
                    var msg = {
                      type: type,
                      event: type,
                      command: type,
                      value: value,
                      time: value
                    };
                    try {
                      frame.contentWindow.postMessage(msg, "*");
                    } catch (e) {}
                  };
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtmlAttr(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '&' -> append("&amp;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                else -> append(ch)
            }
        }
    }

    fun buildRuntimeBridgeScript(initialResumeSec: Long): String {
        val safeResumeSec = initialResumeSec.coerceAtLeast(0L)
        return """
            (function() {
              if (window.__briqRuntimeInitialized) {
                if (window.location.href !== window.__briqCurrentHref) {
                  window.__briqCurrentHref = window.location.href;
                  window.__briqTargetResumeSec = 0;
                  window.__briqResumeApplied = true;
                }
                if (typeof window.__briqEnsureSetup === "function") {
                  window.__briqEnsureSetup();
                }
                return;
              }
              window.__briqRuntimeInitialized = true;
              window.__briqTargetResumeSec = $safeResumeSec;
              window.__briqResumeApplied = false;
              window.__briqResumeAttempts = 0;
              window.__briqLastSec = 0;
              window.__briqLastDur = 0;
              window.__briqCurrentHref = window.location.href;
              window.__briqHudVisible = true;
              window.__briqVideoFirstShown = false;
              window.__briqOverlayBlocking = false;
              window.__briqPendingFraming = window.__briqPendingFraming || null;
              window.__briqDetectedActiveAspect = null;
              window.__briqLetterboxProbedForSrc = null;

              var CONTROL_SELECTOR = 'button, a, input, select, textarea, [role="button"], [role="slider"], [role="menuitem"], [role="option"], [role="dialog"], [role="menu"]';
              var POPUP_ROLE_SELECTOR = '[role="dialog"], [role="menu"], [role="listbox"], [aria-modal="true"]';
              var CAPTION_CLASS_REGEX = /(caption|subtitle|cue|text-track)/i;

              var currentVideo = null;
              var lastEmitMs = 0;
              var hudTimerId = null;
              var keepAliveId = null;
              var heartbeatId = null;
              var mutationDebounceId = null;
              var lastNotifiedHudVisible = null;
              window.__briqDisposed = false;
              var keepAliveFlip = false;
              var suppressClickUntilMs = 0;
              var lastTouchEndMs = 0;
              var activeTouch = null;

              function ensureStyleElement() {
                var head = document.head || document.documentElement;
                if (!head) return;
                if (!document.getElementById("briq-vidy-style")) {
                  var style = document.createElement("style");
                  style.id = "briq-vidy-style";
                  style.textContent =
                    'html.briq-hud-shown [data-briq-hud="1"] {' +
                    '  opacity: 1 !important;' +
                    '  visibility: visible !important;' +
                    '  pointer-events: auto !important;' +
                    '  transition: opacity 180ms ease, visibility 180ms ease !important;' +
                    '}' +
                    'html.briq-hud-hidden [data-briq-hud="1"] {' +
                    '  opacity: 0 !important;' +
                    '  pointer-events: none !important;' +
                    '  visibility: hidden !important;' +
                    '  transition: opacity 200ms ease, visibility 200ms ease !important;' +
                    '}';
                  head.appendChild(style);
                }
              }

              function parseRouteInfo() {
                var path = (window.location && window.location.pathname) ? window.location.pathname : "";
                var tvMatch = path.match(/^\/tv\/\d+\/(\d+)\/(\d+)/i);
                if (tvMatch) {
                  return {
                    season: parseInt(tvMatch[1], 10) || -1,
                    episode: parseInt(tvMatch[2], 10) || -1
                  };
                }
                var animeMatch = path.match(/^\/anime\/\d+\/(\d+)/i);
                if (animeMatch) {
                  return {
                    season: -1,
                    episode: parseInt(animeMatch[1], 10) || -1
                  };
                }
                return { season: -1, episode: -1 };
              }

              function readVideoMetrics(video) {
                var sec = video ? Math.max(0, Math.floor(video.currentTime || 0)) : (window.__briqLastSec || 0);
                var dur = (video && isFinite(video.duration)) ? Math.max(0, Math.floor(video.duration)) : (window.__briqLastDur || 0);
                var isPlaying = !!(video && !video.paused && !video.ended);
                return { sec: sec, dur: dur, isPlaying: isPlaying };
              }

              function emitVideoState(eventType, video, force) {
                var now = Date.now();
                if (!force && now - lastEmitMs < 1000) return;
                lastEmitMs = now;
                var m = readVideoMetrics(video);
                window.__briqLastSec = m.sec;
                window.__briqLastDur = m.dur;
                var route = parseRouteInfo();
                if (window.BriqPlayerBridge && typeof window.BriqPlayerBridge.onVideoState === "function") {
                  try {
                    window.BriqPlayerBridge.onVideoState(
                      String(eventType || "heartbeat"),
                      m.sec,
                      m.dur,
                      m.isPlaying,
                      route.season,
                      route.episode
                    );
                  } catch (e) {}
                }
              }

              function tryApplyResume(video) {
                if (!video) return;
                var target = Number(window.__briqTargetResumeSec || 0);
                if (!(target > 3) || window.__briqResumeApplied) return;
                if (video.readyState < 1 || !isFinite(video.duration) || !(video.duration > target + 2)) {
                  return;
                }
                if (Math.abs(video.currentTime - target) <= 8) {
                  window.__briqResumeApplied = true;
                  return;
                }
                if (Math.abs(video.currentTime - target) > 5) {
                  if (window.__briqResumeAttempts < 2) {
                    window.__briqResumeAttempts += 1;
                    try {
                      video.currentTime = target;
                    } catch (e) {}
                    if (Math.abs(video.currentTime - target) <= 8) {
                      window.__briqResumeApplied = true;
                    }
                  } else {
                    window.__briqResumeApplied = true;
                  }
                } else {
                  window.__briqResumeApplied = true;
                }
              }

              function detectActiveVideoAspect(video) {
                if (!video) return 0;
                var vw = video.videoWidth || 0;
                var vh = video.videoHeight || 0;
                if (vw <= 0 || vh <= 0) return 0;
                var rawAspect = vw / vh;
                if (rawAspect > 1.96) return rawAspect;

                var srcKey = video.currentSrc || "default";
                if (window.__briqLetterboxProbedForSrc === srcKey && window.__briqDetectedActiveAspect) {
                  return window.__briqDetectedActiveAspect;
                }
                if (video.readyState < 2) return rawAspect;

                try {
                  var canvas = document.createElement("canvas");
                  canvas.width = 64;
                  canvas.height = 36;
                  var ctx = canvas.getContext("2d");
                  if (!ctx) return rawAspect;
                  ctx.drawImage(video, 0, 0, 64, 36);
                  var data = ctx.getImageData(0, 0, 64, 36).data;

                  var midSum = 0;
                  var midCount = 0;
                  for (var my = 12; my <= 24; my++) {
                    for (var mx = 0; mx < 64; mx += 2) {
                      var midx = (my * 64 + mx) * 4;
                      midSum += (data[midx] + data[midx + 1] + data[midx + 2]) / 3;
                      midCount += 1;
                    }
                  }
                  if (midCount === 0 || (midSum / midCount) <= 18) {
                    return rawAspect;
                  }

                  var topRow = 0;
                  for (var ty = 0; ty < 36; ty++) {
                    var rowMaxTop = 0;
                    for (var tx = 0; tx < 64; tx += 2) {
                      var tidx = (ty * 64 + tx) * 4;
                      var tlum = (data[tidx] + data[tidx + 1] + data[tidx + 2]) / 3;
                      if (tlum > rowMaxTop) rowMaxTop = tlum;
                    }
                    if (rowMaxTop > 18) {
                      topRow = ty;
                      break;
                    }
                  }

                  var bottomRow = 35;
                  for (var by = 35; by >= 0; by--) {
                    var rowMaxBot = 0;
                    for (var bx = 0; bx < 64; bx += 2) {
                      var bidx = (by * 64 + bx) * 4;
                      var blum = (data[bidx] + data[bidx + 1] + data[bidx + 2]) / 3;
                      if (blum > rowMaxBot) rowMaxBot = blum;
                    }
                    if (rowMaxBot > 18) {
                      bottomRow = by;
                      break;
                    }
                  }

                  var topBar = topRow;
                  var bottomBar = 35 - bottomRow;
                  var activeH = bottomRow - topRow + 1;
                  var detected = rawAspect;
                  if (topBar >= 3 && bottomBar >= 3 && Math.abs(topBar - bottomBar) <= 3 && activeH >= 18 && activeH <= 32) {
                    detected = Math.min(2.55, Math.max(rawAspect, rawAspect * (36 / activeH)));
                  }
                  window.__briqLetterboxProbedForSrc = srcKey;
                  window.__briqDetectedActiveAspect = detected;
                  return detected;
                } catch (e) {
                  window.__briqLetterboxProbedForSrc = srcKey;
                  window.__briqDetectedActiveAspect = rawAspect;
                  return rawAspect;
                }
              }

              function applyPendingFraming(video) {
                if (!video) return;
                var pending = window.__briqPendingFraming || { mode: "FIT", zoom: 1 };
                var mode = pending.mode || "FIT";
                video.style.transformOrigin = "center center";
                video.style.transition = "transform 180ms ease-out";
                if (video.parentElement) {
                  video.parentElement.style.overflow = (mode === "FIT") ? "" : "hidden";
                }

                var container = video.parentElement || document.documentElement;
                var rect = (container && container.getBoundingClientRect)
                  ? container.getBoundingClientRect()
                  : { width: window.innerWidth, height: window.innerHeight };
                var cw = rect.width || window.innerWidth || 0;
                var ch = rect.height || window.innerHeight || 0;
                var screenAspect = (cw > 0 && ch > 0) ? (cw / ch) : 1.6;
                var rawAspect = (video.videoWidth > 0 && video.videoHeight > 0)
                  ? (video.videoWidth / video.videoHeight)
                  : 0;
                var activeAspect = detectActiveVideoAspect(video) || rawAspect;

                if (mode === "FIT") {
                  video.style.objectFit = "contain";
                  video.style.transform = "none";
                } else if (mode === "FILL") {
                  if (rawAspect > 0 && activeAspect > rawAspect + 0.08 && cw > 0 && ch > 0) {
                    var rawRenderedH = (rawAspect > screenAspect) ? (cw / rawAspect) : ch;
                    var activeRenderedH = rawRenderedH * (rawAspect / activeAspect);
                    var fillScale = Math.min(1.65, Math.max(1.0, ch / activeRenderedH));
                    video.style.objectFit = "contain";
                    video.style.transform = fillScale > 1.01 ? ("scale(" + fillScale.toFixed(4) + ")") : "none";
                  } else {
                    video.style.objectFit = "cover";
                    video.style.transform = "none";
                  }
                } else if (mode === "IMAX_190") {
                  video.style.objectFit = "contain";
                  if (activeAspect > 1.96) {
                    var targetAspect = Math.max(1.90, screenAspect);
                    var imaxScale = Math.min(1.45, Math.max(1.0, activeAspect / targetAspect));
                    video.style.transform = imaxScale > 1.01 ? ("scale(" + imaxScale.toFixed(4) + ")") : "none";
                  } else {
                    video.style.transform = "none";
                  }
                } else if (mode === "ZOOM") {
                  var z = Math.min(2.0, Math.max(1.0, Number(pending.zoom || 1.0)));
                  video.style.objectFit = "contain";
                  video.style.transform = z > 1.01 ? ("scale(" + z.toFixed(4) + ")") : "none";
                } else {
                  video.style.objectFit = "contain";
                  video.style.transform = "none";
                }
              }

              function attachVideo(video) {
                if (!video || video === currentVideo) return;
                currentVideo = video;
                applyPendingFraming(video);
                tryApplyResume(video);
                if (!window.__briqVideoFirstShown) {
                  window.__briqVideoFirstShown = true;
                  setHudVisible(true);
                }

                var immediateEvents = ["play", "playing", "pause", "seeked", "ended"];
                immediateEvents.forEach(function(evt) {
                  video.addEventListener(evt, function() {
                    if (evt === "playing") {
                      tryApplyResume(video);
                      applyPendingFraming(video);
                      if (!window.__briqVideoFirstShown) {
                        window.__briqVideoFirstShown = true;
                        setHudVisible(true);
                      }
                    }
                    emitVideoState(evt, video, true);
                  }, { passive: true });
                });

                video.addEventListener("loadedmetadata", function() {
                  tryApplyResume(video);
                  applyPendingFraming(video);
                }, { passive: true });

                video.addEventListener("resize", function() {
                  applyPendingFraming(video);
                }, { passive: true });

                video.addEventListener("canplay", function() {
                  tryApplyResume(video);
                }, { passive: true });

                video.addEventListener("timeupdate", function() {
                  tryApplyResume(video);
                  emitVideoState("timeupdate", video, false);
                }, { passive: true });
              }

              function isElementVisiblyShown(el) {
                if (!el || !el.isConnected) return false;
                var r = el.getBoundingClientRect();
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                if (r.width <= 20 || r.height <= 20) return false;
                if (vw > 0 && vh > 0 && (r.right <= 0 || r.left >= vw || r.bottom <= 0 || r.top >= vh)) {
                  return false;
                }
                var cur = el;
                while (cur && cur.nodeType === 1) {
                  var st = window.getComputedStyle(cur);
                  if (st.display === "none" ||
                      st.visibility === "hidden" ||
                      st.visibility === "collapse" ||
                      parseFloat(st.opacity || "1") <= 0.1 ||
                      st.pointerEvents === "none") {
                    return false;
                  }
                  cur = cur.parentElement;
                }
                return true;
              }

              function isPopupMenuElement(el, video) {
                if (!isElementVisiblyShown(el)) return false;
                if (video && (el === video || el.contains(video))) return false;
                if (el.getAttribute("aria-hidden") === "true" || el.getAttribute("data-state") === "closed") {
                  return false;
                }
                var r = el.getBoundingClientRect();
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                if (vw > 0 && vh > 0 && r.width >= vw * 0.85 && r.height >= vh * 0.85) {
                  return false;
                }
                if (el.matches(POPUP_ROLE_SELECTOR)) return true;

                var st = window.getComputedStyle(el);
                var btnCount = el.querySelectorAll('button, [role="menuitem"], [role="option"]').length;
                if ((st.overflowY === "auto" || st.overflowY === "scroll") &&
                    el.scrollHeight > el.clientHeight + 8 &&
                    btnCount >= 3 &&
                    r.width >= 140 &&
                    (vw <= 0 || r.width <= vw * 0.65) &&
                    r.height >= 120 &&
                    (vh <= 0 || r.height <= vh * 0.85)) {
                  return true;
                }
                if ((st.position === "absolute" || st.position === "fixed") &&
                    r.width >= 140 &&
                    (vw <= 0 || r.width <= vw * 0.65) &&
                    r.height >= 120 &&
                    (vh <= 0 || r.height <= vh * 0.85) &&
                    btnCount >= 4 &&
                    st.backgroundColor &&
                    st.backgroundColor !== "rgba(0, 0, 0, 0)" &&
                    st.backgroundColor !== "transparent") {
                  return true;
                }
                return false;
              }

              function isActualControl(target) {
                var el = target && target.closest ? target.closest(CONTROL_SELECTOR) : null;
                if (!el) return null;
                var r = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                var vw = window.innerWidth || 0;
                var vh = window.innerHeight || 0;
                if (r && vw > 0 && vh > 0 && r.width > vw * 0.65 && r.height > vh * 0.65) {
                  return null;
                }
                return el;
              }

              function findOpenPopupMenus(video) {
                var found = [];
                var candidates = document.querySelectorAll(
                  '[role="dialog"], [role="menu"], [role="listbox"], [aria-modal="true"], div, ul, aside, section'
                );
                for (var i = 0; i < candidates.length; i++) {
                  var el = candidates[i];
                  if (isPopupMenuElement(el, video)) {
                    found.push(el);
                  }
                }
                return found;
              }

              function hasOpenPopupMenu() {
                var video = currentVideo || document.querySelector("video");
                return findOpenPopupMenus(video).length > 0;
              }

              function containsCaptionLayer(el) {
                var descendants = el.querySelectorAll("div, span, p");
                for (var i = 0; i < descendants.length; i++) {
                  var d = descendants[i];
                  var cls = typeof d.className === "string" ? d.className : "";
                  if (CAPTION_CLASS_REGEX.test(cls) && !d.closest(CONTROL_SELECTOR) && !d.querySelector(CONTROL_SELECTOR)) {
                    return true;
                  }
                }
                return false;
              }

              function intersectsAnyMenu(el, openMenus) {
                for (var m = 0; m < openMenus.length; m++) {
                  var menu = openMenus[m];
                  if (el === menu || el.contains(menu) || menu.contains(el)) {
                    return true;
                  }
                }
                return false;
              }

              function isTaggableHudCandidate(el, video, openMenus) {
                if (!el || (video && (el === video || el.contains(video)))) return false;
                if (el.matches(POPUP_ROLE_SELECTOR)) return false;
                if (el.getAttribute("data-state") === "closed" || el.getAttribute("aria-hidden") === "true") return false;
                var st = window.getComputedStyle(el);
                if (st.overflowY === "auto" || st.overflowY === "scroll") return false;
                if (!el.querySelector('button, [role="slider"], input[type="range"]')) return false;
                if (intersectsAnyMenu(el, openMenus)) return false;
                return el.getAttribute("data-briq-hud") === "1" || isElementVisiblyShown(el);
              }

              function tagHudOverlays() {
                var video = currentVideo || document.querySelector("video");
                var openMenus = findOpenPopupMenus(video);
                var nextTagged = [];

                var containers = document.querySelectorAll("div, header, footer, nav, section, aside, ul");
                for (var i = 0; i < containers.length; i++) {
                  var el = containers[i];
                  if (video && (el === video || el.contains(video))) continue;
                  var st = window.getComputedStyle(el);
                  if (st.position !== "absolute" && st.position !== "fixed") continue;
                  if (!el.querySelector('button, [role="slider"], input[type="range"]')) continue;
                  if (intersectsAnyMenu(el, openMenus)) continue;

                  if (!containsCaptionLayer(el)) {
                    if (isTaggableHudCandidate(el, video, openMenus) && nextTagged.indexOf(el) === -1) {
                      nextTagged.push(el);
                    }
                  } else if (el.children && el.children.length > 0) {
                    for (var c = 0; c < el.children.length; c++) {
                      var child = el.children[c];
                      if (isTaggableHudCandidate(child, video, openMenus) &&
                          !containsCaptionLayer(child) &&
                          nextTagged.indexOf(child) === -1) {
                        nextTagged.push(child);
                      }
                    }
                  }
                }

                var prevTagged = document.querySelectorAll('[data-briq-hud="1"]');
                for (var p = 0; p < prevTagged.length; p++) {
                  if (nextTagged.indexOf(prevTagged[p]) === -1) {
                    prevTagged[p].removeAttribute("data-briq-hud");
                  }
                }
                for (var n = 0; n < nextTagged.length; n++) {
                  if (nextTagged[n].getAttribute("data-briq-hud") !== "1") {
                    nextTagged[n].setAttribute("data-briq-hud", "1");
                  }
                }
              }

              function dispatchVidyKeepAlive() {
                var video = currentVideo || document.querySelector("video");
                var target = (video && video.parentElement) ? video.parentElement : (video || document.body || document.documentElement);
                if (!target) return;
                var rect = target.getBoundingClientRect ? target.getBoundingClientRect() : { left: 0, top: 0, width: window.innerWidth, height: window.innerHeight };
                keepAliveFlip = !keepAliveFlip;
                var cx = Math.round(rect.left + (rect.width || window.innerWidth) * 0.5) + (keepAliveFlip ? 1 : -1);
                var cy = Math.round(rect.top + (rect.height || window.innerHeight) * 0.5);
                var targets = [video, target, document];
                for (var t = 0; t < targets.length; t++) {
                  var el = targets[t];
                  if (!el || (t > 0 && el === targets[0])) continue;
                  try {
                    if (typeof PointerEvent === "function") {
                      el.dispatchEvent(new PointerEvent("pointermove", {
                        bubbles: true,
                        cancelable: true,
                        pointerType: "mouse",
                        clientX: cx,
                        clientY: cy
                      }));
                    }
                    el.dispatchEvent(new MouseEvent("mousemove", {
                      bubbles: true,
                      cancelable: true,
                      clientX: cx,
                      clientY: cy
                    }));
                  } catch (e) {}
                }
              }

              function stopHudTimers() {
                if (hudTimerId !== null) {
                  clearTimeout(hudTimerId);
                  hudTimerId = null;
                }
                if (keepAliveId !== null) {
                  clearInterval(keepAliveId);
                  keepAliveId = null;
                }
              }

              function notifyHudBridge(visible) {
                if (window.__briqDisposed) return;
                var v = !!visible;
                if (lastNotifiedHudVisible === v) return;
                lastNotifiedHudVisible = v;
                if (window.BriqPlayerBridge && typeof window.BriqPlayerBridge.onHudVisibilityChanged === "function") {
                  try {
                    window.BriqPlayerBridge.onHudVisibilityChanged(v);
                  } catch (e) {}
                }
              }

              function scheduleAutoHideTimer() {
                stopHudTimers();
                if (!window.__briqHudVisible) return;
                if (window.__briqOverlayBlocking || hasOpenPopupMenu()) return;

                keepAliveId = setInterval(function() {
                  if (!window.__briqHudVisible) {
                    stopHudTimers();
                    return;
                  }
                  if (window.__briqOverlayBlocking || hasOpenPopupMenu()) {
                    stopHudTimers();
                    return;
                  }
                  dispatchVidyKeepAlive();
                }, 1500);

                hudTimerId = setTimeout(function() {
                  if (window.__briqOverlayBlocking || hasOpenPopupMenu()) {
                    scheduleAutoHideTimer();
                    return;
                  }
                  setHudVisible(false);
                }, 5000);
              }

              function setHudVisible(visible) {
                var root = document.documentElement;
                if (!visible && (window.__briqOverlayBlocking || hasOpenPopupMenu())) {
                  visible = true;
                }
                var changed = (window.__briqHudVisible !== !!visible);
                window.__briqHudVisible = !!visible;

                tagHudOverlays();

                if (visible) {
                  if (root) {
                    root.classList.remove("briq-hud-hidden");
                    root.classList.add("briq-hud-shown");
                  }
                  dispatchVidyKeepAlive();
                  scheduleAutoHideTimer();
                } else {
                  stopHudTimers();
                  if (root) {
                    root.classList.remove("briq-hud-shown");
                    root.classList.add("briq-hud-hidden");
                  }
                }

                if (changed) {
                  notifyHudBridge(visible);
                }
              }

              function handleCanvasOrControlTap(target, clientX, eventObj) {
                var w = window.innerWidth || 0;
                if (w > 120 && (clientX < 52 || clientX > w - 52)) {
                  return;
                }

                var menuOpen = hasOpenPopupMenu();
                if (!window.__briqHudVisible) {
                  if (eventObj) {
                    eventObj.preventDefault();
                    eventObj.stopPropagation();
                    if (typeof eventObj.stopImmediatePropagation === "function") {
                      eventObj.stopImmediatePropagation();
                    }
                  }
                  suppressClickUntilMs = Date.now() + 420;
                  setHudVisible(true);
                  return;
                }

                var interactive = isActualControl(target);
                if (interactive || menuOpen) {
                  setTimeout(function() {
                    tagHudOverlays();
                    if (hasOpenPopupMenu()) {
                      if (document.documentElement) {
                        document.documentElement.classList.remove("briq-hud-hidden");
                      }
                      stopHudTimers();
                    } else if (window.__briqHudVisible) {
                      scheduleAutoHideTimer();
                    }
                  }, 60);
                  return;
                }

                if (eventObj) {
                  eventObj.preventDefault();
                  eventObj.stopPropagation();
                  if (typeof eventObj.stopImmediatePropagation === "function") {
                    eventObj.stopImmediatePropagation();
                  }
                }
                suppressClickUntilMs = Date.now() + 420;
                setHudVisible(false);
              }

              document.addEventListener("touchstart", function(e) {
                if (e.touches && e.touches.length === 1) {
                  var t = e.touches[0];
                  activeTouch = {
                    x: t.clientX,
                    y: t.clientY,
                    time: Date.now(),
                    target: e.target
                  };
                  if (window.__briqHudVisible && !window.__briqOverlayBlocking && !hasOpenPopupMenu()) {
                    var interactive = isActualControl(e.target);
                    if (interactive) {
                      scheduleAutoHideTimer();
                    }
                  }
                } else {
                  activeTouch = null;
                }
              }, true);

              document.addEventListener("touchend", function(e) {
                lastTouchEndMs = Date.now();
                var start = activeTouch;
                activeTouch = null;
                if (!start || !e.changedTouches || e.changedTouches.length !== 1) return;
                var endTouch = e.changedTouches[0];
                var dx = Math.abs(endTouch.clientX - start.x);
                var dy = Math.abs(endTouch.clientY - start.y);
                var elapsed = Date.now() - start.time;
                if (dx < 12 && dy < 12 && elapsed < 320) {
                  handleCanvasOrControlTap(e.target || start.target, endTouch.clientX, e);
                }
              }, true);

              document.addEventListener("touchcancel", function() {
                activeTouch = null;
              }, true);

              document.addEventListener("click", function(e) {
                var now = Date.now();
                if (now < suppressClickUntilMs) {
                  e.preventDefault();
                  e.stopPropagation();
                  if (typeof e.stopImmediatePropagation === "function") {
                    e.stopImmediatePropagation();
                  }
                  return;
                }
                if (now - lastTouchEndMs > 500) {
                  handleCanvasOrControlTap(e.target, e.clientX || 0, e);
                }
              }, true);

              window.addEventListener("message", function(event) {
                var payload = null;
                if (typeof event.data === "string") {
                  payload = event.data;
                } else if (typeof event.data === "object" && event.data !== null) {
                  try {
                    payload = JSON.stringify(event.data);
                  } catch (e) {
                    return;
                  }
                }
                if (payload && window.BriqPlayerBridge && typeof window.BriqPlayerBridge.onMessage === "function") {
                  try {
                    window.BriqPlayerBridge.onMessage(payload);
                  } catch (e) {}
                }
              });

              window.__briqGetSnapshot = function() {
                var video = document.querySelector("video") || currentVideo;
                var m = readVideoMetrics(video);
                var sec = (m.sec > 0) ? m.sec : (window.__briqLastSec || 0);
                var dur = (m.dur > 0) ? m.dur : (window.__briqLastDur || 0);
                var route = parseRouteInfo();
                return JSON.stringify({
                  currentTime: sec,
                  duration: dur,
                  isPlaying: m.isPlaying,
                  season: route.season > 0 ? route.season : null,
                  episode: route.episode > 0 ? route.episode : null
                });
              };

              window.briqSetFraming = function(modeOrScale, zoomOrFit) {
                if (typeof modeOrScale === "string") {
                  window.__briqPendingFraming = { mode: modeOrScale, zoom: Number(zoomOrFit || 1) };
                } else {
                  var s = Number(modeOrScale || 1);
                  window.__briqPendingFraming = (s <= 1.001)
                    ? { mode: "FIT", zoom: 1 }
                    : { mode: "ZOOM", zoom: s };
                }
                var video = document.querySelector("video") || currentVideo;
                applyPendingFraming(video);
              };

              window.addEventListener("resize", function() {
                if (window.__briqDisposed) return;
                var video = document.querySelector("video") || currentVideo;
                applyPendingFraming(video);
              });

              window.briqPostCommand = function(action, value) {
                var video = document.querySelector("video") || currentVideo;
                if (!video) return;
                try {
                  if (action === "play") {
                    video.play();
                  } else if (action === "pause") {
                    video.pause();
                  } else if (action === "seek") {
                    var targetSec = Number(value);
                    if (isFinite(targetSec)) {
                      video.currentTime = Math.max(0, targetSec);
                    }
                  } else if (action === "toggle_mute") {
                    video.muted = !video.muted;
                  }
                } catch (e) {}
              };

              window.briqNotifyHudInteraction = function() {
                if (window.__briqHudVisible) {
                  scheduleAutoHideTimer();
                } else {
                  setHudVisible(true);
                }
              };

              window.briqSetHudTimerPaused = function(paused) {
                window.__briqOverlayBlocking = !!paused;
                if (paused) {
                  if (document.documentElement) {
                    document.documentElement.classList.remove("briq-hud-hidden");
                  }
                  stopHudTimers();
                } else if (window.__briqHudVisible) {
                  scheduleAutoHideTimer();
                }
              };

              window.__briqEnsureSetup = function() {
                ensureStyleElement();
                var video = document.querySelector("video");
                if (video) {
                  attachVideo(video);
                  tryApplyResume(video);
                }
                tagHudOverlays();
              };

              var observer = new MutationObserver(function() {
                if (window.__briqDisposed) return;
                if (window.location.href !== window.__briqCurrentHref) {
                  window.__briqCurrentHref = window.location.href;
                  window.__briqTargetResumeSec = 0;
                  window.__briqResumeApplied = true;
                }
                if (mutationDebounceId !== null) {
                  clearTimeout(mutationDebounceId);
                }
                mutationDebounceId = setTimeout(function() {
                  mutationDebounceId = null;
                  if (!window.__briqDisposed) {
                    window.__briqEnsureSetup();
                  }
                }, 250);
              });

              var observeTarget = document.documentElement || document.body;
              if (observeTarget) {
                observer.observe(observeTarget, { childList: true, subtree: true });
              }

              heartbeatId = setInterval(function() {
                if (window.__briqDisposed) return;
                window.__briqEnsureSetup();
                var video = currentVideo || document.querySelector("video");
                if (video) {
                  emitVideoState("heartbeat", video, false);
                }
              }, 1000);

              window.__briqCleanup = function() {
                window.__briqDisposed = true;
                stopHudTimers();
                if (heartbeatId !== null) {
                  clearInterval(heartbeatId);
                  heartbeatId = null;
                }
                if (mutationDebounceId !== null) {
                  clearTimeout(mutationDebounceId);
                  mutationDebounceId = null;
                }
                try { observer.disconnect(); } catch (e) {}
              };

              window.__briqEnsureSetup();
              setHudVisible(true);
              notifyHudBridge(true);
            })();
        """.trimIndent()
    }
}
