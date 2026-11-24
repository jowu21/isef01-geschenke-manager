


<script setup>

import { ref, onMounted, computed, nextTick } from 'vue'
import { API_BASIS_URL } from '../api.js'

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

const vergangeneGeschenke = ref([])
const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)
const geschenkApiVerfuegbar = ref(false)
const geschenkApiHinweis = ref('')

function vergangeneGeschenkeAusApi(alleGeschenke) {
  return alleGeschenke.filter(
    geschenk => geschenk.status === 'GIVEN'
  )
}

function geplanteGeschenkeAusApi(alleGeschenke) {
  return alleGeschenke.filter(
    geschenk =>
      geschenk.status === 'IN_PROGRESS' ||
      geschenk.status === 'READY'
  )
}

function geschenkAusApi(apiGeschenk) {
  return {
    ...apiGeschenk,
    titel: apiGeschenk.title,
    beschreibung: apiGeschenk.description || '',
    link: apiGeschenk.url || '',
    anlassId: apiGeschenk.occasionId || '',
    bild: apiGeschenk.imageUrl || '',
    aufgaben: (apiGeschenk.tasks || []).map(aufgabe => ({
      id: aufgabe.id,
      text: aufgabe.text,
      erledigt: aufgabe.done
    })),
    geschenktAm: apiGeschenk.givenDate || null
  }
}


const vergangenesGeschenkFormularSichtbar = ref(false)

const vergangenerTitel = ref('')
const vergangenePersonId = ref('')
const vergangenesSchenkdatum = ref('')
const vergangenerGeschenklink = ref('')

const bearbeitetesGeschenkId = ref(null)
const formularSichtbar = ref(false)

const zuVerschenkendesGeschenkId = ref(null)
const schenkdatum = ref('')
const heutigesDatum = new Date().toLocaleDateString('sv-SE')

const titel = ref('')

const beschreibung = ref('')
const link = ref('')
const bild = ref('')

const bildDatei = ref(null)

const ausgewaehltePersonId = ref('')
const ausgewaehlterAnlass = ref('')
const aufgaben = ref([])
const neueAufgabe = ref('')


function geschenkFuerApi() {
  return {
    title: titel.value.trim(),
    description: beschreibung.value.trim() || null,
    url: link.value.trim() || null,
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value) || null,
    givenDate: null
  }
}


const anlaesse = ref([])

function anlassIdFuerApi(anlassId) {
  if (!anlassId) return null

  const festerAnlass = {
    weihnachten: 'CHRISTMAS',
    geburtstag: 'BIRTHDAY'
  }

  const kind = festerAnlass[anlassId]

  if (!kind) return anlassId

  const anlass = anlaesse.value.find(
    eintrag => eintrag.kind === kind
  )

  return anlass?.id || null
}

const passendeAnlaesse = computed(() => {
  if (!ausgewaehltePersonId.value) return []

  return anlaesse.value.filter(anlass =>
    anlass.kind === 'CUSTOM' &&
    anlass.personIds?.includes(ausgewaehltePersonId.value)
  )
})

const weihnachtenVerfuegbar = computed(() => {
  if (!ausgewaehltePersonId.value) return false

  const anlass = anlaesse.value.find(
    anlass => anlass.kind === 'CHRISTMAS'
  )

  return anlass?.personIds?.includes(
    ausgewaehltePersonId.value
  ) ?? false
})

const geburtstagVerfuegbar = computed(() => {
  const person = personen.value.find(
    person => person.id === ausgewaehltePersonId.value
  )

  if (!person?.birthday) return false

  const anlass = anlaesse.value.find(
    anlass => anlass.kind === 'BIRTHDAY'
  )

  return anlass?.personIds?.includes(
    ausgewaehltePersonId.value
  ) ?? false
})

async function apiListeAbrufen(pfad) {
  const response = await fetch(`${API_BASIS_URL}${pfad}`, {
    credentials: 'include'
  })

  if (!response.ok) {
    const fehler = new Error(`HTTP ${response.status}`)
    fehler.status = response.status
    throw fehler
  }

  const daten = await response.json()

  if (!Array.isArray(daten.items)) {
    throw new Error('Ungültiges Listenformat')
  }

  return daten.items
}


