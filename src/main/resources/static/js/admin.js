// Administrator / dispatcher panel: hazard moderation, safe havens and alerts.

const ALERT_REASONS = {
  MANUAL_SOS: "SOS apăsat",
  PERICOL_RAPORTAT: "Se simte în pericol",
  OPRIRE_PRELUNGITA: "Oprire prelungită",
  DEPASIRE_ETA: "A depășit ora estimată"
};

/** Where a report comes from: label shown in the table. */
const REPORT_SOURCES = {
  UTILIZATOR: "de pe hartă",
  INREGISTRARE: "la înregistrare",
  OPENSTREETMAP: "OpenStreetMap",
  ALERTE_REPETATE: "alerte repetate"
};

const MODERATION_STATES = {
  IN_ASTEPTARE: ["În așteptare", "warn"],
  APROBAT: ["Aprobat", "ok"],
  RESPINS: ["Respins", "danger"]
};

/** Google Places primary types imported as safe havens. */
const IMPORT_CATEGORIES = [
  { googleType: "pharmacy", type: "FARMACIE" },
  { googleType: "hospital", type: "SPITAL" },
  { googleType: "police", type: "POLITIE" },
  { googleType: "gas_station", type: "BENZINARIE" },
  { googleType: "hotel", type: "HOTEL" },
  { googleType: "taxi_stand", type: "TAXI" }
];

/** Search centres covering Cluj-Napoca; each search uses IMPORT_RADIUS_METERS around its centre. */
const IMPORT_GRID = [46.750, 46.768, 46.786].flatMap(lat =>
  [23.555, 23.585, 23.615, 23.645].map(lng => ({ lat, lng })));
const IMPORT_RADIUS_METERS = 1800;

/** Without published hours, these categories are treated as always reachable. */
const ALWAYS_REACHABLE = ["POLITIE", "SPITAL", "HOTEL", "TAXI"];

const MAX_HAVEN_ROWS = 150;

const admin = {
  map: null,
  Place: null,
  markers: [],
  newMarker: null,
  editingId: null,
  currentTab: "reports",
  havens: []
};

init().catch(e => toast(e.message, "error"));

async function init() {
  const user = await requireLogin();
  if (user.rol !== "ADMIN") {
    location.href = "/index.html";
    return;
  }
  $("account").textContent = "Administrator: " + user.username;

  bindEvents();
  admin.map = await createMap($("map"));
  ({ Place: admin.Place } = await google.maps.importLibrary("places"));
  admin.map.addListener("click", onMapClick);

  loadReports();
  autoImportIfEmpty();
}

function bindEvents() {
  $("btnLogout").onclick = logout;
  document.querySelectorAll(".tabs button").forEach(button => {
    button.onclick = () => switchTab(button.dataset.tab);
  });
  $("statusFilter").onchange = loadReports;
  $("sourceFilter").onchange = loadReports;
  $("btnImportOsm").onclick = importFromOsm;
  $("havenNonStop").onchange = () => $("havenHours").classList.toggle("hidden", $("havenNonStop").checked);
  $("btnSaveHaven").onclick = saveHaven;
  $("btnClearHaven").onclick = clearHavenForm;
  $("btnImport").onclick = importFromGoogle;
  $("havenSearch").oninput = renderHavenRows;
  $("btnReloadAlerts").onclick = loadAlerts;
}

function switchTab(tab) {
  admin.currentTab = tab;
  document.querySelectorAll(".tabs button").forEach(b => b.classList.toggle("active", b.dataset.tab === tab));
  ["reports", "havens", "alerts"].forEach(t => $("tab-" + t).classList.toggle("hidden", t !== tab));
  if (tab === "reports") loadReports();
  if (tab === "havens") loadHavens();
  if (tab === "alerts") loadAlerts();
}

function clearMarkers() {
  admin.markers.forEach(marker => (marker.map = null));
  admin.markers = [];
}

function focusOn(lat, lng) {
  admin.map.panTo({ lat, lng });
  admin.map.setZoom(17);
}

function onMapClick(event) {
  if (admin.currentTab !== "havens") return;
  const position = { lat: event.latLng.lat(), lng: event.latLng.lng() };
  $("havenLat").value = position.lat.toFixed(6);
  $("havenLng").value = position.lng.toFixed(6);
  if (admin.newMarker) admin.newMarker.position = position;
  else admin.newMarker = addPin(admin.map, position, { color: "#8b5cf6", glyph: "+" });
}

/** Builds a table action button whose click handler is attached directly (no inline JavaScript). */
function actionButton(label, cssClass, onClick) {
  const button = document.createElement("button");
  button.className = "small " + cssClass;
  button.textContent = label;
  button.onclick = onClick;
  return button;
}

