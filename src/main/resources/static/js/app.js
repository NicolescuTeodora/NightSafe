// Pedestrian page: SafeRoute, Walk With Me, safe havens, hazard reports and SOS.

const SAFE_ROUTE_COLOR = "#b23a64";
const SHORT_ROUTE_COLOR = "#8b8f98";
const GPS_INTERVAL_MS = 4000;          // position update period while walking
const SIMULATION_STEP_METERS = 25;     // distance "walked" per update in a simulated walk
const MAX_DETOUR_RATIO = 1.6;          // detours longer than this, relative to the shortest route, are ignored
const MAX_WALK_METERS = 25000;         // longer trips are almost always a mistyped address
const MIN_POINT_SPACING_METERS = 8;    // route points closer than this are dropped before sending
const MAX_PATH_POINTS = 1500;          // upper bound on points per route sent to the server
const CITY = "Cluj-Napoca";

const state = {
  user: null,
  map: null,
  Route: null,
  myPosition: null,
  myMarker: null,
  routeLines: [],
  tripMarkers: [],
  routeOptions: [],        // routes shown to the user: { path, distance, duration, score, type }
  selectedRoute: null,
  originMode: "current",   // "current" = start from the GPS position, "custom" = chosen start
  fixedOrigin: null,       // { lat, lng, label } when the start is picked on the map
  fixedDestination: null,  // { lat, lng, label } when a favourite, a safe haven or a map point is chosen
  pickTarget: null,        // "origin" | "destination" while the user picks a place on the map
  pickMarkers: {},
  wakeLock: null,          // keeps the screen on during a trip         // marker of each place picked on the map
  contacts: [],
  havens: [],
  havenMarkers: [],        // { haven, marker }
  shownHavenTypes: new Set(Object.keys(HAVEN_TYPES)), // all types are shown at first
  infoWindow: null,
  trip: null,
  gpsTimer: null,
  etaTimer: null,
  simulation: null,        // { path, index, position, paused }
  lastAlert: null,
  reportMode: false
};

init().catch(e => {
  console.error(e);
  toast(e.message, "error", 8000);
});

// =====================================================================
// Startup
// =====================================================================

async function init() {
  state.user = await requireLogin();
  $("greeting").textContent = state.user.username;
  $("greetingTime").textContent = greetingForNow();
  $("avatar").textContent = state.user.username.charAt(0).toUpperCase();
  updateHero();
  if (state.user.rol === "ADMIN") $("linkAdmin").classList.remove("hidden");

  const config = await appConfig();
  $("simulateOption").classList.toggle("hidden", !config.simulare);

  state.map = await createMap($("map"));
  ({ Route: state.Route } = await google.maps.importLibrary("routes"));
  state.infoWindow = new google.maps.InfoWindow();
  state.map.addListener("click", onMapClick);

  bindEvents();
  startGeolocation();
  loadHazards();
  loadProfile();
  loadHavens();
  resumeActiveTrip();
}

function bindEvents() {
  $("btnLogout").onclick = logout;
  $("btnRoutes").onclick = findRoutes;
  document.querySelectorAll("#tabbar button[data-tab]").forEach(button => {
    button.onclick = () => showTab(button.dataset.tab);
  });
  document.querySelectorAll("#originMode button").forEach(button => {
    button.onclick = () => {
      setOriginMode(button.dataset.mode);
      if (button.dataset.mode === "current" && !state.myPosition && navigator.geolocation) locateMe();
    };
  });
  $("btnPickOrigin").onclick = () => togglePick("origin");
  $("btnPickDestination").onclick = () => togglePick("destination");
  $("origin").addEventListener("input", () => clearPicked("origin"));
  $("destination").addEventListener("input", () => clearPicked("destination"));
  ["origin", "destination"].forEach(id => {
    $(id).addEventListener("keydown", e => { if (e.key === "Enter") findRoutes(); });
  });
  $("btnHavensAll").onclick = () => setShownHavenTypes(Object.keys(HAVEN_TYPES));
  $("btnHavensNone").onclick = () => setShownHavenTypes([]);
  $("btnStartTrip").onclick = startTrip;
  $("btnArrived").onclick = arrived;
  $("btnCancelTrip").onclick = cancelTrip;
  $("btnPauseSimulation").onclick = toggleSimulationPause;
  $("btnDanger").onclick = () => toggleDangerPanel(true);
  $("btnCloseDanger").onclick = () => toggleDangerPanel(false);
  $("btnSendDanger").onclick = sendDanger;
  $("btnImSafe").onclick = markSafe;
  document.querySelectorAll(".danger-reasons .chip").forEach(chip => {
    chip.onclick = () => selectDangerReason(chip);
  });
  $("btnCopyLink").onclick = copyLink;
  $("btnShareLink").onclick = shareLink;
  $("chkOpenOnly").onchange = refreshHavenVisibility;
  $("btnNearestHavens").onclick = showNearestHavens;
  $("btnReportOnMap").onclick = toggleReportMode;
  $("btnReportHere").onclick = () => state.myPosition
    ? reportHazard(state.myPosition)
    : toast("Nu îți cunosc locația. Alege locul pe hartă.", "error");
  $("btnSos").onclick = triggerSos;
  $("btnStopSos").onclick = stopSos;
}

// =====================================================================
// Current position
// =====================================================================

const GEO_OPTIONS = { enableHighAccuracy: true, maximumAge: 5000, timeout: 20000 };

function startGeolocation() {
  if (!navigator.geolocation) return;
  $("btnLocate").classList.remove("hidden");
  $("btnLocate").onclick = locateMe;

  let first = true;
  navigator.geolocation.watchPosition(position => {
    if (state.simulation) return; // during a simulated walk the position comes from the simulation
    setMyPosition({ lat: position.coords.latitude, lng: position.coords.longitude });
    if (first) {
      state.map.panTo(state.myPosition);
      first = false;
    }
  }, onLocationError, GEO_OPTIONS);
}

