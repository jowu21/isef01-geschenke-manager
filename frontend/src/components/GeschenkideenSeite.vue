
<script setup>





import { ref, onMounted, computed, watch, nextTick } from 'vue'
import { API_BASIS_URL, apiSchreiben } from '../api.js'
import TeilenDialog from './TeilenDialog.vue'
import TagAuswahl from './TagAuswahl.vue'

const props = defineProps({
  ausgewaehlterEintragId: {
    type: [String, Number],
    default: null
  },
  neueIdeeAnforderung: {
  type: Number,
  default: 0
}
})

async function zurGeschenkideeScrollen() {
  if (props.ausgewaehlterEintragId == null) return

  await nextTick()

  const karte = document.querySelector(
    '.geschenkidee-hervorgehoben'
  )

  karte?.scrollIntoView({
    behavior: 'smooth',
    block: 'center'
  })
}



const titel = ref('')

const beschreibung = ref('')
const ausgewaehlteTagIds = ref([])

const link = ref('')

const bild = ref('')

const bildDatei = ref(null)

function bildEntfernen() {
  bild.value = ''

bildDatei.value = null

  const dateiEingabe = document.getElementById('bild')

  if (dateiEingabe) {
    dateiEingabe.value = ''
  }
}

function geschenkideeBildFuerApi() {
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
    bild.value = reader.result
  }

  reader.readAsDataURL(datei)

  event.target.value = ''
}

const neueAufgabe = ref('')

const aufgaben = ref([])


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

  if (aufgaben.value.length === 0 && bearbeiteteIdeeId.value !== null) {
    aufgaben.value.push({
      id: Date.now(),
      text: 'Besorgen',
      erledigt: false
    })
  }
}



const personen = ref([])

const anlaesse = ref([])
const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)
const geschenkApiVerfuegbar = ref(false)
const geschenkApiHinweis = ref('')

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

const ausgewaehlterAnlass = ref('')
const ausgewaehltePersonId = ref('')
const personensuche = ref('')
const personenlisteOffen = ref(false)
const aktiverPersonenIndex = ref(-1)

const ausgewaehltePerson = computed(() =>
  personen.value.find(
    person => person.id === ausgewaehltePersonId.value
  )
)

const gefiltertePersonen = computed(() => {
  const suchbegriff = personensuche.value.trim().toLowerCase()

  return personen.value.filter(person =>
    person.name.toLowerCase().includes(suchbegriff)
  )
})

function personenlisteOeffnen() {
  if (personenlisteOffen.value) return

  personensuche.value = ''
  aktiverPersonenIndex.value = -1
  personenlisteOffen.value = true
}

function personenlisteSchliessen() {
  personenlisteOffen.value = false
  aktiverPersonenIndex.value = -1
  personensuche.value = ''
}

function personensucheAendern(event) {
  personensuche.value = event.target.value
  ausgewaehltePersonId.value = ''
  personenlisteOffen.value = true
  aktiverPersonenIndex.value = -1
}

function personAuswaehlen(person) {
  ausgewaehltePersonId.value = person.id
  personenlisteSchliessen()
}

function personensucheTastatur(event) {
  if (event.key === 'Escape') {
    personenlisteSchliessen()
    return
  }

  if (event.key === 'Tab') {
    personenlisteSchliessen()
    return
  }

  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    personenlisteOeffnen()

    const anzahl = gefiltertePersonen.value.length

    if (!anzahl) return

    if (event.key === 'ArrowDown') {
      aktiverPersonenIndex.value =
        (aktiverPersonenIndex.value + 1) % anzahl
    } else {
      aktiverPersonenIndex.value =
        aktiverPersonenIndex.value <= 0
          ? anzahl - 1
          : aktiverPersonenIndex.value - 1
    }

    nextTick(() => {
      document.getElementById(
        `person-option-${aktiverPersonenIndex.value}`
      )?.scrollIntoView({ block: 'nearest' })
    })
  }

  if (event.key === 'Enter' && personenlisteOffen.value) {
    event.preventDefault()

    const person =
      gefiltertePersonen.value[aktiverPersonenIndex.value] ||
      (gefiltertePersonen.value.length === 1
        ? gefiltertePersonen.value[0]
        : null)

    if (person) personAuswaehlen(person)
  }
}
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
  if (!ausgewaehltePersonId.value) return false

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

