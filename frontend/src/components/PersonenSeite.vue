
<script setup>

import { ref, computed, onMounted, nextTick } from 'vue'
import { apiSchreiben } from '../api.js'
import TagAuswahl from './TagAuswahl.vue'
import ReaktionsAuswahl from './ReaktionsAuswahl.vue'
import TeilenDialog from './TeilenDialog.vue'

const API_BASIS_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'

async function apiAntwortPruefen(response) {
  
if (!response.ok) {
  const fehlerdaten = await response.json().catch(() => null)

  const fehlercode = fehlerdaten?.code

  throw new Error(
    fehlercode
      ? `API-Fehler: ${fehlercode} (HTTP ${response.status})`
      : `API-Anfrage fehlgeschlagen (HTTP ${response.status})`
  )
}


  return response.json()
}



function itemsAusApi(apiAntwort) {
  if (!Array.isArray(apiAntwort?.items)) {
    throw new Error('Ungültiges Listenformat der API-Antwort')
  }

  return apiAntwort.items
}


const emit = defineEmits(['eintrag-oeffnen'])

function eintragAnklicken(typ, id) {
  emit('eintrag-oeffnen', typ, id)
}

const formularSichtbar = ref(false)

const apiFehler = ref('')

const apiLaedt = ref(false)

const apiDatenGeladen = ref(false)
const geschenkApiVerfuegbar = ref(false)
const geschenkApiHinweis = ref('')

const name = ref('')
const beziehung = ref('')

const notiz = ref('')
const ausgewaehlteTagIds = ref([])

const geburtstag = ref('')
const geburtsjahr = ref('')

const geburtstagAktiv = ref(true)
const weihnachtenAktiv = ref(true)

const eigeneAnlaesse = ref([])

const festeAnlaesseAusApi = ref([])

function anlassAusApi(apiAnlass) {
  return {
    ...apiAnlass,
    personenIds: apiAnlass.personIds || []
  }
}


function eigeneAnlaesseAusApi(apiAnlaesse) {
  return apiAnlaesse
    .filter(anlass => anlass.kind === 'CUSTOM')
    .map(anlassAusApi)
}

function anlassListeAusApi(apiAntwort) {
  return eigeneAnlaesseAusApi(
    itemsAusApi(apiAntwort)
  )
}

function festeAnlaesseFiltern(apiAnlaesse) {
  return apiAnlaesse.filter(
    anlass =>
      anlass.kind === 'BIRTHDAY' ||
      anlass.kind === 'CHRISTMAS'
  )
}

async function anlaesseVonApiLaden() {
  try {
    
const response = await fetch(`${API_BASIS_URL}/occasions`, {
  credentials: 'include'
})

const daten = await apiAntwortPruefen(response)

festeAnlaesseAusApi.value = festeAnlaesseFiltern(
  itemsAusApi(daten)
)

return anlassListeAusApi(daten)


    
  } catch (fehler) {
    apiFehler.value = 'Die Anlässe konnten nicht geladen werden.'
    console.error('Fehler beim Laden der Anlässe:', fehler)
    return null
  }
}


const ausgewaehlteAnlassIds = ref([])


const personen = ref([])

async function personenSeiteLaden() {
  apiLaedt.value = true
  apiFehler.value = ''
  apiDatenGeladen.value = false

  try {
    const [geladenePersonen, geladeneGeschenke, geladeneAnlaesse] =
      await Promise.all([
        personenVonApiLaden(),
        geschenkeVonApiLaden(),
        anlaesseVonApiLaden()
      ])

    if (
  geladenePersonen === null ||
  geladeneAnlaesse === null
) {
      apiFehler.value =
        'Die Daten konnten nicht vollständig geladen werden. Bitte versuche es erneut.'
      return false
    }

    personen.value = geladenePersonen
    eigeneAnlaesse.value = geladeneAnlaesse

    if (geladeneGeschenke !== null) {
  geschenkideen.value = geladeneGeschenke.ideen
  geschenke.value = geladeneGeschenke.geplant
  vergangeneGeschenke.value = geladeneGeschenke.vergangen
}
    apiDatenGeladen.value = true

    return true
  } finally {
    apiLaedt.value = false
  }
}

const sortiertePersonen = computed(() => {
  return [...personen.value].sort((a, b) =>
    a.name.localeCompare(b.name, 'de')
  )
})


const bearbeitetePersonId = ref(null)

const geoeffnetePersonIds = ref([])

const allePersonenGeoeffnet = computed(() =>
  personen.value.length > 0 &&
  personen.value.every(person =>
    geoeffnetePersonIds.value.includes(person.id)
  )
)

function personAufklappen(personId) {
  if (geoeffnetePersonIds.value.includes(personId)) {
    geoeffnetePersonIds.value =
      geoeffnetePersonIds.value.filter(id => id !== personId)
  } else {
    geoeffnetePersonIds.value.push(personId)
  }
}

function allePersonenUmschalten() {
  geoeffnetePersonIds.value = allePersonenGeoeffnet.value
    ? []
    : personen.value.map(person => person.id)
}

const geoeffneteKategorien = ref({})

const geoeffnetesVergangenesGeschenkId = ref(null)

const bearbeitetesVergangenesGeschenkId = ref(null)
const bearbeiteterGeschenktitel = ref('')
const bearbeitetesSchenkdatum = ref('')
const bearbeitetesSchenkdatumFehler = ref(false)

function schenkdatumIstGueltig(datum) {
  const heute = new Date().toLocaleDateString('sv-SE')

  return (
    /^\d{4}-\d{2}-\d{2}$/.test(datum) &&
    !Number.isNaN(new Date(`${datum}T12:00:00`).getTime()) &&
    new Date(`${datum}T12:00:00`).toLocaleDateString('sv-SE') === datum &&
    datum <= heute
  )
}