/** Locate button: asks for the position again (a tap lets the browser show its prompt) and centres the map. */
function locateMe() {
  navigator.geolocation.getCurrentPosition(position => {
    setMyPosition({ lat: position.coords.latitude, lng: position.coords.longitude });
    state.map.panTo(state.myPosition);
    state.map.setZoom(16);
    if (state.originMode === "custom" && !$("origin").value.trim()) setOriginMode("current");
  }, onLocationError, GEO_OPTIONS);
}

function onLocationError(error) {
  if (state.myPosition) return; // a position is already known; a single failed reading changes nothing
  setOriginMode("custom");
  const isApple = /iPhone|iPad|Macintosh/.test(navigator.userAgent);
  const message = error.code !== error.PERMISSION_DENIED
    ? "Nu îți găsesc locația acum. Încearcă din nou cu butonul ◎ sau selectează locul de pornire."
    : isApple
      ? "Locația este blocată. Pe iPhone: Setări → Confidențialitate și securitate → Servicii de localizare → "
        + "Site-uri Safari → La folosirea aplicației. Apoi apasă ◎."
      : "Locația este blocată. Permite accesul la locație din setările browserului, apoi apasă ◎.";
  toast(message, "error", 12000);
}

function setMyPosition(position) {
  state.myPosition = position;
  if (!state.myMarker) {
    state.myMarker = addPin(state.map, position, { color: "#38bdf8", border: "#0c4a6e", title: "Tu", scale: 0.9 });
    state.myMarker.zIndex = 1000;
  } else {
    state.myMarker.position = position;
  }
}

// =====================================================================
// Hazards and profile
// =====================================================================

async function loadHazards() {
  try {
    const hazards = await api("/api/sesizari");
    hazards.forEach(h => addPin(state.map, { lat: h.latitudine, lng: h.longitudine }, {
      color: "#f59e0b",
      border: "#92400e",
      glyph: "!",
      glyphColor: "#000",
      title: "Loc nesigur" + (h.descriere ? ": " + h.descriere : "")
    }));
  } catch (e) {
    console.warn(e);
  }
}

async function loadProfile() {
  try {
    const [favourites, contacts] = await Promise.all([api("/api/profil/favorite"), api("/api/profil/contacte")]);
    state.contacts = contacts;

    $("favouriteChips").innerHTML = "";
    favourites.forEach(place => {
      const chip = document.createElement("button");
      chip.className = "chip";
      chip.textContent = "⭐ " + place.eticheta;
      chip.title = place.adresa || "";
      chip.onclick = () => {
        const label = place.eticheta + (place.adresa ? " · " + place.adresa : "");
        setPicked("destination", { lat: place.latitudine, lng: place.longitudine }, label, false);
        findRoutes();
      };
      $("favouriteChips").appendChild(chip);
    });

    if (contacts.length === 0) {
      toast("Nu ai persoane de contact. Adaugă-le din Profil, ca să primească alertele.", "", 7000);
    }
  } catch (e) {
    console.warn(e);
  }
}

// =====================================================================
// Safe havens (real places imported from Google Places)
// =====================================================================

async function loadHavens() {
  try {
    state.havens = await api("/api/refugii");
  } catch (e) {
    console.warn(e);
    return;
  }

  state.havenMarkers.forEach(item => (item.marker.map = null));
  state.havenMarkers = state.havens.map(haven => {
    const marker = addHavenPin(state.map, haven);
    marker.addListener("click", () => openHavenInfo(haven, marker));
    return { haven, marker };
  });

  renderHavenFilters();
  updateHero();
  if (state.havens.length === 0) {
    $("havenList").innerHTML = "<small>Locurile sigure nu sunt disponibile momentan.</small>";
  }
}

/** One checkbox per safe haven type; only the checked types stay on the map. */
function renderHavenFilters() {
  const container = $("havenFilters");
  container.innerHTML = "";
  Object.entries(HAVEN_TYPES).forEach(([key, type]) => {
    const count = state.havens.filter(h => h.tipLocatie === key).length;
    if (count === 0) return;

    const chip = document.createElement("label");
    const checked = state.shownHavenTypes.has(key);
    chip.className = "chip check-chip" + (checked ? " on" : "");
    chip.innerHTML = `<input type="checkbox" ${checked ? "checked" : ""} /> ${type.glyph} ${type.label} (${count})`;
    chip.querySelector("input").onchange = e => {
      if (e.target.checked) state.shownHavenTypes.add(key);
      else state.shownHavenTypes.delete(key);
      chip.classList.toggle("on", e.target.checked);
      refreshHavenVisibility();
    };
    container.appendChild(chip);
  });
}

function setShownHavenTypes(types) {
  state.shownHavenTypes = new Set(types);
  renderHavenFilters();
  refreshHavenVisibility();
}

function refreshHavenVisibility() {
  const openOnly = $("chkOpenOnly").checked;
  state.havenMarkers.forEach(({ haven, marker }) => {
    const visible = state.shownHavenTypes.has(haven.tipLocatie) && (!openOnly || haven.deschisAcum);
    marker.map = visible ? state.map : null;
  });
}

function openHavenInfo(haven, marker) {
  const type = HAVEN_TYPES[haven.tipLocatie];
  const content = document.createElement("div");
  content.className = "info-window";
  content.innerHTML = `
    <b>${escapeHtml(haven.numeLocatie)}</b><br>
    ${type.glyph} ${type.label} · ${formatSchedule(haven)}
    <span class="badge ${haven.deschisAcum ? "ok" : ""}">${haven.deschisAcum ? "deschis acum" : "închis acum"}</span><br>
    <small>${escapeHtml(haven.adresa || "")}</small>
    ${haven.telefonContact ? `<br><a href="tel:${escapeHtml(haven.telefonContact)}">📞 ${escapeHtml(haven.telefonContact)}</a>` : ""}
    <br><button class="small">Du-mă aici</button>`;
  content.querySelector("button").onclick = () => navigateTo(haven);
  state.infoWindow.setContent(content);
  state.infoWindow.open({ map: state.map, anchor: marker });
}

