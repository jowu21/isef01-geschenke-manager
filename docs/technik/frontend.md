# Technische Dokumentation: Frontend

*Inhalt: Rolle Frontend (Fassung vom 03.12.2026, Word-Dokument „Technische Dokumentation 1“). Wortlaut unverändert,
nur ins Markdown-Format übertragen durch Backend mit Unterstützung von Claude Code (Anthropic).*

Den Backend-Teil der technischen Dokumentation beschreibt [backend.md](backend.md).

## 1. Technologien und Systemkontext

Das Frontend des Geschenke-Managers wurde als komponentenbasierte Webanwendung mit Vue.js 3 entwickelt. Die Anwendung wird im Webbrowser ausgeführt und stellt die grafische Benutzeroberfläche für die Interaktion mit dem Backend bereit.

### 1.1 Verwendete Technologien

| Technologie | Verwendungszweck |
| --- | --- |
| Vue.js 3 | Komponentenbasierte Entwicklung und reaktive Darstellung der Benutzeroberfläche |
| Vite | Entwicklungsumgebung und Erstellung des produktiven Frontend-Builds |
| JavaScript | Implementierung der Anwendungslogik und API-Kommunikation |
| HTML | Strukturierung der Benutzeroberfläche und Formulare |
| CSS | Gestaltung der Benutzeroberfläche und Anpassung an unterschiedliche Bildschirmgrößen |
| npm | Verwaltung der Projektabhängigkeiten und Ausführung von Entwicklungs- und Build-Befehlen |
| Git und GitHub | Versionsverwaltung und Zusammenarbeit innerhalb des Projektteams |

### 1.2 Einordnung in die Systemarchitektur

Die Anwendung basiert auf einer Trennung zwischen Frontend und Backend. Das Frontend übernimmt die Darstellung der Benutzeroberfläche, die Verarbeitung von Benutzereingaben sowie die Kommunikation mit dem Backend über eine REST-API.

Die dauerhafte Speicherung der Anwendungsdaten und die serverseitige Verarbeitung der Geschäftslogik erfolgen im Backend. Das Frontend greift nicht direkt auf die Datenbank zu.

Durch diese Trennung können Frontend und Backend unabhängig voneinander entwickelt werden. Die gemeinsame OpenAPI-Spezifikation bildet dabei die Grundlage für die Abstimmung der Schnittstellen zwischen beiden Systembestandteilen.

### 1.3 Verteilung und Bereitstellung

Das Frontend wird mithilfe von Vite für den Produktivbetrieb erstellt und auf dem Projektserver bereitgestellt. Der Zugriff auf die Anwendung erfolgt über einen Webbrowser. Die Kommunikation mit dem Backend findet über die bereitgestellte REST-Schnittstelle statt. Eine lokale Installation durch die Anwender ist nicht erforderlich.

## 2. Frontend-Architektur und Komponenten

### 2.1 Projektstruktur

Das Frontend ist modular aufgebaut. Die Trennung zwischen zentraler Anwendungssteuerung, funktionsbezogenen Seitenkomponenten und wiederverwendbaren Komponenten unterstützt die Wartbarkeit und Erweiterbarkeit der Anwendung.

Die wesentlichen Bestandteile befinden sich im Verzeichnis `frontend/src`:

| Datei bzw. Verzeichnis | Funktion |
| --- | --- |
| `main.js` | Initialisierung und Einbindung der Vue-Anwendung |
| `App.vue` | Zentrale Anwendungssteuerung, Navigation und Verwaltung des Anmeldestatus |
| `api.js` | Gemeinsame Funktionen zur Kommunikation mit der Backend-API |
| `style.css` | Globale Gestaltung und responsive Layoutanpassungen |
| `components/` | Funktionsbezogene und wiederverwendbare Vue-Komponenten |

### 2.2 Komponentenstruktur

Die zentrale Komponente `App.vue` steuert anhand des Anmeldestatus und des ausgewählten Navigationsbereichs, welche Seitenkomponenten dargestellt werden.

Die einzelnen Funktionsbereiche sind in eigenständige Vue-Komponenten unterteilt:

| Komponente | Verantwortungsbereich |
| --- | --- |
| `LoginSeite.vue` | Anmeldung |
| `PersonenSeite.vue` | Personenverwaltung und Geschenkideen-Vorschläge |
| `AnlaesseSeite.vue` | Anlassverwaltung |
| `GeschenkideenSeite.vue` | Erfassung und Verwaltung von Geschenkideen |
| `GeschenkeSeite.vue` | Geschenk- und Aufgabenverwaltung |
| `BenachrichtigungenSeite.vue` | Darstellung und Verwaltung von Benachrichtigungen |
| `GesamtlisteSeite.vue` | Personenübergreifende Gesamtübersicht |
| `GeteilteGeschenkideenSeite.vue` | Öffentliche Darstellung freigegebener Geschenkideen |
| `KontoSeite.vue` | Benutzerkontoverwaltung |

Funktionsübergreifend benötigte Elemente wurden in wiederverwendbare Komponenten ausgelagert. Hierzu zählen `TagAuswahl.vue` zur Auswahl von Tags, `ReaktionsAuswahl.vue` zur Sternebewertung und `TeilenDialog.vue` zur Erstellung von Freigabelinks. Dadurch werden redundante Implementierungen reduziert und einheitliche Bedienungselemente gewährleistet.

### 2.3 Zustandsverwaltung und Navigation

Die Komponenten verwenden die Composition API von Vue mit der Syntax `script setup`. Reaktive Zustände werden mithilfe von `ref` verwaltet, während `computed` zur Berechnung abgeleiteter Werte eingesetzt wird. Über `onMounted` werden unter anderem benötigte Daten beim Laden von Komponenten abgerufen.

