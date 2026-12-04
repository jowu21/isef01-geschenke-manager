
<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { API_BASIS_URL, apiSchreiben } from '../api.js'

const fensterOffen = ref(false)
const glocke = ref(null)

const benachrichtigungen = ref([])
const ungeleseneAnzahl = ref(null)

const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)

const lesenLaeuft = ref(false)
const lesenFehler = ref('')

// API-Anbindung

async function ungeleseneAnzahlLaden() {
  try {
    const response = await fetch(
      `${API_BASIS_URL}/notifications/unread-count`,
      {
        credentials: 'include'
      }
    )

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const daten = await response.json()

    if (!Number.isInteger(daten.count) || daten.count < 0) {
      throw new Error('Ungültiges Antwortformat')
    }

    ungeleseneAnzahl.value = daten.count
  } catch (fehler) {
    ungeleseneAnzahl.value = apiDatenGeladen.value
      ? benachrichtigungen.value.filter(
          eintrag => eintrag.read === false
        ).length
      : null

    console.error(
      'Fehler beim Laden des Benachrichtigungszählers:',
      fehler
    )
  }
}

async function benachrichtigungenLaden() {
  if (apiLaedt.value || lesenLaeuft.value) return

  apiLaedt.value = true
  apiFehler.value = ''
  lesenFehler.value = ''
  apiDatenGeladen.value = false

  try {
    const response = await fetch(
      `${API_BASIS_URL}/notifications`,
      {
        credentials: 'include'
      }
    )

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const daten = await response.json()

    if (!Array.isArray(daten.items)) {
      throw new Error('Ungültiges Antwortformat')
    }

    benachrichtigungen.value = [...daten.items].sort(
  (a, b) => a.occasionDate.localeCompare(b.occasionDate)
)
    apiDatenGeladen.value = true
  } catch (fehler) {
    benachrichtigungen.value = []

    apiFehler.value =
      'Die Benachrichtigungen konnten nicht geladen werden.'

    console.error(
      'Fehler beim Laden der Benachrichtigungen:',
      fehler
    )
  } finally {
    await ungeleseneAnzahlLaden()
    apiLaedt.value = false
  }
}

async function alsGelesenMarkieren(benachrichtigung) {
  if (
    apiLaedt.value ||
    lesenLaeuft.value ||
    benachrichtigung.read
  ) return

  lesenLaeuft.value = true
  lesenFehler.value = ''

  try {
    await apiSchreiben(
      `/notifications/${benachrichtigung.id}/read`,
      'POST'
    )

    benachrichtigung.read = true

    await ungeleseneAnzahlLaden()
  } catch (fehler) {
    lesenFehler.value =
      'Die Benachrichtigung konnte nicht als gelesen markiert werden.'

    console.error(
      'Fehler beim Markieren der Benachrichtigung:',
      fehler
    )
  } finally {
    lesenLaeuft.value = false
  }
}

// Benachrichtigungsfenster

function fensterUmschalten() {
  fensterOffen.value = !fensterOffen.value

  if (fensterOffen.value) {
    benachrichtigungenLaden()
  }
}

async function fensterSchliessen() {
  fensterOffen.value = false

  await nextTick()
  glocke.value?.focus()
}

// Darstellung

function datumFormatieren(datum) {
  if (!datum) return '–'

  return new Date(
    `${datum}T12:00:00`
  ).toLocaleDateString('de-DE')
}

function benachrichtigungsTitel(benachrichtigung) {
  if (benachrichtigung.type === 'BIRTHDAY') {
    const name = benachrichtigung.entries[0]?.personName

    return name
      ? `🎂 Geburtstag: ${name}`
      : '🎂 Bevorstehender Geburtstag'
  }

  if (benachrichtigung.type === 'CHRISTMAS_WEEKLY') {
    return '🎄 Weihnachtsübersicht'
  }

  return benachrichtigung.occasionName
}

function verbleibendeTage(datum) {
  const heute = new Date().toLocaleDateString('sv-SE')

  const tage = Math.round(
    (Date.parse(datum) - Date.parse(heute)) / 86400000
  )

  if (tage === 0) return 'heute'
  if (tage === 1) return 'morgen'
  if (tage < 0) return `vor ${Math.abs(tage)} Tagen`

  return `in ${tage} Tagen`
}