const verfuegbareEigeneAnlaesse = computed(() => {
  if (!ausgewaehltePersonId.value) return []

  return anlaesse.value.filter(anlass =>
    anlass.kind === 'CUSTOM' &&
    anlass.personIds?.includes(ausgewaehltePersonId.value)
  )
})


watch(ausgewaehltePersonId, () => {
  ausgewaehlterAnlass.value = ''
  direktUmwandeln.value = false
})

watch(ausgewaehlterAnlass, (anlassId) => {
  if (!anlassId) {
    direktUmwandeln.value = false
  }
})


const geschenkideen = ref([])

function geschenkideeAusApi(apiIdee) {
  return {
    ...apiIdee,
    titel: apiIdee.title,
    beschreibung: apiIdee.description || '',
    link: apiIdee.url || '',
    anlassId: apiIdee.occasionId || '',
    bild: apiIdee.imageUrl || '',
    aufgaben: (apiIdee.tasks || []).map(aufgabe => ({
      id: aufgabe.id,
      text: aufgabe.text,
      erledigt: aufgabe.done
    }))
  }
}


function geschenkideeFuerApi() {
  return {
    title: titel.value.trim(),
    personId: ausgewaehltePersonId.value,
    description: beschreibung.value.trim() || null,
    url: link.value.trim() || null,
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value),
    tagIds: [...ausgewaehlteTagIds.value],
    givenDate: null
  }
}

function geschenkideeAktualisierenFuerApi() {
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


const sichtbareGeschenkideen = computed(() => {
  return geschenkideen.value
})

const bearbeiteteIdeeId = ref(null)

const formularSichtbar = ref(false)

const direktUmwandeln = ref(false)
function anlassNameErmitteln(anlassId) {
  if (!anlassId) return 'Kein Anlass'

  if (anlassId === 'weihnachten') return '🎄 Weihnachten'
  if (anlassId === 'geburtstag') return '🎂 Geburtstag'

  const anlass = anlaesse.value.find(
    eintrag => eintrag.id === anlassId
  )

  if (!anlass) return 'Unbekannter Anlass'

  if (anlass.kind === 'CHRISTMAS') return '🎄 Weihnachten'
  if (anlass.kind === 'BIRTHDAY') return '🎂 Geburtstag'

  return anlass.name
}


function aufgabenStatusErmitteln(idee) {
  if (!idee.aufgaben?.length) return 'Keine Aufgaben'

  const erledigteAufgaben = idee.aufgaben.filter(
    aufgabe => aufgabe.erledigt
  )

  return `${erledigteAufgaben.length} von ${idee.aufgaben.length} erledigt`
}


function geschenkideeStatusErmitteln(idee) {
  return 'Idee'
}



function sollGeschenkideeUmgewandeltWerden() {
  return direktUmwandeln.value &&
    Boolean(ausgewaehlterAnlass.value)
}


function geschenkideeUmwandelnFuerApi() {
  return {
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value)
  }
}
async function aufgabenMitApiSynchronisieren(apiIdee) {
  const gewuenschteAufgaben = aufgaben.value
    .map(aufgabe => aufgabe.text.trim())
    .filter(Boolean)

  if (gewuenschteAufgaben.length === 0) {
    gewuenschteAufgaben.push('Besorgen')
  }

  let aktuellerStand = apiIdee
  const verbleibendeAufgaben = [...gewuenschteAufgaben]
  const zuLoeschendeAufgaben = []

  for (const aufgabe of apiIdee.tasks || []) {
    const index = verbleibendeAufgaben.indexOf(aufgabe.text)

    if (index !== -1) {
      verbleibendeAufgaben.splice(index, 1)
    } else {
      zuLoeschendeAufgaben.push(aufgabe)
    }
  }

  for (const text of verbleibendeAufgaben) {
    aktuellerStand = await apiSchreiben(
      `/gifts/${apiIdee.id}/tasks`,
      'POST',
      { text }
    )
  }

  for (const aufgabe of zuLoeschendeAufgaben) {
    aktuellerStand = await apiSchreiben(
      `/gifts/${apiIdee.id}/tasks/${aufgabe.id}`,
      'DELETE'
    )
  }

  return aktuellerStand
}

