
<script setup>
import { ref, nextTick, onMounted } from 'vue'

import PersonenSeite from './components/PersonenSeite.vue'
import AnlaesseSeite from './components/AnlaesseSeite.vue'
import GeschenkideenSeite from './components/GeschenkideenSeite.vue'
import GeschenkeSeite from './components/GeschenkeSeite.vue'
import BenachrichtigungenSeite from './components/BenachrichtigungenSeite.vue'
import GesamtlisteSeite from './components/GesamtlisteSeite.vue'
import LoginSeite from './components/LoginSeite.vue'
import GeteilteGeschenkideenSeite from './components/GeteilteGeschenkideenSeite.vue'

import { kontoAbrufen, abmelden } from './api.js'
import KontoSeite from './components/KontoSeite.vue'

// Öffentliche Freigabelinks

const istGeteilteAnsicht =
  window.location.pathname === '/geteilt' ||
  window.location.pathname.startsWith('/geteilt/')

const freigabeToken =
  window.location.pathname.match(
    /^\/geteilt\/([A-Za-z0-9_-]{22})\/?$/
  )?.[1] || ''

// Authentifizierung

const konto = ref(null)
const anmeldungWirdGeprueft = ref(true)
const authentifizierungsFehler = ref('')
const abmeldungLaeuft = ref(false)
const kontoloeschungLaeuft = ref(false)
const mobilesMenueOffen = ref(false)
const neueGeschenkideeAnforderung = ref(0)

function neueGeschenkideeErfassen() {
  ausgewaehlterEintrag.value = null
  neueGeschenkideeAnforderung.value++
  seiteWechseln('Geschenkideen')
}
function kontoErfolgreichGeloescht() {
  konto.value = null
  aktuelleSeite.value = 'Personen'
  mobilesMenueOffen.value = false
  ausgewaehlterEintrag.value = null
  authentifizierungsFehler.value = ''
  kontoloeschungLaeuft.value = false
}
async function anmeldungPruefen() {
  anmeldungWirdGeprueft.value = true
  authentifizierungsFehler.value = ''

  try {
    konto.value = await kontoAbrufen()
  } catch (error) {
    authentifizierungsFehler.value =
      'Die Verbindung zum Server konnte nicht hergestellt werden.'
  } finally {
    anmeldungWirdGeprueft.value = false
  }
}

function anmeldungErfolgreich(angemeldetesKonto) {
  konto.value = angemeldetesKonto
  authentifizierungsFehler.value = ''
  aktuelleSeite.value = 'Personen'
  mobilesMenueOffen.value = false
  ausgewaehlterEintrag.value = null
}

async function abmeldungDurchfuehren() {
  if (abmeldungLaeuft.value || kontoloeschungLaeuft.value) return

  abmeldungLaeuft.value = true
  authentifizierungsFehler.value = ''

  try {
    await abmelden()

    konto.value = null
    aktuelleSeite.value = 'Personen'
    mobilesMenueOffen.value = false
    ausgewaehlterEintrag.value = null
  } catch (error) {
    authentifizierungsFehler.value =
      'Die Abmeldung ist fehlgeschlagen. Bitte versuche es erneut.'
  } finally {
    abmeldungLaeuft.value = false
  }
}

onMounted(() => {
  if (!istGeteilteAnsicht) {
    anmeldungPruefen()
  }
})

// Navigation

const aktuelleSeite = ref('Personen')

async function seiteWechseln(seite) {
  aktuelleSeite.value = seite
  mobilesMenueOffen.value = false

  await nextTick()

  window.scrollTo({
    top: 0,
    behavior: 'instant'
  })
}

const ausgewaehlterEintrag = ref(null)

function eintragOeffnen(typ, id) {
  ausgewaehlterEintrag.value = {
    typ,
    id
  }

  if (typ === 'idee') {
    aktuelleSeite.value = 'Geschenkideen'
  } else if (typ === 'geschenk') {
    aktuelleSeite.value = 'Geschenke'
  }
}

