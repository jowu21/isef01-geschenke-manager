
<script setup>
import { ref } from 'vue'

import PersonenSeite from './components/PersonenSeite.vue'

import AnlaesseSeite from './components/AnlaesseSeite.vue'

import GeschenkideenSeite from './components/GeschenkideenSeite.vue'

import GeschenkeSeite from './components/GeschenkeSeite.vue'


const aktuelleSeite = ref('Personen')

const seiten = [
  'Personen',
  'Anlässe',
  'Geschenkideen',
  'Geschenke'
]

</script>

<template>
  <div class="app-layout">
    <aside class="sidebar">
      <h2>🎁 Geschenke-Manager</h2>

      


<nav>
  <button
    v-for="seite in seiten"
    :key="seite"
    @click="aktuelleSeite = seite"
    :class="{ aktiv: aktuelleSeite === seite }"
  >
    {{ seite }}
  </button>
</nav>



    </aside>

    


<main class="content">
  <PersonenSeite v-if="aktuelleSeite === 'Personen'" />

  <AnlaesseSeite v-else-if="aktuelleSeite === 'Anlässe'" />

  <GeschenkideenSeite v-else-if="aktuelleSeite === 'Geschenkideen'" />

<GeschenkeSeite v-else-if="aktuelleSeite === 'Geschenke'" />

  <template v-else>
    <h1>{{ aktuelleSeite }}</h1>
    <p>Hier entsteht die Seite für {{ aktuelleSeite }}.</p>
  </template>
</main>



  </div>
</template>

<style scoped>
.app-layout {
  display: flex;
  min-height: 100vh;
}

.sidebar {
  width: 240px;
  padding: 24px;
  background-color: #253047;
  color: white;
}

.sidebar nav {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sidebar a {
  color: white;
  text-decoration: none;
}

.content {
  flex: 1;
  padding: 32px;
}


.sidebar nav button {
  background: none;
  border: none;
  color: white;
  text-align: left;
  font: inherit;
  cursor: pointer;
  padding: 8px 0;
}

.sidebar nav button:hover {
  color: #c4b5fd;
}

.sidebar nav button.aktiv {
  background-color: #3d4b66;
  border-radius: 6px;
  padding-left: 12px;
  font-weight: bold;
}

</style>
