# NightSafe

**Night-time pedestrian safety web app** – suggests safer walking routes at night and lets a trusted person follow your way home in real time, with automatic alerts when something goes wrong.

🌐 **Live demo:** https://nightsafe-teo.onrender.com
*(free hosting – the first load can take up to a minute)*

🇷🇴 Documentația completă în română: [README.ro.md](README.ro.md)

University project (Software Engineering, Technical University of Cluj-Napoca, 2026) – idea, features and architecture by Teodora-Simina Nicolescu, built with AI-assisted development (Claude).

---

## Features

- **SafeRoute** – compares alternative walking routes from the Google Routes API and picks the safest one, based on approved hazard reports, unlit streets and nearby safe places.
- **Walk With Me** – live trip sharing over WebSocket. A companion follows your position on a map and is alerted automatically on a prolonged stop or late arrival.
- **"I feel unsafe" and SOS** – instant alerts to the companion (sound, vibration, notification) and e-mails with your position to emergency contacts.
- **Real safe places** – 24/7 pharmacies, hospitals, police stations, petrol stations, hotels and taxi ranks in Cluj-Napoca, imported from Google Places, shown as open or closed right now.
- **Hazard reports** – users mark unsafe places on the map; an admin approves them. Unlit streets are imported from OpenStreetMap, and repeated alerts in the same area automatically create a proposal for the admin.
- **Admin panel** – moderation of reports, safe places and alerts.
- **Installable on iPhone** as a Progressive Web App (PWA), and as a desktop window on a laptop.

## Tech stack

| Area | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, WebSocket, Mail, Scheduling) |
| Data | PostgreSQL, Hibernate / JPA (H2 for local development) |
| Frontend | HTML5, CSS3, vanilla JavaScript, PWA (manifest + service worker) |
| Maps | Google Maps Platform: Maps JavaScript, Routes, Places (New), Geocoding APIs |
| Real time | WebSocket |
| Security | BCrypt, CSRF protection, rate limiting, login lockout, Content Security Policy |
| Deployment | Docker on Render, Neon (serverless PostgreSQL), redeployed on every `git push` |
| Build | Maven |

## Architecture

Layered Spring Boot backend exposing a REST API (20+ endpoints) over an 8-table relational schema.

```
ro.nightsafe
├── controller   REST API
├── service      business logic (SafeRoute scoring, trips, alerts)
├── repository   data access (Spring Data JPA)
├── model        JPA entities (8 tables)
├── dto          JSON objects exchanged with the frontend
├── security     filters, rate limiting, login lockout, allowed origins
├── observer     Observer pattern for Walk With Me events
├── websocket    live position for the companion
└── util         geographic calculations
```

### Observer pattern
Every trip event (alert, SOS, "I'm fine now") goes through a `TripEventSubject` that notifies its observers: the companion (WebSocket), emergency contacts (e-mail), the activity log and an `UnsafeZoneDetector`. The detector was added later **without changing the code that emits alerts** – the main benefit of the pattern. Covered by a JUnit test; UML diagram in [`docs/observer-uml.png`](docs/observer-uml.png).

### SafeRoute scoring
Each candidate route gets a cost in metres:

```
cost = length
     + 400 m for each approved unsafe place within 50 m (+400 m more if it is an unlit area)
     − 50 m for each safe place within 100 m (at most 5)
```

The route with the lowest cost is the SafeRoute. Because Google often returns a single walking route, the app also requests four detour routes through points to the left and right of the midpoint.

## Run locally

1. Install PostgreSQL and create the database: `CREATE DATABASE nightsafe;` (tables are created on first start).
2. Copy `config/secrets.example.properties` to `config/secrets.properties` and add your Google Maps key and database password (or set the `GOOGLE_MAPS_KEY` and `DB_PASSWORD` environment variables).
3. Run `ro.nightsafe.NightSafeApplication` and open http://localhost:8080.

No PostgreSQL? Start with the `h2` Spring profile.