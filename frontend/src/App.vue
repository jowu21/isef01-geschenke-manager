
<script setup>

import { ref, nextTick } from 'vue'


import PersonenSeite from './components/PersonenSeite.vue'

import AnlaesseSeite from './components/AnlaesseSeite.vue'

import GeschenkideenSeite from './components/GeschenkideenSeite.vue'

import GeschenkeSeite from './components/GeschenkeSeite.vue'


const aktuelleSeite = ref('Personen')

async function seiteWechseln(seite) {
  aktuelleSeite.value = seite

  await nextTick()

  window.scrollTo({
    top: 0,
    behavior: 'instant'
  })
}

const ausgewaehlterEintrag = ref(null)

function eintragOeffnen(typ, id) {
  ausgewaehlterEintrag.value = {
    typ,
    id
  }

  if (typ === 'idee') {
    aktuelleSeite.value = 'Geschenkideen'
  } else if (typ === 'geschenk') {
    aktuelleSeite.value = 'Geschenke'
  }
}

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
    
@click="seiteWechseln(seite)"

    :class="{ aktiv: aktuelleSeite === seite }"
  >
    {{ seite }}
  </button>
</nav>



    </aside>

    



<main class="content">

  <PersonenSeite
    v-if="aktuelleSeite === 'Personen'"
    @eintrag-oeffnen="eintragOeffnen"
  />

  <AnlaesseSeite
    v-else-if="aktuelleSeite === 'Anlässe'"
  />

  

<GeschenkideenSeite
  v-else-if="aktuelleSeite === 'Geschenkideen'"
  :ausgewaehlter-eintrag-id="ausgewaehlterEintrag?.id"
/>


<GeschenkeSeite
  v-else-if="aktuelleSeite === 'Geschenke'"
  :ausgewaehlter-eintrag-id="
    ausgewaehlterEintrag?.typ === 'geschenk'
      ? ausgewaehlterEintrag.id
      : null
  "
/>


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

  position: sticky;
  top: 0;
  height: 100vh;
  box-sizing: border-box;
  flex-shrink: 0;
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
