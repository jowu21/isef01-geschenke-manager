


<script setup>

import { ref, onMounted, computed, nextTick } from 'vue'
import { API_BASIS_URL, apiSchreiben } from '../api.js'
import TagAuswahl from './TagAuswahl.vue'
import ReaktionsAuswahl from './ReaktionsAuswahl.vue'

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
const vergangeneTagIds = ref([])
const vergangeneReaktion = ref(null)
const schenkreaktion = ref(null)

const bearbeitetesGeschenkId = ref(null)
const formularSichtbar = ref(false)

const zuVerschenkendesGeschenkId = ref(null)
const schenkdatum = ref('')
const heutigesDatum = new Date().toLocaleDateString('sv-SE')
function schenkdatumIstGueltig(datum) {
  const heute = new Date().toLocaleDateString('sv-SE')

  return (
    /^\d{4}-\d{2}-\d{2}$/.test(datum) &&
    !Number.isNaN(new Date(`${datum}T12:00:00`).getTime()) &&
    new Date(`${datum}T12:00:00`).toLocaleDateString('sv-SE') === datum &&
    datum <= heute
  )
}
const vergangenesDatumFehler = ref(false)
const schenkdatumFehler = ref(false)

function datumHatFehler(event) {
  const feld = event.target

  return (
    feld.validity.badInput ||
    (feld.value !== '' && !schenkdatumIstGueltig(feld.value))
  )
}
const titel = ref('')

const beschreibung = ref('')
const ausgewaehlteTagIds = ref([])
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
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value),
    tagIds: [...ausgewaehlteTagIds.value],
    givenDate: null,
    reaction: null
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

async function geschenkAufgabenSynchronisieren(apiGeschenk) {
  let aktuellerStand = apiGeschenk

  const gewuenschteAufgaben = aufgaben.value.map(
    aufgabe => ({ ...aufgabe })
  )

  for (const aufgabe of gewuenschteAufgaben) {
    let vorhandeneAufgabe = aktuellerStand.tasks.find(
      eintrag => eintrag.id === aufgabe.id
    )

    if (!vorhandeneAufgabe) {
      const bisherigeIds = new Set(
        aktuellerStand.tasks.map(eintrag => eintrag.id)
      )

      aktuellerStand = await apiSchreiben(
        `/gifts/${apiGeschenk.id}/tasks`,
        'POST',
        { text: aufgabe.text.trim() }
      )

      vorhandeneAufgabe = aktuellerStand.tasks.find(
        eintrag => !bisherigeIds.has(eintrag.id)
      )

      if (!vorhandeneAufgabe) {
        throw new Error('Die neue Aufgabe konnte nicht zugeordnet werden.')
      }

      const formularAufgabe = aufgaben.value.find(
        eintrag => eintrag.id === aufgabe.id
      )

      if (formularAufgabe) {
        formularAufgabe.id = vorhandeneAufgabe.id
      }

      aufgabe.id = vorhandeneAufgabe.id
    }

    if (
      vorhandeneAufgabe.text !== aufgabe.text.trim() ||
      vorhandeneAufgabe.done !== aufgabe.erledigt
    ) {
      aktuellerStand = await apiSchreiben(
        `/gifts/${apiGeschenk.id}/tasks/${aufgabe.id}`,
        'PUT',
        aufgabeAktualisierenFuerApi(aufgabe)
      )
    }
  }

  const gewuenschteIds = new Set(
    gewuenschteAufgaben.map(aufgabe => aufgabe.id)
  )

  const zuLoeschendeAufgaben = aktuellerStand.tasks.filter(
    aufgabe => !gewuenschteIds.has(aufgabe.id)
  )

  for (const aufgabe of zuLoeschendeAufgaben) {
    aktuellerStand = await apiSchreiben(
      `/gifts/${apiGeschenk.id}/tasks/${aufgabe.id}`,
      'DELETE'
    )
  }

  return aktuellerStand
}