Der Datenaustausch zwischen übergeordneten und untergeordneten Komponenten erfolgt über Props und Events. Formulareingaben werden unter anderem mittels `v-model` mit den jeweiligen Zuständen verknüpft.

Die interne Navigation erfolgt über einen reaktiven Zustand in `App.vue` und die bedingte Darstellung der jeweiligen Seitenkomponenten. Auf eine zusätzliche Routing-Bibliothek wird verzichtet. Öffentliche Freigabelinks werden anhand des URL-Pfades erkannt und unabhängig vom Anmeldestatus dargestellt.

## 3. API-Anbindung und Fehlerbehandlung

### 3.1 Kommunikation mit dem Backend

Die Kommunikation zwischen Frontend und Backend erfolgt asynchron über eine REST-API mithilfe der JavaScript Fetch API. Die Basisadresse der Schnittstelle lautet standardmäßig `/api/v1` und kann über die Umgebungsvariable `VITE_API_BASE_URL` konfiguriert werden.

Für die Kommunikation werden folgende HTTP-Methoden verwendet:

| Methode | Verwendungszweck |
| --- | --- |
| GET | Abrufen vorhandener Daten |
| POST | Erstellen neuer Einträge und Ausführen von Aktionen |
| PUT | Aktualisieren vorhandener Einträge |
| DELETE | Löschen vorhandener Einträge |

Der Datenaustausch erfolgt überwiegend im JSON-Format. Für das Hochladen von Bildern wird FormData verwendet.

### 3.2 Zentrale API-Funktionen

Die Datei `api.js` stellt gemeinsame Funktionen für die Authentifizierung und schreibende API-Anfragen bereit. Die Funktion `apiSchreiben()` bündelt die wiederkehrenden Schritte beim Erstellen, Aktualisieren und Löschen von Daten.

Lesezugriffe erfolgen in den jeweiligen Seitenkomponenten. Die empfangenen Daten werden mithilfe komponentenspezifischer Funktionen in die für die Benutzeroberfläche benötigten Strukturen überführt.

Beispielsweise werden die vom Backend gelieferten Geschenke anhand ihres Status den entsprechenden Geschenkkategorien zugeordnet. Die dauerhafte Datenhaltung erfolgt ausschließlich im Backend.

### 3.3 Fehlerbehandlung und Eingabevalidierung

Vor dem Absenden von Formularen werden Benutzereingaben im Frontend auf Vollständigkeit und zulässige Formate geprüft. Hierzu zählen beispielsweise Pflichtfelder, Datumsangaben und Dateigrößen.

Die API-Antworten werden anhand ihrer HTTP-Statuscodes ausgewertet. Das Backend stellt Fehlermeldungen in einem definierten JSON-Format mit Fehlercodes und gegebenenfalls feldbezogenen Informationen bereit.

Fehler werden innerhalb der Komponenten abgefangen und durch entsprechende Hinweise in der Benutzeroberfläche dargestellt. Bei fehlenden Pflichtangaben oder ungültigen Datumseingaben erfolgt die Rückmeldung über einen Dialog im Browser. Technische Fehlerinformationen können zusätzlich über die Browserkonsole ausgegeben werden.

Während laufender API-Anfragen werden relevante Bedienelemente deaktiviert, um unbeabsichtigte Mehrfachausführungen zu vermeiden. Nach erfolgreichen Änderungen werden die betroffenen Daten aktualisiert und reaktiv in der Benutzeroberfläche dargestellt.

Die serverseitige Validierung bleibt unabhängig von den Prüfungen im Frontend maßgeblich.

## 4. Querschnittsthemen

### 4.1 Authentifizierung und Sicherheit

Die Authentifizierung erfolgt sitzungsbasiert über das Backend. Nach erfolgreicher Anmeldung wird die Sitzung mithilfe eines Cookies verwaltet. Das Frontend berücksichtigt den Anmeldestatus bei der Darstellung der Benutzeroberfläche und der verfügbaren Funktionsbereiche.

Zum Schutz vor Cross-Site Request Forgery (CSRF) wird bei schreibenden API-Anfragen der aktuelle CSRF-Token über den HTTP-Header `X-XSRF-TOKEN` übermittelt.

Öffentlich freigegebene Geschenkideen können unabhängig von einer Anmeldung aufgerufen werden. Die Darstellung beschränkt sich auf die vom Backend für die Freigabe bereitgestellten Informationen. Die serverseitige Zugriffskontrolle bleibt dabei maßgeblich.

Bei der öffentlichen Freigabe von Geschenkideen werden die Namen der zugehörigen Personen durch neutrale Bezeichnungen ersetzt. Die freigegebene Ansicht ermöglicht ausschließlich das Betrachten der bereitgestellten Geschenkideen.

### 4.2 Benachrichtigungen

Die Erstellung der Benachrichtigungen erfolgt serverseitig. Das Frontend ruft die vorhandenen Benachrichtigungen sowie die Anzahl ungelesener Einträge über die REST-API ab.

Die Benutzeroberfläche stellt bevorstehende Anlässe chronologisch dar und visualisiert den jeweiligen Stand der Geschenkvorbereitung. Über eine entsprechende API-Anfrage können Benachrichtigungen als gelesen markiert werden.

### 4.3 Responsive Gestaltung

Die Benutzeroberfläche wurde für unterschiedliche Bildschirmgrößen konzipiert. Mithilfe von CSS-Media-Queries werden Navigation, Formulare und weitere Layoutbestandteile an die verfügbare Bildschirmbreite angepasst.

Auf kleineren Endgeräten kann das Navigationsmenü ein- und ausgeklappt werden. Flexible Layoutstrukturen unterstützen die Nutzung der Anwendung auf Desktop-Computern, Tablets und Smartphones.
