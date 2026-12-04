<script setup>
import { ref } from 'vue'
import { apiSchreiben } from '../api.js'

const props = defineProps({
  konto: {
    type: Object,
    required: true
  },
  abmeldungLaeuft: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits([
  'abmelden',
  'konto-geloescht',
  'loeschstatus'
])

const loeschungLaeuft = ref(false)
const loeschfehler = ref('')

async function kontoLoeschen() {
  if (loeschungLaeuft.value || props.abmeldungLaeuft) return

  const bestaetigt = confirm(
    'Möchtest du dein Konto und sämtliche zugehörigen Daten wirklich unwiderruflich löschen?'
  )

  if (!bestaetigt) return

  loeschungLaeuft.value = true
  emit('loeschstatus', true)
  loeschfehler.value = ''

  try {
    await apiSchreiben('/account', 'DELETE')
    emit('konto-geloescht')
  } catch (fehler) {
    loeschfehler.value =
      'Das Konto konnte nicht gelöscht werden. Bitte versuche es erneut.'

    console.error('Fehler bei der Kontolöschung:', fehler)
  } finally {
    loeschungLaeuft.value = false
    emit('loeschstatus', false)
  }
}
</script>

<template>
  <section class="konto-seite">
    <h1>Mein Konto</h1>

    <div class="konto-karte">
      <h2>Kontoinformationen</h2>

      <p>
        <strong>Anzeigename:</strong>
        {{ konto.displayName }}
      </p>

      <p>
        <strong>Benutzername:</strong>
        {{ konto.username }}
      </p>
    </div>

    <div class="konto-karte">
      <h2>Abmelden</h2>

      <p>Beende deine aktuelle Sitzung.</p>

      <button
        type="button"
        class="konto-button"
        :disabled="abmeldungLaeuft || loeschungLaeuft"
        @click="emit('abmelden')"
      >
        {{ abmeldungLaeuft ? 'Abmeldung läuft ...' : 'Abmelden' }}
      </button>
    </div>

    <div class="konto-karte gefahr">
      <h2>Konto löschen</h2>

      <p>
        Dein Konto und sämtliche zugehörigen Daten,
        einschließlich Personen, Geschenkideen, Geschenken,
        Bildern und Freigabelinks, werden unwiderruflich gelöscht.
      </p>

      <p>Dieser Vorgang kann nicht rückgängig gemacht werden.</p>

      <button
        type="button"
        class="loeschen-button"
        :disabled="loeschungLaeuft || abmeldungLaeuft"
        @click="kontoLoeschen"
      >
        {{ loeschungLaeuft
          ? 'Konto wird gelöscht ...'
          : 'Konto endgültig löschen' }}
      </button>

      <p v-if="loeschfehler" class="loeschfehler" role="alert">
        {{ loeschfehler }}
      </p>
    </div>
  </section>
</template>

<style scoped>
.konto-seite {
  max-width: 800px;
}

.konto-karte {
  padding: 24px;
  margin-bottom: 20px;
  background: white;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
}

.konto-karte h2 {
  margin-top: 0;
  font-size: 20px;
}

.konto-button,
.loeschen-button {
  padding: 10px 16px;
  border-radius: 6px;
  font: inherit;
  cursor: pointer;
}

.konto-button {
  background: #253047;
  color: white;
  border: none;
}

.gefahr {
  border-color: #fca5a5;
}

.gefahr h2,
.loeschfehler {
  color: #b91c1c;
}

.loeschen-button {
  color: #b91c1c;
  background: white;
  border: 1px solid #b91c1c;
}

.loeschen-button:hover {
  background: #fef2f2;
}

button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>