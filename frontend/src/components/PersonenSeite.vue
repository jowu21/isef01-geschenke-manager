
<script setup>

import { ref, watch, computed } from 'vue'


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

const name = ref('')
const beziehung = ref('')

const notiz = ref('')

const geburtstag = ref('')
const geburtsjahr = ref('')

const geburtstagAktiv = ref(true)
const weihnachtenAktiv = ref(true)

const eigeneAnlaesse = ref(
  JSON.parse(localStorage.getItem('geschenke-manager-anlaesse') || '[]')
)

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


const geburtstagAusnahmen = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-geburtstag-ausnahmen') || '[]'
  )
)

const weihnachtenAusnahmen = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-weihnachten-ausnahmen') || '[]'
  )
)





const personen = ref(
  JSON.parse(localStorage.getItem('geschenke-manager-personen') || '[]')
)

watch(
  personen,
  (neuePersonen) => {
    localStorage.setItem(
      'geschenke-manager-personen',
      JSON.stringify(neuePersonen)
    )
  },
  { deep: true }
)

function personenSeiteAusApi(personenAntwort, geschenkeAntwort, anlaesseAntwort) {
  return {
    personen: personenListeAusApi(personenAntwort),
    geschenke: geschenkeListeAusApi(geschenkeAntwort),
    anlaesse: anlassListeAusApi(anlaesseAntwort)
  }
}

async function personenSeiteLaden() {
  apiLaedt.value = true
  apiFehler.value = ''

  try {
    const [geladenePersonen, geladeneGeschenke, geladeneAnlaesse] =
      await Promise.all([
        personenVonApiLaden(),
        geschenkeVonApiLaden(),
        anlaesseVonApiLaden()
      ])

    
if (
  geladenePersonen === null ||
  geladeneGeschenke === null ||
  geladeneAnlaesse === null
) {
  apiFehler.value =
    'Die Daten konnten nicht vollständig geladen werden. Bitte versuche es erneut.'
  return null
}


    return {
      personen: geladenePersonen,
      geschenke: geladeneGeschenke,
      anlaesse: geladeneAnlaesse
    }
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

const geoeffnetePersonId = ref(null)

function personAufklappen(personId) {
  if (geoeffnetePersonId.value === personId) {
    geoeffnetePersonId.value = null
  } else {
    geoeffnetePersonId.value = personId
  }
}

const geoeffneteKategorien = ref({})

const geoeffnetesVergangenesGeschenkId = ref(null)

const bearbeitetesVergangenesGeschenkId = ref(null)
const bearbeiteterGeschenktitel = ref('')
const bearbeitetesSchenkdatum = ref('')
const bearbeiteterGeschenklink = ref('')

function vergangenesGeschenkFuerApi(geschenk) {
  return {
    title: bearbeiteterGeschenktitel.value.trim(),
    description: geschenk.beschreibung || null,
    url: bearbeiteterGeschenklink.value.trim() || null,
    occasionId: geschenk.occasionId || null,
    givenDate: bearbeitetesSchenkdatum.value
  }
}

function vergangenesGeschenkAenderungenSpeichern() {
  const titel = bearbeiteterGeschenktitel.value.trim()
  const datum = bearbeitetesSchenkdatum.value
  const heute = new Date().toLocaleDateString('sv-SE')

  if (!titel) {
    alert('Bitte gib einen Geschenktitel ein.')
    return
  }

const link = bearbeiteterGeschenklink.value.trim()

if (link.length > 2000 || (link && !/^https?:\/\/.+/i.test(link))) {
  alert('Bitte gib einen gültigen Link mit maximal 2000 Zeichen ein, der mit http:// oder https:// beginnt.')
  return
}


  const datumGueltig =
    /^\d{4}-\d{2}-\d{2}$/.test(datum) &&
    !Number.isNaN(new Date(`${datum}T12:00:00`).getTime()) &&
    new Date(`${datum}T12:00:00`).toLocaleDateString('sv-SE') === datum

  if (!datumGueltig || datum > heute) {
    alert('Bitte wähle ein gültiges Schenkdatum, das nicht in der Zukunft liegt.')
    return
  }

  const geschenk = vergangeneGeschenke.value.find(
    eintrag => eintrag.id === bearbeitetesVergangenesGeschenkId.value
  )

  if (!geschenk) return

  geschenk.titel = titel
  geschenk.geschenktAm = datum
geschenk.link = bearbeiteterGeschenklink.value.trim()

  localStorage.setItem(
    'geschenke-manager-vergangene-geschenke',
    JSON.stringify(vergangeneGeschenke.value)
  )

  vergangenesGeschenkBearbeitenAbbrechen()
}

function vergangenesGeschenkBearbeitenAbbrechen() {
  bearbeitetesVergangenesGeschenkId.value = null
  bearbeiteterGeschenktitel.value = ''
  bearbeitetesSchenkdatum.value = ''
  bearbeiteterGeschenklink.value = ''
}

function vergangenesGeschenkBearbeiten(geschenk) {
  bearbeitetesVergangenesGeschenkId.value = geschenk.id
  bearbeiteterGeschenktitel.value = geschenk.titel
  bearbeitetesSchenkdatum.value = geschenk.geschenktAm || ''
bearbeiteterGeschenklink.value = geschenk.link || ''
}

function vergangenesGeschenkLoeschen(geschenk) {
  const bestaetigt = confirm(
    `Möchtest du das vergangene Geschenk "${geschenk.titel}" wirklich löschen?`
  )

  if (!bestaetigt) return

  vergangeneGeschenke.value = vergangeneGeschenke.value.filter(
    eintrag => eintrag.id !== geschenk.id
  )

  localStorage.setItem(
    'geschenke-manager-vergangene-geschenke',
    JSON.stringify(vergangeneGeschenke.value)
  )

  if (geoeffnetesVergangenesGeschenkId.value === geschenk.id) {
    geoeffnetesVergangenesGeschenkId.value = null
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

const geschenkideen = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-geschenkideen') || '[]'
  )
)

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
  try {
    
const response = await fetch(`${API_BASIS_URL}/gifts`, {
  credentials: 'include'
})


    const daten = await apiAntwortPruefen(response)

    return geschenkeListeAusApi(daten)
  } catch (fehler) {
    apiFehler.value = 'Die Geschenke konnten nicht geladen werden.'
    console.error('Fehler beim Laden der Geschenke:', fehler)
    return null
  }
}



function geschenkideenDerPerson(personId) {
  return geschenkideen.value.filter(
    idee => idee.personId === personId
  )
}

const geschenke = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-geschenke') || '[]'
  )
)

