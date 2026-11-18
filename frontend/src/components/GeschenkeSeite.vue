


<script setup>

import { ref, onMounted, computed, nextTick } from 'vue'


const props = defineProps({
  ausgewaehlterEintragId: {
    type: [String, Number],
    default: null
  }
})

async function zumGeschenkScrollen() {
  if (props.ausgewaehlterEintragId == null) return

  await nextTick()

  const karte = document.querySelector(
    '.geschenk-hervorgehoben'
  )

  karte?.scrollIntoView({
    behavior: 'smooth',
    block: 'center'
  })
}

const geschenke = ref([])
const personen = ref([])

const bearbeitetesGeschenkId = ref(null)
const formularSichtbar = ref(false)

const titel = ref('')

const beschreibung = ref('')
const link = ref('')
const bild = ref('')
const ausgewaehltePersonId = ref('')
const ausgewaehlterAnlass = ref('')
const aufgaben = ref([])
const neueAufgabe = ref('')

const anlaesse = ref([])

const passendeAnlaesse = computed(() => {
  if (!ausgewaehltePersonId.value) {
    return []
  }

  return anlaesse.value.filter(anlass =>
    anlass.personenIds?.includes(ausgewaehltePersonId.value)
  )
})

const weihnachtenVerfuegbar = computed(() => {
  if (!ausgewaehltePersonId.value) return false

  const ausnahmen = JSON.parse(
    localStorage.getItem('geschenke-manager-weihnachten-ausnahmen') || '[]'
  )

  return !ausnahmen.includes(ausgewaehltePersonId.value)
})

const geburtstagVerfuegbar = computed(() => {
  const person = personen.value.find(
    p => p.id === ausgewaehltePersonId.value
  )

  if (!person?.geburtstag) return false

  const ausnahmen = JSON.parse(
    localStorage.getItem('geschenke-manager-geburtstag-ausnahmen') || '[]'
  )

  return !ausnahmen.includes(ausgewaehltePersonId.value)
})


onMounted(() => {
  const gespeicherteGeschenke = localStorage.getItem('geschenke-manager-geschenke')

  if (gespeicherteGeschenke) {
    geschenke.value = JSON.parse(gespeicherteGeschenke)
  }

  const gespeichertePersonen = localStorage.getItem('geschenke-manager-personen')

  if (gespeichertePersonen) {
    personen.value = JSON.parse(gespeichertePersonen)
  }

const gespeicherteAnlaesse = localStorage.getItem('geschenke-manager-anlaesse')


if (gespeicherteAnlaesse) {
  anlaesse.value = JSON.parse(gespeicherteAnlaesse)
}

zumGeschenkScrollen()
})


function geschenkSpeichern() {
  if (!titel.value.trim()) {
    alert('Bitte gib einen Titel für das Geschenk ein.')
    return
  }

  if (!ausgewaehltePersonId.value) {
    alert('Bitte wähle eine Person aus.')
    return
  }

  if (!ausgewaehlterAnlass.value) {
    alert('Bitte wähle einen Anlass aus.')
    return
  }

  const geschenk = geschenke.value.find(
    g => g.id === bearbeitetesGeschenkId.value
  )

  if (!geschenk) return

  geschenk.titel = titel.value.trim()
  geschenk.personId = ausgewaehltePersonId.value
  geschenk.anlassId = ausgewaehlterAnlass.value
  geschenk.beschreibung = beschreibung.value.trim()
  geschenk.link = link.value.trim()
  geschenk.bild = bild.value
  geschenk.aufgaben = aufgaben.value.map(
    aufgabe => ({ ...aufgabe })
  )

  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )

  bearbeitetesGeschenkId.value = null
  formularSichtbar.value = false
}

function personGewechselt() {
  ausgewaehlterAnlass.value = ''
}

function geschenkLoeschen(geschenk) {
  const bestaetigt = confirm(
    `Möchtest du das Geschenk "${geschenk.titel}" wirklich löschen?`
  )

  if (!bestaetigt) return

  geschenke.value = geschenke.value.filter(
    g => g.id !== geschenk.id
  )

  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )
}

function bearbeitungAbbrechen() {
  bearbeitetesGeschenkId.value = null
  formularSichtbar.value = false
}

function bildAuswaehlen(event) {
  const datei = event.target.files?.[0]

  if (!datei) return

  if (!datei.type.startsWith('image/')) {
    alert('Bitte wähle eine Bilddatei aus.')
    event.target.value = ''
    return
  }

  if (datei.size > 1024 * 1024) {
    alert('Das Bild darf maximal 1 MB groß sein.')
    event.target.value = ''
    return
  }

  const reader = new FileReader()

  reader.onload = () => {
    bild.value = reader.result
  }

  reader.readAsDataURL(datei)
}


function bildEntfernen() {
  bild.value = ''

  const dateiEingabe = document.getElementById('geschenk-bild')

  if (dateiEingabe) {
    dateiEingabe.value = ''
  }
}

