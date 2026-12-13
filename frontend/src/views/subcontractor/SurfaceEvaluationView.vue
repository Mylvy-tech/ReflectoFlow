<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import EvaluationDecision from '@/components/EvaluationDecision.vue'
import FormField from '@/components/FormField.vue'
import RecordedSurfaceList from '@/components/RecordedSurfaceList.vue'
import SiteEvaluationStep from '@/components/SiteEvaluationStep.vue'
import StatusNotice from '@/components/StatusNotice.vue'
import { useAssignedSiteEvaluation } from '@/composables/useAssignedSiteEvaluation'
import { useSiteEvaluationExit } from '@/composables/useSiteEvaluationExit'
import { useSiteEvaluationStore } from '@/stores/siteEvaluationStore'
import { recommendedFilms, type SurfaceInput } from '@/types/surfaceEvaluation'
import { hasMoreThanTwoDecimalPlaces } from '@/utils/siteEvaluationDecimals'

const props = defineProps<{ siteEvaluationId: number }>()
const store = useSiteEvaluationStore()
const router = useRouter()
const { t, n } = useI18n()
const { evaluation, loading, loadError, unavailable } = useAssignedSiteEvaluation(() => props.siteEvaluationId)

const fields = [
  { key: 'location', inputmode: 'text', required: false },
  { key: 'width', inputmode: 'decimal', required: true },
  { key: 'height', inputmode: 'decimal', required: true },
  { key: 'quantity', inputmode: 'numeric', required: true },
  { key: 'surfaceType', inputmode: 'text', required: false },
  { key: 'recommendedFilm', inputmode: 'text', required: true },
  { key: 'materialAmount', inputmode: 'decimal', required: false },
] as const

type Field = (typeof fields)[number]['key']
type FieldErrors = Partial<Record<Field, string>>
const blankForm = (): Record<Field, string> => ({
  location: '',
  width: '',
  height: '',
  quantity: '',
  surfaceType: '',
  recommendedFilm: '',
  materialAmount: '',
})

const row = ref<number | null>(null)
const form = ref(blankForm())
const localFieldErrors = ref<FieldErrors>({})
const serverFieldErrors = computed<FieldErrors>(() => row.value === null ? {} : store.correction.surfaces.get(row.value) ?? {})
const fieldErrors = computed<FieldErrors>(() => ({ ...serverFieldErrors.value, ...localFieldErrors.value }))
const acknowledgement = ref<{ kind: 'added' } | { kind: 'updated'; row: number }>()
const listHeading = ref<HTMLHeadingElement>()
const formPanel = ref<HTMLFormElement>()
const surfaceCount = computed(() => store.windowMeasurements.length)
const { pendingExit, exitEvaluation, keepWorking, discardAndExit } = useSiteEvaluationExit(
  () => props.siteEvaluationId,
  {
    isUnavailable: () => unavailable.value,
    hasUnconfirmedInput: () => row.value !== null && Object.values(form.value).some(Boolean),
  },
)
const editingSurface = computed(() => row.value !== null && row.value < surfaceCount.value)
const validationSummary = computed(() => {
  const errors = Object.values(fieldErrors.value)
  if (!errors.length) return ''
  if (Object.values(localFieldErrors.value).includes('required')) return t('surfaceEvaluation.validation.missing')
  if (errors.length === 1 && fieldErrors.value.width) return t('surfaceEvaluation.validation.width')
  return t('surfaceEvaluation.validation.invalid')
})
const acknowledgementMessage = computed(() => {
  if (row.value !== null || !acknowledgement.value) return ''
  if (acknowledgement.value.kind === 'updated') {
    return t('surfaceEvaluation.updated', { row: acknowledgement.value.row + 1 })
  }
  return t('surfaceEvaluation.added', surfaceCount.value)
})

async function open() {
  store.start(props.siteEvaluationId)
  row.value = null
  acknowledgement.value = undefined
  if (openSurfaceCorrection()) return
  if (store.correction.missingSurfaces) {
    await nextTick()
    listHeading.value?.focus()
  }
}

