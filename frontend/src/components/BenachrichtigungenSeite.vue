
<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { API_BASIS_URL } from '../api.js'

const fensterOffen = ref(false)
const glocke = ref(null)

const benachrichtigungen = ref([])
const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)

// API-Anbindung

async function benachrichtigungenLaden() {
  if (apiLaedt.value) return

  apiLaedt.value = true
  apiFehler.value = ''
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

    benachrichtigungen.value = daten.items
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
    apiLaedt.value = false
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
    return '🎂 Bevorstehender Geburtstag'
  }

  if (benachrichtigung.type === 'CHRISTMAS_WEEKLY') {
    return '🎄 Weihnachtsübersicht'
  }

  return benachrichtigung.occasionName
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

function relevanteEintraege(benachrichtigung, person) {
  if (benachrichtigung.type === 'BIRTHDAY') {
    return person.gifts.filter(
      geschenk => geschenk.status === 'IDEA'
    )
  }

  return person.gifts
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
      aria-label="Benachrichtigungen"
      :aria-expanded="fensterOffen"
      aria-controls="benachrichtigungsfenster"
      @click="fensterUmschalten"
    >
      🔔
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
        <p v-if="benachrichtigungen.length === 0">
          Aktuell liegen keine Benachrichtigungen vor.
        </p>

        <article
          v-for="benachrichtigung in benachrichtigungen"
          :key="benachrichtigung.id"
          class="benachrichtigung"
        >
          <h3>
            {{ benachrichtigungsTitel(benachrichtigung) }}
          </h3>

          <p class="termin">
            Termin:
            {{ datumFormatieren(benachrichtigung.occasionDate) }}
          </p>

          <div
            v-for="person in benachrichtigung.entries"
            :key="person.personId"
            class="person-eintrag"
          >
            <div class="person-kopf">
              <strong>{{ person.personName }}</strong>

              <span
                v-if="benachrichtigung.type === 'CHRISTMAS_WEEKLY'"
                class="status"
                :class="'status-' + person.bestState"
              >
                {{ statusBezeichnung(person.bestState) }}
              </span>
            </div>

            <p
              v-if="
                relevanteEintraege(
                  benachrichtigung,
                  person
                ).length === 0
              "
              class="keine-eintraege"
            >
              {{
                benachrichtigung.type === 'BIRTHDAY'
                  ? 'Keine Geschenkideen vorhanden.'
                  : 'Keine Einträge vorhanden.'
              }}
            </p>

            <ul v-else class="geschenk-liste">
              <li
                v-for="geschenk in relevanteEintraege(
                  benachrichtigung,
                  person
                )"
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
</style>