function showNearestHavens() {
  const origin = state.myPosition || state.map.getCenter().toJSON();
  const nearest = state.havens
    .filter(h => h.deschisAcum && state.shownHavenTypes.has(h.tipLocatie))
    .map(h => ({ ...h, distance: distanceMeters(origin, { lat: h.latitudine, lng: h.longitudine }) }))
    .sort((a, b) => a.distance - b.distance)
    .slice(0, 8);

  if (nearest.length === 0) {
    $("havenList").innerHTML = "<small>Nu am găsit locuri deschise acum.</small>";
    return;
  }

  $("havenList").innerHTML = nearest.map((h, i) => {
    const type = HAVEN_TYPES[h.tipLocatie];
    return `<div class="card">
      <div class="title">${type.glyph} ${escapeHtml(h.numeLocatie)}
        ${i === 0 ? '<span class="badge ok">cel mai aproape</span>' : ""}</div>
      ${type.label} · ${formatDistance(h.distance)} · <small>${formatSchedule(h)}</small><br>
      <small>${escapeHtml(h.adresa || "")}</small>
      <div class="row" style="margin-top:8px">
        <button class="small" data-index="${i}">Du-mă aici</button>
        ${h.telefonContact ? `<a class="small" href="tel:${escapeHtml(h.telefonContact)}">📞 ${escapeHtml(h.telefonContact)}</a>` : ""}
      </div>
    </div>`;
  }).join("");

  $("havenList").querySelectorAll("button[data-index]").forEach(button => {
    button.onclick = () => navigateTo(nearest[Number(button.dataset.index)]);
  });
}

function navigateTo(haven) {
  if (state.trip) {
    toast("Oprește întâi deplasarea curentă (sau apasă SOS dacă e o urgență).", "error");
    return;
  }
  state.infoWindow.close();
  setPicked("destination", { lat: haven.latitudine, lng: haven.longitudine }, haven.numeLocatie, false);
  findRoutes();
  showTab("routes");
}

// =====================================================================
// SafeRoute: Google proposes routes, the server scores them
// =====================================================================

async function findRoutes() {
  const origin = resolveOrigin();
  if (!origin) return;
  const destination = state.fixedDestination
    ? { lat: state.fixedDestination.lat, lng: state.fixedDestination.lng }
    : withCity($("destination").value.trim());
  if (!destination) return toast("Selectează destinația.", "error");

  clearRouteLines();
  $("routeList").innerHTML = "<small>Caut trasee…</small>";
  $("startBox").classList.add("hidden");

  try {
    const { routes } = await state.Route.computeRoutes({
      origin,
      destination,
      travelMode: "WALKING",
      computeAlternativeRoutes: true,
      fields: ["path", "distanceMeters", "durationMillis"]
    });
    if (!routes || routes.length === 0) {
      $("routeList").innerHTML = "<small>Nu am găsit niciun traseu pe jos.</small>";
      return;
    }

    const candidates = routes.map(toCandidate);
    if (candidates[0].distance > MAX_WALK_METERS) {
      $("routeList").innerHTML = `<small>Destinația este la ${formatDistance(candidates[0].distance)}, prea departe `
        + "pentru un traseu pe jos. Verifică adresa (numele străzii și orașul).</small>";
      return;
    }

    // Walking requests often return a single route, so detours are requested as extra candidates.
    $("routeList").innerHTML = "<small>Caut și trasee ocolitoare…</small>";
    const shortest = Math.min(...candidates.map(c => c.distance || Infinity));
    for (const detour of await findDetours(origin, destination, candidates[0])) {
      const tooLong = detour.distance > shortest * MAX_DETOUR_RATIO;
      const duplicate = candidates.some(c => isSameRoute(c, detour));
      if (!tooLong && !duplicate) candidates.push(detour);
    }

    const scores = await api("/api/rute/evaluare", { method: "POST", body: { rute: candidates.map(c => c.path) } });
    const scored = candidates.map((c, i) => {
      const distance = c.distance ?? scores[i].distantaMetri;
      return { path: c.path, distance, duration: c.duration ?? Math.round(distance / 1.3 * 1000), score: scores[i] };
    });

    const shortestRoute = scored.reduce((a, b) => (a.distance <= b.distance ? a : b));
    const safestRoute = scored.reduce((a, b) =>
      (a.score.scor < b.score.scor || (a.score.scor === b.score.scor && a.distance <= b.distance) ? a : b));

    state.routeOptions = [{ ...safestRoute, type: "SAFEROUTE" }];
    if (shortestRoute !== safestRoute) state.routeOptions.push({ ...shortestRoute, type: "SCURT" });

    $("routeList").innerHTML = "";
    selectRoute(state.routeOptions[0]);
    fitToRoutes(state.routeOptions);
    $("routeList").insertAdjacentHTML("beforeend", routeSummary(scored.length, shortestRoute, safestRoute));
    $("startBox").classList.remove("hidden");
  } catch (e) {
    console.error(e);
    $("routeList").innerHTML = "<small>Eroare la căutarea traseului: " + escapeHtml(e.message)
      + "<br>Verifică adresa și dacă ai activat Routes API pentru cheia ta.</small>";
  }
}

