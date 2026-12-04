
<script setup>
import { ref } from 'vue'
import { csrfTokenAnfordern, anmelden } from '../api.js'

const emit = defineEmits(['angemeldet'])

const benutzername = ref('')
const passwort = ref('')
const fehler = ref('')
const laedt = ref(false)

async function loginDurchfuehren() {
  if (laedt.value) return

  fehler.value = ''
  laedt.value = true

  try {
    await csrfTokenAnfordern()

    const konto = await anmelden(
      benutzername.value.trim(),
      passwort.value
    )

    passwort.value = ''
    emit('angemeldet', konto)
  } catch (error) {
    if (error.message === 'BAD_CREDENTIALS') {
      fehler.value = 'Benutzername oder Passwort ist falsch.'
    } else if (error.message === 'TOO_MANY_ATTEMPTS') {
      fehler.value = 'Zu viele Anmeldeversuche. Bitte versuche es später erneut.'
    } else {
      fehler.value = 'Die Anmeldung ist fehlgeschlagen. Bitte versuche es erneut.'
    }
  } finally {
    laedt.value = false
  }
}
</script>

<template>
  <div class="login-seite">
    <div class="login-karte">
      <h1>Geschenke-Manager</h1>
      <p class="testkonto-hinweis">
  Die Anwendung ist ein Studienprojekt.
  Die Anmeldung erfolgt über bereitgestellte Testkonten.
  Eine eigenständige Registrierung ist nicht möglich.
</p>
      <p>Melde dich an, um deine Geschenke zu verwalten.</p>

      <form @submit.prevent="loginDurchfuehren">
        <label for="benutzername">Benutzername</label>
        <input
          id="benutzername"
          v-model="benutzername"
          type="text"
          autocomplete="username"
          maxlength="64"
          :disabled="laedt"
          required
        />

        <label for="passwort">Passwort</label>
        <input
          id="passwort"
          v-model="passwort"
          type="password"
          autocomplete="current-password"
          maxlength="128"
          :disabled="laedt"
          required
        />

        <p v-if="fehler" class="login-fehler" role="alert">
          {{ fehler }}
        </p>

        <button type="submit" :disabled="laedt">
          {{ laedt ? 'Anmeldung läuft ...' : 'Anmelden' }}
        </button>
      </form>
    </div>
  </div>
</template>

<style scoped>
.login-seite {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  box-sizing: border-box;
}

.login-karte {
  width: 100%;
  max-width: 420px;
  padding: 32px;
  background: white;
  border-radius: 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.08);
  box-sizing: border-box;
}

.login-karte h1 {
  margin: 0 0 12px;
  text-align: center;
}

.login-karte > p {
  margin-bottom: 28px;
  text-align: center;
}

.login-karte form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.login-karte label {
  font-weight: 600;
}

.login-karte input {
  width: 100%;
  padding: 12px;
  border: 1px solid #ccc;
  border-radius: 8px;
  font: inherit;
  box-sizing: border-box;
}

.login-karte button {
  margin-top: 12px;
  padding: 12px;
  border: none;
  border-radius: 8px;
  background: #253047;
  color: white;
  font: inherit;
  cursor: pointer;
}

.login-karte button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.login-fehler {
  color: #b91c1c;
  font-size: 14px;
}
.testkonto-hinweis {
  padding: 12px;
  background: #f1f5f9;
  border-radius: 6px;
  color: #475569;
  font-size: 14px;
  line-height: 1.5;
}
</style>