function schenkdatumHatFehler(event) {
  const feld = event.target

  return (
    feld.validity.badInput ||
    (feld.value !== '' && !schenkdatumIstGueltig(feld.value))
  )
}
const bearbeiteterGeschenklink = ref('')
const bearbeiteteReaktion = ref(null)

function vergangenesGeschenkFuerApi(geschenk) {
  return {
    title: bearbeiteterGeschenktitel.value.trim(),
    description: geschenk.beschreibung || null,
    url: bearbeiteterGeschenklink.value.trim() || null,
    occasionId: geschenk.occasionId || null,
    tagIds: geschenk.tagIds || [],
    givenDate: bearbeitetesSchenkdatum.value,
    reaction: bearbeiteteReaktion.value
  }
}

async function vergangenesGeschenkAenderungenSpeichern() {
  if (apiLaedt.value) return

  const titel = bearbeiteterGeschenktitel.value.trim()
  const datum = bearbeitetesSchenkdatum.value
  const link = bearbeiteterGeschenklink.value.trim()

  if (!titel || titel.length > 200) {
    alert('Bitte gib einen Geschenktitel mit maximal 200 Zeichen ein.')
    return
  }

  if (link.length > 2000 || (link && !/^https?:\/\/.+/i.test(link))) {
    alert('Bitte gib einen gültigen Link ein.')
    return
  }

  if (bearbeitetesSchenkdatumFehler.value || !schenkdatumIstGueltig(datum)) {
  bearbeitetesSchenkdatumFehler.value = true
  return
}

  const geschenk = vergangeneGeschenke.value.find(
    eintrag => eintrag.id === bearbeitetesVergangenesGeschenkId.value
  )

  if (!geschenk) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      `/gifts/${geschenk.id}`,
      'PUT',
      vergangenesGeschenkFuerApi(geschenk)
    )

    vergangenesGeschenkBearbeitenAbbrechen()
    await personenSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Das vergangene Geschenk konnte nicht gespeichert werden.'

    console.error('Fehler beim Speichern:', fehler)

  } finally {
    apiLaedt.value = false
  }
}

function vergangenesGeschenkBearbeitenAbbrechen() {
  bearbeitetesVergangenesGeschenkId.value = null
  bearbeiteterGeschenktitel.value = ''
  bearbeitetesSchenkdatum.value = ''
  bearbeitetesSchenkdatumFehler.value = false
  bearbeiteterGeschenklink.value = ''
  bearbeiteteReaktion.value = null
}

function vergangenesGeschenkBearbeiten(geschenk) {
  if (apiLaedt.value) return

  bearbeitetesVergangenesGeschenkId.value = geschenk.id
  bearbeiteterGeschenktitel.value = geschenk.titel
  bearbeitetesSchenkdatum.value = geschenk.geschenktAm || ''
  bearbeitetesSchenkdatumFehler.value = false
  bearbeiteterGeschenklink.value = geschenk.link || ''
  bearbeiteteReaktion.value = geschenk.reaction ?? null
}

async function vergangenesGeschenkLoeschen(geschenk) {
  if (apiLaedt.value) return

  const bestaetigt = confirm(
    `Möchtest du das vergangene Geschenk "${geschenk.titel}" wirklich löschen?`
  )

  if (!bestaetigt) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(`/gifts/${geschenk.id}`, 'DELETE')

    if (bearbeitetesVergangenesGeschenkId.value === geschenk.id) {
      vergangenesGeschenkBearbeitenAbbrechen()
    }

    if (geoeffnetesVergangenesGeschenkId.value === geschenk.id) {
      geoeffnetesVergangenesGeschenkId.value = null
    }

    await personenSeiteLaden()

  } catch (fehler) {
    apiFehler.value =
      'Das vergangene Geschenk konnte nicht gelöscht werden.'

    console.error('Fehler beim Löschen:', fehler)

  } finally {
    apiLaedt.value = false
  }
}


function vergangenesGeschenkAnklicken(id) {
  geoeffnetesVergangenesGeschenkId.value =
    geoeffnetesVergangenesGeschenkId.value === id ? null : id
}

function schenkdatumFormatieren(datum) {
  if (!datum) return 'Kein Datum angegeben'

  const [jahr, monat, tag] = datum.split('-')
  return `${tag}.${monat}.${jahr}`
}

const geschenkideen = ref([])

function geschenkAusApi(apiGeschenk) {
  return {
    ...apiGeschenk,
    titel: apiGeschenk.title,
    beschreibung: apiGeschenk.description || '',
    link: apiGeschenk.url || '',
    bild: apiGeschenk.imageUrl || '',
    geschenktAm: apiGeschenk.givenDate || ''
  }
}



function geschenkeAusApiAufteilen(apiGeschenke) {
  const geschenke = apiGeschenke.map(geschenkAusApi)

  return {
    ideen: geschenke.filter(
      geschenk => geschenk.status === 'IDEA'
    ),
    geplant: geschenke.filter(
      geschenk =>
        geschenk.status === 'IN_PROGRESS' ||
        geschenk.status === 'READY'
    ),
    vergangen: geschenke.filter(
      geschenk => geschenk.status === 'GIVEN'
    )
  }
}

function geschenkeListeAusApi(apiAntwort) {
  return geschenkeAusApiAufteilen(
    itemsAusApi(apiAntwort)
  )
}

async function geschenkeVonApiLaden() {
  geschenkApiVerfuegbar.value = false
  geschenkApiHinweis.value = ''

  geschenkideen.value = []
  geschenke.value = []
  vergangeneGeschenke.value = []

  try {
    const response = await fetch(
      `${API_BASIS_URL}/gifts`,
      { credentials: 'include' }
    )

    const daten = await apiAntwortPruefen(response)
    const ergebnis = geschenkeListeAusApi(daten)

    geschenkApiVerfuegbar.value = true

    return ergebnis
  } catch (fehler) {
    geschenkApiHinweis.value =
      'Die Geschenkdaten sind momentan nicht verfügbar.'

    console.error('Fehler beim Laden der Geschenke:', fehler)

    return null
  }
}



