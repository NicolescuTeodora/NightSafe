# NightSafe

Aplicație web de navigație pietonală nocturnă și siguranță urbană.
Proiect IS – Nicolescu Teodora-Simina, grupa 30235.

## Tehnologii

| Parte | Tehnologie |
|---|---|
| Limbaj server | Java 21 |
| Framework server | Spring Boot 3.5 (Spring Web, Spring Data JPA, Spring WebSocket, Spring Mail, Spring Scheduling) |
| Acces la date | Hibernate (JPA) |
| Bază de date | PostgreSQL (opțional H2, cu profilul `h2`) |
| Securitate parole | BCrypt (spring-security-crypto) |
| Interfață | HTML5, CSS3, JavaScript (fără framework); PWA (manifest + service worker) pentru iPhone |
| Fereastră desktop | Edge / Chrome în modul aplicație, pornit automat de server |
| Hărți și locuri | Google Maps Platform: Maps JavaScript API, Routes API, Places API (New), Geocoding API |
| Timp real | WebSocket (poziția live pentru însoțitor) |
| E-mail | SMTP prin JavaMailSender |
| Build | Maven |
| IDE | IntelliJ IDEA |

---

## 1. Secretele (parola bazei de date și cheia Google)

Secretele nu stau în cod. Le pui în fișierul `config/secrets.properties`, din rădăcina proiectului. Fișierul e în `.gitignore`, deci nu ajunge pe GitHub:
```
nightsafe.google-maps-key=AIza...
spring.datasource.password=parola_ta_postgres
```
Ai un model în `config/secrets.example.properties`. În loc de fișier poți folosi și variabilele de mediu `GOOGLE_MAPS_KEY` și `DB_PASSWORD`.

## 2. PostgreSQL

1. Instalează PostgreSQL de pe https://www.postgresql.org/download/windows/ (installer-ul include și **pgAdmin**).
2. Creează baza de date: `CREATE DATABASE nightsafe;` (în IntelliJ → panoul Database → Query Console, sau din pgAdmin).
3. Tabelele se creează singure la prima pornire.

### Vizualizarea tabelelor
- **IntelliJ:** panoul **Database** → conexiunea PostgreSQL → `nightsafe → public → tables`, apoi dublu-click pe o tabelă.
  Pentru diagrama cu legăturile dintre tabele: click dreapta pe `public` → **Diagrams → Show Diagram**.
- **pgAdmin:** `nightsafe → Schemas → public → Tables` → click dreapta → **View/Edit Data → All Rows**.

## 3. Cheia Google Maps

În Google Cloud Console activezi **Maps JavaScript API, Routes API, Places API (New), Geocoding API** și creezi o cheie
(APIs & Services → Credentials). Pentru siguranță o restricționezi: la *Websites* adaugi `http://localhost:8080/*`
(și adresa HTTPS de pe telefon), iar la *API restrictions* bifezi doar cele 4 API-uri.

## 4. Pornire pe laptop

Rulezi `ro.nightsafe.NightSafeApplication`. Când serverul e gata, NightSafe **se deschide singur într-o fereastră separată**
(Edge sau Chrome în modul aplicație, fără bara de adrese). Dacă nu vrei fereastra: `nightsafe.desktop-window.enabled=false`;
aplicația rămâne disponibilă la http://localhost:8080.

### Conturi de test
Se creează automat când baza e goală și `nightsafe.demo-data.enabled=true`.

| Utilizator | E-mail | Parolă | Rol |
|---|---|---|---|
| admin | admin@nightsafe.ro | `Admin2026!` | administrator / dispecerat |
| ana | ana@exemplu.ro | `Ana2026!` | pieton (are un contact și 3 locuri favorite) |
| mihai | mihai@exemplu.ro | `Demo2026!` | pieton demo |
| ioana | ioana@exemplu.ro | `Demo2026!` | pieton demo |
| andrei | andrei@exemplu.ro | `Demo2026!` | pieton demo |

