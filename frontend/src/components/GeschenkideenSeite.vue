
<script setup>





import { ref, onMounted, computed, watch, nextTick } from 'vue'
import { API_BASIS_URL } from '../api.js'

const props = defineProps({
  ausgewaehlterEintragId: {
    type: [String, Number],
    default: null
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

const neueAufgabe = ref('')

const aufgaben = ref([])

function neueAufgabeFuerApi() {
  return {
    text: neueAufgabe.value.trim()
  }
}


function zusaetzlicheAufgabenFuerApi() {
  return aufgaben.value
    .filter(aufgabe => aufgabe.text.trim())
    .map(aufgabe => ({
      text: aufgabe.text.trim()
    }))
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
givenDate: null

  }
}

function geschenkideeAktualisierenFuerApi() {
  return {
    title: titel.value.trim(),
    description: beschreibung.value.trim() || null,
    url: link.value.trim() || null,
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value),
    givenDate: null
  }
}


const sichtbareGeschenkideen = computed(() => {
  return geschenkideen.value
})


const geschenke = ref([])

const bearbeiteteIdeeId = ref(null)

const formularSichtbar = ref(false)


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
  return Boolean(ausgewaehlterAnlass.value)
}


function geschenkideeUmwandelnFuerApi() {
  return {
    occasionId: anlassIdFuerApi(ausgewaehlterAnlass.value)
  }
}


function geschenkideeSpeichern() {
    alert('Das Speichern über das Backend ist noch nicht verfügbar.')
return
  if (!titel.value.trim()) {
    alert('Bitte gib einen Titel für die Geschenkidee ein.')
    return
  }

if (!ausgewaehltePersonId.value) {
  alert('Bitte wähle eine Person für die Geschenkidee aus.')
  return
}

if (link.value.trim() && !/^https?:\/\/.+/i.test(link.value.trim())) {
  alert('Bitte gib einen gültigen Link ein, der mit http:// oder https:// beginnt.')
  return
}


  
if (bearbeiteteIdeeId.value !== null) {
  const idee = geschenkideen.value.find(
    idee => idee.id === bearbeiteteIdeeId.value
  )

  
if (idee) {
  idee.titel = titel.value.trim()
  idee.personId = ausgewaehltePersonId.value
  idee.beschreibung = beschreibung.value.trim()

idee.link = link.value.trim()

idee.bild = bild.value

  idee.anlassId = ausgewaehlterAnlass.value
  idee.aufgaben = aufgaben.value.map(aufgabe => ({ ...aufgabe }))


if (sollGeschenkideeUmgewandeltWerden()) {

  geschenke.value.push({ ...idee })

  geschenkideen.value = geschenkideen.value.filter(
    eintrag => eintrag.id !== idee.id
  )

  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )
}

}

} else {
  


const neueGeschenkidee = {
  id: Date.now(),
  titel: titel.value.trim(),
  personId: ausgewaehltePersonId.value,
  beschreibung: beschreibung.value.trim(),
  link: link.value.trim(),
  bild: bild.value,
  anlassId: ausgewaehlterAnlass.value,
  
aufgaben: aufgaben.value.length > 0
  ? [...aufgaben.value]
  : [{ id: Date.now() + 1, text: 'Besorgen', erledigt: false }]

}




if (sollGeschenkideeUmgewandeltWerden()) {
  geschenke.value.push(neueGeschenkidee)

  localStorage.setItem(
    'geschenke-manager-geschenke',
    JSON.stringify(geschenke.value)
  )
} else {
  geschenkideen.value.push(neueGeschenkidee)
}



}


  localStorage.setItem(
    'geschenke-manager-geschenkideen',
    JSON.stringify(geschenkideen.value)
  )

  
titel.value = ''
beschreibung.value = ''

bild.value = ''

bildDatei.value = null

link.value = ''

const dateiEingabe = document.getElementById('bild')

if (dateiEingabe) {
  dateiEingabe.value = ''
}