function aufgabeHinzufuegen() {
  if (!neueAufgabe.value.trim()) return

  const aufgabe = {
    id: Date.now(),
    text: neueAufgabe.value.trim(),
    erledigt: false
  }

  aufgaben.value.push(aufgabe)
  neueAufgabe.value = ''
}


function aufgabeLoeschen(id) {
  aufgaben.value = aufgaben.value.filter(
    aufgabe => aufgabe.id !== id
  )
}


function geschenkBearbeiten(geschenk) {
  bearbeitetesGeschenkId.value = geschenk.id

  titel.value = geschenk.titel
  beschreibung.value = geschenk.beschreibung || ''
  link.value = geschenk.link || ''
  bild.value = geschenk.bild || ''
  ausgewaehltePersonId.value = geschenk.personId || ''
  ausgewaehlterAnlass.value = geschenk.anlassId || ''

  aufgaben.value = (geschenk.aufgaben || []).map(
    aufgabe => ({ ...aufgabe })
  )

  neueAufgabe.value = ''
  formularSichtbar.value = true
}




function personenNameErmitteln(personId) {
  const person = personen.value.find(p => p.id === personId)

  return person?.name || 'Keine Person zugeordnet'
}

function anlassNameErmitteln(anlassId) {
  if (!anlassId) return 'Kein Anlass'

  if (anlassId === 'weihnachten') return '🎄 Weihnachten'

  if (anlassId === 'geburtstag') return '🎂 Geburtstag'

  
const anlass = anlaesse.value.find(a => a.id === anlassId)

return anlass?.name || 'Unbekannter Anlass'

}

function aufgabenSpeichern() {
  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )
}

function geschenkStatusErmitteln(geschenk) {
  const aufgaben = geschenk.aufgaben || []

  if (aufgaben.length === 0) {
    return 'Offen'
  }

  const erledigteAufgaben = aufgaben.filter(
    aufgabe => aufgabe.erledigt
  ).length

  if (erledigteAufgaben === aufgaben.length) {
    return 'Fertig'
  }

  if (erledigteAufgaben > 0) {
    return 'In Arbeit'
  }

  return 'Offen'
}

function aufgabenStatusErmitteln(geschenk) {
  if (!geschenk.aufgaben?.length) {
    return 'Keine Aufgaben'
  }

  const erledigteAufgaben = geschenk.aufgaben.filter(
    aufgabe => aufgabe.erledigt
  )

  return `${erledigteAufgaben.length} von ${geschenk.aufgaben.length} erledigt`
}


</script>



<template>
  <section>
    <h1>Meine Geschenke 🎁</h1>
    <p>Hier kannst du deine geplanten Geschenke verwalten.</p>


<div v-if="formularSichtbar">
  <h2>Geschenk bearbeiten</h2>

  <div class="geschenk-formular">

    <label for="geschenk-titel">Titel des Geschenks</label>
    <input
      id="geschenk-titel"
      v-model="titel"
      type="text"
      placeholder="z. B. Konzertkarten"
    />

    <label for="geschenk-person">Für welche Person?</label>
    <select
      id="geschenk-person"
      v-model="ausgewaehltePersonId"
      @change="personGewechselt"
    >
      <option value="">Bitte Person auswählen</option>

      <option
        v-for="person in personen"
        :key="person.id"
        :value="person.id"
      >
        {{ person.name }}
      </option>
    </select>

    <label for="geschenk-beschreibung">
      Beschreibung (optional)
    </label>
    <textarea
      id="geschenk-beschreibung"
      v-model="beschreibung"
      rows="4"
      placeholder="Beschreibung des Geschenks"
    ></textarea>

    <label for="geschenk-link">Link (optional)</label>
    <input
      id="geschenk-link"
      v-model="link"
      type="url"
      placeholder="https://www.beispiel.de"
    />

    
<label for="geschenk-bild">Bild des Geschenks (optional)</label>

<input
  id="geschenk-bild"
  type="file"
  accept="image/*"
  @change="bildAuswaehlen"
/>

<img
  v-if="bild"
  :src="bild"
  alt="Vorschau des Geschenks"
  style="max-width: 200px; max-height: 200px; object-fit: contain;"
/>

<button
  v-if="bild"
  type="button"
  @click="bildEntfernen"
>
  🗑️ Bild entfernen
</button>


    <label for="geschenk-anlass">Geplanter Anlass</label>
    <select
      id="geschenk-anlass"
      v-model="ausgewaehlterAnlass"
    >
      <option value="">Kein Anlass ausgewählt</option>
     
<option
  v-if="weihnachtenVerfuegbar"
  value="weihnachten"
>
  🎄 Weihnachten
</option>

<option
  v-if="geburtstagVerfuegbar"
  value="geburtstag"
>
  🎂 Geburtstag
</option>

      
<option
  v-for="anlass in passendeAnlaesse"
  :key="anlass.id"
  :value="anlass.id"
