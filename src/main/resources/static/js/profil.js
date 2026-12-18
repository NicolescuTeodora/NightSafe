// Profile page: phone number, emergency contacts and favourite places.

let map;
let geocoder;
let pickedMarker = null;
let pickedPosition = null;

init().catch(e => toast(e.message, "error"));

async function init() {
  const user = await requireLogin();
  $("account").textContent = user.username + " · " + user.email;
  $("phone").value = user.telefon || "";
  if (new URLSearchParams(location.search).has("nou")) $("welcome").classList.remove("hidden");

  $("btnLogout").onclick = logout;
  $("btnSavePhone").onclick = savePhone;
  $("btnAddContact").onclick = addContact;
  $("btnFindAddress").onclick = findAddress;
  $("btnAddFavourite").onclick = addFavourite;
  $("favAddress").addEventListener("keydown", e => { if (e.key === "Enter") findAddress(); });

  loadContacts();
  loadFavourites();

  map = await createMap($("map"), { zoom: 13 });
  const { Geocoder } = await google.maps.importLibrary("geocoding");
  geocoder = new Geocoder();
  map.addListener("click", e => pickPosition({ lat: e.latLng.lat(), lng: e.latLng.lng() }));
}

async function savePhone() {
  try {
    await api("/api/profil/telefon", { method: "PUT", body: { telefon: $("phone").value } });
    toast("Telefon salvat.", "ok");
  } catch (e) {
    toast(e.message, "error");
  }
}

// ---------------------------------------------------------------- contacts

async function loadContacts() {
  const contacts = await api("/api/profil/contacte");
  const list = $("contactList");
  if (contacts.length === 0) {
    list.innerHTML = "<small>Nu ai încă persoane de contact.</small>";
    return;
  }
  list.innerHTML = contacts.map(c => `
    <div class="card">
      <div class="title">${escapeHtml(c.numeContact)}
        <button class="small danger" data-id="${c.id}">Șterge</button></div>
      <small>${escapeHtml(c.telefonContact || "fără telefon")} · ${escapeHtml(c.emailContact || "fără e-mail")}</small>
    </div>`).join("");
  list.querySelectorAll("button[data-id]").forEach(button => {
    button.onclick = () => deleteContact(button.dataset.id);
  });
}

async function addContact() {
  try {
    await api("/api/profil/contacte", {
      method: "POST",
      body: {
        numeContact: $("contactName").value,
        telefonContact: $("contactPhone").value,
        emailContact: $("contactEmail").value
      }
    });
    ["contactName", "contactPhone", "contactEmail"].forEach(id => ($(id).value = ""));
    toast("Contact adăugat.", "ok");
    loadContacts();
  } catch (e) {
    toast(e.message, "error");
  }
}

async function deleteContact(id) {
  await api("/api/profil/contacte/" + id, { method: "DELETE" });
  loadContacts();
}

// ---------------------------------------------------------------- favourite places

async function loadFavourites() {
  const places = await api("/api/profil/favorite");
  const list = $("favouriteList");
  if (places.length === 0) {
    list.innerHTML = "<small>Nu ai încă locuri favorite.</small>";
    return;
  }
  list.innerHTML = places.map(p => `
    <div class="card">
      <div class="title">⭐ ${escapeHtml(p.eticheta)}
        <button class="small danger" data-id="${p.id}">Șterge</button></div>
      <small>${escapeHtml(p.adresa || (p.latitudine.toFixed(5) + ", " + p.longitudine.toFixed(5)))}</small>
    </div>`).join("");
  list.querySelectorAll("button[data-id]").forEach(button => {
    button.onclick = () => deleteFavourite(button.dataset.id);
  });
}

async function findAddress() {
  const address = $("favAddress").value.trim();
  if (!address) return toast("Scrie adresa.", "error");
  try {
    const { results } = await geocoder.geocode({ address, region: "ro" });
    if (!results.length) return toast("Nu am găsit adresa.", "error");
    $("favAddress").value = results[0].formatted_address;
    const location = results[0].geometry.location;
    pickPosition({ lat: location.lat(), lng: location.lng() });
  } catch {
    toast("Nu am găsit adresa (verifică și dacă Geocoding API e activat). Poți alege locul direct pe hartă.", "error", 6000);
  }
}

function pickPosition(position) {
  pickedPosition = position;
  if (pickedMarker) pickedMarker.position = position;
  else pickedMarker = addPin(map, position, { color: "#8b5cf6", glyph: "⭐" });
  map.panTo(position);
  map.setZoom(16);
}

async function addFavourite() {
  if (!pickedPosition) return toast("Caută adresa sau apasă pe hartă ca să alegi locul.", "error");
  try {
    await api("/api/profil/favorite", {
      method: "POST",
      body: {
        eticheta: $("favLabel").value,
        adresa: $("favAddress").value,
        latitudine: pickedPosition.lat,
        longitudine: pickedPosition.lng
      }
    });
    $("favLabel").value = "";
    $("favAddress").value = "";
    pickedPosition = null;
    if (pickedMarker) {
      pickedMarker.map = null;
      pickedMarker = null;
    }
    toast("Loc salvat.", "ok");
    loadFavourites();
  } catch (e) {
    toast(e.message, "error");
  }
}

async function deleteFavourite(id) {
  await api("/api/profil/favorite/" + id, { method: "DELETE" });
  loadFavourites();
}
