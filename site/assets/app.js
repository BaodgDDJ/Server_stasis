/* Server Stasis project site — progressive enhancement only. */
(() => {
  'use strict';

  const doc = document.documentElement;
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const langLinks = Array.from(document.querySelectorAll('.lang-options a'));
  const STORAGE_KEY = 'ss-site-locale';
  const currentLocale = doc.dataset.locale || 'en';
  const SUPPORTED = ['en', 'zh-CN', 'zh-TW', 'ja', 'ko', 'es'];

  const rememberLocale = (locale) => {
    if (!SUPPORTED.includes(locale)) return;
    try { localStorage.setItem(STORAGE_KEY, locale); } catch (_) { /* storage may be unavailable */ }
  };
  const hrefForLocale = (locale) => {
    const link = langLinks.find((item) => item.dataset.locale === locale);
    if (!link) return null;
    const href = link.getAttribute('href');
    return /^https?:/i.test(href) ? null : href;
  };

  langLinks.forEach((link) => {
    link.addEventListener('click', () => rememberLocale(link.dataset.locale));
  });

  // Root is the English page. On a first visit, guide visitors to their browser
  // language; an explicit choice from the language menu is always remembered.
  try {
    const params = new URLSearchParams(window.location.search);
    const forced = params.get('lang');
    let requested = null;
    if (forced && SUPPORTED.includes(forced)) {
      requested = forced;
      rememberLocale(forced);
    } else if (currentLocale === 'en') {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved && saved !== 'en') {
        requested = saved;
      } else if (!saved) {
        for (const raw of (navigator.languages || [navigator.language || 'en'])) {
          const tag = String(raw).toLowerCase();
          if (tag.startsWith('zh')) {
            requested = /(tw|hk|mo|hant)/.test(tag) ? 'zh-TW' : 'zh-CN';
          } else if (tag.startsWith('ja')) {
            requested = 'ja';
          } else if (tag.startsWith('ko')) {
            requested = 'ko';
          } else if (tag.startsWith('es')) {
            requested = 'es';
          }
          if (requested) break;
        }
      }
    }
    if (requested && requested !== currentLocale) {
      const target = hrefForLocale(requested);
      if (target) {
        window.location.replace(target + window.location.hash);
        return;
      }
    }
  } catch (_) { /* URL/local storage is optional */ }

  // Header state and mobile navigation.
  const header = document.getElementById('siteHeader');
  const menuToggle = document.getElementById('menuToggle');
  const langMenu = document.getElementById('langMenu');
  if (header) {
    const syncHeader = () => {
      header.classList.toggle('scrolled', window.scrollY > 16 || header.classList.contains('nav-open'));
    };
    syncHeader();
    window.addEventListener('scroll', syncHeader, { passive: true });

    const setMenu = (open) => {
      header.classList.toggle('nav-open', open);
      if (menuToggle) {
        menuToggle.setAttribute('aria-expanded', String(open));
        const label = open ? doc.dataset.labelMenuClose : doc.dataset.labelMenuOpen;
        if (label) menuToggle.setAttribute('aria-label', label);
      }
      syncHeader();
    };

    if (menuToggle) {
      menuToggle.addEventListener('click', () => setMenu(!header.classList.contains('nav-open')));
      header.querySelectorAll('.nav-links a').forEach((link) => link.addEventListener('click', () => setMenu(false)));
      document.addEventListener('click', (event) => {
        if (header.classList.contains('nav-open') && !header.contains(event.target)) setMenu(false);
      });
      document.addEventListener('keydown', (event) => {
        if (event.key === 'Escape' && header.classList.contains('nav-open')) {
          setMenu(false);
          menuToggle.focus();
        }
      });
    }
  }

  if (langMenu) {
    const summary = langMenu.querySelector('summary');
    document.addEventListener('click', (event) => {
      if (langMenu.open && !langMenu.contains(event.target)) langMenu.open = false;
    });
    langMenu.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && langMenu.open) {
        langMenu.open = false;
        if (summary) summary.focus();
      }
    });
  }

  // Reveal-on-scroll. Without JavaScript (or with reduced motion) everything
  // is visible immediately; the hidden initial state only applies under `.js`.
  const revealItems = Array.from(document.querySelectorAll('.reveal'));
  if (reduceMotion || !('IntersectionObserver' in window)) {
    revealItems.forEach((item) => item.classList.add('is-visible'));
  } else {
    const revealObserver = new IntersectionObserver((entries, observer) => {
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return;
        entry.target.classList.add('is-visible');
        observer.unobserve(entry.target);
      });
    }, { threshold: 0.08, rootMargin: '0px 0px -32px 0px' });
    revealItems.forEach((item) => revealObserver.observe(item));
  }

  // Highlight the section currently in view.
  const navLinks = Array.from(document.querySelectorAll('.nav-links a[href^="#"]'));
  if ('IntersectionObserver' in window && navLinks.length) {
    const navBySection = new Map();
    navLinks.forEach((link) => {
      const section = document.querySelector(link.getAttribute('href'));
      if (section) navBySection.set(section, link);
    });
    const activeObserver = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return;
        navLinks.forEach((link) => {
          const active = link === navBySection.get(entry.target);
          link.classList.toggle('is-active', active);
          if (active) link.setAttribute('aria-current', 'location');
          else link.removeAttribute('aria-current');
        });
      });
    }, { rootMargin: '-38% 0px -52% 0px', threshold: 0 });
    navBySection.forEach((_, section) => activeObserver.observe(section));
  }

  // A light, slow dusting of ice motes. Purely decorative and paused for
  // prefers-reduced-motion; content never depends on this canvas.
  const canvas = document.getElementById('snowCanvas');
  if (canvas && !reduceMotion) {
    const ctx = canvas.getContext('2d');
    if (ctx) {
      let width = 0;
      let height = 0;
      let motes = [];
      const resetMote = (mote, anywhere) => {
        mote.x = Math.random() * width;
        mote.y = anywhere ? Math.random() * height : -12;
        mote.radius = 0.55 + Math.random() * 1.55;
        mote.vy = 0.12 + Math.random() * 0.32;
        mote.drift = -0.1 + Math.random() * 0.2;
        mote.phase = Math.random() * Math.PI * 2;
        mote.speed = 0.006 + Math.random() * 0.013;
        mote.alpha = 0.1 + Math.random() * 0.34;
        return mote;
      };
      const resize = () => {
        const ratio = Math.min(window.devicePixelRatio || 1, 2);
        width = window.innerWidth;
        height = window.innerHeight;
        canvas.width = Math.round(width * ratio);
        canvas.height = Math.round(height * ratio);
        ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
        const count = Math.max(24, Math.min(64, Math.round(width / 21)));
        motes = Array.from({ length: count }, () => resetMote({}, true));
      };
      resize();
      window.addEventListener('resize', resize, { passive: true });

      const draw = () => {
        ctx.clearRect(0, 0, width, height);
        for (const mote of motes) {
          mote.y += mote.vy;
          mote.x += mote.drift + Math.sin(mote.phase) * 0.09;
          mote.phase += mote.speed;
          if (mote.y > height + 12 || mote.x < -18 || mote.x > width + 18) resetMote(mote, false);
          const shimmer = 0.76 + Math.sin(mote.phase * 2.2) * 0.24;
          ctx.beginPath();
          ctx.arc(mote.x, mote.y, mote.radius, 0, Math.PI * 2);
          ctx.fillStyle = `rgba(190, 237, 255, ${(mote.alpha * shimmer).toFixed(3)})`;
          ctx.fill();
        }
        window.requestAnimationFrame(draw);
      };
      window.requestAnimationFrame(draw);
    }
  }

  // Interactive miniature of the real controller's empty-server flow.
  const demo = document.getElementById('simulator');
  if (demo) {
    const COUNTDOWN_SECONDS = 5;
    const cfg = demo.dataset;
    const ui = {
      tick: document.getElementById('demoTick'),
      players: document.getElementById('demoPlayers'),
      state: document.getElementById('demoState'),
      frozenTime: document.getElementById('demoFrozenTime'),
      live: document.getElementById('demoLive'),
      fill: document.getElementById('countdownFill'),
      log: document.getElementById('demoLog'),
      leave: document.getElementById('demoLeave'),
      join: document.getElementById('demoJoin'),
      reset: document.getElementById('demoReset')
    };
    const sim = {
      phase: 'active',
      players: 1,
      remaining: COUNTDOWN_SECONDS,
      frozenSeconds: 0,
      freezeCount: 0,
      shownFrozen: -1,
      startedAt: performance.now()
    };
    let previousFrame = performance.now();

    const formatTemplate = (template, values) => String(template || '').replace(/\{(\w+)\}/g, (match, key) => (
      Object.prototype.hasOwnProperty.call(values, key) ? String(values[key]) : match
    ));

    const addLog = (message, tone) => {
      if (!ui.log) return;
      const line = document.createElement('div');
      line.className = 'log-line' + (tone ? ' ' + tone : '');
      const stamp = document.createElement('span');
      stamp.className = 'log-time';
      const elapsed = Math.max(0, (performance.now() - sim.startedAt) / 1000);
      stamp.textContent = '+' + elapsed.toFixed(1).padStart(4, '0') + 's';
      const body = document.createElement('span');
      body.className = 'log-text';
      body.textContent = '[ServerStasis] ' + message;
      line.append(stamp, body);
      ui.log.append(line);
      while (ui.log.children.length > 18) ui.log.firstElementChild.remove();
      ui.log.scrollTop = ui.log.scrollHeight;
    };

    const setLive = (text) => {
      if (ui.live && text) ui.live.textContent = text;
    };

    const render = () => {
      demo.dataset.state = sim.phase;
      let progress = 100;
      if (sim.phase === 'countdown') progress = Math.max(0, Math.min(100, (sim.remaining / COUNTDOWN_SECONDS) * 100));
      else if (sim.phase === 'frozen') progress = 0;
      demo.style.setProperty('--progress', progress.toFixed(2));
      if (ui.fill) ui.fill.style.width = progress.toFixed(2) + '%';
      if (ui.tick) ui.tick.textContent = sim.phase === 'frozen' ? cfg.frozen : cfg.running;
      if (ui.players) ui.players.textContent = String(sim.players);
      if (ui.state) ui.state.textContent = sim.phase === 'active' ? 'ACTIVE' : (sim.phase === 'countdown' ? 'COUNTDOWN' : 'AUTO_FROZEN');
      if (ui.frozenTime) ui.frozenTime.textContent = sim.phase === 'frozen' ? Math.floor(sim.frozenSeconds) + 's' : '0s';
      if (ui.leave) ui.leave.disabled = sim.phase !== 'active';
      if (ui.join) ui.join.disabled = sim.phase === 'active';
    };

    const startCountdownLog = () => {
      addLog(formatTemplate(cfg.logCounting, { seconds: COUNTDOWN_SECONDS }), 'is-warn');
      setLive(cfg.liveCounting);
    };

    if (ui.leave) {
      ui.leave.addEventListener('click', () => {
        if (sim.phase !== 'active') return;
        sim.phase = 'countdown';
        sim.players = 0;
        sim.remaining = COUNTDOWN_SECONDS;
        sim.frozenSeconds = 0;
        sim.shownFrozen = -1;
        startCountdownLog();
        render();
      });
    }

    if (ui.join) {
      ui.join.addEventListener('click', () => {
        if (sim.phase === 'active') return;
        const joinedDuringCountdown = sim.phase === 'countdown';
        const frozenFor = Math.max(0, Math.floor(sim.frozenSeconds));
        sim.phase = 'active';
        sim.players = 1;
        sim.remaining = COUNTDOWN_SECONDS;
        sim.frozenSeconds = 0;
        sim.shownFrozen = -1;
        if (joinedDuringCountdown) addLog(cfg.logInit, 'is-welcome');
        else addLog(formatTemplate(cfg.logJoined, { seconds: frozenFor }), 'is-welcome');
        setLive(cfg.liveJoined);
        render();
      });
    }

    if (ui.reset) {
      ui.reset.addEventListener('click', () => {
        sim.phase = 'active';
        sim.players = 1;
        sim.remaining = COUNTDOWN_SECONDS;
        sim.frozenSeconds = 0;
        sim.freezeCount = 0;
        sim.shownFrozen = -1;
        sim.startedAt = performance.now();
        previousFrame = sim.startedAt;
        if (ui.log) ui.log.replaceChildren();
        addLog(cfg.logInit);
        setLive(cfg.liveReset);
        render();
      });
    }

    const tick = (now) => {
      const delta = Math.min(Math.max((now - previousFrame) / 1000, 0), 0.25);
      previousFrame = now;
      if (sim.phase === 'countdown') {
        sim.remaining -= delta;
        if (sim.remaining <= 0) {
          sim.remaining = 0;
          sim.phase = 'frozen';
          sim.freezeCount += 1;
          sim.frozenSeconds = 0;
          sim.shownFrozen = -1;
          addLog(formatTemplate(cfg.logFrozen, { count: sim.freezeCount }));
          setLive(cfg.liveFrozen);
        }
        render();
      } else if (sim.phase === 'frozen') {
        sim.frozenSeconds += delta;
        const seconds = Math.floor(sim.frozenSeconds);
        if (seconds !== sim.shownFrozen) {
          sim.shownFrozen = seconds;
          if (ui.frozenTime) ui.frozenTime.textContent = seconds + 's';
        }
      }
      window.requestAnimationFrame(tick);
    };

    addLog(cfg.logInit);
    render();
    window.requestAnimationFrame(tick);
  }
})();
