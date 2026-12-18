# NightSafe – analiza de securitate

NightSafe lucrează cu date sensibile: unde se află o persoană noaptea, numerele de telefon ale apropiaților și alertele de pericol.
Analiza pornește de la trei întrebări: **ce poate fi furat**, **cine poate abuza aplicația** și **ce se întâmplă dacă un serviciu cade**.

## Întrebările de la care am pornit

1. Poate cineva să afle unde se află un pieton fără acordul lui?
2. Poate cineva să intre în contul altei persoane (ghicind parola, furând sesiunea)?
3. Poate un site străin să trimită cereri în numele unui utilizator logat (CSRF)?
4. Poate un utilizator să vadă sau să modifice datele altui utilizator (IDOR)?
5. Poate cineva să injecteze cod în pagini (XSS) sau în baza de date (SQL injection)?
6. Poate cineva să blocheze aplicația sau să trimită spam (alerte false, sesizări, conturi)?
7. Unde stau secretele (parola bazei de date, cheia Google) și cine le poate vedea?
8. Cât timp păstrăm pozițiile GPS și ce se întâmplă cu un link de urmărire uitat?

## Puncte slabe găsite și ce am făcut

| Risc | Unde era vulnerabilă aplicația | Ce am făcut |
|---|---|---|
| Secrete în cod | Cheia Google și parola PostgreSQL erau scrise în `application.properties`, deci ajungeau pe GitHub odată cu codul. | Secretele stau acum în `config/secrets.properties` (în `.gitignore`) sau în variabile de mediu. Codul are doar `config/secrets.example.properties`. |
| Parole slabe | Conturile demo aveau parole ca `admin123`; orice parolă de 6 caractere era acceptată. | Parole noi de minimum 8 caractere, cu litere și cifre. Hash BCrypt cu cost 12. Datele demo se creează doar cu `nightsafe.demo-data.enabled=true`. |
| Parole afișate în interfață | Pagina de login afișa conturile de test și parolele lor. | Am scos textul din pagină. Conturile sunt doar în README. |
| Ghicirea parolei (brute force) | Login-ul accepta încercări nelimitate. | După 5 parole greșite pentru același cont și aceeași adresă IP, login-ul se blochează 5 minute. Mesajul de eroare e același pentru cont inexistent și pentru parolă greșită, iar verificarea durează la fel. |
| Furtul sesiunii (session fixation) | Login-ul folosea aceeași sesiune ca înainte de autentificare. | La fiecare login se creează o sesiune nouă. Cookie-ul e `HttpOnly`, `SameSite=Lax`, `Secure` pe HTTPS, cu expirare după 30 de minute de inactivitate. |
| CSRF | Orice site putea trimite cereri `POST` către API. | Filtrul `ApiProtectionFilter` respinge cererile care modifică date și vin de pe alte origini. Cookie-ul `SameSite` blochează și el aceste cereri. |
| WebSocket deschis tuturor | Conexiunea de urmărire accepta orice origine (`*`) și orice token. | Sunt acceptate doar originile aplicației și doar token-uri ale unor deplasări active. |
| Link de urmărire uitat | Un link rămânea valabil la nesfârșit dacă pietonul nu închidea deplasarea. | Deplasările rămase deschise la peste 2 ore după ora estimată se închid automat, iar link-ul expiră. Token-ul are 256 de biți, deci nu poate fi ghicit. |
| Date personale păstrate prea mult | Pozițiile GPS rămâneau pentru totdeauna. | Pozițiile deplasărilor încheiate de peste 30 de zile se șterg automat în fiecare noapte. |
| Spam și abuz | Fără limite pentru alerte, sesizări, conturi noi sau poziții GPS. | Limite pe utilizator și pe IP: 5 conturi/oră, 10 sesizări/oră, 5 SOS sau „Mă simt în pericol” la 10 minute, 20 de deplasări/oră, 120 de poziții/minut. Peste limită, serverul răspunde cu 429. |
| Date invalide sau uriașe | Textele și coordonatele nu erau verificate pe server; un traseu putea avea oricâte puncte. | Clasa `Validation` verifică pe server lungimi, e-mail, telefon, username, parolă, coordonate și numărul de puncte. Cererile mai mari de 1 MB sunt respinse. Pot exista cel mult 10 contacte și 20 de locuri favorite. |
| XSS | Paginile construiesc HTML din date introduse de utilizatori. | Tot textul trece prin `escapeHtml`. Antetul `Content-Security-Policy` permite doar scripturile aplicației și pe cele de la Google Maps. Nu există scripturi inline. |
| Clickjacking și alte atacuri din browser | Lipseau antetele de securitate. | `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy` și `Permissions-Policy`. Pe HTTPS se adaugă și `Strict-Transport-Security`. |
| Acces la datele altora (IDOR) | Verificat: deplasările, contactele și favoritele sunt verificate după proprietar, iar adminul e verificat pe server. | Am păstrat verificările. Endpoint-ul public de sesizări nu arată cine a raportat. |
| SQL injection | Verificat: accesul la date e făcut prin JPA, cu parametri. | Nicio interogare nu e construită din text introdus de utilizator. |
| Erori care dezvăluie detalii | — | Răspunsurile de eroare au un format unic și nu conțin stack trace. |

## Ce mai rămâne de făcut pentru o lansare reală

- **HTTPS peste tot**, cu un certificat real (acum se folosește un tunel Cloudflare pentru telefon), și `COOKIE_SECURE=true`.
- **Restricționarea cheii Google:** în Google Cloud, la *Application restrictions* se adaugă doar adresele aplicației, iar la *API restrictions* doar cele 4 API-uri. Cheia apare oricum în browser, deci restricțiile sunt singura protecție.
- **Verificarea adresei de e-mail** la crearea contului și resetarea parolei prin e-mail.
- **Limitele de cereri** sunt ținute acum în memorie. Cu mai multe servere, ar trebui mutate într-un loc comun (de exemplu Redis).
- **Contul de administrator** cu autentificare în doi pași (2FA) și un jurnal al acțiunilor lui.
- **Actualizarea dependențelor** (Spring Boot, driverul PostgreSQL) și o scanare automată, de exemplu OWASP Dependency-Check.
- **Consimțământul GDPR** la crearea contului, pentru localizare și pentru datele persoanelor de contact.

## Verificarea finală (decembrie 2026)
- Încercările greșite de login expiră după 15 minute, iar lista lor se curăță automat (nu mai crește la infinit).
- Conexiunile WebSocket ale însoțitorului se închid când drumul se termină; intrările goale sunt șterse.
- Două înregistrări simultane cu același username/e-mail primesc 409 („există deja”), nu 500.
- Pe server: secretele sunt variabile de mediu Render; parola contului admin online vine din `ADMIN_PASSWORD`.
- Fusul orar al serverului este setat (`TZ=Europe/Bucharest`), altfel orele din e-mailuri și din aplicație erau cu 2 ore în urmă.
