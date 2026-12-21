// Changing pages without reloading. A normal reload would stop the Pomodoro and its video, so
// while it is active (or on links/forms marked data-soft, e.g. the character shop) we fetch the next
// page and swap only #page and the sidebar. Otherwise the browser navigates as usual.
(function () {
  if (!document.getElementById("page")) return;
  const keepAlive = () => Boolean(window.sgPomodoro && window.sgPomodoro.active());
  let latest = 0; // only the newest click is shown

  // on phones the menu is one swipeable row: keep the current page in view
  const showCurrentTab = () => document.querySelector(".side-nav .on")?.scrollIntoView({ block: "nearest", inline: "nearest" });

  async function visit(url, options = {}, push = true) {
    const mine = ++latest;
    let res, doc;
    try {
      res = await fetch(url, options);
      doc = new DOMParser().parseFromString(await res.text(), "text/html");
    } catch (err) {
      console.error("Could not load", url, err);
      window.alert("Couldn't reach the server. Check your connection and try again.");
      return;
    }
    if (mine !== latest) return;
    const next = doc.getElementById("page");
    if (!res.ok || !next) {
      // an error stays on this page, so the timer survives; a page without #page (login) is a real move
      if (res.ok) location.assign(res.url);
      else window.alert("Something went wrong (error " + res.status + "). Please try again.");
      return;
    }
    const key = document.activeElement?.dataset?.key;
    const samePage = new URL(res.url).pathname === location.pathname;
    // the welcome screen and the student pages have different frames: load those fully
    if (Boolean(document.querySelector(".side")) !== Boolean(doc.querySelector(".side"))) {
      location.assign(res.url);
      return;
    }
    document.getElementById("page").replaceWith(next);
    // scripts parsed by DOMParser never run; re-create them so page scripts (e.g. homework photo polling) work
    next.querySelectorAll("script").forEach((old) => {
      const s = document.createElement("script");
      s.textContent = old.textContent;
      old.replaceWith(s);
    });
    const side = document.querySelector(".side");
    if (side) side.replaceWith(doc.querySelector(".side")); // level and coins may have changed
    if (push) history.pushState(null, "", res.url);
    if (!samePage) window.scrollTo(0, 0);
    if (key) document.querySelector('[data-key="' + CSS.escape(key) + '"]')?.focus({ preventScroll: true });
    showCurrentTab();
    window.sgPomodoro?.render();
  }
  window.sgNavigate = (url) => visit(url);

  document.addEventListener("click", (e) => {
    const link = e.target instanceof Element ? e.target.closest("a[href]") : null;
    if (!link || e.defaultPrevented || e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
    if (link.target || link.hasAttribute("download") || link.origin !== location.origin) return;
    if (!keepAlive() && !link.hasAttribute("data-soft")) return;
    e.preventDefault();
    visit(link.href);
  });

  document.addEventListener("submit", (e) => {
    const form = e.target;
    if (e.defaultPrevented || form.method !== "post") return;
    if (form.enctype === "multipart/form-data") return; // file uploads (AI quiz photo) need a normal submit
    const action = new URL(form.action);
    if (action.origin !== location.origin || action.pathname.endsWith("/logout")) return; // logging out ends the timer
    if (!keepAlive() && !form.hasAttribute("data-soft")) return;
    e.preventDefault();
    visit(form.action, { method: "POST", body: new URLSearchParams(new FormData(form)) });
  });

  window.addEventListener("popstate", () => visit(location.href, {}, false));
  showCurrentTab();
})();