async function geschenkideeSpeichern() {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  if (!titel.value.trim()) {
    alert('Bitte gib einen Titel für die Geschenkidee ein.')
    return
  }

  if (!ausgewaehltePersonId.value) {
    alert('Bitte wähle eine Person für die Geschenkidee aus.')
    return
  }

  if (titel.value.trim().length > 200) {
    alert('Der Titel darf maximal 200 Zeichen enthalten.')
    return
  }

  if (beschreibung.value.length > 2000) {
    alert('Die Beschreibung darf maximal 2000 Zeichen enthalten.')
    return
  }

  if (
    link.value.trim() &&
    !/^https?:\/\/.+/i.test(link.value.trim())
  ) {
    alert('Bitte gib einen gültigen Link ein, der mit http:// oder https:// beginnt.')
    return
  }

  apiLaedt.value = true
  apiFehler.value = ''

  let ideeGespeichert = false

  try {
  const vorherigeIdeeId = bearbeiteteIdeeId.value
  let apiIdee

    if (bearbeiteteIdeeId.value !== null) {
      apiIdee = await apiSchreiben(
        `/gifts/${bearbeiteteIdeeId.value}`,
        'PUT',
        geschenkideeAktualisierenFuerApi()
      )
    } else {
      apiIdee = await apiSchreiben(
        '/gifts',
        'POST',
        geschenkideeFuerApi()
      )
    }

    bearbeiteteIdeeId.value = apiIdee.id
    ideeGespeichert = true

    geschenkideen.value = [
      ...geschenkideen.value.filter(
        idee => idee.id !== apiIdee.id
      ),
      geschenkideeAusApi(apiIdee)
    ]

    apiIdee = await aufgabenMitApiSynchronisieren(apiIdee)

    if (bildDatei.value) {
      apiIdee = await apiSchreiben(
        `/gifts/${apiIdee.id}/image`,
        'PUT',
        geschenkideeBildFuerApi()
      )

      bildDatei.value = null
      bild.value = apiIdee.imageUrl || ''

    } else if (!bild.value && apiIdee.imageUrl) {
      apiIdee = await apiSchreiben(
        `/gifts/${apiIdee.id}/image`,
        'DELETE'
      )
    }

    if (sollGeschenkideeUmgewandeltWerden()) {
      await apiSchreiben(
        `/gifts/${apiIdee.id}/convert`,
        'POST',
        geschenkideeUmwandelnFuerApi()
      )
    }

    bearbeitenAbbrechen(false)

await geschenkideenSeiteLaden()

await zurIdeeZurueckScrollen(vorherigeIdeeId)

  } catch (fehler) {
    apiFehler.value = ideeGespeichert
      ? 'Die Geschenkidee wurde gespeichert, aber nicht alle Änderungen konnten übernommen werden. Bitte versuche es erneut.'
      : 'Die Geschenkidee konnte nicht gespeichert werden.'

    console.error('Fehler beim Speichern:', fehler)

  } finally {
    apiLaedt.value = false
  }
}



async function geschenkideeLoeschen(id) {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  const bestaetigt = confirm(
    'Möchtest du diese Geschenkidee einschließlich ihrer Aufgaben und ihres Bildes wirklich löschen?'
  )

  if (!bestaetigt) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      `/gifts/${id}`,
      'DELETE'
    )

    if (bearbeiteteIdeeId.value === id) {
      bearbeitenAbbrechen()
    }

    await geschenkideenSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Die Geschenkidee konnte nicht gelöscht werden.'

    console.error('Fehler beim Löschen:', fehler)

  } finally {
    apiLaedt.value = false
  }
}



