// Companion page: follows a Walk With Me trip using the token from the link, without an account.

const POLL_INTERVAL_MS = 5000;
const RECONNECT_DELAY_MS = 10000;

const token = new URLSearchParams(location.search).get("t");
const view = {
  map: null,
  trip: null,
  marker: null,
  trail: null,
  lastPosition: null,
  socket: null,
  pollTimer: null,
  finished: false,
  lastAlert: null
};

init().catch(e => setStatus(e.message, "alert"));

async function init() {
  if (!token) {
    setStatus("Link-ul nu este complet.", "alert");
    return;
  }
  view.map = await createMap($("map"), { zoom: 15 });
  $("btnCenter").onclick = () => view.lastPosition && view.map.panTo(view.lastPosition);
  setupNotifications();

  try {
    view.trip = await api("/api/urmarire/" + encodeURIComponent(token));
  } catch (e) {
    finish(e.message, isSafeArrival(e));
    return;
  }

  render();
  connect();
  setInterval(updateRemaining, 1000);
}

function render() {
  const trip = view.trip;
  $("details").classList.remove("hidden");
  $("pedestrian").textContent = trip.pieton;
  $("routeType").textContent = trip.tipTraseu === "SAFEROUTE" ? "SafeRoute" : "Traseu scurt";
  $("destination").textContent = trip.numeDestinatie;
  $("startTime").textContent = formatTime(trip.oraPlecare);
  $("eta").textContent = formatTime(trip.oraEstimataSosire);
  setStatus(trip.pieton + " este pe drum.", "info");
  if (trip.telefonPieton) {
    $("btnCallPedestrian").href = "tel:" + trip.telefonPieton;
    $("btnCallPedestrian").textContent = `📞 Sună-l/o pe ${trip.pieton} (${trip.telefonPieton})`;
  }
  if (trip.ultimaAlerta) showAlert(trip.ultimaAlerta);

  if (trip.traseu && trip.traseu.length) {
    new google.maps.Polyline({ path: trip.traseu, map: view.map, strokeColor: "#b23a64", strokeOpacity: 0.6, strokeWeight: 6 });
  }
  addPin(view.map, { lat: trip.latPlecare, lng: trip.longPlecare }, { color: "#6b7280", glyph: "A", title: "Plecare" });
  addPin(view.map, { lat: trip.latDestinatie, lng: trip.longDestinatie },
    { color: "#22c55e", border: "#14532d", glyph: "🏁", title: "Destinație" });
  view.trail = new google.maps.Polyline({ path: trip.puncte, map: view.map, strokeColor: "#38bdf8", strokeWeight: 4 });

  const bounds = new google.maps.LatLngBounds();
  [...(trip.traseu || []), ...trip.puncte, { lat: trip.latDestinatie, lng: trip.longDestinatie }]
    .forEach(point => bounds.extend(point));
  view.map.fitBounds(bounds, 60);

  if (trip.puncte.length) moveMarker(trip.puncte[trip.puncte.length - 1], null);
}

function moveMarker(point, timestamp) {
  view.lastPosition = { lat: point.lat, lng: point.lng };
  if (!view.marker) {
    view.marker = addPin(view.map, view.lastPosition,
      { color: "#38bdf8", border: "#0c4a6e", glyph: "🚶", title: view.trip.pieton, scale: 1.2 });
    view.marker.zIndex = 1000;
  } else {
    view.marker.position = view.lastPosition;
  }
  $("lastUpdate").textContent = timestamp ? formatTime(timestamp) : "acum";
}

// ---------------------------------------------------------------- live updates (WebSocket, polling as fallback)

function connect() {
  const protocol = location.protocol === "https:" ? "wss:" : "ws:";
  view.socket = new WebSocket(`${protocol}//${location.host}/ws/urmarire?token=${encodeURIComponent(token)}`);

  view.socket.onopen = () => {
    $("connection").textContent = "Conectat: poziția se actualizează în timp real.";
    clearInterval(view.pollTimer);
  };

  view.socket.onmessage = event => {
    const message = JSON.parse(event.data);
    switch (message.tip) {
      case "pozitie":
        moveMarker(message, message.marcajTimp);
        view.trail.getPath().push(new google.maps.LatLng(message.lat, message.lng));
        break;
      case "alerta":
        showAlert(message.mesaj);
        break;
      case "in_siguranta":
        clearAlert(message.mesaj);
        break;
      case "finalizat":
        finish(`${view.trip.pieton} a ajuns cu bine la ${view.trip.numeDestinatie} (ora ${formatTime(message.oraSosire)}).`, true);
        break;
      case "anulat":
        finish(view.trip.pieton + " a oprit urmărirea.", false);
        break;
    }
  };

  view.socket.onclose = () => {
    if (view.finished) return;
    $("connection").textContent = "Conexiune live întreruptă, reîncerc automat…";
    clearInterval(view.pollTimer);
    view.pollTimer = setInterval(poll, POLL_INTERVAL_MS);
    setTimeout(() => { if (!view.finished) connect(); }, RECONNECT_DELAY_MS);
  };
}