function statusBezeichnung(status) {
  const bezeichnungen = {
    NONE: 'Keine Idee',
    IDEA: 'Geschenkidee',
    IN_PROGRESS: 'In Arbeit',
    READY: 'Fertig',
    GIVEN: 'Verschenkt'
  }

  return bezeichnungen[status] || 'Unbekannt'
}

onMounted(benachrichtigungenLaden)
</script>

<template>
  <div
    class="benachrichtigungsbereich"
    @keydown.esc="fensterSchliessen"
  >
    <button
      ref="glocke"
      type="button"
      class="glocke"
      :aria-label="
        ungeleseneAnzahl === null
          ? 'Benachrichtigungen'
          : `Benachrichtigungen, ${ungeleseneAnzahl} ungelesen`
      "
      :aria-expanded="fensterOffen"
      aria-controls="benachrichtigungsfenster"
      @click="fensterUmschalten"
    >
      🔔

      <span
        v-if="ungeleseneAnzahl > 0"
        class="ungelesen-zaehler"
        aria-hidden="true"
      >
        {{ ungeleseneAnzahl > 99 ? '99+' : ungeleseneAnzahl }}
      </span>
    </button>

    <section
      v-show="fensterOffen"
      id="benachrichtigungsfenster"
      class="benachrichtigungsfenster"
      aria-labelledby="benachrichtigungs-titel"
    >
      <div class="fenster-kopf">
        <h2 id="benachrichtigungs-titel">
          Benachrichtigungen
        </h2>

        <button
          type="button"
          class="schliessen"
          aria-label="Benachrichtigungen schließen"
          @click="fensterSchliessen"
        >
          ✕
        </button>
      </div>

      <p v-if="apiLaedt">
        Benachrichtigungen werden geladen ...
      </p>

      <div v-else-if="apiFehler" class="api-fehler">
        <p role="alert">{{ apiFehler }}</p>

        <button
          type="button"
          @click="benachrichtigungenLaden"
        >
          Erneut versuchen
        </button>
      </div>

      <template v-else-if="apiDatenGeladen">
        <p
          v-if="lesenFehler"
          class="api-fehler"
          role="alert"
        >
          {{ lesenFehler }}
        </p>

        <p v-if="benachrichtigungen.length === 0">
          Aktuell liegen keine Benachrichtigungen vor.
        </p>

        <article
          v-for="benachrichtigung in benachrichtigungen"
          :key="benachrichtigung.id"
          class="benachrichtigung"
          :class="{ ungelesen: benachrichtigung.read === false }"
        >
          <details :open="benachrichtigungen.length < 3">
  <summary class="benachrichtigung-zusammenfassung">
    <div class="benachrichtigung-kopf">
      <h3>
        {{ benachrichtigungsTitel(benachrichtigung) }}
      </h3>

      <span
        v-if="benachrichtigung.read === false"
        class="neu-kennzeichnung"
      >
        Neu
      </span>
    </div>

    <div class="termin">
      am {{ datumFormatieren(benachrichtigung.occasionDate) }}
      · {{ verbleibendeTage(benachrichtigung.occasionDate) }}

      <span
        v-if="benachrichtigung.entries.length === 1"
        class="status"
        :class="'status-' + benachrichtigung.entries[0].bestState"
      >
        {{ statusBezeichnung(
          benachrichtigung.entries[0].bestState
        ) }}
      </span>
    </div>
  </summary>

  <div
    v-for="person in benachrichtigung.entries"
    :key="person.personId"
    class="person-eintrag"
  >
    <div class="person-kopf">
      <strong>{{ person.personName }}</strong>

      <span
        class="status"
        :class="'status-' + person.bestState"
      >
        {{ statusBezeichnung(person.bestState) }}
      </span>
    </div>

    <p
      v-if="person.gifts.length === 0"
      class="keine-eintraege"
    >
      Keine Einträge vorhanden.
    </p>

    <ul v-else class="geschenk-liste">
      <li
        v-for="geschenk in person.gifts"
        :key="geschenk.id"
      >
        <div class="geschenk-eintrag">
          <span>{{ geschenk.title }}</span>

          <span
            class="status"
            :class="'status-' + geschenk.status"
          >
            {{ statusBezeichnung(geschenk.status) }}
          </span>
        </div>

        <small v-if="geschenk.occasionName">
          Anlass: {{ geschenk.occasionName }}
        </small>
      </li>
    </ul>
  </div>