function linkToMap(label, lat, lng) {
  const link = document.createElement("a");
  link.href = "#";
  link.textContent = label;
  link.onclick = event => {
    event.preventDefault();
    focusOn(lat, lng);
  };
  return link;
}

// =====================================================================
// Hazard moderation
// =====================================================================

async function loadReports() {
  const status = $("statusFilter").value;
  const source = $("sourceFilter").value;
  const reports = (await api("/api/admin/sesizari" + (status ? "?status=" + status : "")))
    .filter(r => !source || r.sursa === source);

  clearMarkers();
  reports.forEach(r => admin.markers.push(addPin(admin.map, { lat: r.latitudine, lng: r.longitudine }, {
    color: r.statusModerare === "APROBAT" ? "#f59e0b" : r.statusModerare === "RESPINS" ? "#6b7280" : "#ef4444",
    glyph: "!",
    title: r.descriere || HAZARD_LABELS[r.tipPericol]
  })));

  const body = $("reportRows");
  body.innerHTML = "";
  if (reports.length === 0) {
    body.innerHTML = `<tr><td colspan="4"><small>Nicio sesizare.</small></td></tr>`;
    return;
  }

  reports.forEach(r => {
    const [statusLabel, statusClass] = MODERATION_STATES[r.statusModerare];
    const row = document.createElement("tr");
    row.innerHTML = `
      <td class="cell-title"></td>
      <td>${escapeHtml(r.raportatDe)}<br><small>${formatDateTime(r.dataRaportarii)}</small><br>
        <span class="badge">${REPORT_SOURCES[r.sursa] || ""}</span></td>
      <td><span class="badge ${statusClass}">${statusLabel}</span></td>
      <td><div class="actions"></div></td>`;

    const title = row.querySelector(".cell-title");
    title.appendChild(linkToMap(HAZARD_LABELS[r.tipPericol], r.latitudine, r.longitudine));
    title.insertAdjacentHTML("beforeend", `<br><small>${escapeHtml(r.descriere || "")}</small>`);

    const actions = row.querySelector(".actions");
    if (r.statusModerare !== "APROBAT") actions.appendChild(actionButton("Aprobă", "ok", () => moderate(r.id, "aproba")));
    if (r.statusModerare !== "RESPINS") actions.appendChild(actionButton("Respinge", "secondary", () => moderate(r.id, "respinge")));
    actions.appendChild(actionButton("Șterge", "danger", () => deleteReport(r.id)));
    body.appendChild(row);
  });
}

async function importFromOsm() {
  const button = $("btnImportOsm");
  button.disabled = true;
  button.textContent = "Se importă din OpenStreetMap…";
  try {
    const result = await api("/api/admin/sesizari/import-osm", { method: "POST" });
    toast(result.adaugate > 0
      ? `Am adăugat ${result.adaugate} puncte din zone neluminate.`
      : "Nu există zone neluminate noi.", "ok", 6000);
    $("statusFilter").value = "APROBAT";
    $("sourceFilter").value = "OPENSTREETMAP";
    loadReports();
  } catch (e) {
    toast(e.message, "error", 8000);
  } finally {
    button.disabled = false;
    button.textContent = "Importă zonele neluminate";
  }
}

async function moderate(id, action) {
  try {
    await api(`/api/admin/sesizari/${id}/${action}`, { method: "PUT" });
    toast(action === "aproba" ? "Aprobat: locul apare pe hartă." : "Respins: nu apare public.", "ok");
    loadReports();
  } catch (e) {
    toast(e.message, "error");
  }
}

async function deleteReport(id) {
  if (!confirm("Ștergi definitiv sesizarea (spam / abuz)?")) return;
  await api("/api/admin/sesizari/" + id, { method: "DELETE" });
  toast("Sesizare ștearsă.", "ok");
  loadReports();
}

// =====================================================================
// Safe havens
// =====================================================================

async function loadHavens() {
  admin.havens = await api("/api/admin/refugii");
  clearMarkers();
  admin.havens.forEach(h => admin.markers.push(addHavenPin(admin.map, h)));
  renderHavenRows();
}