watch(evaluation, (assigned) => {
  if (assigned) void open()
})

function continueToDetails() {
  if (!evaluation.value || !surfaceCount.value) return
  if (openSurfaceCorrection()) return
  void router.push({
    name: 'subcontractor-installation-details',
    params: { siteEvaluationId: props.siteEvaluationId },
  })
}

function openSurfaceCorrection(): boolean {
  for (const index of store.correction.surfaces.keys()) {
    const surface = store.windowMeasurements[index]
    if (surface) {
      void editSurface(index, surface)
      return true
    }
  }
  return false
}

async function openSurfaceForm(selectedRow: number, values: Record<Field, string>) {
  row.value = selectedRow
  form.value = values
  localFieldErrors.value = {}
  await nextTick()
  const firstInvalidField = formPanel.value?.querySelector<HTMLElement>('[aria-invalid="true"]')
  const target = firstInvalidField ?? formPanel.value?.querySelector('input')
  target?.focus()
}

function addSurface() {
  void openSurfaceForm(surfaceCount.value, blankForm())
}

function editSurface(selectedRow: number, surface: SurfaceInput) {
  return openSurfaceForm(selectedRow, {
    location: surface.location,
    width: formatNumber(surface.width),
    height: formatNumber(surface.height),
    quantity: String(surface.quantity),
    surfaceType: surface.surfaceType,
    recommendedFilm: surface.recommendedFilm,
    materialAmount: surface.materialAmount === null ? '' : formatNumber(surface.materialAmount),
  })
}

function readDecimal(value: string): number {
  const normalized = value.trim().replace(',', '.')
  return /^[+-]?(?:\d+(?:\.\d*)?|\.\d+)$/.test(normalized) ? Number(normalized) : Number.NaN
}

function dimensionError(field: 'width' | 'height', value: number) {
  if (!form.value[field].trim()) return 'required'
  if (value >= 0.01 && value <= 99_999.99) {
    return hasMoreThanTwoDecimalPlaces(form.value[field]) ? 'precision' : undefined
  }
  return value > 0 && Number.isFinite(value) ? 'range' : 'positive'
}

async function showFieldErrors(errors: FieldErrors) {
  localFieldErrors.value = errors
  await nextTick()
  formPanel.value?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
}

function submitSurface() {
  if (row.value === null) return

  const fields = form.value
  const width = readDecimal(fields.width)
  const height = readDecimal(fields.height)
  const quantity = Number(fields.quantity)
  const recommendedFilm = recommendedFilms.find((film) => film === fields.recommendedFilm)
  const materialAmount = fields.materialAmount.trim() ? readDecimal(fields.materialAmount) : null
  const errors: FieldErrors = {}
  const widthError = dimensionError('width', width)
  if (widthError) errors.width = widthError
  const heightError = dimensionError('height', height)
  if (heightError) errors.height = heightError
  if (!fields.quantity.trim()) errors.quantity = 'required'
  else if (!/^\d+$/.test(fields.quantity.trim()) || quantity < 1 || quantity > 2_147_483_647) errors.quantity = 'whole'
  if (!recommendedFilm) errors.recommendedFilm = 'required'
  if (materialAmount !== null && !Number.isFinite(materialAmount)) errors.materialAmount = 'decimal'

  if (Object.keys(errors).length || !recommendedFilm) {
    void showFieldErrors(errors)
    return
  }

  confirmSurface(row.value, {
    location: fields.location.trim(),
    width,
    height,
    lengthUnit: 'cm',
    quantity,
    surfaceType: fields.surfaceType.trim(),
    recommendedFilm,
    materialAmount,
    materialUnit: 'm²',
  })
}

function confirmSurface(row: number, input: SurfaceInput) {
  const updating = row < surfaceCount.value
  store.recordSurface(row, input)
  acknowledgement.value = updating ? { kind: 'updated', row } : { kind: 'added' }
  void showRecordedSurfaces()
}

async function showRecordedSurfaces() {
  row.value = null
  localFieldErrors.value = {}
  await nextTick()
  listHeading.value?.focus()
}