const seiten = [
  'Personen',
  'Anlässe',
  'Geschenkideen',
  'Geschenke'
]

</script>

<template>
  <GeteilteGeschenkideenSeite
    v-if="istGeteilteAnsicht"
    :token="freigabeToken"
  />

  <div v-else-if="anmeldungWirdGeprueft" class="start-status">
    <p>Anmeldung wird überprüft ...</p>
  </div>

  <div
    v-else-if="!konto && authentifizierungsFehler"
    class="start-status"
  >
    <p role="alert">{{ authentifizierungsFehler }}</p>

    <button @click="anmeldungPruefen">
      Erneut versuchen
    </button>
  </div>

  <LoginSeite
    v-else-if="!konto"
    @angemeldet="anmeldungErfolgreich"
  />

  <div v-else class="app-layout">
    <aside
  class="sidebar"
  :class="{ 'menue-offen': mobilesMenueOffen }"
>
  <div class="sidebar-kopf">
    <h2>🎁 Geschenke-Manager</h2>

    <button
      type="button"
      class="menue-button"
      :aria-expanded="mobilesMenueOffen"
      :aria-label="mobilesMenueOffen
        ? 'Menü schließen'
        : 'Menü öffnen'"
      @click="mobilesMenueOffen = !mobilesMenueOffen"
    >
      {{ mobilesMenueOffen ? '✕' : '☰' }}
    </button>
  </div>

      <nav>
        <button
          v-for="seite in seiten"
          :key="seite"
          @click="seiteWechseln(seite)"
          :class="{ aktiv: aktuelleSeite === seite }"
          :disabled="kontoloeschungLaeuft"
          >
          {{ seite }}
        </button>
        <button
  type="button"
  class="schnellerfassung-button"
  :disabled="kontoloeschungLaeuft"
  @click="neueGeschenkideeErfassen"
>
  + Geschenkidee
</button>
      </nav>

      <div class="konto-bereich">
        <p>Angemeldet als</p>
        <strong>{{ konto.displayName }}</strong>
        <button
  class="abmelden-button"
  :disabled="kontoloeschungLaeuft || abmeldungLaeuft"
  @click="seiteWechseln('Konto')"
>
  Mein Konto
</button>
        <button
          class="abmelden-button"
          :disabled="abmeldungLaeuft || kontoloeschungLaeuft"
          @click="abmeldungDurchfuehren"
        >
          {{ abmeldungLaeuft ? 'Abmeldung läuft ...' : 'Abmelden' }}
        </button>

        <p
          v-if="authentifizierungsFehler"
          class="auth-fehler"
          role="alert"
        >
          {{ authentifizierungsFehler }}
        </p>
      </div>
    </aside>

    <main class="content">
  <GesamtlisteSeite />
<BenachrichtigungenSeite />
      <PersonenSeite
        v-if="aktuelleSeite === 'Personen'"
        @eintrag-oeffnen="eintragOeffnen"
      />

      <AnlaesseSeite
        v-else-if="aktuelleSeite === 'Anlässe'"
      />

      <GeschenkideenSeite
        v-else-if="aktuelleSeite === 'Geschenkideen'"
        :ausgewaehlter-eintrag-id="ausgewaehlterEintrag?.id"
        :neue-idee-anforderung="neueGeschenkideeAnforderung"
      />

      <GeschenkeSeite
        v-else-if="aktuelleSeite === 'Geschenke'"
        :ausgewaehlter-eintrag-id="
          ausgewaehlterEintrag?.typ === 'geschenk'
            ? ausgewaehlterEintrag.id
            : null
        "
      />
      <KontoSeite
  v-else-if="aktuelleSeite === 'Konto'"
  :konto="konto"
  :abmeldung-laeuft="abmeldungLaeuft"
  @abmelden="abmeldungDurchfuehren"
  @konto-geloescht="kontoErfolgreichGeloescht"
  @loeschstatus="kontoloeschungLaeuft = $event"
