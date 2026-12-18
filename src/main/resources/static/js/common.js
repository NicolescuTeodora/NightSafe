// Shared helpers used by every NightSafe page.

const $ = id => document.getElementById(id);

/** Default map centre: Piața Unirii, Cluj-Napoca. */
const DEFAULT_CENTER = { lat: 46.7697, lng: 23.5900 };

const HAZARD_LABELS = {
  LOC_NESIGUR: "Loc nesigur",
  ZONA_NELUMINATA: "Zonă neluminată",
  STALP_ARS: "Stâlp de iluminat ars",
  ALEE_BLOCATA: "Alee blocată",
  CAINI: "Câini agresivi",
  SANTIER: "Șantier nesemnalizat"
};

/** Display settings for each safe haven category. */
const HAVEN_TYPES = {
  FARMACIE:   { label: "Farmacie",   glyph: "💊", color: "#16a34a" },
  SPITAL:     { label: "Spital",     glyph: "🏥", color: "#dc2626" },
  POLITIE:    { label: "Poliție",    glyph: "👮", color: "#2563eb" },
  BENZINARIE: { label: "Benzinărie", glyph: "⛽", color: "#0891b2" },
  HOTEL:      { label: "Hotel",      glyph: "🏨", color: "#9333ea" },
  TAXI:       { label: "Taxi",       glyph: "🚕", color: "#ca8a04" }
};

// ---------------------------------------------------------------- installable app (PWA)

// Registers the service worker; it needs HTTPS (or localhost).
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => navigator.serviceWorker.register("/sw.js").catch(() => {}));
}

// ---------------------------------------------------------------- server API

/** Calls the NightSafe API and throws an Error carrying the server message on failure. */
async function api(url, options = {}) {
  const request = { method: options.method || "GET", headers: {}, credentials: "same-origin" };
  if (options.body !== undefined) {
    request.headers["Content-Type"] = "application/json";
    request.body = JSON.stringify(options.body);
  }

  const response = await fetch(url, request);
  const text = await response.text();
  let data = null;
  if (text) {
    try { data = JSON.parse(text); } catch { data = text; }
  }

  if (!response.ok) {
    const error = new Error((data && data.message) || response.statusText || "Eroare");
    error.status = response.status;
    throw error;
  }
  return data;
}

/** Returns the logged-in user, or redirects to the login page. */
async function requireLogin() {
  try {
    return await api("/api/auth/me");
  } catch (e) {
    location.href = "/login.html";
    throw e;
  }
}

async function logout() {
  try {
    await api("/api/auth/logout", { method: "POST" });
  } finally {
    location.href = "/login.html";
  }
}

// ---------------------------------------------------------------- Google Maps

let configLoader = null;
let mapsLoader = null;

/** Browser settings from the server, loaded once. */
function appConfig() {
  configLoader = configLoader || api("/api/config");
  return configLoader;
}

/** Loads the Google Maps JavaScript API once, using the key configured on the server. */
function loadGoogleMaps() {
  if (mapsLoader) return mapsLoader;

  mapsLoader = appConfig().then(config => new Promise((resolve, reject) => {
    if (!config.googleMapsKey || config.googleMapsKey === "YOUR_GOOGLE_MAPS_KEY") {
      toast("Lipsește cheia Google Maps (config/secrets.properties).", "error", 10000);
    }
    window.onGoogleMapsReady = () => resolve(config);
    window.gm_authFailure = () => toast("Google Maps a refuzat cheia. Verifică cheia și API-urile activate.", "error", 10000);

    const script = document.createElement("script");
    script.src = "https://maps.googleapis.com/maps/api/js"
      + "?key=" + encodeURIComponent(config.googleMapsKey)
      + "&v=weekly&loading=async&language=ro&region=RO&callback=onGoogleMapsReady";
    script.async = true;
    script.onerror = () => reject(new Error("Google Maps nu s-a putut încărca."));
    document.head.appendChild(script);
  }));
  return mapsLoader;
}

/** Creates a dark map with the options shared by all pages. */
async function createMap(element, options = {}) {
  await loadGoogleMaps();
  const { Map } = await google.maps.importLibrary("maps");
  await google.maps.importLibrary("marker");
  return new Map(element, {
    center: DEFAULT_CENTER,
    zoom: 14,
    mapId: "DEMO_MAP_ID",
    colorScheme: (google.maps.ColorScheme && google.maps.ColorScheme.LIGHT) || "LIGHT",
    clickableIcons: false,
    streetViewControl: false,
    mapTypeControl: false,
    ...options
  });
}