async function geschenkSpeichern() {
  if (apiLaedt.value || !geschenkApiVerfuegbar.value) return

  if (!titel.value.trim()) {
    alert('Bitte gib einen Titel ein.')
    return
  }

  if (titel.value.trim().length > 200) {
    alert('Der Titel darf maximal 200 Zeichen enthalten.')
    return
  }

  if (!ausgewaehlterAnlass.value) {
    alert('Bitte wähle einen Anlass aus.')
    return
  }

  if (beschreibung.value.length > 2000) {
    alert('Die Beschreibung darf maximal 2000 Zeichen enthalten.')
    return
  }

  if (
    link.value.trim() &&
    (!/^https?:\/\/.+/.test(link.value.trim()) ||
      link.value.trim().length > 2000)
  ) {
    alert('Bitte gib einen gültigen Link ein.')
    return
  }

  const geschenkId = bearbeitetesGeschenkId.value

  if (!geschenkId) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    let apiGeschenk = await apiSchreiben(
      `/gifts/${geschenkId}`,
      'PUT',
      geschenkFuerApi()
    )

    apiGeschenk = await geschenkAufgabenSynchronisieren(apiGeschenk)

    if (bildDatei.value) {
      apiGeschenk = await apiSchreiben(
        `/gifts/${geschenkId}/image`,
        'PUT',
        geschenkBildFuerApi()
      )

      bildDatei.value = null
      bild.value = apiGeschenk.imageUrl || ''

    } else if (!bild.value && apiGeschenk.imageUrl) {
      await apiSchreiben(
        `/gifts/${geschenkId}/image`,
        'DELETE'
      )
    }

    bearbeitungAbbrechen()

    await geschenkeSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Nicht alle Änderungen konnten gespeichert werden. Bitte versuche es erneut.'

    console.error('Fehler beim Speichern:', fehler)

  } finally {
    apiLaedt.value = false
  }
}

function geschenkAlsVerschenktMarkieren(geschenk) {
  zuVerschenkendesGeschenkId.value = geschenk.id
  schenkdatum.value = heutigesDatum
  schenkdatumFehler.value = false
  schenkreaktion.value = null
}

function verschenkenAbbrechen() {
  zuVerschenkendesGeschenkId.value = null
  schenkdatum.value = ''
  schenkdatumFehler.value = false
  schenkreaktion.value = null
}

function schenkdatumFuerApi() {
  return schenkdatum.value || null
}

function verschenkenFuerApi(geschenk) {
  return {
    givenDate: schenkdatumFuerApi(),
    occasionId: anlassIdFuerApi(geschenk.anlassId),
    reaction: schenkreaktion.value
  }
}

async function verschenkenBestaetigen(geschenk) {
  if (apiLaedt.value || !geschenkApiVerfuegbar.value) return

  if (!schenkdatumIstGueltig(schenkdatum.value)) {
    alert('Bitte wähle ein gültiges Datum, das nicht in der Zukunft liegt.')
    return
  }

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      `/gifts/${geschenk.id}/give`,
      'POST',
      verschenkenFuerApi(geschenk)
    )

    if (bearbeitetesGeschenkId.value === geschenk.id) {
      bearbeitungAbbrechen()
    }

    verschenkenAbbrechen()

    await geschenkeSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Das Geschenk konnte nicht als verschenkt markiert werden.'

    console.error('Fehler beim Verschenken:', fehler)

  } finally {
    apiLaedt.value = false
  }
}


function vergangenesGeschenkFuerApi() {
  return {
    title: vergangenerTitel.value.trim(),
    personId: vergangenePersonId.value,
    description: null,
    url: vergangenerGeschenklink.value.trim() || null,
    givenDate: vergangenesSchenkdatum.value,
    occasionId: null,
    tagIds: [...vergangeneTagIds.value],
    reaction: vergangeneReaktion.value
  }
}

