
<script setup>
import { ref, nextTick, useId } from 'vue'
import { apiSchreiben } from '../api.js'

const props = defineProps({
  personen: {
    type: Array,
    required: true
  },
  deaktiviert: {
    type: Boolean,
    default: false
  },
  vorausgewaehltePersonId: {
    type: String,
    default: null
  },
  kompakt: {
    type: Boolean,
    default: false
  }
})
const dialogTitelId = useId()
const freigabeLinkId = useId()

const dialog = ref(null)
const teilenButton = ref(null)
const linkEingabe = ref(null)

const ausgewaehltePersonen = ref([])
const freigabeLink = ref('')
const apiLaedt = ref(false)
const apiFehler = ref('')
const kopierHinweis = ref('')

function teilenOeffnen() {
  ausgewaehltePersonen.value =
    props.vorausgewaehltePersonId &&
    props.personen.some(
      person => person.id === props.vorausgewaehltePersonId
    )
      ? [props.vorausgewaehltePersonId]
      : []

  freigabeLink.value = ''
  apiFehler.value = ''
  kopierHinweis.value = ''

  dialog.value.showModal()
}

function teilenSchliessen() {
  if (apiLaedt.value) return

  dialog.value.close()
}

function fokusZuruecksetzen() {
  nextTick(() => teilenButton.value?.focus())
}

function personAuswahlAendern(personId, ausgewaehlt) {
  if (ausgewaehlt) {
    ausgewaehltePersonen.value = [
      ...new Set([...ausgewaehltePersonen.value, personId])
    ]
  } else {
    ausgewaehltePersonen.value =
      ausgewaehltePersonen.value.filter(id => id !== personId)
  }

  freigabeLink.value = ''
  kopierHinweis.value = ''
  apiFehler.value = ''
}

async function linkErstellen() {
  if (apiLaedt.value || freigabeLink.value) return

  if (ausgewaehltePersonen.value.length === 0) {
    apiFehler.value = 'Bitte wähle mindestens eine Person aus.'
    return
  }

  apiLaedt.value = true
  apiFehler.value = ''
  kopierHinweis.value = ''

  try {
    const daten = await apiSchreiben('/shares', 'POST', {
      personIds: [...ausgewaehltePersonen.value]
    })

    if (
      typeof daten?.path !== 'string' ||
      !/^\/geteilt\/[A-Za-z0-9_-]{22}$/.test(daten.path)
    ) {
      throw new Error('Ungültiger Freigabelink')
    }

    freigabeLink.value = new URL(
      daten.path,
      window.location.origin
    ).href
  } catch (fehler) {
    if (fehler.message === 'NOTHING_TO_SHARE') {
      apiFehler.value =
        'Die ausgewählten Personen haben keine Geschenkideen zum Teilen.'
    } else {
      apiFehler.value =
        'Der Freigabelink konnte nicht erstellt werden.'
    }

    console.error('Fehler beim Teilen:', fehler)
  } finally {
    apiLaedt.value = false
  }
}

async function linkKopieren() {
  if (!freigabeLink.value) return

  try {
    await navigator.clipboard.writeText(freigabeLink.value)
    kopierHinweis.value = 'Link wurde kopiert.'
  } catch {
    linkEingabe.value?.focus()
    linkEingabe.value?.select()

    kopierHinweis.value =
      'Bitte kopiere den markierten Link manuell.'
  }
}
</script>

<template>
  <button
  ref="teilenButton"
  class="teilen-button"
  :class="{ kompakt: kompakt }"
  type="button"
  aria-haspopup="dialog"
  aria-label="Geschenkideen teilen"
  title="Geschenkideen teilen"
  :disabled="deaktiviert"
  @click="teilenOeffnen"
>
  {{ kompakt ? '↗' : 'Geschenkideen teilen' }}