async function geschenkeVonApiLaden() {
  geschenkApiVerfuegbar.value = false
  geschenkApiHinweis.value = ''

  try {
    const alleGeschenke = await apiListeAbrufen('/gifts')

    geschenke.value = geplanteGeschenkeAusApi(alleGeschenke)
      .map(geschenkAusApi)

    vergangeneGeschenke.value =
      vergangeneGeschenkeAusApi(alleGeschenke)
        .map(geschenkAusApi)

    geschenkApiVerfuegbar.value = true

  } catch (fehler) {
    if (fehler.status === 404) {
      geschenkApiHinweis.value =
        'Die Geschenkverwaltung ist momentan noch nicht verfügbar.'
    } else {
      geschenkApiHinweis.value =
        'Die Geschenke konnten nicht geladen werden.'
    }

    console.error('Fehler beim Laden der Geschenke:', fehler)
  }
}


async function geschenkeSeiteLaden() {
  apiLaedt.value = true
  apiFehler.value = ''
  apiDatenGeladen.value = false

  try {
    const [geladenePersonen, geladeneAnlaesse] =
      await Promise.all([
        apiListeAbrufen('/persons'),
        apiListeAbrufen('/occasions')
      ])

    personen.value = geladenePersonen
    anlaesse.value = geladeneAnlaesse

    apiDatenGeladen.value = true

    await geschenkeVonApiLaden()

    await zumGeschenkScrollen()

  } catch (fehler) {
    apiFehler.value =
      'Die Personen und Anlässe konnten nicht geladen werden.'

    console.error('Fehler beim Laden der Seite:', fehler)
  } finally {
    apiLaedt.value = false
  }
}


onMounted(geschenkeSeiteLaden)



function geschenkSpeichern() {
    alert('Das Speichern über das Backend ist noch nicht verfügbar.')
return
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

bildDatei.value = null

  bearbeitetesGeschenkId.value = null
  formularSichtbar.value = false
}

function personGewechselt() {
  ausgewaehlterAnlass.value = ''
}


function geschenkAlsVerschenktMarkieren(geschenk) {
  zuVerschenkendesGeschenkId.value = geschenk.id
  schenkdatum.value = heutigesDatum
}

function verschenkenAbbrechen() {
  zuVerschenkendesGeschenkId.value = null
  schenkdatum.value = ''
}

function schenkdatumFuerApi() {
  return schenkdatum.value || null
}

function verschenkenFuerApi(geschenk) {
  return {
    givenDate: schenkdatumFuerApi(),
    occasionId: anlassIdFuerApi(geschenk.anlassId)
  }
}

function verschenkenBestaetigen(geschenk) {
    alert('Das Speichern über das Backend ist noch nicht verfügbar.')
return
  const datum = schenkdatum.value

  if (!datum || datum > heutigesDatum) {
    alert('Bitte wähle ein gültiges Datum, das nicht in der Zukunft liegt.')
    return
  }

  const vergangeneGeschenke = JSON.parse(
    localStorage.getItem('geschenke-manager-vergangene-geschenke') || '[]'
  )

  vergangeneGeschenke.push({
    ...geschenk,
    geschenktAm: datum
  })

  localStorage.setItem(
    'geschenke-manager-vergangene-geschenke',
    JSON.stringify(vergangeneGeschenke)
  )

  geschenke.value = geschenke.value.filter(
    g => g.id !== geschenk.id
  )

  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )

  verschenkenAbbrechen()
}


function vergangenesGeschenkFuerApi() {
  return {
    title: vergangenerTitel.value.trim(),
    personId: vergangenePersonId.value,
    description: null,
    url: vergangenerGeschenklink.value.trim() || null,
    status: 'GIVEN',
    givenDate: vergangenesSchenkdatum.value,
    occasionId: null
  }
}