/** Start of the trip: the GPS position or the chosen place. Returns null (and explains why) when missing. */
function resolveOrigin() {
  if (state.originMode === "current") {
    if (state.myPosition) return state.myPosition;
    toast("Nu am acces la locația curentă. Selectează locul de pornire.", "error", 6000);
    setOriginMode("custom");
    return null;
  }
  if (state.fixedOrigin) return { lat: state.fixedOrigin.lat, lng: state.fixedOrigin.lng };
  const typed = withCity($("origin").value.trim());
  if (!typed) toast("Selectează locul de pornire.", "error");
  return typed || null;
}

// ---------------------------------------------------------------- tabs and status card

/** Shows one part of the panel; "map" only lowers the sheet so the whole map is visible (phones). */
function showTab(name) {
  if (name === "map") {
    setSheet("collapsed");
    return;
  }
  document.querySelectorAll("#tabbar button[data-tab]").forEach(button => {
    button.classList.toggle("active", button.dataset.tab === name);
  });
  document.querySelectorAll(".tab-page").forEach(page => {
    page.classList.toggle("hidden", page.dataset.page !== name);
  });
  const panel = document.querySelector(".panel");
  if (panel.dataset.sheet === "collapsed") setSheet("half");
  panel.scrollTop = 0;
}

function greetingForNow() {
  const hour = new Date().getHours();
  if (hour >= 5 && hour < 12) return "Bună dimineața,";
  if (hour >= 12 && hour < 18) return "Bună ziua,";
  return "Bună seara,";
}

/** The coloured card at the top: open safe places before a trip, the countdown during one. */
function updateHero() {
  const hero = $("hero");
  const trip = state.trip;

  if (!trip) {
    const night = new Date().getHours() >= 18 || new Date().getHours() < 6;
    hero.className = "hero";
    $("heroKicker").textContent = night ? "Pe drum în seara asta?" : "Pe drum azi?";
    $("heroTitle").textContent = "Ajungi acasă în siguranță";
    $("heroSub").textContent = "SafeRoute alege drumul cel mai sigur, nu doar cel mai scurt.";
    $("heroStat").textContent = state.havens.filter(h => h.deschisAcum).length || "–";
    $("heroStatLabel").textContent = "locuri sigure deschise acum";
    return;
  }

  const alerting = !$("alertBox").classList.contains("hidden");
  const ms = new Date(trip.oraEstimataSosire) - new Date();
  const minutes = Math.ceil(Math.abs(ms) / 60000);
  hero.className = "hero " + (alerting ? "alert" : "trip");
  $("heroKicker").textContent = alerting ? "Alertă trimisă" : "Walk With Me activ";
  $("heroTitle").textContent = trip.numeDestinatie || "Spre destinație";
  $("heroSub").textContent = "Sosire estimată " + formatTime(trip.oraEstimataSosire) + " · persoanele de încredere te văd";
  $("heroStat").textContent = ms >= 0 ? minutes : "+" + minutes;
  $("heroStatLabel").textContent = ms >= 0 ? "minute până ajungi" : "minute întârziere";
}

// ---------------------------------------------------------------- start and destination

function setOriginMode(mode) {
  state.originMode = mode;
  document.querySelectorAll("#originMode button").forEach(button => {
    button.classList.toggle("active", button.dataset.mode === mode);
  });
  $("originRow").classList.toggle("hidden", mode === "current");
  if (mode === "current") {
    clearPicked("origin");
    $("origin").value = "";
    if (state.pickTarget === "origin") togglePick("origin");
  }
}

/** Starts (or stops) waiting for a map click that sets the start or the destination. */
function togglePick(target) {
  if (state.reportMode) toggleReportMode();
  state.pickTarget = state.pickTarget === target ? null : target;
  setSheet(state.pickTarget ? "collapsed" : "half"); // on a phone, show the map while picking
  $("btnPickOrigin").classList.toggle("active", state.pickTarget === "origin");
  $("btnPickDestination").classList.toggle("active", state.pickTarget === "destination");
  $("pickHint").classList.toggle("hidden", !state.pickTarget);
  state.map.setOptions({ draggableCursor: state.pickTarget ? "crosshair" : null });
}

/** Stores a chosen place for the start or the destination and marks it on the map. */
function setPicked(target, position, label, marker = true) {
  clearPicked(target);
  const place = { ...position, label };
  if (target === "origin") state.fixedOrigin = place;
  else state.fixedDestination = place;
  $(target).value = label;
  if (marker) {
    state.pickMarkers[target] = addPin(state.map, position, {
      color: SAFE_ROUTE_COLOR, border: "#7a2445", glyph: target === "origin" ? "A" : "B", title: label
    });
  }
}

function clearPicked(target) {
  if (target === "origin") state.fixedOrigin = null;
  else state.fixedDestination = null;
  if (state.pickMarkers[target]) {
    state.pickMarkers[target].map = null;
    delete state.pickMarkers[target];
  }
}

async function onPlacePicked(target, position) {
  togglePick(target);
  setPicked(target, position, "Punct ales pe hartă");
  const address = await addressOf(position);
  const place = target === "origin" ? state.fixedOrigin : state.fixedDestination;
  // The user may have picked another point while the address was loading.
  if (address && place && place.lat === position.lat && place.lng === position.lng) {
    place.label = address;
    $(target).value = address;
  }
}

/** Street address of a point (Geocoding API); null when it cannot be found. */
async function addressOf(position) {
  try {
    const { Geocoder } = await google.maps.importLibrary("geocoding");
    const { results } = await new Geocoder().geocode({ location: position });
    return results && results[0] ? results[0].formatted_address.replace(/, Romania$|, România$/, "") : null;
  } catch {
    return null;
  }
}

/** Adds the city to a typed address that does not name one, so "Strada X" is searched in Cluj. */
function withCity(address) {
  if (!address) return address;
  return address.toLowerCase().includes("cluj") ? address : `${address}, ${CITY}`;
}