function fieldDescription(field: Field) {
  const id = `surface-${field}`
  if (field === 'quantity') return fieldErrors.value[field] ? `${id}-hint ${id}-error` : `${id}-hint`
  if (fieldErrors.value[field]) return `${id}-error`
}

function fieldError(field: Field) {
  const error = localFieldErrors.value[field]
  return error ? t(`surfaceEvaluation.errors.${field}.${error}`) : serverFieldErrors.value[field]
}

function formatNumber(value: number) {
  return n(value, { maximumSignificantDigits: 21, useGrouping: false })
}
</script>

<template>
  <EvaluationDecision v-if="unavailable" kind="unavailable" />
  <EvaluationDecision v-else-if="pendingExit" kind="exit" @keep-working="keepWorking" @discard="discardAndExit" />
  <div v-show="!unavailable && !pendingExit" class="owner-main surface-evaluation">
    <header class="surface-heading">
      <h1>{{ t('surfaceEvaluation.title') }}</h1>
      <p>{{ t(row === null ? 'surfaceEvaluation.intro' : 'surfaceEvaluation.formIntro') }}</p>
    </header>

    <StatusNotice v-if="loading" :title="t('surfaceEvaluation.load.loading')" />
    <StatusNotice v-else-if="loadError" :title="t(loadError)" tone="error">
      <RouterLink class="owner-button owner-button--secondary" :to="{ name: 'subcontractor-work' }">
        {{ t('surfaceEvaluation.backToWork') }}
      </RouterLink>
    </StatusNotice>

    <SiteEvaluationStep v-else-if="evaluation" :evaluation="evaluation" :step="t('surfaceEvaluation.step')">
        <p class="surface-announcement" role="status">{{ acknowledgementMessage }}</p>

        <form
          v-if="row !== null"
          ref="formPanel"
          class="owner-card surface-card"
          aria-labelledby="surface-form-title"
          novalidate
          @submit.prevent="submitSurface"
        >
          <h2 id="surface-form-title">{{ t('surfaceEvaluation.rowTitle', { row: row + 1 }) }}</h2>
          <p class="form-hint">{{ t('surfaceEvaluation.requiredHint') }}</p>
          <StatusNotice
            v-if="validationSummary"
            class="surface-validation"
            tone="error"
            :title="validationSummary"
            :message="t(editingSurface ? 'surfaceEvaluation.validation.edit' : 'surfaceEvaluation.validation.add')"
          />
          <div class="surface-fields">
            <FormField
              v-for="field in fields"
              :id="`surface-${field.key}`"
              :key="field.key"
              :class="{ 'field-wide': field.key === 'location' }"
              :label="t(`surfaceEvaluation.fields.${field.key}.label`)"
              :required="field.required"
              :hint="field.key === 'quantity' ? t('surfaceEvaluation.quantityHint') : undefined"
              :error="fieldError(field.key)"
              :announce-error="false"
            >
              <select
                v-if="field.key === 'recommendedFilm'"
                id="surface-recommendedFilm"
                v-model="form.recommendedFilm"
                :class="{ 'choose-film': !form.recommendedFilm }"
                required
                :aria-label="t('surfaceEvaluation.fields.recommendedFilm.label')"
                :aria-invalid="!!fieldErrors.recommendedFilm"
                :aria-describedby="fieldDescription(field.key)"
              >
                <option value="" disabled>{{ t('surfaceEvaluation.chooseFilm') }}</option>
                <option v-for="film in recommendedFilms" :key="film" :value="film">
                  {{ t(`surfaceEvaluation.films.${film}`) }}
                </option>
              </select>
              <input
                v-else
                :id="`surface-${field.key}`"
                v-model="form[field.key]"
                :inputmode="field.inputmode"
                :required="field.required"
                :placeholder="t(`surfaceEvaluation.fields.${field.key}.example`)"
                :aria-invalid="!!fieldErrors[field.key]"
                :aria-describedby="fieldDescription(field.key)"
              />
            </FormField>
          </div>

          <div class="surface-actions">
            <button class="owner-button" type="submit">
              {{ t(editingSurface ? 'surfaceEvaluation.saveChanges' : 'surfaceEvaluation.add') }}
            </button>
            <button class="owner-button owner-button--secondary" type="button" @click="showRecordedSurfaces">
              {{ t('surfaceEvaluation.back') }}
            </button>
            <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">
              {{ t('surfaceEvaluation.exit') }}
            </button>
          </div>
        </form>

        <section v-else class="owner-card surface-card" aria-labelledby="recorded-surfaces-title">
          <h2 id="recorded-surfaces-title" ref="listHeading" tabindex="-1">{{ t('surfaceEvaluation.recorded') }}</h2>
          <p v-if="store.correction.missingSurfaces" class="owner-request-error" role="alert">
            {{ t('surfaceEvaluation.validation.surfaceRequired') }}
          </p>
          <template v-if="surfaceCount">
            <p v-if="acknowledgementMessage" class="owner-badge" aria-hidden="true">
              {{ acknowledgementMessage }}
            </p>
            <RecordedSurfaceList :surfaces="store.windowMeasurements">
              <template #row-actions="{ surface, index }">
                <p v-if="store.correction.surfaces.has(index)" class="owner-request-error">
                  {{ t('surfaceEvaluation.validation.surfaceCorrection') }}
                </p>
                <button class="owner-button owner-button--secondary edit-surface" type="button" @click="editSurface(index, surface)">
                  {{ t('surfaceEvaluation.edit', { row: index + 1 }) }}
                </button>
              </template>
            </RecordedSurfaceList>
          </template>
          <p v-else class="empty-state">{{ t('surfaceEvaluation.empty') }}</p>

          <div class="surface-actions" :class="{ 'empty-actions': !surfaceCount }">
            <button v-if="surfaceCount" class="owner-button" type="button" @click="continueToDetails">
              {{ t('surfaceEvaluation.continue') }}
            </button>
            <button
              class="owner-button"
              :class="{ 'owner-button--secondary': surfaceCount > 0 }"
              type="button"
              @click="addSurface"
            >
              {{ t(surfaceCount ? 'surfaceEvaluation.addAnother' : 'surfaceEvaluation.add') }}
            </button>
            <button class="owner-button owner-button--quiet" type="button" @click="exitEvaluation">
              {{ t('surfaceEvaluation.exit') }}
            </button>
          </div>
        </section>
    </SiteEvaluationStep>
  </div>