function renderHavenRows() {
  const query = $("havenSearch").value.trim().toLowerCase();
  const matches = admin.havens.filter(h =>
    !query || h.numeLocatie.toLowerCase().includes(query) || (h.adresa || "").toLowerCase().includes(query));

  const body = $("havenRows");
  body.innerHTML = "";
  if (matches.length === 0) {
    body.innerHTML = `<tr><td colspan="3"><small>Niciun loc.</small></td></tr>`;
    return;
  }

  matches.slice(0, MAX_HAVEN_ROWS).forEach(h => {
    const type = HAVEN_TYPES[h.tipLocatie];
    const row = document.createElement("tr");
    row.innerHTML = `
      <td class="cell-title"></td>
      <td>${formatSchedule(h)}<br>
        <span class="badge ${h.deschisAcum ? "ok" : ""}">${h.deschisAcum ? "deschis acum" : "închis acum"}</span></td>
      <td><div class="actions"></div></td>`;

    const title = row.querySelector(".cell-title");
    title.appendChild(linkToMap(`${type.glyph} ${h.numeLocatie}`, h.latitudine, h.longitudine));
    title.insertAdjacentHTML("beforeend",
      `<br><small>${type.label}${h.dinGoogle ? " · Google" : " · adăugat manual"} · ${escapeHtml(h.adresa || "")}</small>`);

    const actions = row.querySelector(".actions");
    actions.appendChild(actionButton("Editează", "secondary", () => editHaven(h)));
    actions.appendChild(actionButton("Șterge", "danger", () => deleteHaven(h.id)));
    body.appendChild(row);
  });

  if (matches.length > MAX_HAVEN_ROWS) {
    body.insertAdjacentHTML("beforeend",
      `<tr><td colspan="3"><small>Încă ${matches.length - MAX_HAVEN_ROWS} locuri; folosește căutarea.</small></td></tr>`);
  }
}

function editHaven(h) {
  admin.editingId = h.id;
  $("formTitle").textContent = "Editează: " + h.numeLocatie;
  $("havenName").value = h.numeLocatie;
  $("havenType").value = h.tipLocatie;
  $("havenPhone").value = h.telefonContact || "";
  $("havenAddress").value = h.adresa || "";
  $("havenNonStop").checked = h.esteNonStop;
  $("havenHours").classList.toggle("hidden", h.esteNonStop);
  $("havenOpens").value = (h.oraDeschidere || "").slice(0, 5);
  $("havenCloses").value = (h.oraInchidere || "").slice(0, 5);
  $("havenLat").value = h.latitudine;
  $("havenLng").value = h.longitudine;
  focusOn(h.latitudine, h.longitudine);
  $("formTitle").scrollIntoView({ behavior: "smooth" });
}

function clearHavenForm() {
  admin.editingId = null;
  $("formTitle").textContent = "Adaugă manual un loc sigur";
  ["havenName", "havenPhone", "havenAddress", "havenOpens", "havenCloses", "havenLat", "havenLng"]
    .forEach(id => ($(id).value = ""));
  $("havenNonStop").checked = true;
  $("havenHours").classList.add("hidden");
  if (admin.newMarker) {
    admin.newMarker.map = null;
    admin.newMarker = null;
  }
}

async function saveHaven() {
  const nonStop = $("havenNonStop").checked;
  const body = {
    numeLocatie: $("havenName").value,
    tipLocatie: $("havenType").value,
    adresa: $("havenAddress").value,
    telefonContact: $("havenPhone").value,
    esteNonStop: nonStop,
    oraDeschidere: nonStop || !$("havenOpens").value ? null : $("havenOpens").value,
    oraInchidere: nonStop || !$("havenCloses").value ? null : $("havenCloses").value,
    latitudine: parseFloat($("havenLat").value) || null,
    longitudine: parseFloat($("havenLng").value) || null
  };
  try {
    if (admin.editingId) {
      await api("/api/admin/refugii/" + admin.editingId, { method: "PUT", body });
    } else {
      await api("/api/admin/refugii", { method: "POST", body });
    }
    toast("Loc salvat.", "ok");
    clearHavenForm();
    loadHavens();
  } catch (e) {
    toast(e.message, "error");
  }
}

async function deleteHaven(id) {
  if (!confirm("Ștergi acest loc sigur?")) return;
  await api("/api/admin/refugii/" + id, { method: "DELETE" });
  loadHavens();
}

// =====================================================================
// Import of real places from Google Places
// =====================================================================

async function autoImportIfEmpty() {
  try {
    const stats = await api("/api/admin/refugii/statistici");
    if (stats.importateDinGoogle === 0) {
      toast("Nu există încă locuri sigure reale. Pornesc importul din Google Places…", "", 6000);
      switchTab("havens");
      await importFromGoogle();
    }
  } catch (e) {
    console.warn(e);
  }
}