function geschenkideenDerPerson(personId) {
  return geschenkideen.value.filter(
    idee => idee.personId === personId
  )
}

const geschenke = ref([])

function geschenkeDerPerson(personId) {
  return geschenke.value.filter(
    geschenk => geschenk.personId === personId
  )
}

const vergangeneGeschenke = ref([])

function vergangeneGeschenkeDerPerson(personId) {
  return vergangeneGeschenke.value.filter(
    geschenk => geschenk.personId === personId
  )
}


function kategorieAufklappen(personId, kategorie) {
  const schluessel = `${personId}-${kategorie}`

  geoeffneteKategorien.value[schluessel] =
    !kategorieIstOffen(personId, kategorie)
}

function kategorieIstOffen(personId, kategorie) {
  const schluessel = `${personId}-${kategorie}`

  return geoeffneteKategorien.value[schluessel] ?? true
}



function geburtstagFuerApi() {
  if (!geburtstag.value) {
    return null
  }

  const [tag, monat] = geburtstag.value.split('.').map(Number)

  return {
    day: tag,
    month: monat,
    year: geburtsjahr.value ? Number(geburtsjahr.value) : null
  }
}

function anlassIdsFuerApi() {
  const ids = [...ausgewaehlteAnlassIds.value]

  
const geburtstagsAnlass = festeAnlaesseAusApi.value.find(
  anlass => anlass.kind === 'BIRTHDAY'
)


  
const weihnachtsAnlass = festeAnlaesseAusApi.value.find(
  anlass => anlass.kind === 'CHRISTMAS'
)


  if (geburtstag.value && geburtstagAktiv.value && geburtstagsAnlass) {
    ids.push(geburtstagsAnlass.id)
  }

  if (weihnachtenAktiv.value && weihnachtsAnlass) {
    ids.push(weihnachtsAnlass.id)
  }

  return [...new Set(ids)]
}

function personFuerApi() {
  return {
    name: name.value.trim(),
    relation: beziehung.value.trim(),
    birthday: geburtstagFuerApi(),
    note: notiz.value.trim() || null,
    occasionIds: anlassIdsFuerApi(),
    tagIds: [...ausgewaehlteTagIds.value]
  }
}

function personAusApi(apiPerson) {
  const birthday = apiPerson.birthday

  return {
    ...apiPerson,

occasionIds: apiPerson.occasionIds || [],

    beziehung: apiPerson.relation,
    notiz: apiPerson.note || '',
    geburtstag: birthday
      ? `${String(birthday.day).padStart(2, '0')}.${String(birthday.month).padStart(2, '0')}`
      : '',
    geburtsjahr: birthday?.year ? String(birthday.year) : ''
  }
}


function personenListeAusApi(apiAntwort) {
  return itemsAusApi(apiAntwort).map(personAusApi)
}


async function personenVonApiLaden() {
  try {
    
const response = await fetch(`${API_BASIS_URL}/persons`, {
  credentials: 'include'
})


    const daten = await apiAntwortPruefen(response)

    return personenListeAusApi(daten)
  } catch (fehler) {
    apiFehler.value = 'Die Personen konnten nicht geladen werden.'


console.error('Fehler beim Laden der Personen:', fehler)
    return null
  }
}



function geburtstagIstGueltig() {
  if (!geburtstag.value && !geburtsjahr.value) {
    return true
  }

  if (!/^\d{2}\.\d{2}$/.test(geburtstag.value)) {
    return false
  }

  const [tag, monat] = geburtstag.value.split('.').map(Number)

  const jahr = geburtsjahr.value
    ? Number(geburtsjahr.value)
    : 2000

  if (!Number.isInteger(jahr) || jahr < 1 || jahr > 9999) {
    return false
  }

  const datum = new Date(0)
  datum.setFullYear(jahr, monat - 1, tag)

  return (
    datum.getFullYear() === jahr &&
    datum.getMonth() === monat - 1 &&
    datum.getDate() === tag
  )
}

function alterBerechnen(person) {
  if (!person.geburtstag || !person.geburtsjahr) {
    return null
  }

  const heute = new Date()
  const [tag, monat] = person.geburtstag.split('.').map(Number)

  let alter = heute.getFullYear() - Number(person.geburtsjahr)

  if (
    heute.getMonth() + 1 < monat ||
    (heute.getMonth() + 1 === monat && heute.getDate() < tag)
  ) {
    alter--
  }

  return alter
}

function altersgruppeBerechnen(person) {
  const alter = alterBerechnen(person)

  
if (alter === null) {
  return 'Unbekannt'
}


  if (alter <= 7) {
    return 'Kind'
  }

  if (alter <= 18) {
    return 'Jugendliche/r'
  }

  if (alter <= 65) {
    return 'Erwachsene/r'
  }

  return 'Senior/in'
}


async function personSpeichern() {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  if (!name.value.trim() || !beziehung.value.trim()) {
    alert('Bitte gib einen Namen und eine Beziehung ein.')
    return
  }

  if (!geburtstagIstGueltig()) {
    return
    }

  apiLaedt.value = true
  apiFehler.value = ''

 try {
  const vorherigePersonId = bearbeitetePersonId.value
  const daten = personFuerApi()

    if (bearbeitetePersonId.value !== null) {
      await apiSchreiben(
        `/persons/${bearbeitetePersonId.value}`,
        'PUT',
        daten
      )
    } else {
      await apiSchreiben('/persons', 'POST', daten)
    }

    name.value = ''
    beziehung.value = ''
    notiz.value = ''
    ausgewaehlteTagIds.value = []
    geburtstag.value = ''
    geburtsjahr.value = ''
    bearbeitetePersonId.value = null
    formularSichtbar.value = false

    geburtstagAktiv.value = true
    weihnachtenAktiv.value = true
    ausgewaehlteAnlassIds.value = []

    await personenSeiteLaden()
    await zurPersonZurueckScrollen(vorherigePersonId)
  } catch (fehler) {
    apiFehler.value =
      'Die Person konnte nicht gespeichert werden.'

    console.error('Fehler beim Speichern:', fehler)
  } finally {
    apiLaedt.value = false
  }
}