function geschenkeDerPerson(personId) {
  return geschenke.value.filter(
    geschenk => geschenk.personId === personId
  )
}

const vergangeneGeschenke = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-vergangene-geschenke') || '[]'
  )
)

function vergangeneGeschenkeDerPerson(personId) {
  return vergangeneGeschenke.value.filter(
    geschenk => geschenk.personId === personId
  )
}


function kategorieAufklappen(personId, kategorie) {
  const schluessel = `${personId}-${kategorie}`

  geoeffneteKategorien.value[schluessel] =
    !geoeffneteKategorien.value[schluessel]
}

function kategorieIstOffen(personId, kategorie) {
  const schluessel = `${personId}-${kategorie}`

  return !!geoeffneteKategorien.value[schluessel]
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


occasionIds: anlassIdsFuerApi()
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

  if (
    geburtsjahr.value &&
    (!Number.isInteger(jahr) || jahr < 1900 || jahr > new Date().getFullYear())
  ) {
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
    return 'Jugendlicher'
  }

  if (alter <= 65) {
    return 'Erwachsener'
  }

  return 'Senior'
}


function personSpeichern() {
  if (!name.value.trim() || !beziehung.value.trim()) {
    alert('Bitte gib einen Namen und eine Beziehung ein.')
    return
  }

if (!geburtstagIstGueltig()) {
  alert('Bitte gib einen gültigen Geburtstag im Format TT.MM ein. Ein Geburtsjahr kann nur zusammen mit Tag und Monat angegeben werden.')
  return
}


  if (bearbeitetePersonId.value !== null) {
    const person = personen.value.find(
      person => person.id === bearbeitetePersonId.value
    )

    if (person) {
      person.name = name.value.trim()
      person.beziehung = beziehung.value.trim()
      person.notiz = notiz.value.trim()

person.geburtstag = geburtstag.value
person.geburtsjahr = geburtsjahr.value

anlassZuordnungenSpeichern(person.id)


    }
  } else {
    




const neuePersonId = crypto.randomUUID()

personen.value.push({
  id: neuePersonId,

  name: name.value.trim(),
  beziehung: beziehung.value.trim(),
  notiz: notiz.value.trim(),
  geburtstag: geburtstag.value,
  geburtsjahr: geburtsjahr.value
})

anlassZuordnungenSpeichern(neuePersonId)



  }

  

name.value = ''
beziehung.value = ''
notiz.value = ''
geburtstag.value = ''
geburtsjahr.value = ''
bearbeitetePersonId.value = null
formularSichtbar.value = false

geburtstagAktiv.value = true
weihnachtenAktiv.value = true


ausgewaehlteAnlassIds.value = []


}
function anlassZuordnungenSpeichern(personId) {
  const geburtstagAusgeschlossen =
    !geburtstag.value || !geburtstagAktiv.value

  const geburtstagIds = new Set(
    JSON.parse(
      localStorage.getItem('geschenke-manager-geburtstag-ausnahmen') || '[]'
    )
  )

  const weihnachtenIds = new Set(
    JSON.parse(
      localStorage.getItem('geschenke-manager-weihnachten-ausnahmen') || '[]'
    )
  )

  if (geburtstagAusgeschlossen) {
    geburtstagIds.add(personId)
  } else {
    geburtstagIds.delete(personId)
  }

  if (weihnachtenAktiv.value) {
    weihnachtenIds.delete(personId)
  } else {
    weihnachtenIds.add(personId)
  }

  geburtstagAusnahmen.value = [...geburtstagIds]
  weihnachtenAusnahmen.value = [...weihnachtenIds]

  localStorage.setItem(
    'geschenke-manager-geburtstag-ausnahmen',
    JSON.stringify(geburtstagAusnahmen.value)
  )

  localStorage.setItem(
    'geschenke-manager-weihnachten-ausnahmen',
    JSON.stringify(weihnachtenAusnahmen.value)
  )


  const gespeicherteAnlaesse = JSON.parse(
    localStorage.getItem('geschenke-manager-anlaesse') || '[]'
  )

  gespeicherteAnlaesse.forEach(anlass => {
    const personenIds = new Set(anlass.personenIds || [])

    if (ausgewaehlteAnlassIds.value.includes(anlass.id)) {
      personenIds.add(personId)
    } else {
      personenIds.delete(personId)
    }

    anlass.personenIds = [...personenIds]
  })

  localStorage.setItem(
    'geschenke-manager-anlaesse',
    JSON.stringify(gespeicherteAnlaesse)
  )

}