async function geschenkideeBearbeiten(idee) {
    direktUmwandeln.value = false
  bearbeiteteIdeeId.value = idee.id

formularSichtbar.value = true

  titel.value = idee.titel
  ausgewaehltePersonId.value = idee.personId
  beschreibung.value = idee.beschreibung || ''
  ausgewaehlteTagIds.value = [...(idee.tagIds || [])]

link.value = idee.link || ''

bild.value = idee.bild || ''

bildDatei.value = null


aufgaben.value = (idee.aufgaben || []).map(
  aufgabe => ({ ...aufgabe })
)

  await nextTick()

  ausgewaehlterAnlass.value = idee.anlassId || ''
await nextTick()

document.querySelector('.geschenkidee-formular')
  ?.scrollIntoView({
    behavior: 'smooth',
    block: 'start'
  })
}

async function zurIdeeZurueckScrollen(id) {
  if (id == null) return

  await nextTick()

  document.getElementById('geschenkidee-' + id)
    ?.scrollIntoView({
      behavior: 'smooth',
      block: 'center'
    })
}

function bearbeitenAbbrechen(zurueckScrollen = true) {
  const vorherigeIdeeId = bearbeiteteIdeeId.value
    direktUmwandeln.value = false
  bearbeiteteIdeeId.value = null

  titel.value = ''
  beschreibung.value = ''
  ausgewaehlteTagIds.value = []

  const dateiEingabe = document.getElementById('bild')

  if (dateiEingabe) {
    dateiEingabe.value = ''
  }

  link.value = ''
  bild.value = ''
  bildDatei.value = null

  ausgewaehltePersonId.value = ''
personenlisteSchliessen()
ausgewaehlterAnlass.value = ''

  aufgaben.value = []
  neueAufgabe.value = ''

  formularSichtbar.value = false
  if (zurueckScrollen !== false) {
  zurIdeeZurueckScrollen(vorherigeIdeeId)
}
}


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


async function geschenkideenVonApiLaden() {
  geschenkApiVerfuegbar.value = false
  geschenkApiHinweis.value = ''

  try {
    const geladeneGeschenke = await apiListeAbrufen('/gifts')

    geschenkideen.value = geladeneGeschenke
      .filter(geschenk => geschenk.status === 'IDEA')
      .map(geschenkideeAusApi)

    geschenkApiVerfuegbar.value = true

  } catch (fehler) {
    if (fehler.status === 404) {
      geschenkApiHinweis.value =
        'Die Geschenkideenverwaltung ist momentan noch nicht verfügbar.'
    } else {
      geschenkApiHinweis.value =
        'Die Geschenkideen konnten nicht geladen werden.'
    }

    console.error('Fehler beim Laden der Geschenkideen:', fehler)
  }
}


async function geschenkideenSeiteLaden() {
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

    await geschenkideenVonApiLaden()

    await zurGeschenkideeScrollen()

  } catch (fehler) {
    apiFehler.value =
      'Die Personen und Anlässe konnten nicht geladen werden.'

    console.error('Fehler beim Laden der Seite:', fehler)
  } finally {
    apiLaedt.value = false
  }
}


onMounted(geschenkideenSeiteLaden)
watch(
  () => props.neueIdeeAnforderung,
  async (anforderung) => {
    if (!anforderung || apiLaedt.value) return

    if (formularSichtbar.value) return

    bearbeitenAbbrechen()
    formularSichtbar.value = true

    await nextTick()
  },
  { immediate: true }
)
</script>

<template>
  <section>
    <h1>Geschenkideen 🎁</h1>

    <p>Hier kannst du deine Geschenkideen verwalten.</p>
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
  @click="geschenkideenSeiteLaden"
>
  Erneut versuchen
</button>