</button>

  <Teleport to="body">
    <dialog
      ref="dialog"
      class="teilen-dialog"
      :aria-labelledby="dialogTitelId"
      @close="fokusZuruecksetzen"
      @cancel="apiLaedt && $event.preventDefault()"
    >
      <header class="teilen-kopf">
        <h2 :id="dialogTitelId">Geschenkideen teilen</h2>

        <button
          class="schliessen-button"
          type="button"
          aria-label="Teilen-Dialog schließen"
          :disabled="apiLaedt"
          @click="teilenSchliessen"
        >
          ✕
        </button>
      </header>

      <p>
        Wähle die Personen aus, deren Geschenkideen
        du teilen möchtest.
      </p>

      <p v-if="personen.length === 0">
        Es sind noch keine Personen vorhanden.
      </p>

      <fieldset class="personenauswahl" :disabled="apiLaedt">
        <legend>Personen auswählen</legend>

        <label
          v-for="person in personen"
          :key="person.id"
          class="person-option"
        >
          <input
            type="checkbox"
            :checked="ausgewaehltePersonen.includes(person.id)"
            @change="personAuswahlAendern(
              person.id,
              $event.target.checked
            )"
          />

          <span>{{ person.name }}</span>

          <span
            v-if="ausgewaehltePersonen.includes(person.id)"
            class="person-nummer"
          >
            Person {{ ausgewaehltePersonen.indexOf(person.id) + 1 }}
          </span>
        </label>
      </fieldset>

      <p class="teilen-hinweis">
        Die Namen der Personen werden nicht geteilt.
        Jeder mit dem Link kann die freigegebenen
        Geschenkideen ohne Anmeldung ansehen.
      </p>

      <p class="teilen-hinweis">
        Spätere Änderungen werden nicht automatisch
        übernommen. Der Link kann nicht einzeln
        widerrufen werden.
      </p>

      <p v-if="apiFehler" class="api-fehler" role="alert">
        {{ apiFehler }}
      </p>

      <button
        class="primaer-button"
        type="button"
        :disabled="
          apiLaedt ||
          ausgewaehltePersonen.length === 0 ||
          !!freigabeLink
        "
        @click="linkErstellen"
      >
        {{ apiLaedt ? 'Link wird erstellt ...' : 'Link erstellen' }}
      </button>

      <div v-if="freigabeLink" class="freigabe-bereich">
        <label :for="freigabeLinkId">Dein Freigabelink</label>

        <div class="link-zeile">
          <input
            :id="freigabeLinkId"
            ref="linkEingabe"
            :value="freigabeLink"
            readonly
          />

          <button type="button" @click="linkKopieren">
            Kopieren
          </button>
        </div>

        <p v-if="kopierHinweis" role="status">
          {{ kopierHinweis }}
        </p>

        <a
          :href="freigabeLink"
          target="_blank"
          rel="noopener noreferrer"
        >
          Geteilte Ansicht öffnen
        </a>
      </div>
    </dialog>
  </Teleport>
</template>

<style scoped>
.teilen-button,
.primaer-button {
  padding: 10px 16px;
  border: none;
  border-radius: 6px;
  background: #253047;
  color: white;
  font: inherit;
  cursor: pointer;
}

.teilen-button {
  margin: 8px 0 16px;
}

button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.teilen-dialog {
  box-sizing: border-box;
  width: calc(100vw - 40px);
  max-width: 560px;
  max-height: calc(100vh - 48px);
  margin: auto;
  padding: 24px;
  overflow-y: auto;
  border: none;
  border-radius: 12px;
  background: white;
  color: #253047;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.2);
}

.teilen-dialog::backdrop {
  background: rgba(0, 0, 0, 0.45);
}

.teilen-kopf {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.teilen-kopf h2 {
  margin: 0;
}

.schliessen-button {
  padding: 8px 12px;
  border: none;
  border-radius: 6px;
  background: #f3f4f6;
  cursor: pointer;
}

.personenauswahl {
  padding: 12px;
  border: 1px solid #d1d5db;
  border-radius: 8px;
  max-height: 250px;
  overflow-y: auto;
}

.person-option {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 4px;
  cursor: pointer;
}

.person-nummer {
  margin-left: auto;
  color: #64748b;
  font-size: 13px;
}

.teilen-hinweis {
  font-size: 13px;
  color: #64748b;
}

.api-fehler {
  color: #b91c1c;
}

.primaer-button {
  width: 100%;
}

.freigabe-bereich {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #d1d5db;
}

.link-zeile {
  display: flex;
  gap: 8px;
  margin: 10px 0;
}

.link-zeile input {
  flex: 1;
  min-width: 0;
  padding: 10px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
}

.link-zeile button {
  padding: 10px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  background: #f3f4f6;
  cursor: pointer;
}
.teilen-button.kompakt {
  margin: 0;
  padding: 8px 12px;
  font-size: 18px;
}
</style>