/** Drops points closer than MIN_POINT_SPACING_METERS and rounds coordinates, keeping the request small. */
function simplifyPath(points) {
  const round = v => Math.round(v * 1e6) / 1e6;
  const kept = [points[0]];
  for (let i = 1; i < points.length - 1; i++) {
    if (distanceMeters(kept[kept.length - 1], points[i]) >= MIN_POINT_SPACING_METERS) kept.push(points[i]);
  }
  kept.push(points[points.length - 1]);

  const step = Math.ceil(kept.length / MAX_PATH_POINTS);
  const thinned = step > 1 ? kept.filter((_, i) => i % step === 0 || i === kept.length - 1) : kept;
  return thinned.map(p => ({ lat: round(p.lat), lng: round(p.lng) }));
}

function toCandidate(route) {
  return {
    path: simplifyPath(route.path.map(p => ({ lat: p.lat, lng: p.lng }))),
    distance: route.distanceMeters,
    duration: route.durationMillis
  };
}

function isSameRoute(a, b) {
  const middle = r => r.path[Math.floor(r.path.length / 2)];
  return Math.abs(a.distance - b.distance) < 30 && distanceMeters(middle(a), middle(b)) < 60;
}

function routeSummary(count, shortest, safest) {
  let text = `<small>Am comparat ${count} ${count === 1 ? "traseu" : "trasee"} posibile. `;
  if (shortest === safest) {
    return text + "Cel mai scurt este și cel mai sigur.</small>";
  }
  const avoided = shortest.score.nrPericole - safest.score.nrPericole;
  text += `SafeRoute face ${formatDistance(safest.distance - shortest.distance)} în plus, dar `;
  return text + (avoided > 0
    ? `evită ${avoided} ${avoided === 1 ? "loc nesigur" : "locuri nesigure"} de pe traseul scurt.</small>`
    : "trece pe lângă mai multe locuri sigure.</small>");
}

/**
 * Requests routes forced through a waypoint placed to the left and right of the trip midpoint,
 * at two different offsets. Failed requests are ignored.
 */
async function findDetours(origin, destination, base) {
  const start = base.path[0];
  const end = base.path[base.path.length - 1];
  const middle = { lat: (start.lat + end.lat) / 2, lng: (start.lng + end.lng) / 2 };
  const metersPerLat = 110540;
  const metersPerLng = 111320 * Math.cos(middle.lat * Math.PI / 180);

  const dx = (end.lng - start.lng) * metersPerLng;
  const dy = (end.lat - start.lat) * metersPerLat;
  const length = Math.hypot(dx, dy);
  if (length < 300) return [];

  const perpX = -dy / length;
  const perpY = dx / length;
  const offsets = [
    Math.min(Math.max(length * 0.18, 120), 450),
    Math.min(Math.max(length * 0.35, 250), 900)
  ];

  const waypoints = [];
  for (const offset of offsets) {
    for (const side of [1, -1]) {
      waypoints.push({
        lat: middle.lat + (perpY * offset * side) / metersPerLat,
        lng: middle.lng + (perpX * offset * side) / metersPerLng
      });
    }
  }

  const results = await Promise.allSettled(waypoints.map(w => routeVia(origin, destination, w)));
  return results.filter(r => r.status === "fulfilled" && r.value).map(r => r.value);
}

async function routeVia(origin, destination, waypoint) {
  const request = intermediate => state.Route.computeRoutes({
    origin,
    destination,
    travelMode: "WALKING",
    intermediates: [intermediate],
    fields: ["path", "distanceMeters", "durationMillis"]
  });

  let response;
  try {
    response = await request({ location: waypoint, via: true });
  } catch {
    response = await request(waypoint);
  }
  const route = response.routes && response.routes[0];
  return route ? toCandidate(route) : null;
}

function selectRoute(option) {
  state.selectedRoute = option;
  drawRouteOptions();
  renderRouteCards();
}

function renderRouteCards() {
  $("routeList").querySelectorAll(".card").forEach(card => card.remove());

  const html = state.routeOptions.map((option, i) => {
    const s = option.score;
    const isSafe = option.type === "SAFEROUTE";
    const badge = s.indiceSiguranta >= 70 ? "ok" : s.indiceSiguranta >= 40 ? "warn" : "danger";
    return `<div class="card clickable ${isSafe ? "saferoute" : "scurt"} ${option === state.selectedRoute ? "selected" : ""}" data-index="${i}">
      <div class="title">${isSafe ? "SafeRoute" : "Cel mai scurt"}
        <span class="badge ${badge}">Siguranță ${s.indiceSiguranta}/100</span></div>
      ${formatDistance(option.distance)} · ${Math.round(option.duration / 60000)} min pe jos<br>
      <small>Locuri nesigure pe traseu: ${s.nrPericole} ·
        Locuri sigure aproape: ${s.nrRefugiiAproape}</small>
      <div class="bar"><div style="width:${s.indiceSiguranta}%"></div></div>
    </div>`;
  }).join("");

  $("routeList").insertAdjacentHTML("afterbegin", html);
  $("routeList").querySelectorAll(".card").forEach(card => {
    card.onclick = () => selectRoute(state.routeOptions[Number(card.dataset.index)]);
  });
}

function drawRouteOptions() {
  clearRouteLines();
  // The selected route is drawn last so that it stays on top.
  [...state.routeOptions]
    .sort((a, b) => (a === state.selectedRoute) - (b === state.selectedRoute))
    .forEach(option => state.routeLines.push(drawLine(
      option.path,
      option.type === "SAFEROUTE" ? SAFE_ROUTE_COLOR : SHORT_ROUTE_COLOR,
      option.type === "SCURT",
      option === state.selectedRoute)));
}