async function vergangenesGeschenkSpeichern() {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  if (!vergangenerTitel.value.trim()) {
    alert('Bitte gib einen Titel für das Geschenk ein.')
    return
  }

  if (vergangenerTitel.value.trim().length > 200) {
    alert('Der Titel darf maximal 200 Zeichen enthalten.')
    return
  }

  if (!vergangenePersonId.value) {
    alert('Bitte wähle eine Person aus.')
    return
  }

  if (!schenkdatumIstGueltig(vergangenesSchenkdatum.value)) {
    alert('Bitte wähle ein gültiges Schenkdatum, das nicht in der Zukunft liegt.')
    return
  }

  const geschenklink = vergangenerGeschenklink.value.trim()

  if (
    geschenklink &&
    (!/^https?:\/\/.+/.test(geschenklink) ||
      geschenklink.length > 2000)
  ) {
    alert('Bitte gib einen gültigen Link ein.')
    return
  }

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      '/gifts',
      'POST',
      vergangenesGeschenkFuerApi()
    )

    vergangenerTitel.value = ''
    vergangenePersonId.value = ''
    vergangenesSchenkdatum.value = ''
    vergangenesDatumFehler.value = false
    vergangenerGeschenklink.value = ''
    vergangeneTagIds.value = []
    vergangeneReaktion.value = null
    vergangenesGeschenkFormularSichtbar.value = false

    await geschenkeSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Das vergangene Geschenk konnte nicht gespeichert werden.'

    console.error('Fehler beim Speichern:', fehler)

  } finally {
    apiLaedt.value = false
  }
}

async function geschenkLoeschen(geschenk) {
  if (apiLaedt.value || !geschenkApiVerfuegbar.value) return

  const bestaetigt = confirm(
    `Möchtest du das Geschenk "${geschenk.titel}" einschließlich seiner Aufgaben und seines Bildes wirklich löschen?`
  )

  if (!bestaetigt) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      `/gifts/${geschenk.id}`,
      'DELETE'
    )

    if (bearbeitetesGeschenkId.value === geschenk.id) {
      bearbeitungAbbrechen()
    }

    if (zuVerschenkendesGeschenkId.value === geschenk.id) {
      verschenkenAbbrechen()
    }

    await geschenkeSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Das Geschenk konnte nicht gelöscht werden.'

    console.error('Fehler beim Löschen:', fehler)

  } finally {
    apiLaedt.value = false
  }
}