<div class="geschenkideen-aktionen">
  <TeilenDialog
    :personen="personen"
    :deaktiviert="apiLaedt || !apiDatenGeladen"
  />

  <button
    v-if="!formularSichtbar"
    type="button"
    class="hinzufuegen-button"
    :disabled="apiLaedt || !apiDatenGeladen"
    @click="formularSichtbar = true"
  >
    + Geschenkidee hinzufügen
  </button>
</div>

<div v-if="formularSichtbar">

<div class="geschenkidee-formular">

<h2>
  {{ bearbeiteteIdeeId !== null
    ? 'Geschenkidee bearbeiten'
    : 'Neue Geschenkidee erstellen' }}
</h2>


<label for="titel">Titel der Geschenkidee</label>

<input
  id="titel"
  v-model="titel"
  type="text"

maxlength="200"

  placeholder="z. B. Konzertkarten"
/>


<label for="person">Für welche Person?</label>

<div
  class="personen-combobox"
  @focusout="personenlisteSchliessen"
>
  <div class="personen-eingabe">
    <input
      id="person"
      type="text"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      aria-controls="personen-auswahlliste"
      aria-required="true"
      :aria-expanded="personenlisteOffen"
      :aria-activedescendant="
        personenlisteOffen && aktiverPersonenIndex >= 0
          ? `person-option-${aktiverPersonenIndex}`
          : undefined
      "
      :value="
        personenlisteOffen
          ? personensuche
          : ausgewaehltePerson?.name || ''
      "
      :placeholder="
        ausgewaehltePerson?.name ||
        'Person suchen oder auswählen …'
      "
      :disabled="bearbeiteteIdeeId !== null || apiLaedt"
      @focus="personenlisteOeffnen"
      @click="personenlisteOeffnen"
      @input="personensucheAendern"
      @keydown="personensucheTastatur"
    />

    <button
      type="button"
      class="personen-pfeil"
      tabindex="-1"
      aria-label="Personenliste umschalten"
      :disabled="bearbeiteteIdeeId !== null || apiLaedt"
      @mousedown.prevent
      @click="
        personenlisteOffen
          ? personenlisteSchliessen()
          : personenlisteOeffnen()
      "
    >
      {{ personenlisteOffen ? '▴' : '▾' }}
    </button>
  </div>

  <div
    v-if="personenlisteOffen"
    class="personen-auswahlliste"
  >
    <ul
      id="personen-auswahlliste"
      role="listbox"
      aria-label="Verfügbare Personen"
    >
      <li
        v-for="(person, index) in gefiltertePersonen"
        :id="`person-option-${index}`"
        :key="person.id"
        role="option"
        :aria-selected="person.id === ausgewaehltePersonId"
        :class="{
          'person-aktiv': index === aktiverPersonenIndex,
          'person-ausgewaehlt':
            person.id === ausgewaehltePersonId
        }"
        @mousedown.prevent
        @click="personAuswaehlen(person)"
      >
        {{ person.name }}

        <span v-if="person.id === ausgewaehltePersonId">
          ✓
        </span>
      </li>
    </ul>

    <p
      v-if="gefiltertePersonen.length === 0"
      class="personensuche-hinweis"
      role="status"
    >
      Keine passende Person gefunden.
    </p>
  </div>
</div>
<label for="beschreibung">Beschreibung (optional)</label>

<textarea
  id="beschreibung"
  v-model="beschreibung"

maxlength="2000"

  placeholder="z. B. Konzertkarten für die Lieblingsband"
  rows="4"
></textarea>
<label>Passende Tags (optional)</label>

<TagAuswahl
  v-model="ausgewaehlteTagIds"
  :deaktiviert="apiLaedt"
/>
<label for="link">Link zur Geschenkidee (optional)</label>
<input
  id="link"
  v-model="link"
  type="url"

maxlength="2000"

  placeholder="https://www.beispiel.de"
/>


<label for="bild">Bild zur Geschenkidee (optional)</label>
<input
  id="bild"
  type="file"
  accept="image/jpeg,image/png,image/webp,image/heic,.heic"
  @change="bildAuswaehlen"