function drawLine(path, color, dashed, active) {
  const options = {
    path,
    map: state.map,
    strokeColor: color,
    strokeWeight: active ? 7 : 5,
    strokeOpacity: active ? 0.95 : 0.45,
    zIndex: active ? 10 : 1
  };
  if (dashed) {
    options.strokeOpacity = 0;
    options.icons = [{
      icon: { path: "M 0,-1 0,1", strokeOpacity: active ? 1 : 0.5, strokeColor: color, scale: 4 },
      offset: "0",
      repeat: "16px"
    }];
  }
  return new google.maps.Polyline(options);
}

function clearRouteLines() {
  state.routeLines.forEach(line => line.setMap(null));
  state.routeLines = [];
}

function fitToRoutes(options) {
  const bounds = new google.maps.LatLngBounds();
  options.forEach(option => option.path.forEach(point => bounds.extend(point)));
  state.map.fitBounds(bounds, 60);
}

// =====================================================================
// Walk With Me
// =====================================================================

async function startTrip() {
  if (!state.selectedRoute) return toast("Alege mai întâi un traseu.", "error");
  const path = state.selectedRoute.path;
  const start = path[0];
  const end = path[path.length - 1];

  try {
    state.trip = await api("/api/sesiuni", {
      method: "POST",
      body: {
        latPlecare: start.lat,
        longPlecare: start.lng,
        latDestinatie: end.lat,
        longDestinatie: end.lng,
        numeDestinatie: state.fixedDestination ? state.fixedDestination.label : $("destination").value.trim(),
        tipTraseu: state.selectedRoute.type,
        durataEstimataSec: Math.round(state.selectedRoute.duration / 1000),
        traseu: path,
        trimiteContactelor: $("chkNotifyContacts").checked
      }
    });
    toast("Deplasarea a început. Persoanele de încredere te pot urmări.", "ok");
    showTrip();
    startPositionUpdates(!$("simulateOption").classList.contains("hidden") && $("chkSimulate").checked);
  } catch (e) {
    toast(e.message, "error");
  }
}

async function resumeActiveTrip() {
  try {
    const trip = await api("/api/sesiuni/activa");
    if (!trip) return;
    state.trip = trip;
    showTrip();
    startPositionUpdates(false);
    toast("Ai o deplasare în desfășurare. Continui să trimit locația.");
  } catch (e) {
    console.warn(e);
  }
}

function showTrip() {
  const trip = state.trip;
  showTab("routes");
  $("planPanel").classList.add("hidden");
  $("tripPanel").classList.remove("hidden");
  $("tripDestination").textContent = trip.numeDestinatie || "Destinație";
  $("tripType").textContent = trip.tipTraseu === "SAFEROUTE" ? "SafeRoute" : "Traseu scurt";
  $("tripStart").textContent = formatTime(trip.oraPlecare);
  $("tripEta").textContent = formatTime(trip.oraEstimataSosire);
  $("tripLink").value = companionLink();
  $("tripBanner").className = "banner info";
  $("tripBanner").textContent = "Ești pe drum. Ține aplicația deschisă: locația se trimite automat.";

  hideAlert();
  toggleDangerPanel(false);
  if (trip.ultimaAlerta) showAlert(trip.ultimaAlerta);

  clearRouteLines();
  clearTripMarkers();
  if (trip.traseu && trip.traseu.length) {
    state.routeLines.push(drawLine(trip.traseu,
      trip.tipTraseu === "SAFEROUTE" ? SAFE_ROUTE_COLOR : SHORT_ROUTE_COLOR, trip.tipTraseu === "SCURT", true));
  }
  state.tripMarkers.push(addPin(state.map, { lat: trip.latDestinatie, lng: trip.longDestinatie },
    { color: "#22c55e", border: "#14532d", glyph: "🏁", title: "Destinație" }));

  clearInterval(state.etaTimer);
  state.etaTimer = setInterval(updateRemainingTime, 1000);
  updateRemainingTime();
}

/** Companion link built from the current page origin, so it also works on the local network. */
function companionLink() {
  try {
    return location.origin + "/urmarire.html" + new URL(state.trip.link).search;
  } catch {
    return state.trip.link;
  }
}

function updateRemainingTime() {
  if (!state.trip) return;
  const ms = new Date(state.trip.oraEstimataSosire) - new Date();
  const minutes = Math.floor(Math.abs(ms) / 60000);
  $("tripRemaining").textContent = ms >= 0
    ? `Ajungi în aproximativ ${minutes} min.`
    : `Ai depășit ora estimată cu ${minutes} min.`;
  updateHero();
}

function startPositionUpdates(simulate) {
  clearInterval(state.gpsTimer);
  state.simulation = null;
  $("btnPauseSimulation").classList.add("hidden");

  const route = state.trip.traseu;
  if (simulate && route && route.length > 1) {
    state.simulation = { path: route, index: 0, position: { ...route[0] }, paused: false };
    $("btnPauseSimulation").classList.remove("hidden");
    $("btnPauseSimulation").textContent = "⏸ Oprește deplasarea simulată";
    setMyPosition(state.simulation.position);
  }

  sendPosition();
  state.gpsTimer = setInterval(sendPosition, GPS_INTERVAL_MS);
  keepScreenOn();
}

/**
 * A phone with a locked screen stops sending its position (on iPhone, web apps get no GPS in the
 * background). During a trip the app asks the browser to keep the screen on.
 */
async function keepScreenOn() {
  if (!("wakeLock" in navigator) || state.wakeLock) return;
  try {
    state.wakeLock = await navigator.wakeLock.request("screen");
    state.wakeLock.addEventListener("release", () => { state.wakeLock = null; });
  } catch {
    // Refused (for example while the page is in the background); retried when it is visible again.
  }
}

function releaseScreen() {
  if (state.wakeLock) state.wakeLock.release();
  state.wakeLock = null;
}

// Back in the app during a trip: keep the screen on again and send the position at once.
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible" && state.trip) {
    keepScreenOn();
    sendPosition();
  }
});