function vergangenesGeschenkSpeichern() {
    alert('Das Speichern über das Backend ist noch nicht verfügbar.')
return
  if (!vergangenerTitel.value.trim()) {
    alert('Bitte gib einen Titel für das Geschenk ein.')
    return
  }

  if (!vergangenePersonId.value) {
    alert('Bitte wähle eine Person aus.')
    return
  }

  const datum = vergangenesSchenkdatum.value
  const heute = new Date().toLocaleDateString('sv-SE')

  const datumGueltig =
    /^\d{4}-\d{2}-\d{2}$/.test(datum) &&
    !Number.isNaN(new Date(`${datum}T12:00:00`).getTime()) &&
    new Date(`${datum}T12:00:00`).toLocaleDateString('sv-SE') === datum

  if (!datumGueltig || datum > heute) {
    alert('Bitte wähle ein gültiges Schenkdatum, das nicht in der Zukunft liegt.')
    return
  }

  const gespeicherteVergangeneGeschenke = JSON.parse(
    localStorage.getItem('geschenke-manager-vergangene-geschenke') || '[]'
  )

  
gespeicherteVergangeneGeschenke.push({
  id: Date.now(),
  titel: vergangenerTitel.value.trim(),
  personId: vergangenePersonId.value,
  geschenktAm: datum,
  link: vergangenerGeschenklink.value.trim()
})


  localStorage.setItem(
    'geschenke-manager-vergangene-geschenke',
    JSON.stringify(gespeicherteVergangeneGeschenke)
  )

  vergangeneGeschenke.value = gespeicherteVergangeneGeschenke

  vergangenerTitel.value = ''
  vergangenePersonId.value = ''
  vergangenesSchenkdatum.value = ''
  vergangenerGeschenklink.value = ''
  vergangenesGeschenkFormularSichtbar.value = false
}

function geschenkLoeschen(geschenk) {
    alert('Das Speichern über das Backend ist noch nicht verfügbar.')
return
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
     bildDatei.value = null
  bearbeitetesGeschenkId.value = null
  formularSichtbar.value = false
}

function geschenkBildFuerApi() {
  if (!bildDatei.value) return null

  const formData = new FormData()
  formData.append('file', bildDatei.value)

  return formData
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

  bildDatei.value = datei

  const reader = new FileReader()

  reader.onload = () => {
    bild.value = reader.result
  }

  reader.readAsDataURL(datei)

  event.target.value = ''
}


function bildEntfernen() {
  bild.value = ''

bildDatei.value = null

  const dateiEingabe = document.getElementById('geschenk-bild')

  if (dateiEingabe) {
    dateiEingabe.value = ''
  }
}

function aufgabenFuerApi() {
  return aufgaben.value.map(aufgabe => ({
    text: aufgabe.text.trim(),
    done: aufgabe.erledigt
  }))
}

function neueAufgabeFuerApi() {
  return {
    text: neueAufgabe.value.trim()
  }
}