async function personLoeschen(id) {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  const bestaetigt = confirm(
  'Möchtest du diese Person wirklich löschen? Dabei werden auch alle zugehörigen Geschenkideen, Geschenke, vergangenen Geschenke und Teilen-Links gelöscht. Dieser Vorgang kann nicht rückgängig gemacht werden.'
)

  if (!bestaetigt) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(`/persons/${id}`, 'DELETE')
    if (bearbeitetePersonId.value === id) {
  formularSchliessen()
}

geoeffnetePersonIds.value =
  geoeffnetePersonIds.value.filter(personId => personId !== id)
    await personenSeiteLaden()
  } catch (fehler) {
    apiFehler.value =
      'Die Person konnte nicht gelöscht werden.'

    console.error('Fehler beim Löschen:', fehler)
  } finally {
    apiLaedt.value = false
  }
}


async function personBearbeiten(person) {
  bearbeitetePersonId.value = person.id

  name.value = person.name
  beziehung.value = person.beziehung
  notiz.value = person.notiz || ''
  ausgewaehlteTagIds.value = [...(person.tagIds || [])]

  geburtstag.value = person.geburtstag || ''
  geburtsjahr.value = person.geburtsjahr || ''

  const anlassIds = person.occasionIds || []

  geburtstagAktiv.value = anlassIds.some(id =>
    festeAnlaesseAusApi.value.some(
      anlass => anlass.id === id && anlass.kind === 'BIRTHDAY'
    )
  )

  weihnachtenAktiv.value = anlassIds.some(id =>
    festeAnlaesseAusApi.value.some(
      anlass => anlass.id === id && anlass.kind === 'CHRISTMAS'
    )
  )

  ausgewaehlteAnlassIds.value = anlassIds.filter(id =>
    eigeneAnlaesse.value.some(anlass => anlass.id === id)
  )

  formularSichtbar.value = true
  await nextTick()

document.querySelector('.personen-formular')
  ?.scrollIntoView({
    behavior: 'smooth',
    block: 'start'
  })
}
async function zurPersonZurueckScrollen(id) {
  if (id == null) return

  await nextTick()

  document.getElementById('person-' + id)
    ?.scrollIntoView({
      behavior: 'smooth',
      block: 'center'
    })
}

function formularSchliessen() {
        const vorherigePersonId = bearbeitetePersonId.value
  formularSichtbar.value = false
  bearbeitetePersonId.value = null
  name.value = ''
  beziehung.value = ''
  notiz.value = ''

geburtstag.value = ''
geburtsjahr.value = ''

geburtstagAktiv.value = true
weihnachtenAktiv.value = true

ausgewaehlteAnlassIds.value = []
ausgewaehlteTagIds.value = []

zurPersonZurueckScrollen(vorherigePersonId)
}


function formularOeffnen() {
  if (formularSichtbar.value) {
    formularSchliessen()
  } else {
    formularSchliessen()
    formularSichtbar.value = true
  }
}
const vorschlaegeProPerson = ref({})

function vorschlagsStatus(personId) {
  if (!vorschlaegeProPerson.value[personId]) {
    vorschlaegeProPerson.value[personId] = {
      items: [],
      ausgewaehlteKeys: [],
      laedt: false,
      geladen: false,
      fehler: '',
      erfolg: ''
    }
  }

  return vorschlaegeProPerson.value[personId]
}

async function vorschlaegeGenerieren(personId) {
  const status = vorschlagsStatus(personId)

  if (status.laedt || apiLaedt.value) return

  status.laedt = true
  status.geladen = false
  status.fehler = ''
  status.erfolg = ''
  status.items = []
  status.ausgewaehlteKeys = []

  try {
    const response = await fetch(
      `${API_BASIS_URL}/persons/${personId}/suggestions`,
      { credentials: 'include' }
    )

    const daten = await apiAntwortPruefen(response)

    status.items = itemsAusApi(daten)
    status.geladen = true
  } catch (fehler) {
    status.fehler =
      'Geschenkvorschläge sind momentan nicht verfügbar.'

    console.error('Fehler beim Laden der Vorschläge:', fehler)
  } finally {
    status.laedt = false
  }
}

async function vorschlaegeUebernehmen(personId) {
  const status = vorschlagsStatus(personId)

  if (
    status.laedt ||
    apiLaedt.value ||
    status.ausgewaehlteKeys.length === 0
  ) return

  status.laedt = true
  status.fehler = ''
  status.erfolg = ''

  try {
    const daten = await apiSchreiben(
      `/persons/${personId}/suggestions/accept`,
      'POST',
      { keys: [...status.ausgewaehlteKeys] }
    )

    const uebernommeneIdeen = itemsAusApi(daten)

    status.erfolg =
      `${uebernommeneIdeen.length} Geschenkidee(n) übernommen.`

    status.items = []
    status.ausgewaehlteKeys = []
    status.geladen = false

    await personenSeiteLaden()
  } catch (fehler) {
    status.fehler =
      'Die Vorschläge konnten nicht übernommen werden.'

    console.error('Fehler beim Übernehmen:', fehler)
  } finally {
    status.laedt = false
  }
}

onMounted(personenSeiteLaden)

</script>

<template>
  <section>
    <h1>Personen</h1>

<p v-if="apiFehler" role="alert" class="api-fehler">
  {{ apiFehler }}
</p>

<p v-if="apiLaedt" role="status" class="api-ladehinweis">
  ⏳ Personen und Geschenke werden geladen ...
</p>


    <p>Hier verwaltest du die Personen, für die du Geschenke planst.</p>

    