/>

<img
  v-if="bild"
  :src="bild"
  alt="Vorschau der Geschenkidee"
  style="max-width: 200px; max-height: 200px; object-fit: contain;"
/>

<button
  v-if="bild"
  type="button"
  @click="bildEntfernen"
>
  🗑️ Bild entfernen
</button>


<label for="anlass">Geplanter Anlass (optional)</label>

<select id="anlass" v-model="ausgewaehlterAnlass">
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
    
v-for="anlass in verfuegbareEigeneAnlaesse"

    :key="anlass.id"
    :value="anlass.id"
  >
    {{ anlass.name }}
  </option>
</select>
<label
  v-if="ausgewaehlterAnlass"
  class="umwandeln-option"
>
  <input
    type="checkbox"
    v-model="direktUmwandeln"
  />

  Direkt in ein Geschenk umwandeln
</label>

<p v-if="direktUmwandeln" class="api-hinweis">
  Die Geschenkidee wird als Geschenk gespeichert.
  Die vorhandenen Aufgaben bleiben erhalten.
</p>


<label for="neueAufgabe">Aufgabe hinzufügen (optional)</label>

<input
  id="neueAufgabe"
  v-model="neueAufgabe"
  type="text"

maxlength="200"

  placeholder="z. B. Geschenk bestellen"
/>

<button type="button" @click="aufgabeHinzufuegen">
  Aufgabe hinzufügen
</button>


<ul v-if="aufgaben.length > 0">
  <li v-for="aufgabe in aufgaben" :key="aufgabe.id">
    {{ aufgabe.text }}

    <button
      type="button"
      @click="aufgabeLoeschen(aufgabe.id)"
    >
      Entfernen
    </button>
  </li>
</ul>


<button type="button" @click="geschenkideeSpeichern" :disabled="apiLaedt || !apiDatenGeladen">
  {{ bearbeiteteIdeeId !== null ? 'Änderungen speichern' : 'Geschenkidee speichern' }}
</button>

<button
  type="button"
  @click="bearbeitenAbbrechen"
  :disabled="apiLaedt"
>
  Abbrechen
</button>

</div>
</div>

<h2>Meine Geschenkideen</h2>


<p v-if="geschenkApiVerfuegbar && sichtbareGeschenkideen.length === 0">
  Noch keine Geschenkideen vorhanden.
</p>


<div
  v-for="idee in sichtbareGeschenkideen"
  :key="idee.id"
:id="'geschenkidee-' + idee.id"
class="geschenkidee-karte"
  
:class="{
  'geschenkidee-hervorgehoben':
    props.ausgewaehlterEintragId != null &&
    String(props.ausgewaehlterEintragId) === String(idee.id)
}"

>

  <h3>{{ idee.titel }}</h3>

<img
  v-if="idee.bild"
  :src="idee.bild"
  :alt="'Bild zu ' + idee.titel"
  style="max-width: 200px; max-height: 200px; object-fit: contain;"
/>


<p>
  <strong>Status:</strong>
  
<span
  class="status-badge"
  :style="{
    backgroundColor:
      geschenkideeStatusErmitteln(idee) === 'Fertig' ? '#d4edda' :
      geschenkideeStatusErmitteln(idee) === 'In Arbeit' ? '#fff3cd' :
      '#f1f3f5',
    color:
      geschenkideeStatusErmitteln(idee) === 'Fertig' ? '#155724' :
      geschenkideeStatusErmitteln(idee) === 'In Arbeit' ? '#856404' :
      '#495057'
  }"
>
  {{ geschenkideeStatusErmitteln(idee) }}
</span>

</p>


<p>
  <strong>Geplanter Anlass:</strong>
  {{ anlassNameErmitteln(idee.anlassId) }}
</p>

  <p>
    <strong>Person:</strong>
    {{ personen.find(person => person.id === idee.personId)?.name }}
  </p>

  <p v-if="idee.beschreibung">
    <strong>Beschreibung:</strong> {{ idee.beschreibung }}
  </p>