function advanceSimulation() {
  const sim = state.simulation;
  let remaining = SIMULATION_STEP_METERS;
  while (remaining > 0 && sim.index < sim.path.length - 1) {
    const next = sim.path[sim.index + 1];
    const segment = distanceMeters(sim.position, next);
    if (segment <= remaining) {
      sim.position = { ...next };
      sim.index++;
      remaining -= segment;
    } else {
      const f = remaining / segment;
      sim.position = {
        lat: sim.position.lat + (next.lat - sim.position.lat) * f,
        lng: sim.position.lng + (next.lng - sim.position.lng) * f
      };
      remaining = 0;
    }
  }
  setMyPosition(sim.position);
}

async function sendPosition() {
  if (!state.trip) return;
  if (state.simulation && !state.simulation.paused) advanceSimulation();
  const position = state.simulation ? state.simulation.position : state.myPosition;
  if (!position) return;

  try {
    const response = await api(`/api/sesiuni/${state.trip.id}/gps`, {
      method: "POST",
      body: { lat: position.lat, lng: position.lng }
    });
    if (!state.trip) return;

    state.trip.status = response.status;
    if (response.oraEstimataSosire) state.trip.oraEstimataSosire = response.oraEstimataSosire;
    if (response.ultimaAlerta) showAlert(response.ultimaAlerta);
    else if (state.lastAlert) hideAlert();
    if (response.status === "FINALIZAT") endTrip("Ai ajuns cu bine! Tu și persoanele de contact primiți e-mailul de confirmare.");
    if (response.status === "ANULAT") endTrip("Deplasarea a fost oprită.");
  } catch (e) {
    console.warn("Position update failed:", e.message);
  }
}

function showAlert(message) {
  if (message === state.lastAlert) return;
  state.lastAlert = message;
  $("alertBanner").textContent = "⚠ " + message + " Persoana care te urmărește și contactele tale au fost anunțate.";
  $("alertBox").classList.remove("hidden");
  updateHero();
  toast("Alertă trimisă: " + message, "error", 8000);
  if (navigator.vibrate) navigator.vibrate([300, 100, 300]);
}

function hideAlert() {
  state.lastAlert = null;
  $("alertBox").classList.add("hidden");
  if (state.trip) updateHero();
}

// ---------------------------------------------------------------- "I feel unsafe"

function toggleDangerPanel(open) {
  $("dangerPanel").classList.toggle("hidden", !open);
  $("btnDanger").classList.toggle("hidden", open);
  if (!open) {
    $("dangerNote").value = "";
    document.querySelectorAll(".danger-reasons .chip").forEach(chip => chip.classList.remove("selected"));
  }
}

function selectDangerReason(chip) {
  const wasSelected = chip.classList.contains("selected");
  document.querySelectorAll(".danger-reasons .chip").forEach(c => c.classList.remove("selected"));
  if (!wasSelected) chip.classList.add("selected");
}

/** Warns the companion and the emergency contacts, without the SOS siren. */
async function sendDanger() {
  if (!state.trip) return;
  const selected = document.querySelector(".danger-reasons .chip.selected");
  const note = $("dangerNote").value.trim();
  const reason = [selected ? selected.dataset.reason : "", note].filter(Boolean).join(". ");
  const position = state.simulation ? state.simulation.position : state.myPosition;

  $("btnSendDanger").disabled = true;
  try {
    const response = await api(`/api/sesiuni/${state.trip.id}/pericol`, {
      method: "POST",
      body: { mesaj: reason || null, lat: position?.lat ?? null, lng: position?.lng ?? null }
    });
    toggleDangerPanel(false);
    toast(response.mesaj, "ok", 6000);
    if (navigator.vibrate) navigator.vibrate(200);
    sendPosition();
  } catch (e) {
    toast(e.message, "error");
  } finally {
    $("btnSendDanger").disabled = false;
  }
}

async function markSafe() {
  if (!state.trip) return;
  try {
    await api(`/api/sesiuni/${state.trip.id}/sunt-bine`, { method: "POST" });
    hideAlert();
    toast("Am anunțat că ești bine.", "ok");
  } catch (e) {
    toast(e.message, "error");
  }
}

function toggleSimulationPause() {
  if (!state.simulation) return;
  state.simulation.paused = !state.simulation.paused;
  $("btnPauseSimulation").textContent = state.simulation.paused
    ? "▶ Reia deplasarea simulată"
    : "⏸ Oprește deplasarea simulată";
}

async function arrived() {
  if (!state.trip) return;
  try {
    await api(`/api/sesiuni/${state.trip.id}/finalizare`, { method: "POST" });
    endTrip("Ai ajuns cu bine! Tu și persoanele de contact primiți e-mailul de confirmare.");
  } catch (e) {
    toast(e.message, "error");
  }
}

async function cancelTrip() {
  if (!state.trip) return;
  try {
    await api(`/api/sesiuni/${state.trip.id}/anulare`, { method: "POST" });
    endTrip("Deplasarea a fost oprită. Link-ul prietenului nu mai funcționează.");
  } catch (e) {
    toast(e.message, "error");
  }
}

function endTrip(message) {
  clearInterval(state.gpsTimer);
  releaseScreen();
  clearInterval(state.etaTimer);
  state.simulation = null;
  state.trip = null;

  $("tripPanel").classList.add("hidden");
  hideAlert();
  toggleDangerPanel(false);
  $("planPanel").classList.remove("hidden");
  $("startBox").classList.add("hidden");
  $("routeList").innerHTML = `<div class="banner ok">${escapeHtml(message)}</div>`;
  updateHero();

  clearTripMarkers();
  clearRouteLines();
  toast(message, "ok", 6000);
}

