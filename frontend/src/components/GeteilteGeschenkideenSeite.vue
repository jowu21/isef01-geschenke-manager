
<script setup>
import { ref, onMounted } from 'vue'
import { API_BASIS_URL } from '../api.js'

const props = defineProps({
  token: {
    type: String,
    required: true
  }
})

const personen = ref([])
const apiLaedt = ref(false)
const apiFehler = ref('')
const apiDatenGeladen = ref(false)

function sichererGeschenklink(url) {
  if (!url) return null

  try {
    const adresse = new URL(url)

    return ['http:', 'https:'].includes(adresse.protocol)
      ? adresse.href
      : null
  } catch {
    return null
  }
}

function sichererBildlink(url) {
  if (!url) return null

  try {
    const basis = new URL(
      `${API_BASIS_URL.replace(/\/$/, '')}/`,
      window.location.origin
    )

    const adresse = new URL(url, basis)

    const erlaubterPfad =
      `${basis.pathname}public/shares/${props.token}/images/`

    const bildId = adresse.pathname.slice(erlaubterPfad.length)

    if (
      adresse.origin !== basis.origin ||
      !adresse.pathname.startsWith(erlaubterPfad) ||
      !/^[0-9a-f-]{36}$/i.test(bildId)
    ) {
      return null
    }

    return adresse.href
  } catch {
    return null
  }
}

async function geteilteIdeenLaden() {
  if (apiLaedt.value) return

  apiLaedt.value = true
  apiFehler.value = ''
  apiDatenGeladen.value = false
  personen.value = []

  try {
    if (!/^[A-Za-z0-9_-]{22}$/.test(props.token)) {
      apiFehler.value = 'Dieser Freigabelink ist ungültig.'
      return
    }

    const response = await fetch(
      `${API_BASIS_URL}/public/shares/${props.token}`,
      {
        credentials: 'omit',
        cache: 'no-store',
        referrerPolicy: 'no-referrer'
      }
    )

    if (response.status === 404) {
      apiFehler.value =
        'Dieser Freigabelink ist ungültig oder nicht mehr verfügbar.'
      return
    }

    if (response.status === 429) {
      apiFehler.value =
        'Zu viele Anfragen. Bitte versuche es später erneut.'
      return
    }

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const daten = await response.json()

    if (
      !Array.isArray(daten.persons) ||
      !daten.persons.every(person =>
        Array.isArray(person.items)
      )
    ) {
      throw new Error('Ungültiges Antwortformat')
    }

    personen.value = daten.persons.map((person, index) => ({
      label: `Person ${index + 1}`,
      items: person.items.map(idee => ({
        title: idee.title,
        url: sichererGeschenklink(idee.url),
        imageUrl: sichererBildlink(idee.imageUrl),
        occasionName: idee.occasionName
      }))
    }))

    apiDatenGeladen.value = true
  } catch (fehler) {
    apiFehler.value =
      'Die geteilten Geschenkideen konnten nicht geladen werden.'

    console.error('Fehler beim Laden der geteilten Geschenkideen:', fehler)
  } finally {
    apiLaedt.value = false
  }
}

onMounted(geteilteIdeenLaden)
</script>

<template>
  <main class="geteilte-seite">
    <header class="geteilte-kopf">
      <h1>🎁 Geteilte Geschenkideen</h1>

      <p>Hier wurden Geschenkideen mit dir geteilt.</p>
    </header>

    <p v-if="apiLaedt" role="status">
      Geschenkideen werden geladen ...
    </p>

    <div v-else-if="apiFehler" class="api-fehler" role="alert">
      <p>{{ apiFehler }}</p>

      <button type="button" @click="geteilteIdeenLaden">
        Erneut versuchen
      </button>
    </div>

    <div v-else-if="apiDatenGeladen">
      <p v-if="personen.length === 0">
        Es sind keine geteilten Geschenkideen mehr vorhanden.
      </p>

      <section
        v-for="person in personen"
        :key="person.label"
        class="geteilte-person"
      >
        <h2>{{ person.label }}</h2>

        <p v-if="person.items.length === 0">
          Keine Geschenkideen vorhanden.
        </p>

        <div class="ideen-liste">
          <article
            v-for="(idee, index) in person.items"
            :key="index"
            class="ideen-karte"
          >
            <img
              v-if="idee.imageUrl"
              :src="idee.imageUrl"
              :alt="idee.title"
              referrerpolicy="no-referrer"
              loading="lazy"
              class="ideen-bild"
            />

            <h3>{{ idee.title }}</h3>

            <p v-if="idee.occasionName">
              Geplant für: {{ idee.occasionName }}
            </p>

            <a
              v-if="idee.url"
              :href="idee.url"
              target="_blank"
              rel="noopener noreferrer"
              referrerpolicy="no-referrer"
            >
              Geschenklink öffnen
            </a>
          </article>
        </div>
      </section>
    </div>
  </main>
</template>

<style scoped>
.geteilte-seite {
  box-sizing: border-box;
  max-width: 900px;
  margin: 0 auto;
  padding: 32px 20px;
  color: #253047;
}

.geteilte-kopf {
  text-align: center;
  margin-bottom: 32px;
}

.geteilte-kopf p {
  color: #64748b;
}

.geteilte-person {
  margin-bottom: 24px;
  padding: 20px;
  border: 1px solid #d1d5db;
  border-radius: 12px;
  background: white;
}

.geteilte-person h2 {
  margin-top: 0;
}

.ideen-liste {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
}

.ideen-karte {
  padding: 16px;
  border-radius: 8px;
  background: #f3f4f6;
  overflow-wrap: anywhere;
}

.ideen-karte h3 {
  margin: 8px 0;
}

.ideen-karte p {
  color: #64748b;
  font-size: 14px;
}

.ideen-karte a {
  color: #2563eb;
}

.ideen-bild {
  display: block;
  width: 100%;
  max-height: 220px;
  object-fit: contain;
  border-radius: 6px;
}

.api-fehler {
  padding: 20px;
  text-align: center;
  color: #b91c1c;
}
</style>