function personLoeschen(id) {
  const bestaetigt = confirm(
    'Möchtest du diese Person wirklich löschen?'
  )

  if (!bestaetigt) {
    return
  }

  personen.value = personen.value.filter(
    person => person.id !== id
  )

  const gespeicherteAnlaesse = JSON.parse(
    localStorage.getItem('geschenke-manager-anlaesse') || '[]'
  )

  gespeicherteAnlaesse.forEach(anlass => {
    anlass.personenIds = (anlass.personenIds || []).filter(
      personId => personId !== id
    )
  })

  localStorage.setItem(
    'geschenke-manager-anlaesse',
    JSON.stringify(gespeicherteAnlaesse)
  )

  geburtstagAusnahmen.value = geburtstagAusnahmen.value.filter(
    personId => personId !== id
  )

  weihnachtenAusnahmen.value = weihnachtenAusnahmen.value.filter(
    personId => personId !== id
  )

  localStorage.setItem(
    'geschenke-manager-geburtstag-ausnahmen',
    JSON.stringify(geburtstagAusnahmen.value)
  )

  localStorage.setItem(
    'geschenke-manager-weihnachten-ausnahmen',
    JSON.stringify(weihnachtenAusnahmen.value)
  )
}


function personBearbeiten(person) {
  bearbeitetePersonId.value = person.id

  name.value = person.name
  beziehung.value = person.beziehung
  notiz.value = person.notiz || ''

geburtstag.value = person.geburtstag || ''
geburtsjahr.value = person.geburtsjahr || ''


geburtstagAktiv.value = person.occasionIds
  ? person.occasionIds.some(id =>
      festeAnlaesseAusApi.value.some(
        anlass => anlass.id === id && anlass.kind === 'BIRTHDAY'
      )
    )
  : !geburtstagAusnahmen.value.includes(person.id)

weihnachtenAktiv.value = person.occasionIds
  ? person.occasionIds.some(id =>
      festeAnlaesseAusApi.value.some(
        anlass => anlass.id === id && anlass.kind === 'CHRISTMAS'
      )
    )
  : !weihnachtenAusnahmen.value.includes(person.id)



  
ausgewaehlteAnlassIds.value = person.occasionIds
  ? person.occasionIds.filter(id =>
      eigeneAnlaesse.value.some(anlass => anlass.id === id)
    )
  : eigeneAnlaesse.value
      .filter(anlass => (anlass.personenIds || []).includes(person.id))
      .map(anlass => anlass.id)


  formularSichtbar.value = true
}