Te poți loga cu username-ul sau cu e-mailul. Dacă baza ta a fost creată de o versiune mai veche (cu parolele vechi),
o golești ca să primești conturile noi: `DROP DATABASE nightsafe;` apoi `CREATE DATABASE nightsafe;` (din baza `postgres`).

## 5. Pe iPhone (aplicație instalabilă, fără Mac)

NightSafe este o **PWA**: se instalează din Safari și apare pe ecranul principal cu iconița ei, pe tot ecranul.
iPhone-ul cere **HTTPS** pentru instalare și pentru GPS, așa că pornești un tunel HTTPS gratuit:

1. Pe laptop instalezi Cloudflare Tunnel: `winget install Cloudflare.cloudflared`.
2. Cu aplicația pornită, rulezi `cloudflared tunnel --url http://localhost:8080`. Primești o adresă `https://….trycloudflare.com`.
3. Pui adresa în `config/secrets.properties`: `nightsafe.base-url=https://….trycloudflare.com` și repornești aplicația.
   Adaugi adresa și la restricțiile cheii Google (*Websites*).
4. Pe iPhone deschizi adresa în **Safari** → butonul **Partajează** → **Adaugă pe ecranul principal** → **Adaugă**.
5. Deschizi NightSafe de pe ecranul principal și permiți accesul la locație.

Adresa tunelului se schimbă la fiecare pornire. Limita unei PWA pe iPhone: locația nu se trimite cu ecranul blocat.

## 5b. Online (Render + Neon), fără laptop pornit
- Aplicația: **Render** (Docker, plan Free, Frankfurt), construită automat din GitHub la fiecare `git push`.
- Baza de date: **Neon** (PostgreSQL pe AWS, Frankfurt).
- Variabile pe Render (Environment): `GOOGLE_MAPS_KEY`, `DATABASE_URL`, `DB_USER`, `DB_PASSWORD`,
  `NIGHTSAFE_BASE_URL`, `ADMIN_PASSWORD`, `TZ=Europe/Bucharest`. Setările sunt în `application-cloud.properties`.
- Contul admin online folosește parola din `ADMIN_PASSWORD`, nu `Admin2026!`.
- Planul gratuit adoarme după 15 minute fără trafic; un job pe cron-job.org accesează site-ul la 10 minute.
- În timpul unui Walk With Me aplicația ține ecranul aprins (Wake Lock), pentru că un iPhone blocat nu mai trimite locația.

## 6. Securitate

Analiza completă (ce riscuri are aplicația, unde era vulnerabilă, ce am rezolvat și ce rămâne) este în `docs/SECURITATE.md`.

La prima pornire se adaugă și ~46 de sesizări de pericole (aprobate, în așteptare, respinse). Sunt fictive, cu poziții aproximative.

Un loc nesigur se semnalează fără categorii: scrii pe scurt de ce nu e sigur și alegi locul pe hartă (sau „Unde sunt acum”). După aprobare apare pe hartă cu insigna „Loc nesigur”.

### Locurile sigure reale
Locurile sigure sunt **reale**, luate din Google Places: farmacii, spitale, secții de poliție, benzinării, hoteluri și stații de taxi
din Cluj-Napoca. Prima dată când intri ca **admin**, importul pornește automat (durează ~1 minut). Îl poți reface oricând din
*Locuri sigure → Importă / actualizează din Google*.

Pe harta pietonului fiecare loc are iconița categoriei (💊 farmacie, 🏥 spital, 👮 poliție, ⛽ benzinărie, 🏨 hotel, 🚕 taxi),
colorat dacă e deschis acum și gri dacă e închis. Din listă bifezi ce categorii rămân pe hartă (inițial toate).

Programul este simplificat: un loc e fie non-stop, fie are un singur interval pe zi (cel din ziua importului).
Spitalele, poliția, recepțiile de hotel și stațiile de taxi fără program publicat sunt considerate mereu accesibile.