ausgewaehltePersonId.value = ''
ausgewaehlterAnlass.value = ''

aufgaben.value = []
neueAufgabe.value = ''

bearbeiteteIdeeId.value = null

formularSichtbar.value = false


}




function geschenkideeLoeschen(id) {
    alert('Das Löschen über das Backend ist noch nicht verfügbar.')
return
  const bestaetigt = confirm(
    'Möchtest du diese Geschenkidee wirklich löschen?'
  )

  if (!bestaetigt) return

  geschenkideen.value = geschenkideen.value.filter(
    idee => idee.id !== id
  )

  localStorage.setItem(
    'geschenke-manager-geschenkideen',
    JSON.stringify(geschenkideen.value)
  )
}



async function geschenkideeBearbeiten(idee) {
  bearbeiteteIdeeId.value = idee.id

formularSichtbar.value = true

  titel.value = idee.titel
  ausgewaehltePersonId.value = idee.personId
  beschreibung.value = idee.beschreibung || ''

link.value = idee.link || ''

bild.value = idee.bild || ''

bildDatei.value = null


aufgaben.value = (idee.aufgaben || []).map(
  aufgabe => ({ ...aufgabe })
)

  await nextTick()

  ausgewaehlterAnlass.value = idee.anlassId || ''
}



function bearbeitenAbbrechen() {
  bearbeiteteIdeeId.value = null

  titel.value = ''
  beschreibung.value = ''

  const dateiEingabe = document.getElementById('bild')

  if (dateiEingabe) {
    dateiEingabe.value = ''
  }

  link.value = ''
  bild.value = ''
  bildDatei.value = null

  ausgewaehltePersonId.value = ''
  ausgewaehlterAnlass.value = ''

  aufgaben.value = []
  neueAufgabe.value = ''

  formularSichtbar.value = false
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

<button
  v-if="!formularSichtbar"
  type="button"
  class="hinzufuegen-button"
  :disabled="apiLaedt || !apiDatenGeladen"
  @click="formularSichtbar = true"
>
  + Geschenkidee hinzufügen
</button>

<div v-if="formularSichtbar">

<h2>
  {{ bearbeiteteIdeeId !== null
    ? 'Geschenkidee bearbeiten'
    : 'Neue Geschenkidee erstellen' }}
</h2>

<div class="geschenkidee-formular">


<label for="titel">Titel der Geschenkidee</label>

<input
  id="titel"
  v-model="titel"
  type="text"

maxlength="200"

  placeholder="z. B. Konzertkarten"
/>


<label for="person">Für welche Person?</label>


<select
  id="person"
  v-model="ausgewaehltePersonId"
  

:disabled="bearbeiteteIdeeId !== null"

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

<label for="beschreibung">Beschreibung (optional)</label>

<textarea
  id="beschreibung"
  v-model="beschreibung"

maxlength="2000"

  placeholder="z. B. Konzertkarten für die Lieblingsband"
  rows="4"
></textarea>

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
  accept="image/*"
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


<button type="button" @click="geschenkideeSpeichern" disabled>
  {{ bearbeiteteIdeeId !== null ? 'Änderungen speichern' : 'Geschenkidee speichern' }}
</button>

<button
  type="button"
  @click="bearbeitenAbbrechen"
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

<button type="button" @click="geschenkideeLoeschen(idee.id)" disabled>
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
  gap: 10px;
  margin-bottom: 32px;
}

.geschenkidee-formular label {
  display: block;
  margin-top: 12px;
  font-weight: 600;
}

.geschenkidee-formular input,
.geschenkidee-formular select,
.geschenkidee-formular textarea {
  width: 100%;
  max-width: 450px;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #dce3ef;
  border-radius: 8px;
  font: inherit;
}

.geschenkidee-formular textarea {
  resize: vertical;
}

.hinzufuegen-button {
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 8px;
  padding: 12px 20px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
  margin-bottom: 24px;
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

</style>

