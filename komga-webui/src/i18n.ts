import Vue from 'vue'
import VueI18n, {LocaleMessageObject} from 'vue-i18n'
import en from './locales/en.json'

Vue.use(VueI18n)

// Full locale catalogs are code-split into lazy chunks ('lazy' mode), so only
// the active locale is downloaded instead of bundling every translation into
// the boot bundle. English is bundled as the default and fallback locale.
const lazyLocales = require.context('./locales', true, /[A-Za-z0-9-_,\s]+\.json$/i, 'lazy')

const localeOf = (key: string): string | undefined => {
  const matched = key.match(/([A-Za-z0-9-_]+)\./i)
  return matched && matched.length > 1 ? matched[1] : undefined
}

export const availableLocales: string[] = lazyLocales
  .keys()
  .map(localeOf)
  .filter((x): x is string => !!x)
  .sort()

// the name of a locale, in that locale, without bundling its catalog
export function localeName(locale: string): string {
  try {
    const name = new Intl.DisplayNames([locale], {type: 'language'}).of(locale)
    if (name && name !== locale) return name.charAt(0).toLocaleUpperCase(locale) + name.slice(1)
  } catch (e) {
  }
  return locale
}

const loadedLocales = ['en']

export async function loadLocale(locale: string): Promise<void> {
  if (loadedLocales.includes(locale) || !availableLocales.includes(locale)) return
  const key = lazyLocales.keys().find(k => localeOf(k) === locale)
  if (key) {
    const messages = await lazyLocales(key)
    i18n.setLocaleMessage(locale, (messages.default ?? messages) as LocaleMessageObject)
    loadedLocales.push(locale)
  }
}

const i18n = new VueI18n({
  locale: process.env.VUE_APP_I18N_LOCALE || 'en',
  fallbackLocale: process.env.VUE_APP_I18N_FALLBACK_LOCALE || 'en',
  messages: {en: en as unknown as LocaleMessageObject},
  silentFallbackWarn: true,
  pluralizationRules: {
    /**
     * @param choice {number} a choice index given by the input to $tc: `$tc('path.to.rule', choiceIndex)`
     * @param choicesLength {number} an overall amount of available choices
     * @returns a final choice index to select plural word by
     */
    'pl': function (choice, choicesLength) {
      // brak stron
      if (choice === 0) {
        return 0
      }

      // 1 strona
      if (choice === 1) {
        return 1
      }

      const betweenTwoAndFour = ((choice % 10) >= 2 && (choice % 10) <= 4)
      const lessThanTen = choice < 10
      const moreThanTwenty = choice > 20

      // 2 strony, 3 strony, 4 strony, 22 strony ...
      if (betweenTwoAndFour && (lessThanTen || moreThanTwenty)) {
        return 2
      }

      // other cases, 5 stron, 67 stron, 259 stron and so on
      return (choicesLength < 4) ? 2 : 3
    },
  },
})

export default i18n
