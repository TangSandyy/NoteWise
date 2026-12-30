<script setup lang="ts">
import { useCourseWorkspaceStore } from '~/stores/courseWorkspace'

const route = useRoute()
const workspaces = useCourseWorkspaceStore()
const courseId = computed(() => String(route.params.courseId))
// Follow the current course so a reused page never shows another course's chat.
const messages = computed(() => workspaces.workspaceFor(courseId.value).messages)
const draft = ref('')

watch(courseId, () => {
  draft.value = ''
})
const history = useTemplateRef<HTMLElement>('history')

// Add the message and a demo reply, then scroll to the latest message.
async function send() {
  const text = draft.value.trim()
  if (!text) return

  messages.value.push(
    { role: 'user', text },
    {
      role: 'assistant',
      text: 'Das ist eine Demo-Antwort. Hier erscheinen später die Antworten des NoteWise-Backends.'
    }
  )

  draft.value = ''
  await nextTick()
  history.value?.scrollTo({ top: history.value.scrollHeight })
}
</script>

<template>
  <div class="flex min-h-112 flex-1 flex-col gap-4 p-[clamp(1rem,2vw,1.5rem)]">
    <div
      ref="history"
      class="flex max-h-[max(14rem,calc(100dvh-15rem))] min-h-56 flex-1 flex-col gap-6 overflow-y-auto"
      role="log"
      aria-label="Chatverlauf"
    >
      <div
        v-for="(message, index) in messages"
        :key="index"
        class="flex items-start gap-3"
        :class="{ 'flex-row-reverse': message.role === 'user' }"
      >
        <UAvatar
          :icon="message.role === 'assistant' ? 'i-lucide-bot' : undefined"
          :text="message.role === 'user' ? 'NW' : undefined"
          :alt="message.role === 'user' ? 'Du' : 'NoteWise'"
          size="sm"
        />
        <p
          class="max-w-[min(29rem,80%)] rounded-[.65rem] px-4 py-3 text-sm wrap-anywhere whitespace-pre-wrap"
          :class="message.role === 'user'
            ? 'bg-[color:color-mix(in_srgb,var(--ui-primary)_10%,var(--workspace-surface))]'
            : 'bg-workspace'"
        >
          {{ message.text }}
        </p>
      </div>
    </div>

    <form
      class="flex items-center gap-2 rounded-[.55rem] border border-workspace-border p-[.35rem] focus-within:border-primary"
      @submit.prevent="send"
    >
      <UInput
        v-model="draft"
        class="min-w-0 flex-1"
        variant="none"
        placeholder="Schreib eine Nachricht …"
        aria-label="Nachricht"
      />
      <UButton
        type="submit"
        icon="i-lucide-arrow-up"
        aria-label="Nachricht senden"
        :disabled="!draft.trim()"
      />
    </form>
  </div>
</template>
