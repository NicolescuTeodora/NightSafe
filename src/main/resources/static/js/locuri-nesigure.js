// "Places I avoid at night": a new user marks unsafe places on the map, each with a short reason.

const MIN_REASON_LENGTH = 5;

const page = {
  map: null,
  geocoder: null,
  places: [],   // { id, position, address, reason, marker }
  nextId: 1
};

init().catch(e => toast(e.message, "error"));

async function init() {
  await requireLogin();
  const isNewAccount = new URLSearchParams(location.search).has("nou");
  if (isNewAccount) $("stepInfo").textContent = "Contul tău e gata · ultimul pas";
  $("btnSkip").textContent = isNewAccount ? "Sari peste" : "Renunță";

  $("btnSend").onclick = sendPlaces;
  $("btnSkip").onclick = () => { location.href = "/index.html"; };
  render();

  page.map = await createMap($("map"), { zoom: 13 });
  const { Geocoder } = await google.maps.importLibrary("geocoding");
  page.geocoder = new Geocoder();
  page.map.addListener("click", e => addPlace({ lat: e.latLng.lat(), lng: e.latLng.lng() }));
}

async function addPlace(position) {
  const place = { id: page.nextId++, position, address: "Punct ales pe hartă", reason: "", marker: null };
  page.places.push(place);
  render();
  $("reason-" + place.id).focus();

  try {
    const { results } = await page.geocoder.geocode({ location: position });
    if (results && results[0]) {
      place.address = results[0].formatted_address.replace(/, (Romania|România)$/, "");
      const label = document.querySelector(`[data-address="${place.id}"]`);
      if (label) label.textContent = place.address;
    }
  } catch {
    // The address is only a convenience; the point itself is enough.
  }
}

function removePlace(id) {
  const place = page.places.find(p => p.id === id);
  if (place && place.marker) place.marker.map = null;
  page.places = page.places.filter(p => p.id !== id);
  render();
}

/** Redraws the list and the numbered pins (numbers follow the list order). */
function render() {
  $("emptyHint").classList.toggle("hidden", page.places.length > 0);
  $("btnSend").disabled = page.places.length === 0;

  $("placeList").innerHTML = page.places.map((place, i) => `
    <div class="card">
      <div class="title">
        <span>${i + 1}. <span data-address="${place.id}">${escapeHtml(place.address)}</span></span>
        <button class="small ghost" data-remove="${place.id}">Șterge</button>
      </div>
      <textarea id="reason-${place.id}" rows="2" maxlength="500"
                placeholder="De ce nu e sigur? (ex.: stradă neluminată)">${escapeHtml(place.reason)}</textarea>
    </div>`).join("");

  page.places.forEach((place, i) => {
    $("reason-" + place.id).oninput = e => { place.reason = e.target.value; };
    if (place.marker) place.marker.map = null;
    if (page.map) {
      place.marker = addPin(page.map, place.position, {
        color: "#f59e0b", border: "#92400e", glyph: String(i + 1), glyphColor: "#000", title: place.address
      });
    }
  });
  document.querySelectorAll("[data-remove]").forEach(button => {
    button.onclick = () => removePlace(Number(button.dataset.remove));
  });
}

async function sendPlaces() {
  const missing = page.places.find(p => p.reason.trim().length < MIN_REASON_LENGTH);
  if (missing) {
    toast("Scrie pe scurt de ce nu e sigur fiecare loc.", "error");
    $("reason-" + missing.id).focus();
    return;
  }

  $("btnSend").disabled = true;
  try {
    const response = await api("/api/sesizari/lot", {
      method: "POST",
      body: page.places.map(p => ({ descriere: p.reason.trim(), latitudine: p.position.lat, longitudine: p.position.lng }))
    });
    toast(response.mesaj, "ok", 5000);
    setTimeout(() => { location.href = "/index.html"; }, 1800);
  } catch (e) {
    toast(e.message, "error");
    $("btnSend").disabled = false;
  }
}