>
  {{ anlass.name }}
</option>

    </select>

    <label>Aufgaben</label>

    <ul v-if="aufgaben.length > 0">
      
<li
  v-for="aufgabe in aufgaben"
  :key="aufgabe.id"
>
  <label>
    <input
      type="checkbox"
      v-model="aufgabe.erledigt"
    />
    {{ aufgabe.text }}
  </label>

  <button
    type="button"
    @click="aufgabeLoeschen(aufgabe.id)"
  >
    Entfernen
  </button>
</li>

    </ul>

    <label for="geschenk-neue-aufgabe">
      Neue Aufgabe (optional)
    </label>
    <input
      id="geschenk-neue-aufgabe"
      v-model="neueAufgabe"
      type="text"
      placeholder="z. B. Geschenk einpacken"
    />


<button
  type="button"
  @click="aufgabeHinzufuegen"
>
  Aufgabe hinzufügen
</button>

<button
  type="button"
  @click="geschenkSpeichern"
>
  Änderungen speichern
</button>

<button
  type="button"
  @click="bearbeitungAbbrechen"
>
  Abbrechen
</button>

</div>
</div>



    <div v-if="geschenke.length === 0">
      <p>Du hast noch keine Geschenke geplant.</p>
    </div>

    
<div v-else>
  <h2>Geplante Geschenke</h2>

  

<div
  v-for="geschenk in geschenke"
  :key="geschenk.id"
  class="geschenk-karte"
  :class="{
    'geschenk-hervorgehoben':
      props.ausgewaehlterEintragId === geschenk.id
  }"
>


    <h3>{{ geschenk.titel }}</h3>


<p>
  <strong>Status:</strong>

  <span
    class="status-badge"
    :style="{
      backgroundColor:
        geschenkStatusErmitteln(geschenk) === 'Fertig' ? '#d4edda' :
        geschenkStatusErmitteln(geschenk) === 'In Arbeit' ? '#fff3cd' :
        '#f1f3f5',
      color:
        geschenkStatusErmitteln(geschenk) === 'Fertig' ? '#155724' :
        geschenkStatusErmitteln(geschenk) === 'In Arbeit' ? '#856404' :
        '#495057'
    }"
  >
    {{ geschenkStatusErmitteln(geschenk) }}
  </span>
</p>


<img
  v-if="geschenk.bild"
  :src="geschenk.bild"
  :alt="'Bild zu ' + geschenk.titel"
  style="max-width: 200px; max-height: 200px; object-fit: contain;"
/>


<p>Für: {{ personenNameErmitteln(geschenk.personId) }}</p>

<p>Anlass: {{ anlassNameErmitteln(geschenk.anlassId) }}</p>

<p v-if="geschenk.beschreibung">
  <strong>Beschreibung:</strong> {{ geschenk.beschreibung }}
</p>

<p v-if="geschenk.link">
  <strong>Link:</strong>
  <a
    :href="geschenk.link"
    target="_blank"
    rel="noopener noreferrer"
  >
    Geschenk ansehen 🔗
  </a>
</p>

<div v-if="geschenk.aufgaben?.length > 0">
  
<strong>
  Aufgaben: {{ aufgabenStatusErmitteln(geschenk) }}
</strong>


  <ul>
    
<li
  v-for="aufgabe in geschenk.aufgaben"
  :key="aufgabe.id"
>
  <label>
    <input
      type="checkbox"
      v-model="aufgabe.erledigt"
      @change="aufgabenSpeichern"
    />
    {{ aufgabe.text }}
  </label>
</li>

  </ul>
</div>

<button
  type="button"
  @click="geschenkBearbeiten(geschenk)"
>
  Geschenk bearbeiten
</button>

<button
  type="button"
  @click="geschenkLoeschen(geschenk)"
>
  Geschenk löschen
</button>

  </div>
</div>

  </section>
</template>

<style scoped>
.geschenk-karte {
  background-color: white;
  border: 1px solid #dce3ef;
  border-radius: 16px;
  padding: 24px;
  margin-bottom: 20px;
}

.geschenk-karte h3 {
  margin-top: 0;
  margin-bottom: 12px;
}

.geschenk-karte p {
  margin: 8px 0;
}

.status-badge {
  display: inline-block;
  padding: 5px 12px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: 600;
}

.geschenk-formular {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 32px;
}

.geschenk-formular label {
  display: block;
  margin-top: 12px;
  font-weight: 600;
}

.geschenk-formular input:not([type="checkbox"]),
.geschenk-formular select,
.geschenk-formular textarea {
  width: 100%;
  max-width: 450px;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #dce3ef;
  border-radius: 8px;
  font: inherit;
}

.geschenk-formular textarea {
  resize: vertical;
}


.geschenk-hervorgehoben {
  border: 2px solid #2563eb;
  background-color: #eff6ff;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}

</style>
