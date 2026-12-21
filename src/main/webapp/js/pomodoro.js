// Pomodoro timer + music. Runs only in the browser (the server just sends the page).
// The countdown uses an end time, not "minus one every second", so it stays right in background tabs.
// It is on every student page: full size on /pomodoro, a mini player elsewhere ("i" toggles).
// /js/nav.js keeps it alive across pages by asking sgPomodoro.active().
(function () {
  const root = document.getElementById("pomodoro");
  if (!root) return;

  const LIMITS = { focus: 180, break: 60 };
  const RING = 2 * Math.PI * 96; // circle radius 96 in the SVG
  const CHORDS = [
    [130.81, 164.81, 196, 246.94],
    [110, 130.81, 164.81, 196],
    [87.31, 110, 130.81, 164.81],
    [98, 123.47, 146.83, 196],
  ];
  const YOUTUBE_HOSTS = ["youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be"];

  const $ = (sel) => root.querySelector(sel);
  const el = {
    title: $("[data-phase-title]"), state: $("[data-state]"), clock: $("[data-clock]"), phase: $("[data-phase]"),
    ring: $("[data-ring]"), start: $("[data-start]"), pause: $("[data-pause]"), restart: $("[data-restart]"),
    focusBtn: $('[data-mode="focus"]'), breakBtn: $('[data-mode="break"]'), settings: $("[data-settings]"),
    focusMin: $('[data-minutes="focus"]'), breakMin: $('[data-minutes="break"]'), notice: $("[data-notice]"),
    music: $("[data-music]"), musicText: $("[data-music-text]"), audioError: $("[data-audio-error]"),
    youtube: $("[data-youtube]"), musicPanel: $("[data-music-panel]"), screen: $("[data-screen]"), scene: $("[data-scene]"),
    hero: $("[data-hero] .hero > svg:last-child"), mini: $("[data-mini]"), miniClock: $("[data-mini-clock]"),
    miniState: $("[data-mini-state]"), miniNotice: $("[data-mini-notice]"), miniToggle: $("[data-mini-toggle]"),
    minimize: $("[data-minimize]"),
  };

  let mode = "focus";
  let running = false;
  let endsAt = null;     // ms timestamp while running
  let timeLeft = 25 * 60; // seconds
  let ticker = null;
  let noticeText = "";
  let audio = null;      // AudioContext while the lo-fi plays
  let chordTimer = null;
  let video = null;      // the YouTube <iframe> while a video plays
  let lastPage = root.dataset.home.replace(/pomodoro$/, ""); // where "Minimize" goes back to

  function minutes(input, m) {
    const n = Math.floor(Number(input.value));
    return Math.min(LIMITS[m], Math.max(1, Number.isFinite(n) ? n : 1));
  }
  const duration = (m) => minutes(m === "focus" ? el.focusMin : el.breakMin, m) * 60;
  const onHome = () => location.pathname === root.dataset.home;
  // something worth keeping: a started or paused session, music, or an unread "time is over"
  const active = () => running || timeLeft !== duration(mode) || audio !== null || video !== null || noticeText !== "";

  function render() {
    const mini = !onHome();
    if (mini) lastPage = location.pathname + location.search;
    const total = duration(mode);
    const progress = total > 0 ? (total - timeLeft) / total : 0;
    const clock = String(Math.floor(timeLeft / 60)).padStart(2, "0") + ":" + String(timeLeft % 60).padStart(2, "0");
    const label = mode === "focus" ? "Focus" : "Break";

    // full size or mini player: only classes and "hidden" change, the video is never moved or rebuilt
    root.hidden = mini && !active();
    root.className = mini ? "pomo-mini panel fixed right-3 bottom-3 z-30 w-[min(360px,calc(100vw-24px))]"
      : "grid gap-6 lg:grid-cols-[1.05fr_0.95fr]";
    if (mini) {
      root.setAttribute("role", "region");
      root.setAttribute("aria-label", "Pomodoro mini player");
    } else {
      root.removeAttribute("role");
      root.removeAttribute("aria-label");
    }
    root.querySelectorAll("[data-full]").forEach((node) => { node.hidden = mini; });
    el.mini.hidden = !mini;
    el.musicPanel.className = mini ? "mb-3" : "panel";
    el.musicPanel.hidden = mini && video === null;
    el.screen.classList.toggle("h-[208px]", mini);
    el.screen.classList.toggle("h-[270px]", !mini);
    el.screen.classList.toggle("sm:h-[310px]", !mini);

    el.clock.textContent = el.miniClock.textContent = clock;
    el.title.textContent = label + " time";
    el.phase.textContent = label;
    el.state.textContent = running ? "Running" : "Ready";
    el.miniState.textContent = label + " · " + (running ? "Running" : "Paused");
    el.miniToggle.textContent = running ? "Pause" : "Start";
    el.ring.setAttribute("stroke", mode === "focus" ? "var(--violet)" : "var(--mint-dark)");
    el.ring.setAttribute("stroke-dasharray", RING.toFixed(2));
    el.ring.setAttribute("stroke-dashoffset", (RING * (1 - progress)).toFixed(2));
    el.focusBtn.className = mode === "focus" ? "btn" : "btn-sec";
    el.breakBtn.className = mode === "break" ? "btn" : "btn-sec";
    el.focusBtn.disabled = el.breakBtn.disabled = running;
    el.focusMin.disabled = el.breakMin.disabled = running;
    el.settings.querySelector("button").disabled = running;
    el.start.hidden = running;
    el.pause.hidden = !running;
    el.minimize.hidden = !active();
    el.notice.textContent = el.miniNotice.textContent = noticeText;
    el.notice.hidden = mini || !noticeText;
    el.miniNotice.hidden = !noticeText;

    const playing = audio !== null || video !== null;
    el.music.textContent = playing ? "Stop music" : el.youtube.value.trim() ? "Play YouTube" : "Play music";
    el.music.className = playing ? "btn-sec" : "btn";
    el.music.setAttribute("aria-pressed", String(playing));
    el.musicText.textContent = video ? "Playing from YouTube" : "Play browser-generated lo-fi or paste a YouTube video URL";
    el.scene.hidden = video !== null;
    if (el.hero) el.hero.classList.toggle("hero-sprite", running); // the character bobs while you work
  }

  function tick() {
    if (endsAt === null) return;
    const remaining = Math.max(0, Math.ceil((endsAt - Date.now()) / 1000));
    if (remaining === timeLeft) return;
    timeLeft = remaining;
    if (timeLeft === 0) {
      const finished = mode;
      stop();
      mode = finished === "focus" ? "break" : "focus";
      timeLeft = duration(mode);
      noticeText = finished === "focus" ? "Focus time is over. Start your break!" : "Break is over. Start your next focus session!";
    }
    render();
  }

  function stop() {
    running = false;
    endsAt = null;
    clearInterval(ticker);
  }

  function start() {
    if (timeLeft <= 0) return;
    endsAt = Date.now() + timeLeft * 1000;
    running = true;
    noticeText = "";
    ticker = setInterval(tick, 250);
    render();
  }

  function pause() {
    if (endsAt !== null) timeLeft = Math.max(0, Math.ceil((endsAt - Date.now()) / 1000));
    stop();
    render();
  }

  function chooseMode(m) {
    stop();
    mode = m;
    timeLeft = duration(m);
    noticeText = "";
    render();
  }

  const go = (url) => (window.sgNavigate ? window.sgNavigate(url) : location.assign(url));

  el.start.addEventListener("click", start);
  el.pause.addEventListener("click", pause);
  el.miniToggle.addEventListener("click", () => (running ? pause() : start()));
  el.restart.addEventListener("click", () => chooseMode(mode));
  el.focusBtn.addEventListener("click", () => chooseMode("focus"));
  el.breakBtn.addEventListener("click", () => chooseMode("break"));
  el.minimize.addEventListener("click", () => go(lastPage));
  $("[data-open]").addEventListener("click", () => go(root.dataset.home));
  $("[data-close]").addEventListener("click", () => {
    stopLofi();
    stopVideo();
    chooseMode(mode);
  });
  for (const [input, m] of [[el.focusMin, "focus"], [el.breakMin, "break"]]) {
    input.addEventListener("input", () => {
      if (mode === m) {
        timeLeft = minutes(input, m) * 60;
        render();
      }
    });
  }
  el.settings.addEventListener("submit", (e) => {
    e.preventDefault();
    el.focusMin.value = minutes(el.focusMin, "focus");
    el.breakMin.value = minutes(el.breakMin, "break");
    stop();
    timeLeft = duration(mode);
    noticeText = "";
    render();
  });

  document.addEventListener("keydown", (e) => {
    if (e.key.toLowerCase() !== "i" || e.ctrlKey || e.metaKey || e.altKey || e.repeat || !active()) return;
    // never steal the letter from someone typing, or act behind an open dialog
    if (e.target instanceof Element && e.target.closest("input, textarea, select, [contenteditable]")) return;
    if (document.querySelector(":popover-open")) return; // focus stays on the button that opened it
    go(onHome() ? lastPage : root.dataset.home);
  });

  // ---------- lo-fi music: soft chords made with the Web Audio API ----------
  function playChord(context, output, index) {
    const now = context.currentTime;
    CHORDS[index % CHORDS.length].forEach((frequency, i) => {
      const osc = context.createOscillator();
      const env = context.createGain();
      osc.type = i === 0 ? "triangle" : "sine";
      osc.frequency.value = frequency;
      osc.detune.value = i === 3 ? -4 : 0;
      env.gain.setValueAtTime(0.0001, now);
      env.gain.exponentialRampToValueAtTime(i === 0 ? 0.035 : 0.018, now + 0.5);
      env.gain.setTargetAtTime(0.0001, now + 3.4, 0.45);
      osc.connect(env);
      env.connect(output);
      osc.start(now);
      osc.stop(now + 5);
    });
  }

  function audioError(text) {
    el.audioError.textContent = text;
    el.audioError.hidden = !text;
  }

  function stopLofi() {
    clearInterval(chordTimer);
    const ctx = audio;
    audio = null;
    if (ctx && ctx.state !== "closed") {
      ctx.close().catch((err) => {
        console.error("Could not stop lo-fi audio", err);
        audioError("Couldn't stop the lo-fi music. Check your browser's audio settings.");
      });
    }
  }

  async function startLofi() {
    if (!window.AudioContext) {
      audioError("This browser can't play the lo-fi audio.");
      return;
    }
    let ctx = null;
    try {
      ctx = new AudioContext();
      const volume = ctx.createGain();
      const filter = ctx.createBiquadFilter();
      filter.type = "lowpass";
      filter.frequency.value = 1400;
      volume.gain.value = 0.55;
      volume.connect(filter);
      filter.connect(ctx.destination);
      await ctx.resume();
      audio = ctx;
      let i = 0;
      playChord(ctx, volume, i);
      chordTimer = setInterval(() => playChord(ctx, volume, ++i), 4000);
    } catch (err) {
      console.error("Could not start lo-fi audio", err);
      if (ctx && ctx.state !== "closed") await ctx.close();
      audioError("Couldn't start the lo-fi music. Check your browser's audio settings.");
    }
  }

  // ---------- YouTube ----------
  /** The 11-character video id, only for real https YouTube links; otherwise null. */
  function youtubeId(value) {
    try {
      const url = new URL(/^https?:\/\//i.test(value) ? value : "https://" + value);
      if (url.protocol !== "https:" || !YOUTUBE_HOSTS.includes(url.hostname)) return null;
      const id = url.hostname === "youtu.be"
        ? url.pathname.slice(1).split("/")[0]
        : url.searchParams.get("v") ?? url.pathname.match(/^\/(?:embed|shorts)\/([^/]+)/)?.[1];
      return id && /^[\w-]{11}$/.test(id) ? id : null;
    } catch {
      return null;
    }
  }

  function stopVideo() {
    if (video) video.remove();
    video = null;
  }

  el.youtube.addEventListener("input", render);
  el.music.addEventListener("click", async () => {
    audioError("");
    const link = el.youtube.value.trim();
    if (video) {
      stopVideo();
    } else if (link) {
      const id = youtubeId(link);
      if (!id) {
        audioError("Enter a valid YouTube video URL.");
        return;
      }
      stopLofi();
      video = document.createElement("iframe");
      video.className = "absolute inset-0 h-full w-full";
      video.src = "https://www.youtube-nocookie.com/embed/" + id + "?autoplay=1&rel=0";
      video.title = "YouTube music player";
      video.allow = "autoplay; encrypted-media; picture-in-picture";
      video.allowFullscreen = true;
      el.screen.appendChild(video);
    } else if (audio) {
      stopLofi();
    } else {
      await startLofi();
    }
    render();
  });

  window.sgPomodoro = { active, render };
  render();
})();
