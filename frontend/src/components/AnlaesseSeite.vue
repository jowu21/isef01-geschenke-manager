
<script setup>



import { ref, onMounted, computed, nextTick } from 'vue'
import { API_BASIS_URL, apiSchreiben } from '../api.js'



const formularSichtbar = ref(false)

const name = ref('')
const datum = ref('')
const datumFehler = ref(false)

function datumIstGueltig(datum) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(datum)) {
    return false
  }

  const [jahr, monat, tag] = datum.split('-').map(Number)

  const pruefDatum = new Date(0)
  pruefDatum.setFullYear(jahr, monat - 1, tag)

  return (
    jahr > 0 &&
    pruefDatum.getFullYear() === jahr &&
    pruefDatum.getMonth() === monat - 1 &&
    pruefDatum.getDate() === tag
  )
}

function datumHatFehler(event) {
  const feld = event.target

  return (
    feld.validity.badInput ||
    (feld.value !== '' && !datumIstGueltig(feld.value))
  )
}
const wiederholung = ref('jaehrlich')

const bearbeiteterAnlassId = ref(null)

function wiederholungFuerApi() {
  return wiederholung.value === 'jaehrlich' ? 'YEARLY' : 'ONCE'
}



function anlassFuerApi() {
  return {
    name: name.value.trim(),
    date: datum.value,
    recurrence: wiederholungFuerApi()
  }
}

function geburtstagAusApi(birthday) {
  if (!birthday) return null

  return `${String(birthday.day).padStart(2, '0')}.${String(birthday.month).padStart(2, '0')}`
}

function festeAnlaesseAusApi(alleAnlaesse) {
  return {
    geburtstag: alleAnlaesse.find(
      anlass => anlass.kind === 'BIRTHDAY'
    ) || null,
    weihnachten: alleAnlaesse.find(
      anlass => anlass.kind === 'CHRISTMAS'
    ) || null
  }
}

function istPersonLautApiZugeordnet(anlass, personId) {
  return anlass?.personIds?.includes(personId) ?? false
}





const anlasse = ref([])
const personen = ref([])
const alleAnlaesse = ref([])

const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)