### Date inițiale: cine semnalează locurile nesigure la lansare?
O aplicație nouă nu are încă utilizatori care să semnaleze. NightSafe pornește cu date din trei surse, toate gestionate de admin
(în pagina de admin, filtrul „sursa” le separă):
1. **OpenStreetMap** (ziua 0): în tab-ul Sesizări, butonul „Importă zonele neluminate” aduce străzile și aleile din Cluj marcate
   `lit=no`, câte un punct la fiecare 200 m. Intră aprobate; un nou import adaugă doar ce e nou.
2. **La înregistrare**: după crearea contului, utilizatorul poate marca pe hartă oricâte locuri pe care le evită noaptea, fiecare
   cu o scurtă explicație (pagina `locuri-nesigure.html`, accesibilă și din Profil). Toate așteaptă aprobarea adminului.
3. **Alerte repetate** (pe termen lung): când în aceeași zonă (150 m) apar cel puțin 2 alerte „Mă simt în pericol” / SOS
   în 30 de zile, se creează automat o propunere de loc nesigur pentru admin.

### Simularea deplasării (pentru prezentare)
Interfața normală nu are opțiuni de test. Pentru a arăta Walk With Me fără să te miști, pune
`nightsafe.simulation.enabled=true` în `application.properties` și repornește: la pornirea deplasării apare
„Simulează deplasarea pe traseu”, iar în timpul ei butonul „Oprește deplasarea simulată” (după 3 minute pe loc vine alerta).

### Walk With Me: „Mă simt în pericol”
În timpul unei deplasări, butonul **⚠ Mă simt în pericol** trimite o alertă persoanei care te urmărește, fără sirena de la SOS.
Poți alege un motiv (de exemplu „Mă urmărește cineva”) sau scrie un mesaj scurt. Însoțitorul primește alerta pe loc pe hartă,
cu sunet, vibrație, notificare de sistem (dacă a activat-o) și un buton pentru a te suna; contactele de urgență primesc și un e-mail
cu poziția ta. Când ești din nou în siguranță, apeși **Sunt bine acum**, iar însoțitorul este anunțat imediat.

### E-mailuri
Fără server SMTP configurat, e-mailurile apar în consola IntelliJ. Pentru trimitere reală, completează secțiunea
`spring.mail.*` din `application.properties` (parola în `config/secrets.properties`) (de exemplu Gmail cu o parolă pentru aplicații).

### Fără PostgreSQL (opțional)
Pornește cu profilul `h2` (**Run → Edit Configurations → Active profiles: `h2`**): baza se salvează în folderul `data/`,
iar tabelele se văd la http://localhost:8080/h2-console.

---

## Structura codului

```
ro.nightsafe
├── NightSafeApplication   punctul de pornire
├── config                 WebSocket, date demo
├── controller             API-ul REST
├── dto                    obiectele JSON schimbate cu interfața
├── exception              răspunsuri de eroare uniforme
├── security               filtre, limite de cereri, blocare login, origini permise
├── model                  entitățile = cele 8 tabele
├── repository             acces la date (Spring Data JPA)
├── service                logica aplicației
├── observer               șablonul Observer pentru Walk With Me
├── util                   calcule geografice
└── websocket              poziția live pentru însoțitor
src/main/resources/static
├── *.html                 paginile: login, index (pieton), urmarire (însoțitor), profil, admin
├── manifest.webmanifest, sw.js, icons/   aplicația instalabilă (PWA)
├── css/style.css
└── js/                    câte un fișier pentru fiecare pagină + common.js
```