<button
  v-if="!formularSichtbar"
  class="hinzufuegen-button"
  @click="formularOeffnen"
  :disabled="apiLaedt || !apiDatenGeladen"
>
  + Person hinzufügen
</button>




<div v-if="formularSichtbar" class="personen-formular">
  <h2>
  {{ bearbeitetePersonId !== null ? 'Person bearbeiten' : 'Neue Person anlegen' }}
</h2>

<label for="name">Name (Pflichtfeld)</label>
<input id="name" type="text" v-model="name" maxlength="200" />
<label for="beziehung">Beziehung (Pflichtfeld)</label>
<input
  id="beziehung"
  type="text"
  v-model="beziehung"
  maxlength="100"
  list="beziehungsvorschlaege"
/>

<datalist id="beziehungsvorschlaege">
  <option value="Mutter" />
  <option value="Vater" />
  <option value="Schwester" />
  <option value="Bruder" />
  <option value="Partner" />
  <option value="Partnerin" />
  <option value="Oma" />
  <option value="Opa" />
  <option value="Freund" />
  <option value="Freundin" />
  <option value="Kollege" />
  <option value="Kollegin" />
  <option value="Kind" />
  <option value="Verwandte" />
</datalist>
<label for="geburtstag">Geburtstag (optional)</label>

<input
  id="geburtstag"
  type="text"
  v-model="geburtstag"
  placeholder="TT.MM"
  maxlength="5"
  :class="{ 'datum-ungueltig': !geburtstagIstGueltig() }"
/>

<label for="geburtsjahr">
  Geburtsjahr (optional, nur mit Geburtstag)
</label>

<input
  id="geburtsjahr"
  type="number"
  v-model="geburtsjahr"
  placeholder="Zum Beispiel 1998"
  min="1"
  max="9999"
  :class="{ 'datum-ungueltig': !geburtstagIstGueltig() }"
/>

<p
  v-if="!geburtstagIstGueltig()"
  class="datum-fehler"
  role="alert"
>
  Bitte gib ein gültiges Datum ein
</p>



<label for="notiz">Notiz (optional)</label>

<textarea
  id="notiz"
  v-model="notiz"
  rows="3"
  maxlength="2000"
  placeholder="Zum Beispiel Hobbys, Wünsche oder Vorlieben"
></textarea>

<h3>Interessen und Vorlieben (optional)</h3>

<p class="anlass-hinweis">
  Wähle passende Tags für bessere Geschenkvorschläge.
</p>

<TagAuswahl
  v-model="ausgewaehlteTagIds"
  :deaktiviert="apiLaedt"
/>
<h3>Geschenkanlässe</h3>

<label class="anlass-checkbox">
  
<input
  type="checkbox"
  :checked="geburtstag ? geburtstagAktiv : false"
  :disabled="!geburtstag"
  @change="geburtstagAktiv = $event.target.checked"
/>

  🎂 Geburtstag
</label>

<label class="anlass-checkbox">
  <input
    type="checkbox"
    v-model="weihnachtenAktiv"
  />
  🎄 Weihnachten
</label>

<label
  v-for="anlass in eigeneAnlaesse"
  :key="anlass.id"
  class="anlass-checkbox"
>
  
<input
  type="checkbox"
  :value="anlass.id"
  v-model="ausgewaehlteAnlassIds"
/>

  🎉 {{ anlass.name }}
</label>



<p v-if="!geburtstag" class="anlass-hinweis">
  Um Geburtstagsgeschenke zu planen, muss ein Geburtstag hinterlegt sein.
</p>

  
<div class="formular-aktionen">
  <button
    type="button"
    class="formular-speichern"
    @click="personSpeichern"
    :disabled="apiLaedt || !apiDatenGeladen || !geburtstagIstGueltig()"
  >
    ✓ {{ bearbeitetePersonId !== null
      ? 'Änderungen speichern'
      : 'Person speichern' }}
  </button>

  <button
    type="button"
    class="formular-abbrechen"
    @click="formularSchliessen"
  >
    Abbrechen
  </button>

  <button
    v-if="bearbeitetePersonId !== null"
    type="button"
    class="person-loeschen-button"
    :disabled="apiLaedt || !apiDatenGeladen"
    @click="personLoeschen(bearbeitetePersonId)"
  >
    Person löschen
  </button>
</div>
</div>


    <div class="personen-liste">
      <div class="personen-listenkopf">
  <h2>Meine Personen</h2>

  <button
    v-if="personen.length > 0"
    type="button"
    class="aufklappen-button"
    @click="allePersonenUmschalten"
  >
    {{ allePersonenGeoeffnet
      ? '▲ Alle zuklappen'
      : '▼ Alle aufklappen' }}
  </button>
</div>

<p v-if="apiDatenGeladen && personen.length === 0">        Du hast noch keine Personen angelegt.
      </p>

      
<div v-else class="personen-grid">
  <article
    
v-for="person in sortiertePersonen"

    :key="person.id"
:id="'person-' + person.id"
class="personen-karte"
  >
    <div class="karten-kopf">
      <div>
        <h3>{{ person.name }}</h3>
        <p class="beziehung">{{ person.beziehung }}</p>
        


<p v-if="alterBerechnen(person) !== null" class="beziehung">
  Alter: {{ alterBerechnen(person) }} Jahre
  · {{ altersgruppeBerechnen(person) }}
</p>



    </div>

      <span v-if="person.geburtstag" class="geburtstag">
        🎂 {{ person.geburtstag }}
        <span v-if="person.geburtsjahr">.{{ person.geburtsjahr }}</span>
      </span>
    </div>

    <p v-if="person.notiz" class="personen-notiz">
      📝 {{ person.notiz }}
    </p>

    <div class="karten-aktionen">
  <button
    type="button"
    class="symbol-button"
    title="Person bearbeiten"
    :aria-label="`${person.name} bearbeiten`"
    :disabled="apiLaedt || !apiDatenGeladen"
    @click="personBearbeiten(person)"
  >
    ⚙
  </button>

  <TeilenDialog
    :personen="sortiertePersonen"
    :vorausgewaehlte-person-id="person.id"
    :deaktiviert="apiLaedt || !apiDatenGeladen"
    kompakt
  />