async function importFromGoogle() {
  const button = $("btnImport");
  button.disabled = true;
  const found = new Map();
  const total = IMPORT_GRID.length * IMPORT_CATEGORIES.length;
  let done = 0;

  try {
    for (const category of IMPORT_CATEGORIES) {
      for (const center of IMPORT_GRID) {
        $("importInfo").textContent = `Caut ${HAVEN_TYPES[category.type].label.toLowerCase()}… (${++done}/${total})`;
        for (const place of await searchPlaces(category.googleType, center)) {
          const haven = toHaven(place, category.type);
          if (haven && !found.has(haven.googlePlaceId)) found.set(haven.googlePlaceId, haven);
        }
      }
    }

    const result = await api("/api/admin/refugii/import", { method: "POST", body: [...found.values()] });
    $("importInfo").textContent = `Import terminat: ${result.adaugate} locuri noi, ${result.actualizate} actualizate.`;
    toast(`Am importat ${found.size} locuri sigure reale.`, "ok", 6000);
    loadHavens();
  } catch (e) {
    $("importInfo").textContent = "Importul a eșuat: " + e.message + " (verifică dacă Places API (New) e activat).";
    toast(e.message, "error", 8000);
  } finally {
    button.disabled = false;
  }
}

async function searchPlaces(googleType, center) {
  try {
    const { places } = await admin.Place.searchNearby({
      fields: ["id", "displayName", "location", "formattedAddress", "nationalPhoneNumber",
        "regularOpeningHours", "businessStatus"],
      locationRestriction: { center, radius: IMPORT_RADIUS_METERS },
      includedPrimaryTypes: [googleType],
      maxResultCount: 20
    });
    return places || [];
  } catch (e) {
    console.warn(`Search failed for ${googleType}:`, e.message);
    if (String(e.message).includes("PERMISSION_DENIED") || String(e.message).includes("not activated")) throw e;
    return [];
  }
}

/** Converts a Google place into a safe haven, or returns null if it should not be imported. */
function toHaven(place, type) {
  if (place.businessStatus && place.businessStatus !== "OPERATIONAL") return null;
  const schedule = scheduleOf(place.regularOpeningHours, type);
  if (!schedule) return null;

  return {
    googlePlaceId: place.id,
    numeLocatie: place.displayName,
    tipLocatie: type,
    adresa: place.formattedAddress,
    telefonContact: place.nationalPhoneNumber || null,
    esteNonStop: schedule.nonStop,
    oraDeschidere: schedule.opens || null,
    oraInchidere: schedule.closes || null,
    latitudine: place.location.lat(),
    longitudine: place.location.lng()
  };
}

/**
 * Reduces Google opening hours to the model used by NightSafe: either open 24/7,
 * or one daily interval (today's, as an approximation for places with varying hours).
 * Returns null when the hours are unknown and the category is not always reachable.
 */
function scheduleOf(openingHours, type) {
  const periods = openingHours && openingHours.periods;
  if (!periods || periods.length === 0) {
    return ALWAYS_REACHABLE.includes(type) ? { nonStop: true } : null;
  }

  // Google describes a 24/7 place as a single period that opens on Sunday at 00:00 and never closes.
  if (periods.length === 1 && !periods[0].close) return { nonStop: true };

  const fullDays = periods.filter(p => p.close
    && p.open.hour === 0 && p.open.minute === 0
    && ((p.close.hour === 23 && p.close.minute >= 59) || (p.close.hour === 0 && p.close.minute === 0)));
  if (fullDays.length >= 7) return { nonStop: true };

  const today = periods.find(p => p.open.day === new Date().getDay()) || periods[0];
  if (!today.close) return { nonStop: true };
  return { nonStop: false, opens: hhmm(today.open), closes: hhmm(today.close) };
}

function hhmm(point) {
  return String(point.hour).padStart(2, "0") + ":" + String(point.minute).padStart(2, "0");
}

// =====================================================================
// Alerts
// =====================================================================

async function loadAlerts() {
  const alerts = await api("/api/admin/alerte");
  clearMarkers();
  alerts.filter(a => a.latitudine != null).forEach(a => admin.markers.push(addPin(admin.map,
    { lat: a.latitudine, lng: a.longitudine },
    { color: "#e53935", glyph: "!", title: (a.username || "") + ": " + ALERT_REASONS[a.tipDeclansare] })));

  const body = $("alertRows");
  body.innerHTML = "";
  if (alerts.length === 0) {
    body.innerHTML = `<tr><td colspan="4"><small>Nicio alertă.</small></td></tr>`;
    return;
  }

  alerts.forEach(a => {
    const row = document.createElement("tr");
    row.innerHTML = `
      <td>${formatDateTime(a.timestampDeclansare)}</td>
      <td>${escapeHtml(a.username)}</td>
      <td><span class="badge danger">${escapeHtml(ALERT_REASONS[a.tipDeclansare])}</span>
        ${a.activa ? "" : '<span class="badge ok">rezolvată</span>'}
        ${a.mesaj ? `<br><small>„${escapeHtml(a.mesaj)}”</small>` : ""}</td>
      <td></td>`;
    if (a.latitudine != null) {
      row.lastElementChild.appendChild(actionButton("Pe hartă", "secondary", () => focusOn(a.latitudine, a.longitudine)));
    }
    body.appendChild(row);
  });
}
