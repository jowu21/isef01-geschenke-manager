<script setup>
import { ref, onMounted, computed } from 'vue'

const API_BASIS_URL =
  import.meta.env.VITE_API_BASE_URL || '/api/v1'

const props = defineProps({
  modelValue: {
    type: Array,
    default: () => []
  },
  deaktiviert: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue'])

const tags = ref([])
const tagsLadenLaeuft = ref(false)
const tagsFehler = ref('')

const tagGruppen = computed(() => {
  const gruppen = new Map()

  for (const tag of tags.value) {
    const gruppe = tag.group || 'Weitere Tags'

    if (!gruppen.has(gruppe)) {
      gruppen.set(gruppe, [])
    }

    gruppen.get(gruppe).push(tag)
  }

  return [...gruppen.entries()].map(([name, eintraege]) => ({
    name,
    eintraege
  }))
})

async function tagsLaden() {
  if (tagsLadenLaeuft.value) return

  tagsLadenLaeuft.value = true
  tagsFehler.value = ''

  try {
    const response = await fetch(`${API_BASIS_URL}/tags`, {
      credentials: 'include'
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const daten = await response.json()

    if (!Array.isArray(daten.items)) {
      throw new Error('Ungültiges Antwortformat')
    }

    tags.value = daten.items
  } catch (fehler) {
    tagsFehler.value =
      'Die Standard-Tags konnten nicht geladen werden.'

    console.error('Fehler beim Laden der Tags:', fehler)
  } finally {
    tagsLadenLaeuft.value = false
  }
}

function tagUmschalten(tagId) {
  if (props.deaktiviert) return

  const ids = props.modelValue.includes(tagId)
    ? props.modelValue.filter(id => id !== tagId)
    : [...props.modelValue, tagId]

  emit('update:modelValue', ids)
}

onMounted(tagsLaden)
</script>

<template>
  <div class="tag-auswahl">
    <p v-if="tagsLadenLaeuft" role="status">
      Standard-Tags werden geladen ...
    </p>

    <div v-else-if="tagsFehler">
      <p class="tag-fehler" role="alert">
        {{ tagsFehler }}
      </p>

      <button
        type="button"
        class="tag-button"
        :disabled="deaktiviert"
        @click="tagsLaden"
      >
        Erneut versuchen
      </button>
    </div>

    <p v-else-if="tags.length === 0">
      Es sind keine Standard-Tags verfügbar.
    </p>

    <div v-else>
      <div
        v-for="gruppe in tagGruppen"
        :key="gruppe.name"
        class="tag-gruppe"
      >
        <p class="gruppenname">{{ gruppe.name }}</p>

        <div class="tag-liste">
          <button
            v-for="tag in gruppe.eintraege"
            :key="tag.id"
            type="button"
            class="tag-button"
            :class="{
              ausgewaehlt: modelValue.includes(tag.id)
            }"
            :aria-pressed="modelValue.includes(tag.id)"
            :disabled="deaktiviert"
            @click="tagUmschalten(tag.id)"
          >
            {{ modelValue.includes(tag.id) ? '✓ ' : '' }}
            {{ tag.name }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.tag-auswahl {
  margin: 8px 0 16px;
}

.tag-gruppe {
  margin-bottom: 12px;
}

.gruppenname {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: bold;
  color: #64748b;
  text-transform: capitalize;
}

.tag-liste {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tag-button {
  padding: 7px 12px;
  border: 1px solid #d1d5db;
  border-radius: 20px;
  background-color: #f3f4f6;
  color: #253047;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.tag-button:hover {
  background-color: #e2e8f0;
}

.tag-button.ausgewaehlt {
  background-color: #253047;
  border-color: #253047;
  color: white;
}

.tag-button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.tag-fehler {
  color: #b91c1c;
  font-size: 13px;
}
</style>