/** Adds a coloured pin (AdvancedMarkerElement) to the map. */
function addPin(map, position, { color = "#8b5cf6", border = "#00000055", glyph = "", glyphColor = "#fff", title = "", scale = 1 } = {}) {
  const { AdvancedMarkerElement, PinElement } = google.maps.marker;
  const pin = new PinElement({ background: color, borderColor: border, glyph: glyph || null, glyphColor, scale });
  return new AdvancedMarkerElement({ map, position, content: pin.element, title });
}

/** Pin for a safe haven: category icon, grey when the place is closed now. */
function addHavenPin(map, haven) {
  const type = HAVEN_TYPES[haven.tipLocatie] || HAVEN_TYPES.FARMACIE;
  return addPin(map, { lat: haven.latitudine, lng: haven.longitudine }, {
    color: haven.deschisAcum ? type.color : "#4b5563",
    border: "#00000088",
    glyph: type.glyph,
    title: haven.numeLocatie,
    scale: 0.95
  });
}

// ---------------------------------------------------------------- formatting

function toast(message, type = "", durationMs = 4000) {
  let container = $("toast");
  if (!container) {
    container = document.createElement("div");
    container.id = "toast";
    document.body.appendChild(container);
  }
  const item = document.createElement("div");
  item.className = "toast " + type;
  item.textContent = message;
  container.appendChild(item);
  setTimeout(() => item.remove(), durationMs);
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, c =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

function formatTime(iso) {
  if (!iso) return "–";
  return new Date(iso).toLocaleTimeString("ro-RO", { hour: "2-digit", minute: "2-digit" });
}

function formatDateTime(iso) {
  if (!iso) return "–";
  return new Date(iso).toLocaleString("ro-RO", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });
}

function formatDistance(meters) {
  return meters >= 1000 ? (meters / 1000).toFixed(2) + " km" : Math.round(meters) + " m";
}

function formatSchedule(haven) {
  if (haven.esteNonStop) return "non-stop";
  const short = t => (t || "").slice(0, 5);
  return short(haven.oraDeschidere) + "–" + short(haven.oraInchidere);
}

/** Distance in meters between two {lat, lng} points (haversine). */
function distanceMeters(a, b) {
  const R = 6371000;
  const rad = x => x * Math.PI / 180;
  const dLat = rad(b.lat - a.lat);
  const dLng = rad(b.lng - a.lng);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}

// =====================================================================
// Bottom sheet (phones): the panel can be dragged down to show the whole map
// =====================================================================

const SHEET_COLLAPSED_PX = 100;

/** Sets the sheet to "collapsed", "half" or "full" (does nothing on wide screens). */
function setSheet(name) {
  const panel = document.querySelector(".panel");
  if (!panel || !panel.querySelector(".sheet-handle")) return;
  panel.style.maxHeight = "";
  if (name === "half") delete panel.dataset.sheet;
  else panel.dataset.sheet = name;
  if (name === "collapsed") panel.scrollTop = 0;
}

function initBottomSheet() {
  const panel = document.querySelector(".panel");
  const handle = panel && panel.querySelector(".sheet-handle");
  if (!handle) return;

  let startY = 0;
  let startHeight = 0;
  let moved = false;

  handle.addEventListener("pointerdown", e => {
    startY = e.clientY;
    startHeight = panel.getBoundingClientRect().height;
    moved = false;
    panel.classList.add("dragging");
    handle.setPointerCapture(e.pointerId);
  });

  handle.addEventListener("pointermove", e => {
    if (!handle.hasPointerCapture(e.pointerId)) return;
    const delta = startY - e.clientY;
    if (Math.abs(delta) > 6) moved = true;
    const height = Math.min(Math.max(startHeight + delta, SHEET_COLLAPSED_PX), window.innerHeight * 0.88);
    panel.style.maxHeight = height + "px";
  });

  handle.addEventListener("pointerup", e => {
    handle.releasePointerCapture(e.pointerId);
    panel.classList.remove("dragging");
    const height = panel.getBoundingClientRect().height;

    if (!moved) {
      // A tap switches between the map and the panel.
      setSheet(panel.dataset.sheet === "collapsed" ? "half" : "collapsed");
      return;
    }
    // After a drag the sheet snaps to the nearest position.
    const stops = { collapsed: SHEET_COLLAPSED_PX, half: window.innerHeight * 0.58, full: window.innerHeight * 0.88 };
    const nearest = Object.keys(stops).reduce((a, b) => Math.abs(stops[a] - height) < Math.abs(stops[b] - height) ? a : b);
    setSheet(nearest);
  });
}

document.addEventListener("DOMContentLoaded", initBottomSheet);