</template>

<style scoped>
.surface-evaluation {
  gap: var(--space-24);
  overflow-wrap: anywhere;
}

.surface-heading {
  display: grid;
  gap: var(--space-8);
}

.surface-heading p,
.empty-state,
.form-hint {
  color: var(--color-text-muted);
}

.surface-card,
.surface-fields {
  display: grid;
  gap: var(--space-16);
}

.form-hint {
  font-size: var(--font-size-small);
}

.surface-card {
  border-color: var(--color-border);
}

.surface-card .surface-validation {
  padding: var(--space-24);
  border: 0;
}

.surface-validation :deep(.notice-message) {
  color: var(--color-error);
}

.surface-fields {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.field-wide {
  grid-column: 1 / -1;
}

.choose-film {
  color: var(--color-text-muted);
}

.surface-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-12);
}

.surface-actions .owner-button {
  width: min(220px, 100%);
}

.empty-actions .owner-button {
  width: min(300px, 100%);
}

.owner-badge {
  width: min(168px, 100%);
}

.surface-announcement {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

.recorded-surfaces:has(li:only-child) .edit-surface {
  width: min(220px, 100%);
}

@media (max-width: 700px) {
  .surface-card {
    border: 0;
    box-shadow: inset 0 0 0 1px var(--color-border);
  }

  .surface-card,
  .surface-card .surface-validation {
    padding: var(--space-16);
  }

  .surface-fields {
    grid-template-columns: minmax(0, 1fr);
  }

  .surface-actions .owner-button,
  .empty-actions .owner-button,
  .edit-surface,
  .recorded-surfaces:has(li:only-child) .edit-surface {
    width: 100%;
  }
}
</style>