<p v-if="idee.link">
  <strong>Link:</strong>
  <a
    :href="idee.link"
    target="_blank"
    rel="noopener noreferrer"
  >
    Geschenkidee ansehen 🔗
  </a>
</p>

<div v-if="idee.aufgaben?.length > 0">
  

<strong>
  Aufgaben: {{ aufgabenStatusErmitteln(idee) }}
</strong>


 
<ul>
  <li v-for="aufgabe in idee.aufgaben" :key="aufgabe.id">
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

<button type="button" @click="geschenkideeBearbeiten(idee)">
  Geschenkidee bearbeiten
</button>

<button
  type="button"
  @click="geschenkideeLoeschen(idee.id)"
  :disabled="apiLaedt || !geschenkApiVerfuegbar"
>
    Geschenkidee löschen
</button>

</div>


  </section>
</template>


<style scoped>
.geschenkidee-karte {
  background-color: white;
  border: 1px solid #dce3ef;
  border-radius: 16px;
  padding: 24px;
  margin-bottom: 20px;
}

.geschenkidee-karte h3 {
  margin-top: 0;
  margin-bottom: 12px;
}

.geschenkidee-karte p {
  margin: 8px 0;
}

.geschenkidee-karte button {
  margin-top: 12px;
  margin-right: 8px;
}

.geschenkidee-formular {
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

.geschenkidee-formular h2 {
  margin: 0 0 8px;
}

.geschenkidee-formular label {
  font-weight: 600;
}

.geschenkidee-formular input:not([type="checkbox"]),
.geschenkidee-formular select,
.geschenkidee-formular textarea {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background-color: white;
  font: inherit;
}

.geschenkidee-formular textarea {
  resize: vertical;
}

.geschenkidee-formular textarea {
  resize: vertical;
}

.geschenkideen-aktionen {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin: 8px 0 24px;
}

.geschenkideen-aktionen :deep(.teilen-button),
.hinzufuegen-button {
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 6px;
  padding: 10px 16px;
  font: inherit;
  font-weight: normal;
  cursor: pointer;
  margin: 0;
}

.hinzufuegen-button:hover {
  background-color: #36445f;
}

.status-badge {
  display: inline-block;
  padding: 5px 12px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: 600;
}

.geschenkidee-hervorgehoben {
  border: 2px solid #2563eb;
  background-color: #eff6ff;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}
.api-fehler {
  color: #b91c1c;
  margin: 16px 0;
}

.api-hinweis {
  color: #64748b;
  font-size: 14px;
}

button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.geschenkidee-formular .umwandeln-option {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: normal;
  margin-top: 4px;
}

.umwandeln-option input[type="checkbox"] {
  width: auto;
}
.personen-combobox {
  position: relative;
  width: 100%;
}

.personen-eingabe {
  position: relative;
  width: 100%;
}

.personen-eingabe input {
  padding-right: 44px;
}

.personen-eingabe .personen-pfeil {
  position: absolute;
  right: 4px;
  top: 50%;
  transform: translateY(-50%);
  background: transparent;
  color: #253047;
  border: none;
  padding: 8px 12px;
  margin: 0;
  cursor: pointer;
  font-size: 18px;
}

.personen-auswahlliste {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  z-index: 20;
  background: white;
  border: 1px solid #dce3ef;
  border-radius: 8px;
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.12);
  max-height: 220px;
  overflow-y: auto;
}

.personen-auswahlliste ul {
  list-style: none;
  padding: 4px;
  margin: 0;
}

.personen-auswahlliste li {
  display: flex;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 5px;
  cursor: pointer;
}

.personen-auswahlliste li:hover,
.personen-auswahlliste .person-aktiv {
  background: #eff6ff;
}

.personen-auswahlliste .person-ausgewaehlt {
  color: #2563eb;
  font-weight: 600;
}

.personensuche-hinweis {
  padding: 12px;
  margin: 0;
  color: #64748b;
  font-size: 14px;
}
</style>

