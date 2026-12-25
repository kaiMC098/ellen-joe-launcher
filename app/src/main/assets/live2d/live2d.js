/*
 * Local Live2D host for Ellen Joe (Cubism 4, pixi.js + pixi-live2d-display).
 *
 * Kotlin -> JS API (window.EllenLive2D):
 *   setMood(expName), playMotion(motionName), setPhysicsEnabled(enabled),
 *   setTextureScale(scale), setPaused(paused), dispose()
 *
 * JS -> Kotlin bridge (window.AndroidLive2D), minimal four methods:
 *   onModelReady(), onModelError(message), onMoodChanged(name), onMemoryWarning()
 */
(function () {
  'use strict';

  // Mặc định sạch/nhẹ: dùng model được import cục bộ (nếu có) hoặc slot "default".
  // Không bundle model Ellen Joe nặng vào APK công khai.
  var MODEL_FILES = {
    1024: (window.__LIVE2D_MODEL_1024__ || 'default/model3.1024.json'),
    2048: (window.__LIVE2D_MODEL_2048__ || window.__LIVE2D_MODEL__ || 'default/model3.json'),
    4096: (window.__LIVE2D_MODEL_4096__ || 'default/model3.4096.json')
  };
  var IDLE_INTERVAL_MS = 20000;
  var LOAD_TIMEOUT_MS = 30000;

  var bridge = (typeof window.AndroidLive2D === 'object' && window.AndroidLive2D) ? window.AndroidLive2D : null;
  var app = null;
  var canvas = null;

  var state = {
    model: null,
    scale: 2048,
    mood: 'black',
    motion: 'idle',
    physicsEnabled: true,
    paused: true,
    ready: false,
    loading: false,
    loadToken: 0,
    idleIndex: 0,
    idleTimer: null,
    loadTimer: null,
    savedPhysics: null
  };

  function post(fn, arg) {
    if (!bridge) return;
    try {
      if (typeof arg === 'undefined') fn.call(bridge);
      else fn.call(bridge, String(arg));
    } catch (err) {
      // Bridge can be torn down while the WebView is being destroyed.
    }
  }

  function notifyError(message) {
    post(bridge && bridge.onModelError, message || 'unknown');
  }

  function showError(message) {
    var el = document.getElementById('error');
    if (!el) return;
    el.textContent = message || 'Render failed';
    el.hidden = false;
  }

  function hideError() {
    var el = document.getElementById('error');
    if (el) el.hidden = true;
  }

  function normalizeScale(scale) {
    var n = Number(scale);
    if (!isFinite(n)) return 2048;
    if (n >= 4096) return 4096;
    if (n >= 2048) return 2048;
    return 1024;
  }

  function ensureApp() {
    if (app) return app;
    canvas = document.createElement('canvas');
    canvas.id = 'live2d-canvas';
    document.getElementById('stage').appendChild(canvas);
    canvas.addEventListener('webglcontextlost', function (event) {
      event.preventDefault();
      post(bridge && bridge.onMemoryWarning);
      notifyError('webgl_context_lost');
    }, false);

    PIXI.live2d.Live2DModel.registerTicker(PIXI.Ticker);
    PIXI.settings.FAIL_IF_MAJOR_PERFORMANCE_CAVEAT = false;

    app = new PIXI.Application({
      view: canvas,
      backgroundAlpha: 0,
      antialias: true,
      autoDensity: true,
      width: Math.max(1, window.innerWidth),
      height: Math.max(1, window.innerHeight),
      resolution: Math.min(window.devicePixelRatio || 1, 2),
      powerPreference: 'high-performance'
    });
    app.stage.sortableChildren = false;
    app.ticker.add(function () {
      if (state.model) {
        state.model.update(app.ticker.deltaMS);
      }
    });
    app.ticker.stop();

    window.addEventListener('resize', function () {
      if (!app) return;
      var w = Math.max(1, window.innerWidth);
      var h = Math.max(1, window.innerHeight);
      app.renderer.resize(w, h);
      layoutModel();
    });
    return app;
  }

  function layoutModel() {
    var model = state.model;
    if (!model) return;
    var w = Math.max(1, window.innerWidth);
    var h = Math.max(1, window.innerHeight);
    model.scale.set(1);
    model.anchor.set(0.5, 0.5);
    var mw = model.width || 1;
    var mh = model.height || 1;
    var fit = Math.min(w / mw, h / mh) * 0.98;
    model.scale.set(fit);
    model.position.set(w / 2, h / 2);
  }

  function destroyModel() {
    var model = state.model;
    state.model = null;
    state.savedPhysics = null;
    if (!model) return;
    try {
      if (model.parent) model.parent.removeChild(model);
      model.destroy({ children: true, texture: true, baseTexture: true });
    } catch (err) {
      // Partial models after a failed load can throw during cleanup.
    }
  }

  function applyMood() {
    var model = state.model;
    if (!model) return;
    try {
      var result = model.expression(state.mood);
      if (result && typeof result.catch === 'function') {
        result.catch(function () { /* unknown expression must not break rendering */ });
      }
      post(bridge && bridge.onMoodChanged, state.mood);
    } catch (err) {
      // Keep rendering even when an expression file fails to apply.
    }
  }

  function applyMotion() {
    var model = state.model;
    if (!model) return;
    var index = state.motion === 'idle2' ? 1 : 0;
    state.idleIndex = index;
    try {
      model.motion('Idle', index, 3);
    } catch (err) {
      // Motion failure should not stop the idle loop.
    }
  }

  function applyPhysics() {
    var model = state.model;
    if (!model || !model.internalModel) return;
    var internalModel = model.internalModel;
    if (state.savedPhysics === null && internalModel.physics) {
      state.savedPhysics = internalModel.physics;
    }
    internalModel.physics = state.physicsEnabled ? state.savedPhysics : null;
  }

  function applyPaused() {
    if (!app) return;
    if (state.paused) {
      app.ticker.stop();
    } else if (state.model) {
      app.ticker.start();
    }
  }

  function startIdleLoop() {
    if (state.idleTimer !== null) {
      window.clearInterval(state.idleTimer);
      state.idleTimer = null;
    }
    state.idleTimer = window.setInterval(function () {
      if (state.paused || !state.model) return;
      state.idleIndex = (state.idleIndex + 1) % 2;
      state.motion = state.idleIndex === 0 ? 'idle' : 'idle2';
      try {
        state.model.motion('Idle', state.idleIndex, 1);
      } catch (err) {
        // ignore
      }
    }, IDLE_INTERVAL_MS);
  }

  function loadModel(scale) {
    var tier = normalizeScale(scale);
    state.scale = tier;
    state.loading = true;
    state.ready = false;
    hideError();
    var token = ++state.loadToken;

    if (state.loadTimer !== null) {
      window.clearTimeout(state.loadTimer);
      state.loadTimer = null;
    }
    state.loadTimer = window.setTimeout(function () {
      if (token === state.loadToken && !state.ready) {
        state.loadTimer = null;
        state.loading = false;
        notifyError('timeout');
      }
    }, LOAD_TIMEOUT_MS);

    ensureApp();
    destroyModel();
    app.ticker.stop();

    PIXI.live2d.Live2DModel.from(MODEL_FILES[tier], {
      autoUpdate: false,
      autoInteract: false
    }).then(function (model) {
      if (token !== state.loadToken) {
        try {
          model.destroy({ children: true, texture: true, baseTexture: true });
        } catch (err) { /* ignore */ }
        return;
      }
      if (state.loadTimer !== null) {
        window.clearTimeout(state.loadTimer);
        state.loadTimer = null;
      }
      state.model = model;
      model.anchor.set(0.5, 0.5);
      app.stage.addChild(model);
      state.loading = false;
      state.ready = true;
      state.savedPhysics = null;
      layoutModel();
      applyPhysics();
      applyMood();
      applyMotion();
      startIdleLoop();
      post(bridge && bridge.onModelReady);
      applyPaused();
    }).catch(function (err) {
      if (token !== state.loadToken) return;
      if (state.loadTimer !== null) {
        window.clearTimeout(state.loadTimer);
        state.loadTimer = null;
      }
      state.loading = false;
      state.ready = false;
      var message = (err && err.message) ? err.message : String(err || 'load_failed');
      showError(message);
      notifyError(message);
    });
  }

  function setMood(expName) {
    var name = String(expName || '').trim().toLowerCase();
    if (!name) return;
    state.mood = name;
    if (state.model) applyMood();
  }

  function playMotion(motionName) {
    var name = String(motionName || '').trim().toLowerCase();
    state.motion = name === 'idle2' ? 'idle2' : 'idle';
    state.idleIndex = state.motion === 'idle2' ? 1 : 0;
    if (state.model) applyMotion();
  }

  function setPhysicsEnabled(enabled) {
    state.physicsEnabled = !!enabled;
    applyPhysics();
  }

  function setTextureScale(scale) {
    var tier = normalizeScale(scale);
    if (tier === state.scale && state.ready) return;
    state.scale = tier;
    loadModel(tier);
  }

  function setPaused(paused) {
    state.paused = !!paused;
    applyPaused();
  }

  function dispose() {
    state.loadToken++;
    state.ready = false;
    state.loading = false;
    if (state.loadTimer !== null) {
      window.clearTimeout(state.loadTimer);
      state.loadTimer = null;
    }
    if (state.idleTimer !== null) {
      window.clearInterval(state.idleTimer);
      state.idleTimer = null;
    }
    destroyModel();
    if (app) {
      try {
        var gl = app.renderer && app.renderer.gl;
        app.destroy(false, { children: true, texture: true, baseTexture: true });
        if (gl) {
          var lose = gl.getExtension('WEBGL_lose_context');
          if (lose) lose.loseContext();
        }
      } catch (err) {
        // ignore cleanup issues
      }
      app = null;
    }
    if (canvas && canvas.parentNode) {
      canvas.parentNode.removeChild(canvas);
    }
    canvas = null;
  }

  window.EllenLive2D = {
    setMood: setMood,
    playMotion: playMotion,
    setPhysicsEnabled: setPhysicsEnabled,
    setTextureScale: setTextureScale,
    setPaused: setPaused,
    dispose: dispose,
    getState: function () {
      return {
        ready: state.ready,
        loading: state.loading,
        scale: state.scale,
        mood: state.mood,
        motion: state.motion,
        physicsEnabled: state.physicsEnabled,
        paused: state.paused
      };
    }
  };

  // Initial tier can be passed by Kotlin as ?tier=1024|2048|4096.
  var params = new URLSearchParams(window.location.search);
  var initialTier = normalizeScale(params.get('tier'));
  state.paused = params.get('paused') === '1';
  loadModel(initialTier);
})();