</div>

<button
  type="button"
  class="details-button"
  :aria-expanded="geoeffnetePersonIds.includes(person.id)"
  @click="personAufklappen(person.id)"
>
  {{ geoeffnetePersonIds.includes(person.id)
    ? '▲ Details schließen'
    : '▼ Geschenke anzeigen' }}
</button>


<div
  v-if="geoeffnetePersonIds.includes(person.id)"
  class="personen-details"
>
<div class="vorschlags-bereich">
  <h3>✨ Automatische Geschenkvorschläge</h3>

  <p>
    Entdecke passende Geschenkideen auf Grundlage
    bisheriger Geschenkideen und vergangener Geschenke.
  </p>

  <button
    type="button"
    class="vorschlags-button"
    :disabled="vorschlagsStatus(person.id).laedt || apiLaedt"
    @click="vorschlaegeGenerieren(person.id)"
  >
    {{ vorschlagsStatus(person.id).laedt
      ? 'Bitte warten ...'
      : 'Vorschläge generieren' }}
  </button>

  <p
    v-if="vorschlagsStatus(person.id).fehler"
    class="api-hinweis"
    role="alert"
  >
    {{ vorschlagsStatus(person.id).fehler }}
  </p>

  <p
    v-if="vorschlagsStatus(person.id).erfolg"
    class="vorschlags-erfolg"
    role="status"
  >
    {{ vorschlagsStatus(person.id).erfolg }}
  </p>

  <template v-if="vorschlagsStatus(person.id).geladen">
    <p v-if="vorschlagsStatus(person.id).items.length === 0">
      Momentan sind keine neuen Vorschläge vorhanden.
    </p>

    <div v-else class="vorschlags-liste">
      <label
        v-for="vorschlag in vorschlagsStatus(person.id).items"
        :key="vorschlag.key"
        class="vorschlags-eintrag"
      >
        <input
          type="checkbox"
          :value="vorschlag.key"
          v-model="vorschlagsStatus(person.id).ausgewaehlteKeys"
          :disabled="vorschlagsStatus(person.id).laedt"
        />

        <span class="vorschlags-text">
  <strong>{{ vorschlag.title }}</strong>

  <small
    v-if="vorschlag.reason"
    class="vorschlags-begruendung"
  >
    {{ vorschlag.reason }}
  </small>
</span>
      </label>

      <button
        type="button"
        class="vorschlags-button"
        :disabled="
          vorschlagsStatus(person.id).laedt ||
          apiLaedt ||
          vorschlagsStatus(person.id).ausgewaehlteKeys.length === 0
        "
        @click="vorschlaegeUebernehmen(person.id)"
      >
        {{ vorschlagsStatus(person.id).ausgewaehlteKeys.length }}
        Vorschläge übernehmen
      </button>
    </div>
  </template>
</div>
<p
  v-if="geschenkApiHinweis"
  class="api-hinweis"
  role="status"
>
  {{ geschenkApiHinweis }}
</p>
  <div
    v-for="kategorie in [
      { id: 'ideen', name: '💡 Geschenkideen' },
      { id: 'geplant', name: '🎁 Geplante Geschenke' },
      { id: 'vergangen', name: '🕘 Vergangene Geschenke' }
    ]"
    :key="kategorie.id"
    class="geschenk-kategorie"
    v-show="geschenkApiVerfuegbar"
  >
    <button
      type="button"
      class="kategorie-button"
      :aria-expanded="kategorieIstOffen(person.id, kategorie.id)"
      @click="kategorieAufklappen(person.id, kategorie.id)"
    >
      <span>{{ kategorie.name }}</span>

      <span>
        {{ kategorieIstOffen(person.id, kategorie.id) ? '▲' : '▼' }}
      </span>
    </button>

    
<div
  v-if="kategorieIstOffen(person.id, kategorie.id)"
  class="kategorie-inhalt"
>
  <template v-if="kategorie.id === 'ideen'">
    <p v-if="geschenkideenDerPerson(person.id).length === 0">
      Noch keine Geschenkideen vorhanden.
    </p>

    <ul v-else class="geschenk-liste">
      
<li
  v-for="idee in geschenkideenDerPerson(person.id)"
  :key="idee.id"
>
  <button
    type="button"
    class="geschenk-link"
    @click="eintragAnklicken('idee', idee.id)"
  >
    💡 {{ idee.titel }}
  </button>
</li>

    </ul>
  </template>

  
<template v-else-if="kategorie.id === 'geplant'">
  <p v-if="geschenkeDerPerson(person.id).length === 0">
    Noch keine geplanten Geschenke vorhanden.
  </p>

  <ul v-else class="geschenk-liste">
    
<li
  v-for="geschenk in geschenkeDerPerson(person.id)"
  :key="geschenk.id"
>
  <button
    type="button"
    class="geschenk-link"
    @click="eintragAnklicken('geschenk', geschenk.id)"
  >
    🎁 {{ geschenk.titel }}
  </button>
</li>

  </ul>
</template>