/>
      <template v-else>
        <h1>{{ aktuelleSeite }}</h1>
        <p>Hier entsteht die Seite für {{ aktuelleSeite }}.</p>
      </template>
    </main>
  </div>
<footer class="rechtliche-links">
  <a href="/impressum">Impressum</a>
  <span>·</span>
  <a href="/datenschutz">Datenschutz</a>
  <span>·</span>
  <a href="/cookies">Cookies</a>
</footer>
</template>

<style scoped>
.app-layout {
  display: flex;
  min-height: 100vh;
}

.sidebar {
  width: 240px;
  padding: 24px;
  background-color: #253047;
  color: white;

  position: sticky;
  top: 0;
  height: 100vh;
  box-sizing: border-box;
  flex-shrink: 0;

  display: flex;
  flex-direction: column;
}

.sidebar nav {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sidebar a {
  color: white;
  text-decoration: none;
}

.content {
  flex: 1;
  padding: 32px;
}

.sidebar nav button {
  background: none;
  border: none;
  color: white;
  text-align: left;
  font: inherit;
  cursor: pointer;
  padding: 8px 0;
}

.sidebar nav button:hover {
  color: #c4b5fd;
}

.sidebar nav button.aktiv {
  background-color: #3d4b66;
  border-radius: 6px;
  padding-left: 12px;
  font-weight: bold;
}

.konto-bereich {
  margin-top: auto;
  padding-top: 24px;
  border-top: 1px solid #3d4b66;
}

.konto-bereich p {
  margin: 0 0 6px;
  font-size: 13px;
}

.abmelden-button {
  display: block;
  width: 100%;
  margin-top: 16px;
  padding: 10px;
  border: 1px solid #64748b;
  border-radius: 6px;
  background: none;
  color: white;
  font: inherit;
  cursor: pointer;
}

.abmelden-button:hover {
  background-color: #3d4b66;
}

.abmelden-button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.konto-bereich .auth-fehler {
  margin-top: 12px;
  color: #fca5a5;
}

.start-status {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
}
/* Responsive Navigation */

.sidebar-kopf {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.menue-button {
  display: none;
}

.content {
  min-width: 0;
}

.sidebar {
  overflow-y: auto;
}

@media screen and (max-width: 900px) {
  .app-layout {
    flex-direction: column;
  }

  .sidebar {
    position: static;
    width: 100%;
    height: auto;
    padding: 12px 16px;
    overflow: visible;
  }

  .sidebar-kopf {
    gap: 12px;
  }

  .sidebar-kopf h2 {
    margin: 0;
    font-size: 18px;
  }

  .menue-button {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 44px;
    height: 44px;
    flex-shrink: 0;
    background: none;
    color: white;
    border: 1px solid #64748b;
    border-radius: 6px;
    font-size: 24px;
    cursor: pointer;
  }

  .sidebar nav,
  .sidebar .konto-bereich {
    display: none;
  }

  .sidebar.menue-offen nav {
    display: flex;
    margin-top: 16px;
    gap: 6px;
  }

  .sidebar.menue-offen .konto-bereich {
    display: block;
    margin-top: 16px;
    padding-top: 16px;
  }

  .sidebar nav button {
    min-height: 44px;
    padding: 10px 12px;
  }

  .content {
    width: 100%;
    padding: 16px;
  }
}
.sidebar nav .schnellerfassung-button {
  margin-top: 16px;
  background: #15803d;
  color: white;
  font-weight: bold;
  text-align: center;
}

.sidebar nav .schnellerfassung-button:hover {
  background: #166534;
}
.rechtliche-links {
  display: flex;
  justify-content: center;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 16px;
  border-top: 1px solid #e2e8f0;
  background-color: #f8fafc;
  color: #64748b;
  font-size: 13px;
}

.rechtliche-links a {
  color: #64748b;
  text-decoration: none;
}

.rechtliche-links a:hover {
  text-decoration: underline;
}
</style>