function formularSchliessen() {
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



}


function formularOeffnen() {
  if (formularSichtbar.value) {
    formularSchliessen()
  } else {
    formularSchliessen()
    formularSichtbar.value = true
  }
}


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
  class="hinzufuegen-button"
  @click="formularOeffnen"
>
  {{ formularSichtbar ? 'Abbrechen' : '+ Person hinzufügen' }}
</button>




<div v-if="formularSichtbar" class="personen-formular">
  <h2>
  {{ bearbeitetePersonId !== null ? 'Person bearbeiten' : 'Neue Person anlegen' }}
</h2>

  <label for="name">Name</label>
<input id="name" type="text" v-model="name" maxlength="200" />
  <label for="beziehung">Beziehung</label>

<input id="beziehung" type="text" v-model="beziehung" maxlength="100" />
<label for="geburtstag">Geburtstag (optional)</label>
<input
  id="geburtstag"
  type="text"
  v-model="geburtstag"
  placeholder="TT.MM"
  maxlength="5"
/>

<label for="geburtsjahr">Geburtsjahr (optional, nur mit Geburtstag)</label>

<input
  id="geburtsjahr"
  type="number"
  v-model="geburtsjahr"
  placeholder="Zum Beispiel 1998"
  min="1900"
  :max="new Date().getFullYear()"
/>



<label for="notiz">Notiz (optional)</label>

<textarea
  id="notiz"
  v-model="notiz"
  rows="3"
  maxlength="2000"
  placeholder="Zum Beispiel Hobbys, Wünsche oder Vorlieben"
></textarea>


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

  
<button type="button" @click="personSpeichern">
  {{ bearbeitetePersonId !== null ? 'Änderungen speichern' : 'Person speichern' }}
</button>

</div>


    <div class="personen-liste">
      <h2>Meine Personen</h2>

      <p v-if="personen.length === 0">
        Du hast noch keine Personen angelegt.
      </p>

      
<div v-else class="personen-grid">
  <article
    
v-for="person in sortiertePersonen"

    :key="person.id"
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
      <button type="button" @click="personBearbeiten(person)">
        Bearbeiten
      </button>

      <button type="button" @click="personLoeschen(person.id)">
        Löschen
      </button>
    </div>

<button
  type="button"
  class="details-button"
  :aria-expanded="geoeffnetePersonId === person.id"
  @click="personAufklappen(person.id)"
>
  {{ geoeffnetePersonId === person.id
    ? '▲ Details schließen'
    : '▼ Geschenke anzeigen' }}
</button>


<div
  v-if="geoeffnetePersonId === person.id"
  class="personen-details"
>
  <div
    v-for="kategorie in [
      { id: 'ideen', name: '💡 Geschenkideen' },
      { id: 'geplant', name: '🎁 Geplante Geschenke' },
      { id: 'vergangen', name: '🕘 Vergangene Geschenke' }
    ]"
    :key="kategorie.id"
    class="geschenk-kategorie"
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
  >
    ✏️ Bearbeiten
  </button>

  <button
    type="button"
    class="vergangenes-geschenk-loeschen"
    @click="vergangenesGeschenkLoeschen(geschenk)"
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
/>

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


<div class="vergangenes-geschenk-formular-aktionen">
    <button
      type="button"
      @click="vergangenesGeschenkAenderungenSpeichern"
    >
      ✓ Änderungen speichern
    </button>

    <button
      type="button"
      @click="vergangenesGeschenkBearbeitenAbbrechen"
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
  gap: 10px;
  max-width: 400px;
  margin-top: 24px;
  margin-bottom: 32px;
}

.personen-formular label {
  font-weight: bold;
}

.personen-formular input,
.personen-formular textarea {
  width: 100%;
  padding: 10px;
  border: 1px solid #ccc;
  border-radius: 6px;
  font: inherit;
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


</style>