<template v-else-if="kategorie.id === 'vergangen'">
  <p v-if="vergangeneGeschenkeDerPerson(person.id).length === 0">
    Noch keine vergangenen Geschenke vorhanden.
  </p>

  <ul v-else class="geschenk-liste">
    <li
      v-for="geschenk in vergangeneGeschenkeDerPerson(person.id)"
      :key="geschenk.id"
    >
      <button
        type="button"
        class="geschenk-link"
        :aria-expanded="geoeffnetesVergangenesGeschenkId === geschenk.id"
        @click="vergangenesGeschenkAnklicken(geschenk.id)"
      >
        🎁 {{ geschenk.titel }}
        · {{ schenkdatumFormatieren(geschenk.geschenktAm) }}
      </button>

      <div
        v-if="geoeffnetesVergangenesGeschenkId === geschenk.id"
        class="vergangenes-geschenk-details"
      >
        <p>
          <strong>Geschenk:</strong> {{ geschenk.titel }}
        </p>

        <p>
          <strong>Verschenkt am:</strong>
          {{ schenkdatumFormatieren(geschenk.geschenktAm) }}
        </p>
        <p>
  <strong>Reaktion:</strong>

  <span
    v-if="geschenk.reaction != null"
    class="gespeicherte-reaktion"
  >
    {{ '★'.repeat(geschenk.reaction) }}
    {{ '☆'.repeat(5 - geschenk.reaction) }}
    ({{ geschenk.reaction }}/5)
  </span>

  <span v-else>
    Noch nicht bewertet
  </span>
</p>

        <p v-if="geschenk.beschreibung">
          <strong>Beschreibung:</strong>
          {{ geschenk.beschreibung }}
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

        <img
          v-if="geschenk.bild"
          :src="geschenk.bild"
          :alt="'Bild zu ' + geschenk.titel"
          class="vergangenes-geschenk-bild"
        />

<div class="vergangenes-geschenk-aktionen">
  <button
    type="button"
    class="vergangenes-geschenk-bearbeiten"
    @click="vergangenesGeschenkBearbeiten(geschenk)"
    :disabled="apiLaedt"
    >
    ✏️ Bearbeiten
  </button>

  <button
    type="button"
    class="vergangenes-geschenk-loeschen"
    @click="vergangenesGeschenkLoeschen(geschenk)"
    :disabled="apiLaedt"
  >
    🗑️ Löschen
  </button>
</div>

<div
  v-if="bearbeitetesVergangenesGeschenkId === geschenk.id"
  class="vergangenes-geschenk-formular"
>
  <label :for="'titel-' + geschenk.id">
    Geschenktitel
  </label>

  
<input
  :id="'titel-' + geschenk.id"
  v-model="bearbeiteterGeschenktitel"
  type="text"
  maxlength="200"
/>


  <label :for="'datum-' + geschenk.id">
    Tatsächliches Schenkdatum
  </label>


  
<input
  :id="'datum-' + geschenk.id"
  v-model="bearbeitetesSchenkdatum"
  type="date"
  :max="new Date().toLocaleDateString('sv-SE')"
  :class="{ 'datum-ungueltig': bearbeitetesSchenkdatumFehler }"
  @input="bearbeitetesSchenkdatumFehler = schenkdatumHatFehler($event)"
  @blur="bearbeitetesSchenkdatumFehler = schenkdatumHatFehler($event)"
/>

<p
  v-if="bearbeitetesSchenkdatumFehler"
  class="datum-fehler"
  role="alert"
>
  Bitte gib ein gültiges Datum ein
</p>

<label :for="'link-' + geschenk.id">
  Link zum Geschenk (optional)
</label>


<input
  :id="'link-' + geschenk.id"
  v-model="bearbeiteterGeschenklink"
  type="url"
  maxlength="2000"
  placeholder="https://www.beispiel.de"
/>
<ReaktionsAuswahl
  v-model="bearbeiteteReaktion"
  :deaktiviert="apiLaedt"
/>

<div class="vergangenes-geschenk-formular-aktionen">
    <button
      type="button"
      @click="vergangenesGeschenkAenderungenSpeichern"
    :disabled="apiLaedt || bearbeitetesSchenkdatumFehler || !schenkdatumIstGueltig(bearbeitetesSchenkdatum)"
      >
      ✓ Änderungen speichern
    </button>

    <button
      type="button"
      @click="vergangenesGeschenkBearbeitenAbbrechen"
    :disabled="apiLaedt"
      >
      Abbrechen
    </button>
  </div>
</div>

      </div>
    </li>
  </ul>
</template>



</div>

  </div>
</div>


  </article>
</div>

    </div>
  </section>
</template>


<style scoped>
.hinzufuegen-button {
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 6px;
  padding: 12px 20px;
  cursor: pointer;
  font-size: 14px;
}

.hinzufuegen-button:hover {
  background-color: #3d4b66;
}


.personen-formular {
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

.personen-formular h2 {
  margin: 0 0 8px;
}

.personen-formular label {
  font-weight: 600;
}

.personen-formular input:not([type="checkbox"]),
.personen-formular textarea {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background-color: white;
  font: inherit;
}

.personen-formular textarea {
  resize: vertical;
}

.personen-notiz {
  color: #64748b;
  font-size: 14px;
  margin: 8px 0;
  white-space: pre-wrap;
}

.personen-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 20px;
  margin-top: 20px;
}