const festeAnlaesse = computed(() =>
  festeAnlaesseAusApi(alleAnlaesse.value)
)
async function apiListeAbrufen(pfad) {
  const response = await fetch(`${API_BASIS_URL}${pfad}`, {
    credentials: 'include'
  })

  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`)
  }

  const daten = await response.json()

  if (!Array.isArray(daten.items)) {
    throw new Error('Ungültiges Listenformat')
  }

  return daten.items
}

function personAusApi(person) {
  return {
    ...person,
    geburtstag: geburtstagAusApi(person.birthday)
  }
}

function anlassAusApi(anlass) {
  return {
    ...anlass,
    datum: anlass.date,
    wiederholung: anlass.recurrence === 'YEARLY'
      ? 'jaehrlich'
      : 'einmalig',
    personenIds: anlass.personIds || []
  }
}

async function anlaesseSeiteLaden() {
  apiLaedt.value = true
  apiFehler.value = ''
  apiDatenGeladen.value = false

  try {
    const [geladenePersonen, geladeneAnlaesse] =
      await Promise.all([
        apiListeAbrufen('/persons'),
        apiListeAbrufen('/occasions')
      ])

    personen.value = geladenePersonen.map(personAusApi)

    alleAnlaesse.value = geladeneAnlaesse

    anlasse.value = geladeneAnlaesse
      .filter(anlass => anlass.kind === 'CUSTOM')
      .map(anlassAusApi)

    apiDatenGeladen.value = true
    return true
  } catch (fehler) {
    apiFehler.value =
      'Die Anlässe konnten nicht geladen werden.'

    console.error('Fehler beim Laden der Anlässe:', fehler)
    return false
  } finally {
    apiLaedt.value = false
  }
}

const weihnachtenPersonenSichtbar = ref(false)

function naechstesDatum(tag, monat) {
  const heute = new Date()
  heute.setHours(0, 0, 0, 0)

  function datumImJahr(jahr) {
    const letzterTag = new Date(jahr, monat, 0).getDate()

    return new Date(
      jahr,
      monat - 1,
      Math.min(tag, letzterTag)
    )
  }

  let jahr = heute.getFullYear()
  let datum = datumImJahr(jahr)

  if (datum < heute) {
    datum = datumImJahr(jahr + 1)
  }

  return datum
}

const sortierteGeburtstage = computed(() => {
  return personen.value
    .filter(person =>
      person.geburtstag && istGeburtstagZugeordnet(person.id)
    )
    .sort((a, b) => {
      const [tagA, monatA] = a.geburtstag.split('.').map(Number)
      const [tagB, monatB] = b.geburtstag.split('.').map(Number)

      return naechstesDatum(tagA, monatA) -
             naechstesDatum(tagB, monatB)
    })
})

const festeAnlaesseSortiert = computed(() => {
  const eintraege = sortierteGeburtstage.value.map(person => {
    const [tag, monat] = person.geburtstag.split('.').map(Number)

    return {
      id: `geburtstag-${person.id}`,
      typ: 'geburtstag',
      person,
      datum: naechstesDatum(tag, monat)
    }
  })

  if (festeAnlaesse.value.weihnachten) {
  eintraege.push({
    id: festeAnlaesse.value.weihnachten.id,
    typ: 'weihnachten',
    datum: naechstesDatum(24, 12)
  })
}

  return eintraege.sort((a, b) => a.datum - b.datum)
})

const sortierteEigeneAnlaesse = computed(() => {
  const heute = new Date()
  heute.setHours(0, 0, 0, 0)

  function sortierDatum(anlass) {
    const [jahr, monat, tag] = anlass.datum.split('-').map(Number)

    if (anlass.wiederholung === 'jaehrlich') {
      return naechstesDatum(tag, monat)
    }

    return new Date(jahr, monat - 1, tag)
  }

  return [...anlasse.value].sort((a, b) => {
    const datumA = sortierDatum(a)
    const datumB = sortierDatum(b)

    const aVergangen = datumA < heute
    const bVergangen = datumB < heute

    if (aVergangen !== bVergangen) {
      return aVergangen ? 1 : -1
    }

    return datumA - datumB
  })
})


function istGeburtstagZugeordnet(personId) {
  return istPersonLautApiZugeordnet(
    festeAnlaesse.value.geburtstag,
    personId
  )
}

function istWeihnachtenZugeordnet(personId) {
  return istPersonLautApiZugeordnet(
    festeAnlaesse.value.weihnachten,
    personId
  )
}

const weihnachtenPersonen = computed(() => {
  return personen.value.filter(person =>
    istWeihnachtenZugeordnet(person.id)
  )
})

async function personAnlassZuordnungAendern(
  personId,
  anlassId,
  zugeordnet
) {
  if (apiLaedt.value || !apiDatenGeladen.value) return
  if (!anlassId) return

  const person = personen.value.find(
    person => person.id === personId
  )

  if (!person) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    const occasionIds = new Set(person.occasionIds || [])

    if (zugeordnet) {
      occasionIds.add(anlassId)
    } else {
      occasionIds.delete(anlassId)
    }

    const daten = {
      name: person.name,
      relation: person.relation,
      birthday: person.birthday ?? null,
      note: person.note ?? null,
      occasionIds: [...occasionIds],
      tagIds: person.tagIds || []
    }

    await apiSchreiben(
      `/persons/${personId}`,
      'PUT',
      daten
    )

    await anlaesseSeiteLaden()
  } catch (fehler) {
    apiFehler.value =
      'Die Anlasszuordnung konnte nicht geändert werden.'

    console.error('Fehler bei der Anlasszuordnung:', fehler)
  } finally {
    apiLaedt.value = false
  }
}

async function geburtstagZuordnungAendern(personId) {
  await personAnlassZuordnungAendern(
    personId,
    festeAnlaesse.value.geburtstag?.id,
    !istGeburtstagZugeordnet(personId)
  )
}

async function weihnachtenZuordnungAendern(personId, zugeordnet) {
  await personAnlassZuordnungAendern(
    personId,
    festeAnlaesse.value.weihnachten?.id,
    zugeordnet
  )
}

onMounted(anlaesseSeiteLaden)

async function anlassSpeichern() {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  if (!name.value.trim() || !datum.value) {
    alert('Bitte gib einen Namen und ein Datum ein.')
    return
  }
  if (datumFehler.value || !datumIstGueltig(datum.value)) {
  datumFehler.value = true
  return
}

  if (name.value.trim().length > 200) {
    alert('Der Name darf maximal 200 Zeichen enthalten.')
    return
  }

  apiLaedt.value = true
  apiFehler.value = ''

  try {
  const vorherigeAnlassId = bearbeiteterAnlassId.value
  const daten = anlassFuerApi()

    if (bearbeiteterAnlassId.value !== null) {
      await apiSchreiben(
        `/occasions/${bearbeiteterAnlassId.value}`,
        'PUT',
        daten
      )
    } else {
      await apiSchreiben(
        '/occasions',
        'POST',
        daten
      )
    }

    formularSchliessen(false)

await anlaesseSeiteLaden()

await zumAnlassZurueckScrollen(vorherigeAnlassId)
  } catch (fehler) {
    apiFehler.value =
      'Der Anlass konnte nicht gespeichert werden.'

    console.error('Fehler beim Speichern:', fehler)
  } finally {
    apiLaedt.value = false
  }
}


function personVonAnlassEntfernen(anlassId, personId) {
  const anlass = anlasse.value.find(
    anlass => anlass.id === anlassId
  )

  if (!anlass) return

  anlass.personenIds = (anlass.personenIds || []).filter(
    id => id !== personId
  )
}


async function anlassBearbeiten(anlass) {
  bearbeiteterAnlassId.value = anlass.id

  name.value = anlass.name
  datum.value = anlass.datum
  datumFehler.value = false
  wiederholung.value = anlass.wiederholung

  formularSichtbar.value = true

  await nextTick()

  document.querySelector('.anlass-formular')
    ?.scrollIntoView({
      behavior: 'smooth',
      block: 'start'
    })
}

async function zumAnlassZurueckScrollen(id) {
  if (id == null) return

  await nextTick()

  document.getElementById('anlass-' + id)
    ?.scrollIntoView({
      behavior: 'smooth',
      block: 'center'
    })
}

async function anlassLoeschen(id) {
  if (apiLaedt.value || !apiDatenGeladen.value) return

  const anlass = anlasse.value.find(
    anlass => anlass.id === id
  )

  if (!anlass) return

  const bestaetigt = confirm(
    `Möchtest du den Anlass "${anlass.name}" wirklich löschen?

Die Zuordnungen werden entfernt.
Geplante Geschenke werden wieder zu Geschenkideen.
Vergangene Geschenke bleiben erhalten.

Dieser Vorgang kann nicht rückgängig gemacht werden.`
  )

  if (!bestaetigt) return

  apiLaedt.value = true
  apiFehler.value = ''

  try {
    await apiSchreiben(
      `/occasions/${id}`,
      'DELETE'
    )

    if (bearbeiteterAnlassId.value === id) {
      formularSchliessen()
    }

    await anlaesseSeiteLaden()
  } catch (fehler) {
    apiFehler.value =
      'Der Anlass konnte nicht gelöscht werden.'

    console.error('Fehler beim Löschen:', fehler)
  } finally {
    apiLaedt.value = false
  }
}




function formularSchliessen(zurueckScrollen = true) {
  const vorherigeAnlassId = bearbeiteterAnlassId.value

  formularSichtbar.value = false
  bearbeiteterAnlassId.value = null

  name.value = ''
  datum.value = ''
  datumFehler.value = false
  wiederholung.value = 'jaehrlich'

  if (zurueckScrollen !== false) {
    zumAnlassZurueckScrollen(vorherigeAnlassId)
  }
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
    <h1>Anlässe</h1>

    <p>
      Hier verwaltest du Geburtstage, Weihnachten
      und deine eigenen Anlässe.
    </p>
<p v-if="apiLaedt">
  Daten werden geladen ...
</p>

<p v-if="apiFehler" class="api-fehler" role="alert">
  {{ apiFehler }}
</p>

<button
  v-if="apiFehler && !apiDatenGeladen && !apiLaedt"
  @click="anlaesseSeiteLaden"
>
  Erneut versuchen
</button>
    <h2>Feste Anlässe</h2>


<template v-for="eintrag in festeAnlaesseSortiert" :key="eintrag.id">


<div v-if="eintrag.typ === 'weihnachten'" class="anlass-karte">

  <h3>🎄 Weihnachten</h3>
  <p>24. Dezember · Jährlich</p>

<p class="zugeordnete-personen">
  <strong>Personen:</strong>
  {{
    weihnachtenPersonen.length > 0
      ? weihnachtenPersonen.map(person => person.name).join(', ')
      : 'Keine Personen zugeordnet'
  }}
</p>


  <button
    type="button"
    @click="weihnachtenPersonenSichtbar = !weihnachtenPersonenSichtbar"
  >
    {{ weihnachtenPersonenSichtbar ? 'Schließen' : 'Personen verwalten' }}
  </button>

  <div v-if="weihnachtenPersonenSichtbar">
    <h4>Personen für Weihnachten</h4>

    <p v-if="personen.length === 0">
      Du hast noch keine Personen angelegt.
    </p>

    <label
      v-for="person in personen"
      :key="person.id"
      class="weihnachten-person"
    >
      
<input
  type="checkbox"
  :checked="istWeihnachtenZugeordnet(person.id)"
  :disabled="apiLaedt || !apiDatenGeladen"
  @change="weihnachtenZuordnungAendern(person.id, $event.target.checked)"
/>

      {{ person.name }}
    </label>
  </div>
</div>




<div
  v-else-if="eintrag.typ === 'geburtstag'"
  class="anlass-karte"
>
  <h3>🎂 Geburtstag von {{ eintrag.person.name }}</h3>
  <p>{{ eintrag.person.geburtstag }} · Jährlich</p>

  <button
    type="button"
    :disabled="apiLaedt || !apiDatenGeladen"
    @click="geburtstagZuordnungAendern(eintrag.person.id)"
  >
    {{
      istGeburtstagZugeordnet(eintrag.person.id)
        ? 'Geburtstag deaktivieren'
        : 'Geburtstag aktivieren'
    }}
  </button>
</div>

</template>




    <h2>Eigene Anlässe</h2>

<button
    v-if="!formularSichtbar"
  class="hinzufuegen-button"
  @click="formularOeffnen"
  :disabled="apiLaedt || !apiDatenGeladen"
>
  {{ formularSichtbar ? 'Abbrechen' : '+ Anlass hinzufügen' }}
</button>

<div v-if="formularSichtbar" class="anlass-formular">
  <h2>
  {{ bearbeiteterAnlassId !== null
    ? 'Anlass bearbeiten'
    : 'Neuen Anlass anlegen' }}
</h2>
    <label for="anlass-name">Name (Pflichtfeld)</label>
  <input
    id="anlass-name"
    type="text"
    v-model="name"
    placeholder="Zum Beispiel Hochzeitstag"
    maxlength="200"
  />

  <label for="anlass-datum">Datum (Pflichtfeld)</label>

<input
  id="anlass-datum"
  type="date"
  v-model="datum"
  :class="{ 'datum-ungueltig': datumFehler }"
  @input="datumFehler = datumHatFehler($event)"
  @blur="datumFehler = datumHatFehler($event)"
/>

<p
  v-if="datumFehler"
  class="datum-fehler"
  role="alert"
>
  Bitte gib ein gültiges Datum ein
</p>

  <label for="wiederholung">Wiederholung</label>
  <select id="wiederholung" v-model="wiederholung">
    <option value="jaehrlich">Jährlich</option>
    <option value="einmalig">Einmalig</option>
  </select>

  
<div class="formular-aktionen">
  <button
    type="button"
    class="formular-speichern"
    @click="anlassSpeichern"
:disabled="apiLaedt || !apiDatenGeladen || datumFehler || !datumIstGueltig(datum)"
  >
    ✓ {{ bearbeiteterAnlassId !== null
      ? 'Änderungen speichern'
      : 'Anlass speichern' }}
  </button>

  <button
    type="button"
    class="formular-abbrechen"
    @click="formularSchliessen"
  >
    Abbrechen
  </button>
</div>

</div>

<div class="anlaesse-liste">
<p v-if="apiDatenGeladen && anlasse.length === 0">    Du hast noch keine eigenen Anlässe angelegt.
  </p>

  <div v-else class="anlaesse-grid">
    <article
     
v-for="anlass in sortierteEigeneAnlaesse"

      :key="anlass.id"
:id="'anlass-' + anlass.id"
class="anlass-karte"
    >
      <h3>🎉 {{ anlass.name }}</h3>

<p>
  {{ anlass.datum.split('-').reverse().join('.') }}
  ·
  {{ anlass.wiederholung === 'jaehrlich' ? 'Jährlich' : 'Einmalig' }}
</p>

      

<p
  v-if="!(anlass.personenIds || []).length"
  class="zugeordnete-personen"
>
  Keine Personen zugeordnet
</p>


<div
  v-for="person in personen.filter(p =>
    (anlass.personenIds || []).includes(p.id)
  )"
  :key="person.id"
  class="anlass-person"
>
  <span>{{ person.name }}</span>

  <button
    type="button"
    @click="personVonAnlassEntfernen(anlass.id, person.id)"
    disabled
    >
    Deaktivieren
  </button>
</div>


<button
  type="button"
  @click="anlassBearbeiten(anlass)"
  :disabled="apiLaedt || !apiDatenGeladen"
>
  Bearbeiten
</button>

<button
  type="button"
  @click="anlassLoeschen(anlass.id)"
  :disabled="apiLaedt || !apiDatenGeladen"
>
  Löschen
</button>

    </article>
  </div>
</div>




  </section>
</template>

<style scoped>

.anlass-karte {
  background-color: white;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 20px;
  margin-top: 16px;
  margin-bottom: 24px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.anlass-karte h3 {
  margin: 0 0 8px;
}

.anlass-karte p {
  color: #64748b;
  margin: 0;
}

.hinzufuegen-button {
  background-color: #253047;
  color: white;
  border: none;
  border-radius: 6px;
  padding: 12px 20px;
  cursor: pointer;
  margin-top: 12px;
}

.anlass-formular {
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

.anlass-formular h2 {
  margin: 0 0 8px;
}

.anlass-formular label {
  font-weight: 600;
}

.anlass-formular input,
.anlass-formular select {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background-color: white;
  font: inherit;
}

.anlaesse-liste {
  margin-top: 24px;
}

.anlaesse-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 20px;
}

.anlaesse-grid .anlass-karte {
  margin-top: 0;
  margin-bottom: 0;
}


.weihnachten-person {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
  cursor: pointer;
}

.anlass-karte .zugeordnete-personen {
  margin-top: 12px;
  margin-bottom: 12px;
}

.anlass-karte .geburtstag-status {
  margin-top: 12px;
  margin-bottom: 12px;
}

.anlass-person {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid #e2e8f0;
}

.anlass-person span {
  font-weight: 500;
}

.anlass-person button {
  padding: 6px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  background-color: #f8fafc;
  cursor: pointer;
}

.anlass-person button:hover {
  background-color: #e2e8f0;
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
</style>
