
<script setup>
import { ref, nextTick } from 'vue'
import { API_BASIS_URL } from '../api.js'

const vorschau = ref(null)
const listenButton = ref(null)
const personen = ref([])
const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)

const kategorien = [
  { feld: 'ideas', titel: 'Geschenkideen' },
  { feld: 'gifts', titel: 'Geschenke' },
  { feld: 'given', titel: 'Vergangene Geschenke' }
]

async function gesamtlisteLaden() {
  if (apiLaedt.value) return

  apiLaedt.value = true
  apiFehler.value = ''
  apiDatenGeladen.value = false
  personen.value = []

  try {
    const response = await fetch(`${API_BASIS_URL}/gift-list`, {
      credentials: 'include'
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const daten = await response.json()

    if (
      !Array.isArray(daten.persons) ||
      !daten.persons.every(person =>
        kategorien.every(kategorie =>
          Array.isArray(person[kategorie.feld])
        )
      )
    ) {
      throw new Error('Ungültiges Antwortformat')
    }

    personen.value = [...daten.persons].sort((a, b) =>
      a.name.localeCompare(b.name, 'de')
    )

    apiDatenGeladen.value = true
  } catch (fehler) {
    apiFehler.value = 'Die Gesamtliste konnte nicht geladen werden.'
    console.error('Fehler beim Laden der Gesamtliste:', fehler)
  } finally {
    apiLaedt.value = false
  }
}

function gesamtlisteOeffnen() {
  vorschau.value.showModal()
  gesamtlisteLaden()
}

function gesamtlisteSchliessen() {
  vorschau.value.close()
}

function fokusZuruecksetzen() {
  nextTick(() => listenButton.value?.focus())
}

function gesamtlisteDrucken() {
  if (!apiDatenGeladen.value || apiLaedt.value) return

  window.print()
}

function datumFormatieren(datum) {
  if (!datum) return '–'

  return new Date(`${datum}T12:00:00`).toLocaleDateString('de-DE')
}

function geburtstagFormatieren(geburtstag) {
  if (!geburtstag) return 'Nicht angegeben'

  const tag = String(geburtstag.day).padStart(2, '0')
  const monat = String(geburtstag.month).padStart(2, '0')

  return `${tag}.${monat}.${geburtstag.year ?? ''}`
}

function statusFormatieren(status) {
  const bezeichnungen = {
    IDEA: 'Geschenkidee',
    IN_PROGRESS: 'In Arbeit',
    READY: 'Fertig',
    GIVEN: 'Verschenkt'
  }

  return bezeichnungen[status] || '–'
}
</script>

<template>
  <button
    ref="listenButton"
    class="gesamtliste-button"
    type="button"
    aria-haspopup="dialog"
    @click="gesamtlisteOeffnen"
  >
    📋 Gesamtliste
  </button>

  <Teleport to="body">
    <dialog
      ref="vorschau"
      class="gesamtliste-dialog"
      aria-labelledby="gesamtliste-titel"
      @close="fokusZuruecksetzen"
    >
      <header class="gesamtliste-kopf">
        <h1 id="gesamtliste-titel">Gesamtliste</h1>

        <div class="gesamtliste-aktionen">
          <button
            class="drucken-button"
            type="button"
            :disabled="apiLaedt || !apiDatenGeladen"
            @click="gesamtlisteDrucken"
          >
            Drucken
          </button>

          <button
            class="schliessen-button"
            type="button"
            aria-label="Gesamtliste schließen"
            @click="gesamtlisteSchliessen"
          >
            ✕
          </button>
        </div>
      </header>

      <p v-if="apiLaedt" role="status">
        Die Gesamtliste wird geladen ...
      </p>

      <div v-else-if="apiFehler" class="api-fehler" role="alert">
        <p>{{ apiFehler }}</p>

        <button type="button" @click="gesamtlisteLaden">
          Erneut versuchen
        </button>
      </div>

      <div v-else-if="apiDatenGeladen" class="gesamtliste-inhalt">
        <p v-if="personen.length === 0">
          Es sind noch keine Personen vorhanden.
        </p>

        <article
          v-for="(person, index) in personen"
          :key="index"
          class="listen-person"
        >
          <h2>{{ person.name }}</h2>

          <p class="person-informationen">
            {{ person.relation }} ·
            Geburtstag: {{ geburtstagFormatieren(person.birthday) }}
          </p>

          <section
            v-for="kategorie in kategorien"
            :key="kategorie.feld"
            class="listen-kategorie"
          >
            <h3>
              {{ kategorie.titel }}
              ({{ person[kategorie.feld].length }})
            </h3>

            <p
              v-if="person[kategorie.feld].length === 0"
              class="leere-kategorie"
            >
              Keine Einträge vorhanden.
            </p>

            <div v-else class="tabellen-container">
              <table class="gesamtliste-tabelle">
                <thead>
                  <tr>
                    <th>Titel</th>
                    <th>Anlass</th>
                    <th>
                      {{ kategorie.feld === 'given'
                        ? 'Schenkdatum'
                        : 'Geplantes Datum' }}
                    </th>
                    <th>Status</th>
                    <th v-if="kategorie.feld === 'gifts'">
                      Aufgaben
                    </th>
                  </tr>
                </thead>

                <tbody>
                  <tr
                    v-for="eintrag in person[kategorie.feld]"
                    :key="eintrag.id"
                  >
                    <td>
                      <strong>{{ eintrag.title }}</strong>

                      <p v-if="eintrag.description" class="beschreibung">
                        {{ eintrag.description }}
                      </p>

                      <p v-if="eintrag.url" class="geschenklink">
                        {{ eintrag.url }}
                      </p>
                    </td>

                    <td>{{ eintrag.occasionName || '–' }}</td>

                    <td>
                      {{ datumFormatieren(
                        kategorie.feld === 'given'
                          ? eintrag.givenDate
                          : eintrag.plannedDate
                      ) }}
                    </td>

                    <td>{{ statusFormatieren(eintrag.status) }}</td>

                    <td v-if="kategorie.feld === 'gifts'">
                      <span v-if="!eintrag.tasks?.length">–</span>

                      <div
                        v-for="aufgabe in eintrag.tasks"
                        :key="aufgabe.id"
                      >
                        {{ aufgabe.done ? '☑' : '☐' }}
                        {{ aufgabe.text }}
                      </div>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </article>
      </div>
    </dialog>
  </Teleport>
</template>

<style scoped>
.gesamtliste-button {
  position: fixed;
  top: 20px;
  right: 80px;
  z-index: 100;
  height: 44px;
  padding: 0 16px;
  border: 1px solid #d1d5db;
  border-radius: 8px;
  background: white;
  color: #253047;
  font-weight: 600;
  cursor: pointer;
}

.gesamtliste-button:hover {
  background: #f3f4f6;
}

.gesamtliste-dialog {
  box-sizing: border-box;
  width: calc(100vw - 48px);
  max-width: 1100px;
  max-height: calc(100vh - 64px);
  margin: auto;
  padding: 28px;
  border: none;
  border-radius: 12px;
  background: white;
  color: #253047;
  overflow-y: auto;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.2);
}

.gesamtliste-dialog::backdrop {
  background: rgba(0, 0, 0, 0.45);
}

.gesamtliste-kopf {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 24px;
}

.gesamtliste-kopf h1 {
  margin: 0;
}

.gesamtliste-aktionen {
  display: flex;
  align-items: center;
  gap: 12px;
}

.drucken-button {
  padding: 10px 18px;
  border: none;
  border-radius: 6px;
  background: #253047;
  color: white;
  cursor: pointer;
}

.drucken-button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.schliessen-button {
  padding: 8px 12px;
  border: none;
  border-radius: 6px;
  background: #f3f4f6;
  cursor: pointer;
}

.listen-person {
  margin-bottom: 28px;
  padding: 20px;
  border: 1px solid #d1d5db;
  border-radius: 8px;
}

.listen-person h2 {
  margin: 0 0 6px;
}

.person-informationen {
  margin: 0 0 20px;
  color: #64748b;
}

.listen-kategorie {
  margin-top: 20px;
}

.listen-kategorie h3 {
  margin-bottom: 10px;
  font-size: 16px;
}

.tabellen-container {
  overflow-x: auto;
}

.gesamtliste-tabelle {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.gesamtliste-tabelle th,
.gesamtliste-tabelle td {
  padding: 10px;
  border: 1px solid #d1d5db;
  text-align: left;
  vertical-align: top;
  overflow-wrap: anywhere;
}

.gesamtliste-tabelle th {
  background: #f3f4f6;
}

.beschreibung,
.geschenklink {
  margin: 5px 0 0;
  font-size: 13px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.leere-kategorie {
  color: #64748b;
  font-size: 14px;
}

.api-fehler {
  color: #b91c1c;
}

@media print {
  :global(body:has(.gesamtliste-dialog[open]) #app) {
    display: none !important;
  }

  .gesamtliste-dialog[open] {
    position: static;
    display: block;
    width: 100%;
    max-width: none;
    height: auto;
    max-height: none;
    margin: 0;
    padding: 0;
    overflow: visible;
    border: none;
    border-radius: 0;
    box-shadow: none;
    color: black;
  }

  .gesamtliste-dialog::backdrop {
    display: none;
  }

  .gesamtliste-aktionen {
    display: none !important;
  }

  .listen-person {
    padding: 12px 0;
    border: none;
    border-bottom: 1px solid #999;
    border-radius: 0;
  }

  .tabellen-container {
    overflow: visible;
  }

  .gesamtliste-tabelle {
    font-size: 10pt;
    table-layout: fixed;
  }

  .gesamtliste-tabelle thead {
    display: table-header-group;
  }

  .gesamtliste-tabelle tr {
    break-inside: avoid;
  }

  h2,
  h3 {
    break-after: avoid;
  }
}
</style>
