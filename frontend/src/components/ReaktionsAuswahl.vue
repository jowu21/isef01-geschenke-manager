<script setup>
defineProps({
  modelValue: {
    type: Number,
    default: null
  },
  deaktiviert: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue'])
</script>

<template>
  <div class="reaktions-auswahl">
    <span>Reaktion (optional)</span>

    <div class="sterne" role="group" aria-label="Reaktion bewerten">
      <button
        v-for="stern in 5"
        :key="stern"
        type="button"
        class="stern"
        :class="{ ausgewaehlt: stern <= modelValue }"
        :disabled="deaktiviert"
        :aria-label="stern + ' von 5 Sternen'"
        :aria-pressed="modelValue === stern"
        @click="emit('update:modelValue', stern)"
      >
        {{ stern <= modelValue ? '★' : '☆' }}
      </button>
    </div>

    <small>
      {{ modelValue === null
        ? 'Keine Bewertung'
        : modelValue + ' von 5 Sternen' }}
    </small>

    <button
      v-if="modelValue !== null"
      type="button"
      class="reaktion-entfernen"
      :disabled="deaktiviert"
      @click="emit('update:modelValue', null)"
    >
      Bewertung entfernen
    </button>
  </div>
</template>

<style scoped>
.reaktions-auswahl {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  margin: 12px 0;
}

.sterne {
  display: flex;
  gap: 4px;
}

.stern {
  background: transparent;
  border: none;
  color: #9ca3af;
  font-size: 30px;
  padding: 4px;
  cursor: pointer;
}

.stern.ausgewaehlt,
.stern:hover {
  color: #d97706;
}

.stern:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.reaktion-entfernen {
  background: transparent;
  border: none;
  color: #64748b;
  text-decoration: underline;
  cursor: pointer;
  padding: 4px 0;
}
</style>