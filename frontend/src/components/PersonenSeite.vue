
<script setup>
import { ref, watch } from 'vue'

const emit = defineEmits(['eintrag-oeffnen'])

function eintragAnklicken(typ, id) {
  emit('eintrag-oeffnen', typ, id)
}

const formularSichtbar = ref(false)

const name = ref('')
const beziehung = ref('')

const notiz = ref('')

const geburtstag = ref('')
const geburtsjahr = ref('')

const manuelleAltersgruppe = ref('')

const geburtstagAktiv = ref(true)
const weihnachtenAktiv = ref(true)

const eigeneAnlaesse = ref(
  JSON.parse(localStorage.getItem('geschenke-manager-anlaesse') || '[]')
)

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

const geschenkideen = ref(
  JSON.parse(
    localStorage.getItem('geschenke-manager-geschenkideen') || '[]'
  )
)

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
  return person.manuelleAltersgruppe || 'Unbekannt'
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
  alert('Bitte gib einen gültigen Geburtstag im Format TT.MM ein. Das Geburtsjahr ist optional.')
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
person.manuelleAltersgruppe = geburtsjahr.value
  ? ''
  : manuelleAltersgruppe.value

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
  geburtsjahr: geburtsjahr.value,
  manuelleAltersgruppe: geburtsjahr.value
  ? ''
  : manuelleAltersgruppe.value

})

anlassZuordnungenSpeichern(neuePersonId)



  }

  

name.value = ''
beziehung.value = ''
notiz.value = ''
geburtstag.value = ''
geburtsjahr.value = ''
manuelleAltersgruppe.value = ''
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
manuelleAltersgruppe.value = person.manuelleAltersgruppe || ''

geburtstagAktiv.value = !geburtstagAusnahmen.value.includes(person.id)
weihnachtenAktiv.value = !weihnachtenAusnahmen.value.includes(person.id)



  const gespeicherteAnlaesse = JSON.parse(
    localStorage.getItem('geschenke-manager-anlaesse') || '[]'
  )

  ausgewaehlteAnlassIds.value = gespeicherteAnlaesse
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
manuelleAltersgruppe.value = ''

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
  <input id="name" type="text" v-model="name" />

  <label for="beziehung">Beziehung</label>
  <input id="beziehung" type="text" v-model="beziehung" />

<label for="geburtstag">Geburtstag (optional)</label>
<input
  id="geburtstag"
  type="text"
  v-model="geburtstag"
  placeholder="TT.MM"
  maxlength="5"
/>

<label for="geburtsjahr">Geburtsjahr (optional)</label>
<input
  id="geburtsjahr"
  type="number"
  v-model="geburtsjahr"
  placeholder="Zum Beispiel 1998"
  min="1900"
  max="2100"
/>

<label v-if="!geburtsjahr" for="altersgruppe">
  Altersgruppe (optional)
</label>

<select
  v-if="!geburtsjahr"
  id="altersgruppe"
  v-model="manuelleAltersgruppe"
>
  <option value="">Bitte auswählen</option>
  <option value="Kind">Kind (0–7 Jahre)</option>
  <option value="Jugendlicher">Jugendlicher (8–18 Jahre)</option>
  <option value="Erwachsener">Erwachsener (19–65 Jahre)</option>
  <option value="Senior">Senior (ab 66 Jahren)</option>
</select>


<label for="notiz">Notiz (optional)</label>
<textarea
  id="notiz"
  v-model="notiz"
  rows="3"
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
    v-for="person in personen"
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

<p
  v-else-if="person.manuelleAltersgruppe"
  class="beziehung"
>
  Altersgruppe: {{ altersgruppeBerechnen(person) }}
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
      🎁 {{ geschenk.titel }}
      <span v-if="geschenk.schenkdatum">
        · {{ geschenk.schenkdatum }}
      </span>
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


</style>