function bearbeitungAbbrechen() {
  bildDatei.value = null
  bearbeitetesGeschenkId.value = null
  ausgewaehlteTagIds.value = []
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

  const erlaubteBildtypen = [
    'image/jpeg',
    'image/png',
    'image/webp',
    'image/heic'
  ]

  if (!erlaubteBildtypen.includes(datei.type)) {
    alert('Bitte wähle ein Bild im Format JPEG, PNG, WebP oder HEIC.')
    event.target.value = ''
    return
  }

  if (datei.size > 15 * 1024 * 1024) {
    alert('Das Bild darf maximal 15 MB groß sein.')
    event.target.value = ''
    return
  }

  bildDatei.value = datei

  const reader = new FileReader()

  reader.onload = () => {
    if (bildDatei.value === datei) {
      bild.value = reader.result
    }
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
async function aufgabenStatusAendern(geschenk, aufgabe, erledigt) {
  if (apiLaedt.value || !geschenkApiVerfuegbar.value) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    const apiGeschenk = await apiSchreiben(
      `/gifts/${geschenk.id}/tasks/${aufgabe.id}`,
      'PUT',
      {
        text: aufgabe.text,
        done: erledigt
      }
    )

    geschenke.value = geschenke.value.map(
      eintrag => eintrag.id === geschenk.id
        ? geschenkAusApi(apiGeschenk)
        : eintrag
    )

  } catch (fehler) {
    apiFehler.value =
      'Der Aufgabenstatus konnte nicht geändert werden.'

    console.error('Fehler beim Aktualisieren:', fehler)

  } finally {
    apiLaedt.value = false
  }
}

function geschenkBearbeiten(geschenk) {
  bearbeitetesGeschenkId.value = geschenk.id

  titel.value = geschenk.titel
  beschreibung.value = geschenk.beschreibung || ''
  ausgewaehlteTagIds.value = [...(geschenk.tagIds || [])]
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
  return geschenkStatusAusApi(geschenk.status)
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

  <label for="vergangenes-datum">
  Tatsächliches Schenkdatum
</label>

<input
  id="vergangenes-datum"
  v-model="vergangenesSchenkdatum"
  type="date"
  :max="heutigesDatum"
  :class="{ 'datum-ungueltig': vergangenesDatumFehler }"
  @input="vergangenesDatumFehler = datumHatFehler($event)"
  @blur="vergangenesDatumFehler = datumHatFehler($event)"
/>

<p
  v-if="vergangenesDatumFehler"
  class="datum-fehler"
  role="alert"
>
  Bitte gib ein gültiges Datum ein
</p>

<label for="vergangener-geschenklink">
  Link zum Geschenk (optional)
</label>

<input
  id="vergangener-geschenklink"
  v-model="vergangenerGeschenklink"
  type="url"
  placeholder="https://www.beispiel.de"
/>
<label>Passende Tags (optional)</label>

<TagAuswahl
  v-model="vergangeneTagIds"
  :deaktiviert="apiLaedt"
/>
<ReaktionsAuswahl
  v-model="vergangeneReaktion"
  :deaktiviert="apiLaedt"
/>
  <div class="vergangenes-geschenk-aktionen">
    <button
      type="button"
      class="btn-bestaetigen"
      @click="vergangenesGeschenkSpeichern"
:disabled="apiLaedt || !apiDatenGeladen || !schenkdatumIstGueltig(vergangenesSchenkdatum)"
    >
      ✓ Geschenk speichern
    </button>

    <button
      type="button"
      class="btn-abbrechen"
      @click="
  vergangenesGeschenkFormularSichtbar = false;
  vergangeneTagIds = []
"
    >
      Abbrechen
    </button>
  </div>
</div>


<div v-if="formularSichtbar">
  <h2>Geschenk bearbeiten</h2>

  <fieldset
  class="geschenk-formular"
  :disabled="apiLaedt"
>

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
  disabled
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

    <label>Passende Tags (optional)</label>

<TagAuswahl
  v-model="ausgewaehlteTagIds"
  :deaktiviert="apiLaedt"
/>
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
  accept="image/jpeg,image/png,image/webp,image/heic,.heic"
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
  :disabled="apiLaedt || !geschenkApiVerfuegbar"
>
  Änderungen speichern
</button>

<button
  type="button"
  @click="bearbeitungAbbrechen"
>
  Abbrechen
</button>

</fieldset>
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
      :disabled="apiLaedt || !geschenkApiVerfuegbar || formularSichtbar"
      @change="
        aufgabenStatusAendern(
          geschenk,
          aufgabe,
          $event.target.checked
        )
      "
    />
    {{ aufgabe.text }}
  </label>
</li>

  </ul>
</div>


<button
  type="button"
  @click="geschenkAlsVerschenktMarkieren(geschenk)"
    :disabled="apiLaedt || !geschenkApiVerfuegbar"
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
  :class="{ 'datum-ungueltig': schenkdatumFehler }"
  @input="schenkdatumFehler = datumHatFehler($event)"
  @blur="schenkdatumFehler = datumHatFehler($event)"
/>

<p
  v-if="schenkdatumFehler"
  class="datum-fehler"
  role="alert"
>
  Bitte gib ein gültiges Datum ein
</p>
<ReaktionsAuswahl
  v-model="schenkreaktion"
  :deaktiviert="apiLaedt"
/>
  <div class="schenkdatum-aktionen">
    <button
      type="button"
      class="btn-bestaetigen"
      @click="verschenkenBestaetigen(geschenk)"
:disabled="apiLaedt || !geschenkApiVerfuegbar || !schenkdatumIstGueltig(schenkdatum)"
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
  :disabled="apiLaedt || !geschenkApiVerfuegbar"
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
fieldset.geschenk-formular {
  border: none;
  padding: 0;
  min-width: 0;
}
.datum-fehler {
  color: #b91c1c;
  font-size: 13px;
  margin: 4px 0 0;
}

input.datum-ungueltig {
  border: 1px solid #b91c1c !important;
}
</style>