async function poll() {
  try {
    const trip = await api("/api/urmarire/" + encodeURIComponent(token));
    view.trip = trip;
    view.trail.setPath(trip.puncte);
    if (trip.puncte.length) moveMarker(trip.puncte[trip.puncte.length - 1], null);
    if (trip.ultimaAlerta) showAlert(trip.ultimaAlerta);
    else if (view.lastAlert) clearAlert(trip.pieton + " a confirmat că este bine.");
  } catch (e) {
    finish(e.message, isSafeArrival(e));
  }
}

// ---------------------------------------------------------------- UI state

function updateRemaining() {
  if (!view.trip || view.finished) return;
  const ms = new Date(view.trip.oraEstimataSosire) - new Date();
  const minutes = Math.floor(Math.abs(ms) / 60000);
  $("remaining").textContent = ms >= 0 ? `Mai are aproximativ ${minutes} min.` : `Întârzie de ${minutes} min.`;
}

function showAlert(message) {
  if (message === view.lastAlert) return;
  view.lastAlert = message;
  $("alert").textContent = "⚠ " + message;
  $("alert").classList.remove("hidden");
  if (view.trip && view.trip.telefonPieton) $("btnCallPedestrian").classList.remove("hidden");
  setStatus("ALERTĂ: încearcă să suni persoana.", "alert");
  beep();
  if (navigator.vibrate) navigator.vibrate([400, 150, 400]);
  notify("NightSafe: alertă", message);
}

function clearAlert(message) {
  view.lastAlert = null;
  $("alert").classList.add("hidden");
  $("btnCallPedestrian").classList.add("hidden");
  setStatus("✅ " + message, "ok");
  notify("NightSafe", message);
}

// ---------------------------------------------------------------- system notifications

/** Offers system notifications, so alerts are seen even when the page is in the background. */
function setupNotifications() {
  if (!("Notification" in window) || Notification.permission !== "default") return;
  const button = $("btnEnableNotifications");
  button.classList.remove("hidden");
  button.onclick = async () => {
    const permission = await Notification.requestPermission();
    button.classList.add("hidden");
    if (permission === "granted") toast("Notificările sunt activate.", "ok");
  };
}

function notify(title, body) {
  if (!("Notification" in window) || Notification.permission !== "granted") return;
  try {
    new Notification(title, { body, tag: "nightsafe-" + token, renotify: true });
  } catch {
    // Some mobile browsers only allow notifications from a service worker.
  }
}

function finish(message, safeArrival) {
  view.finished = true;
  clearInterval(view.pollTimer);
  if (view.socket) {
    try { view.socket.close(); } catch { /* already closed */ }
  }
  $("alert").classList.add("hidden");
  $("btnCallPedestrian").classList.add("hidden");
  setStatus((safeArrival ? "✅ " : "") + message + " Link-ul nu mai este activ.", safeArrival ? "ok" : "info");
  $("connection").textContent = "Urmărire încheiată.";
}

/** The server answers 410 Gone once the trip is over; the message says whether it ended safely. */
function isSafeArrival(error) {
  return error.status === 410 && error.message.includes("ajuns");
}

function setStatus(text, type) {
  $("status").className = "banner " + type;
  $("status").textContent = text;
}

function beep() {
  try {
    const audio = new (window.AudioContext || window.webkitAudioContext)();
    const oscillator = audio.createOscillator();
    oscillator.frequency.value = 880;
    oscillator.connect(audio.destination);
    oscillator.start();
    setTimeout(() => {
      oscillator.stop();
      audio.close();
    }, 600);
  } catch {
    // Browsers may block sound until the first user interaction.
  }
}