function clearTripMarkers() {
  state.tripMarkers.forEach(marker => (marker.map = null));
  state.tripMarkers = [];
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText($("tripLink").value);
    toast("Link copiat.", "ok");
  } catch {
    $("tripLink").select();
    toast("Selectează link-ul și copiază-l manual.");
  }
}

async function shareLink() {
  const text = `Merg spre ${state.trip?.numeDestinatie || "casă"}. Mă poți urmări aici până ajung:`;
  const url = $("tripLink").value;
  if (navigator.share) {
    try {
      await navigator.share({ title: "NightSafe", text, url });
      return;
    } catch {
      // Share sheet dismissed: fall back to WhatsApp.
    }
  }
  window.open("https://wa.me/?text=" + encodeURIComponent(text + " " + url), "_blank");
}

// =====================================================================
// Hazard reports
// =====================================================================

function toggleReportMode() {
  if (!state.reportMode && !hazardDescription()) return;
  if (state.pickTarget) togglePick(state.pickTarget);
  state.reportMode = !state.reportMode;
  setSheet(state.reportMode ? "collapsed" : "half");
  $("btnReportOnMap").classList.toggle("ok", state.reportMode);
  $("btnReportOnMap").textContent = state.reportMode ? "Apasă pe hartă…" : "Aleg locul pe hartă";
  state.map.setOptions({ draggableCursor: state.reportMode ? "crosshair" : null });
}

function onMapClick(event) {
  const position = { lat: event.latLng.lat(), lng: event.latLng.lng() };
  if (state.pickTarget) {
    onPlacePicked(state.pickTarget, position);
  } else if (state.reportMode) {
    toggleReportMode();
    reportHazard(position);
  }
}

/** The typed reason why the place is unsafe; asks for it when missing. */
function hazardDescription() {
  const text = $("hazardNote").value.trim();
  if (text.length >= 5) return text;
  toast("Scrie pe scurt de ce locul nu e sigur.", "error");
  $("hazardNote").focus();
  return null;
}

async function reportHazard(position) {
  const description = hazardDescription();
  if (!description) return;
  try {
    const response = await api("/api/sesizari", {
      method: "POST",
      body: {
        descriere: description,
        latitudine: position.lat,
        longitudine: position.lng
      }
    });
    addPin(state.map, position, { color: "#6b7280", border: "#374151", glyph: "?", title: "Trimis spre aprobare" });
    $("hazardNote").value = "";
    toast(response.mesaj, "ok", 6000);
  } catch (e) {
    toast(e.message, "error");
  }
}

// =====================================================================
// SOS: siren, strobe screen, quick calls and alert to contacts
// =====================================================================

const sos = { audio: null, oscillator: null, sirenTimer: null, strobeTimer: null, torchTrack: null, torchTimer: null };

async function triggerSos() {
  $("sosOverlay").classList.remove("hidden");
  $("sosStatus").textContent = "Trimit alerta persoanelor de contact…";
  $("sosContacts").innerHTML = state.contacts
    .filter(c => c.telefonContact)
    .map(c => `<a class="call" href="tel:${escapeHtml(c.telefonContact)}">📞 Sună: ${escapeHtml(c.numeContact)}</a>`)
    .join("");

  startSiren();
  sos.strobeTimer = setInterval(() => $("sosOverlay").classList.toggle("flash"), 120);
  if (navigator.vibrate) navigator.vibrate([500, 200, 500, 200, 500]);
  startTorch();

  const position = state.simulation ? state.simulation.position : state.myPosition;
  try {
    const response = await api("/api/sos", {
      method: "POST",
      body: { lat: position?.lat ?? null, lng: position?.lng ?? null }
    });
    $("sosStatus").textContent = response.mesaj;
  } catch (e) {
    $("sosStatus").textContent = "Nu am putut trimite alerta (" + e.message + "). Sună direct!";
  }
}

function startSiren() {
  try {
    sos.audio = new (window.AudioContext || window.webkitAudioContext)();
    sos.oscillator = sos.audio.createOscillator();
    const gain = sos.audio.createGain();
    sos.oscillator.type = "sawtooth";
    sos.oscillator.frequency.value = 700;
    gain.gain.value = 1.0;
    sos.oscillator.connect(gain).connect(sos.audio.destination);
    sos.oscillator.start();

    let rising = true;
    sos.sirenTimer = setInterval(() => {
      const t = sos.audio.currentTime;
      const frequency = sos.oscillator.frequency;
      frequency.cancelScheduledValues(t);
      frequency.setValueAtTime(frequency.value, t);
      frequency.linearRampToValueAtTime(rising ? 1600 : 650, t + 0.45);
      rising = !rising;
    }, 500);
  } catch (e) {
    console.warn("Siren unavailable:", e);
  }
}

/** Phone torch strobe; supported only by some Android browsers over HTTPS. */
async function startTorch() {
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: { ideal: "environment" } } });
    sos.torchTrack = stream.getVideoTracks()[0];
    const capabilities = sos.torchTrack.getCapabilities ? sos.torchTrack.getCapabilities() : {};
    if (!capabilities.torch) return;
    let on = false;
    sos.torchTimer = setInterval(() => {
      on = !on;
      sos.torchTrack.applyConstraints({ advanced: [{ torch: on }] }).catch(() => {});
    }, 200);
  } catch (e) {
    console.info("Torch unavailable:", e.message);
  }
}

function stopSos() {
  clearInterval(sos.sirenTimer);
  clearInterval(sos.strobeTimer);
  clearInterval(sos.torchTimer);
  try { sos.oscillator?.stop(); } catch { /* already stopped */ }
  try { sos.audio?.close(); } catch { /* already closed */ }
  try { sos.torchTrack?.stop(); } catch { /* no camera track */ }
  if (navigator.vibrate) navigator.vibrate(0);
  $("sosOverlay").classList.add("hidden");
  $("sosOverlay").classList.remove("flash");
}