function aufgabeAktualisierenFuerApi(aufgabe) {
  return {
    text: aufgabe.text.trim(),
    done: aufgabe.erledigt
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

bildDatei.value = null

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

  const anlass = anlaesse.value.find(
    anlass => anlass.id === anlassId
  )

  if (!anlass) return 'Unbekannter Anlass'

  if (anlass.kind === 'CHRISTMAS') return '🎄 Weihnachten'
  if (anlass.kind === 'BIRTHDAY') return '🎂 Geburtstag'

  return anlass.name
}

function geschenkStatusFuerApi(geschenk) {
  const aufgaben = geschenk.aufgaben || []

  if (aufgaben.length === 0) {
    return 'IN_PROGRESS'
  }

  const alleErledigt = aufgaben.every(
    aufgabe => aufgabe.erledigt
  )

  return alleErledigt ? 'READY' : 'IN_PROGRESS'
}

function geschenkStatusAusApi(status) {
  switch (status) {
    case 'IN_PROGRESS':
      return 'In Arbeit'
    case 'READY':
      return 'Fertig'
    case 'GIVEN':
      return 'Verschenkt'
    default:
      return 'Offen'
  }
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
    <p v-if="apiLaedt">
  Daten werden geladen ...
</p>

<p v-if="apiFehler" class="api-fehler" role="alert">
  {{ apiFehler }}
</p>

<p v-if="geschenkApiHinweis" class="api-hinweis">
  {{ geschenkApiHinweis }}
</p>

<button
  v-if="apiFehler && !apiLaedt"
  @click="geschenkeSeiteLaden"
>
  Erneut versuchen
</button>
<button
  type="button"
  class="btn-vergangen-hinzufuegen"
  :disabled="apiLaedt || !apiDatenGeladen"
  @click="vergangenesGeschenkFormularSichtbar = !vergangenesGeschenkFormularSichtbar"
>
  + Vergangenes Geschenk hinzufügen
</button>

<div
  v-if="vergangenesGeschenkFormularSichtbar"
  class="vergangenes-geschenk-formular"
>
  <h2>Vergangenes Geschenk erfassen</h2>

  <label for="vergangener-titel">Geschenk</label>
  <input
    id="vergangener-titel"
    v-model="vergangenerTitel"
    type="text"
    placeholder="z. B. Konzertkarten"
  />

  <label for="vergangene-person">Beschenkte Person</label>
  <select
    id="vergangene-person"
    v-model="vergangenePersonId"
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

  <label for="vergangenes-datum">Tatsächliches Schenkdatum</label>
  <input
    id="vergangenes-datum"
    v-model="vergangenesSchenkdatum"
    type="date"
    :max="heutigesDatum"
  />

<label for="vergangener-geschenklink">
  Link zum Geschenk (optional)
</label>

<input
  id="vergangener-geschenklink"
  v-model="vergangenerGeschenklink"
  type="url"
  placeholder="https://www.beispiel.de"
/>

  <div class="vergangenes-geschenk-aktionen">
    <button
      type="button"
      class="btn-bestaetigen"
      @click="vergangenesGeschenkSpeichern"
      disabled
    >
      ✓ Geschenk speichern
    </button>

    <button
      type="button"
      class="btn-abbrechen"
      @click="vergangenesGeschenkFormularSichtbar = false"
    >
      Abbrechen
    </button>
  </div>
</div>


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
  :value="anlassIdFuerApi('weihnachten')"
>
  🎄 Weihnachten
</option>

<option
  v-if="geburtstagVerfuegbar"
  :value="anlassIdFuerApi('geburtstag')"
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
  disabled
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



    <div v-if="geschenkApiVerfuegbar && geschenke.length === 0">
  <p>Du hast noch keine Geschenke geplant.</p>
</div>

<div v-else-if="geschenkApiVerfuegbar && geschenke.length > 0">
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
  :checked="aufgabe.erledigt"
  disabled
/>
    {{ aufgabe.text }}
  </label>
</li>

  </ul>
</div>


<button
  type="button"
  @click="geschenkAlsVerschenktMarkieren(geschenk)"
    disabled
  >
  🎁 Als verschenkt markieren
</button>

<div
  v-if="zuVerschenkendesGeschenkId === geschenk.id"
  class="schenkdatum-formular"
>
  <label :for="'schenkdatum-' + geschenk.id">
    Tatsächliches Schenkdatum
  </label>

  <input
    :id="'schenkdatum-' + geschenk.id"
    v-model="schenkdatum"
    type="date"
    :max="heutigesDatum"
  />

  <div class="schenkdatum-aktionen">
    <button
      type="button"
      class="btn-bestaetigen"
      @click="verschenkenBestaetigen(geschenk)"
      disabled
    >
      ✓ Verschenken bestätigen
    </button>

    <button
      type="button"
      class="btn-abbrechen"
      @click="verschenkenAbbrechen"
    >
      Abbrechen
    </button>
  </div>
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
  disabled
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

.schenkdatum-formular {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  margin: 16px 0;
  padding: 18px;
  background-color: #f8fafc;
  border: 1px solid #dce3ef;
  border-radius: 12px;
}

.schenkdatum-formular label {
  font-weight: 600;
}

.schenkdatum-formular input[type="date"] {
  padding: 10px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  font: inherit;
  background-color: white;
}

.schenkdatum-aktionen {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 4px;
}

.schenkdatum-aktionen button {
  padding: 10px 16px;
  border: none;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.btn-bestaetigen {
  background-color: #2563eb;
  color: white;
}

.btn-bestaetigen:hover {
  background-color: #1d4ed8;
}

.btn-abbrechen {
  background-color: #e2e8f0;
  color: #334155;
}

.btn-abbrechen:hover {
  background-color: #cbd5e1;
}

.btn-vergangen-hinzufuegen {
  padding: 10px 16px;
  margin: 16px 0;
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.btn-vergangen-hinzufuegen:hover {
  background-color: #3d4b66;
}

.vergangenes-geschenk-formular {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  max-width: 500px;
  padding: 20px;
  margin: 12px 0 28px;
  background-color: #f8fafc;
  border: 1px solid #dce3ef;
  border-radius: 12px;
}

.vergangenes-geschenk-formular h2 {
  margin: 0 0 8px;
}

.vergangenes-geschenk-formular label {
  font-weight: 600;
}

.vergangenes-geschenk-formular input,
.vergangenes-geschenk-formular select {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background-color: white;
  font: inherit;
}

.vergangenes-geschenk-aktionen {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
}

.vergangenes-geschenk-aktionen button {
  padding: 10px 16px;
  border: none;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}
.api-fehler {
  color: #b91c1c;
  margin: 16px 0;
}

.api-hinweis {
  color: #64748b;
  font-size: 14px;
}

button:disabled,
input:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