</details>

          <button
            v-if="benachrichtigung.read === false"
            type="button"
            class="gelesen-button"
            :disabled="apiLaedt || lesenLaeuft"
            @click="alsGelesenMarkieren(benachrichtigung)"
          >
            ✓ Als gelesen markieren
          </button>

          <p
            v-else-if="benachrichtigung.read === true"
            class="gelesen-hinweis"
          >
            ✓ Gelesen
          </p>
        </article>
      </template>
    </section>
  </div>
</template>

<style scoped>
.benachrichtigungsbereich {
  position: fixed;
  top: 20px;
  right: 24px;
  z-index: 100;
}

.glocke {
  width: 44px;
  height: 44px;
  border: 1px solid #d1d5db;
  border-radius: 50%;
  background-color: white;
  font-size: 22px;
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.1);
}

.glocke:hover {
  background-color: #f1f5f9;
}

.benachrichtigungsfenster {
  position: absolute;
  top: 56px;
  right: 0;
  width: 420px;
  max-width: calc(100vw - 48px);
  max-height: calc(100vh - 100px);
  overflow-y: auto;
  box-sizing: border-box;
  padding: 20px;
  background-color: white;
  color: #253047;
  border: 1px solid #d1d5db;
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.15);
}

.fenster-kopf {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e5e7eb;
}

.fenster-kopf h2 {
  margin: 0;
  font-size: 18px;
}

.schliessen {
  border: none;
  background: none;
  font-size: 18px;
  cursor: pointer;
}

.benachrichtigung {
  border-bottom: 1px solid #e5e7eb;
  padding: 16px 0;
}

.benachrichtigung:last-child {
  border-bottom: none;
}

.benachrichtigung h3 {
  margin: 0;
  font-size: 16px;
}

.termin {
  font-size: 13px;
  color: #64748b;
}

.person-eintrag {
  margin-top: 16px;
}

.person-kopf,
.geschenk-eintrag {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.geschenk-liste {
  list-style: none;
  padding: 0;
}

.geschenk-liste li {
  background-color: #f8fafc;
  border-radius: 6px;
  padding: 10px;
  margin-top: 8px;
  font-size: 14px;
}

.geschenk-liste small,
.keine-eintraege {
  color: #64748b;
  font-size: 13px;
}

.status {
  display: inline-block;
  padding: 4px 8px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: bold;
}

.status-NONE {
  background-color: #fee2e2;
  color: #991b1b;
}

.status-IDEA {
  background-color: #e0e7ff;
  color: #3730a3;
}

.status-IN_PROGRESS {
  background-color: #fef3c7;
  color: #92400e;
}

.status-READY {
  background-color: #dcfce7;
  color: #166534;
}

.status-GIVEN {
  background-color: #e2e8f0;
  color: #475569;
}

.api-fehler {
  background-color: #fef2f2;
  color: #991b1b;
  padding: 12px;
  margin-top: 16px;
  border-radius: 6px;
}

.api-fehler button {
  cursor: pointer;
}
.glocke {
  position: relative;
}

.ungelesen-zaehler {
  position: absolute;
  top: -5px;
  right: -6px;
  min-width: 20px;
  height: 20px;
  padding: 0 4px;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background-color: #dc2626;
  color: white;
  font-size: 11px;
  font-weight: bold;
}

.benachrichtigung.ungelesen {
  background-color: #eff6ff;
  border: 1px solid #bfdbfe;
  border-radius: 8px;
  padding: 12px;
  margin-top: 12px;
}

.benachrichtigung-kopf {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.neu-kennzeichnung {
  background-color: #dbeafe;
  color: #1d4ed8;
  padding: 4px 8px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: bold;
}

.gelesen-button {
  width: 100%;
  margin-top: 12px;
  padding: 8px 12px;
  border: 1px solid #94a3b8;
  border-radius: 6px;
  background-color: white;
  color: #253047;
  cursor: pointer;
  font: inherit;
  font-size: 13px;
}

.gelesen-button:hover {
  background-color: #f1f5f9;
}

.gelesen-button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.gelesen-hinweis {
  margin: 12px 0 0;
  color: #64748b;
  font-size: 12px;
}
.benachrichtigung-zusammenfassung {
  cursor: pointer;
  padding: 4px 0;
}

.benachrichtigung-zusammenfassung::marker {
  color: #64748b;
}

.benachrichtigung-zusammenfassung h3 {
  overflow-wrap: anywhere;
}

.benachrichtigung-zusammenfassung .termin {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.benachrichtigung-zusammenfassung:focus-visible {
  outline: 2px solid #2563eb;
  outline-offset: 4px;
  border-radius: 4px;
}
</style>