### Șablonul de design: Observer (laborator IS)
Pachetul `ro.nightsafe.observer` aplică șablonul **Observer** (GoF) pentru Walk With Me:
- `TripEventSubject` (Subject) ține lista de observatori și îi anunță prin `notifyObservers(e)`;
- `TripObserver` (Observer) e interfața cu metoda `update(e)`;
- `CompanionNotifier`, `EmergencyContactsNotifier`, `TripActivityLogger` (ConcreteObserver) trimit evenimentul
  însoțitorului (WebSocket), contactelor (e-mail) și în jurnal;
- `UnsafeZoneDetector` (ConcreteObserver) propune adminului un loc nesigur unde se repetă alertele. A fost adăugat
  ulterior fără nicio modificare în codul care emite alertele: exact avantajul șablonului.
- `TripEvent` / `TripEventType` reprezintă ce s-a întâmplat, iar `SesiuneService` creează evenimentele.

Diagrama UML de clase este în `docs/observer-uml.png` (sursa: `docs/observer-uml.puml` pentru PlantUML și
`docs/observer-uml.dot` pentru Graphviz). Testul mecanismului este `src/test/java/ro/nightsafe/observer/TripEventSubjectTest.java`.

### SafeRoute
Google (Routes API) propune traseele pe jos. Pentru că pe jos dă adesea un singur traseu, interfața cere în plus 4 trasee ocolitoare
(printr-un punct aflat la stânga / dreapta mijlocului drumului). Serverul (`RutareService`) dă fiecărui traseu un cost în metri:
lungimea + 400 m pentru fiecare loc nesigur aprobat aflat la mai puțin de 50 m + încă 400 m dacă e o zonă neluminată
− 50 m pentru fiecare loc sigur aflat la mai puțin de 100 m (maximum 5). Traseul cu costul cel mai mic este SafeRoute.

### Endpoint-uri
| Metodă | URL | Ce face |
|---|---|---|
| POST | `/api/auth/register`, `/login`, `/logout` · GET `/api/auth/me` | cont |
| GET/POST/DELETE | `/api/profil/contacte`, `/api/profil/favorite` · PUT `/api/profil/telefon` | profil |
| POST | `/api/rute/evaluare` | scorul SafeRoute |
| POST | `/api/sesiuni` · GET `/api/sesiuni/activa` | Walk With Me |
| POST | `/api/sesiuni/{id}/gps`, `/finalizare`, `/anulare` | poziție, final |
| POST | `/api/sesiuni/{id}/pericol`, `/api/sesiuni/{id}/sunt-bine` | „Mă simt în pericol” / „Sunt bine acum” |
| GET | `/api/urmarire/{token}` + WebSocket `/ws/urmarire?token=` | însoțitor |
| GET/POST | `/api/sesizari` | locuri nesigure aprobate / semnalare |
| POST | `/api/sesizari/lot` | locurile marcate la înregistrare |
| GET | `/api/refugii` | locuri sigure |
| POST | `/api/sos` | alertă SOS |
| * | `/api/admin/sesizari`, `/api/admin/sesizari/import-osm`, `/api/admin/refugii`, `/api/admin/refugii/import`, `/api/admin/alerte` | administrare |

### Diferențe față de documentația inițială
- Hărțile, traseele și locurile vin din **Google Maps Platform**, nu din OpenStreetMap.
- Interfața este HTML/CSS/JavaScript simplu, nu React.
- Coloana `timestamp` din `puncte_gps_traseu` se numește `marcaj_timp` (TIMESTAMP e cuvânt rezervat în SQL).
- Coloane în plus: `rol` (utilizatori), `nume_destinatie` și `traseu` (sesiuni), `ora_deschidere`, `ora_inchidere`
  și `google_place_id` (puncte_refugiu), `mesaj` și `rezolvata` (alerte_sos); tipul de loc `SPITAL`; tipul de alertă
  `PERICOL_RAPORTAT`; starea `ANULAT` pentru sesiuni.

Fișierele OCSF de la laborator (`ocsf`, `client`, `common`, `EchoServer`, `ClientConsole`) au rămas neschimbate.