.personen-karte {
  background-color: white;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.karten-kopf {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.karten-kopf h3 {
  margin: 0;
  font-size: 18px;
}

.beziehung {
  color: #64748b;
  margin: 6px 0 0;
}

.geburtstag {
  font-size: 13px;
  white-space: nowrap;
}

.karten-aktionen {
  display: flex;
  gap: 10px;
  margin-top: 20px;
}

.karten-aktionen button {
  padding: 8px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  background-color: white;
  cursor: pointer;
}

.karten-aktionen button:hover {
  background-color: #f1f5f9;
}

.personen-formular .anlass-checkbox {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: normal;
  cursor: pointer;
}

.personen-formular .anlass-checkbox input {
  width: auto;
  margin: 0;
}

.anlass-hinweis {
  font-size: 13px;
  color: #64748b;
  margin: 0;
}


.details-button {
  margin-top: 16px;
  padding: 10px 0;
  background: none;
  border: none;
  color: #253047;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.details-button:hover {
  text-decoration: underline;
}

.personen-details {
  margin-top: 12px;
  padding-top: 16px;
  border-top: 1px solid #e2e8f0;
}

.geschenk-kategorie {
  margin-bottom: 10px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  overflow: hidden;
}

.kategorie-button {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
  padding: 14px;
  background-color: #f8fafc;
  border: none;
  color: #253047;
  font: inherit;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
}

.kategorie-button:hover {
  background-color: #f1f5f9;
}

.kategorie-inhalt {
  padding: 12px 14px;
  border-top: 1px solid #e2e8f0;
}

.kategorie-inhalt p {
  margin: 0;
  color: #64748b;
  font-size: 14px;
}

.geschenk-liste {
  list-style: none;
  padding: 0;
  margin: 0;
}

.geschenk-liste li {
  padding: 10px 0;
  border-bottom: 1px solid #e2e8f0;
}

.geschenk-liste li:last-child {
  border-bottom: none;
}

.geschenk-link {
  width: 100%;
  padding: 4px 0;
  border: none;
  background: transparent;
  color: #253047;
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.geschenk-link:hover {
  color: #2563eb;
  text-decoration: underline;
}

.geschenk-link:focus-visible {
  outline: 2px solid #2563eb;
  outline-offset: 4px;
  border-radius: 4px;
}

.vergangenes-geschenk-details {
  margin-top: 10px;
  padding: 14px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}

.vergangenes-geschenk-details p {
  margin: 8px 0;
  color: #334155;
}

.vergangenes-geschenk-bild {
  display: block;
  max-width: 200px;
  max-height: 200px;
  object-fit: contain;
  margin-top: 12px;
  border-radius: 8px;
}

.vergangenes-geschenk-loeschen {
  margin-top: 14px;
  padding: 9px 14px;
  background-color: white;
  color: #b91c1c;
  border: 1px solid #fecaca;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.vergangenes-geschenk-loeschen:hover {
  background-color: #fef2f2;
}

.vergangenes-geschenk-bearbeiten {
  margin-top: 14px;
  margin-right: 10px;
  padding: 9px 14px;
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 8px;
  font: inherit;
  cursor: pointer;
}

.vergangenes-geschenk-bearbeiten:hover {
  background-color: #3d4b66;
}

.vergangenes-geschenk-formular {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 14px;
  padding: 14px;
  background-color: white;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
}

.vergangenes-geschenk-formular label {
  font-weight: 600;
}

.vergangenes-geschenk-formular input {
  width: 100%;
  box-sizing: border-box;
  padding: 10px;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  font: inherit;
}

.vergangenes-geschenk-formular-aktionen {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.vergangenes-geschenk-formular-aktionen button {
  padding: 9px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  background-color: #f8fafc;
  font: inherit;
  cursor: pointer;
}
.vergangenes-geschenk-aktionen {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
}


.vergangenes-geschenk-aktionen button {
  width: 115px;
  height: 36px;
  margin: 0;
  padding: 0 8px;
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}

.api-fehler {
  padding: 12px 16px;
  margin: 16px 0;
  background-color: #fef2f2;
  color: #b91c1c;
  border: 1px solid #fecaca;
  border-radius: 8px;
  font-size: 14px;
}

.api-ladehinweis {
  padding: 12px 16px;
  margin: 16px 0;
  background-color: #f1f5f9;
  color: #334155;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  font-size: 14px;
}

.api-hinweis {
  padding: 12px 16px;
  margin: 12px 0;
  background-color: #fffbeb;
  color: #92400e;
  border: 1px solid #fde68a;
  border-radius: 8px;
  font-size: 14px;
}
.vorschlags-bereich {
  padding: 16px;
  margin: 12px 0;
  background-color: #f8fafc;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
}

.vorschlags-bereich h3 {
  margin-top: 0;
  margin-bottom: 8px;
  font-size: 16px;
}

.vorschlags-bereich p {
  font-size: 14px;
  line-height: 1.5;
}

.vorschlags-button {
  width: 100%;
  padding: 10px 12px;
  margin: 8px 0;
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}

.vorschlags-button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.vorschlags-liste {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
}

.vorschlags-eintrag {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  background-color: white;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  cursor: pointer;
}

.vorschlags-eintrag input {
  width: auto;
  margin: 0;
  accent-color: #253047;
}

.vorschlags-erfolg {
  padding: 10px;
  background-color: #f0fdf4;
  color: #166534;
  border: 1px solid #bbf7d0;
  border-radius: 6px;
}
.gespeicherte-reaktion {
  color: #b45309;
}

.vorschlags-text {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.vorschlags-begruendung {
  color: #64748b;
  font-size: 13px;
  font-weight: normal;
}
.personen-listenkopf {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.aufklappen-button {
  background: white;
  color: #253047;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  padding: 10px 14px;
  cursor: pointer;
}

.karten-aktionen .symbol-button {
  font-size: 20px;
  min-width: 44px;
  padding: 8px 12px;
}

.personen-formular .person-loeschen-button {
  background: white;
  color: #b91c1c;
  border: 1px solid #b91c1c;
  border-radius: 6px;
  padding: 10px 14px;
  cursor: pointer;
}

.person-loeschen-button:hover {
  background: #fef2f2;
}

.personen-formular {
  scroll-margin-top: 20px;
}
.formular-aktionen {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
}

.formular-aktionen button {
  padding: 10px 16px;
  border: none;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.formular-speichern {
  background-color: #2563eb;
  color: white;
}

.formular-speichern:hover {
  background-color: #1d4ed8;
}

.formular-abbrechen {
  background-color: #e2e8f0;
  color: #334155;
}

.formular-abbrechen:hover {
  background-color: #cbd5e1;
}
.datum-fehler {
  color: #b91c1c;
  font-size: 13px;
  margin: 4px 0 0;
}

input.datum-ungueltig {
  border: 1px solid #b91c1c !important;
}
.formular-speichern:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.vergangenes-geschenk-formular-aktionen button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
