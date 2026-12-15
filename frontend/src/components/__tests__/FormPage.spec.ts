// US-66: the shared form layout
import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import FormPage from '../FormPage.vue'

it('shows the page title above the white card that holds the form', () => {
  const page = mount(FormPage, {
    slots: {
      heading: '<h1>Demander une soumission</h1>',
      default: '<form data-test="the-form" />',
    },
  })

  const heading = page.get('.form-page-heading')
  const card = page.get('[data-test="form-page-card"]')
  expect(heading.text()).toBe('Demander une soumission')
  expect(card.find('[data-test="the-form"]').exists()).toBe(true)
  // the title is outside the card, and comes before it
  expect(card.find('h1').exists()).toBe(false)
  expect(heading.element.compareDocumentPosition(card.element) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
})

it('shows only the card when the page gives no title', () => {
  const page = mount(FormPage, { slots: { default: '<form />' } })

  expect(page.find('.form-page-heading').exists()).toBe(false)
  expect(page.get('[data-test="form-page-card"]').find('form').exists()).toBe(true)
})
