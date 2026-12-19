import i18next from 'i18next';
import I18NextChainedBackend from 'i18next-chained-backend';
import I18NextLocalStorageBackend from 'i18next-localstorage-backend';
import I18NextHttpBackend from 'i18next-http-backend';
import { initReactI18next, useTranslation } from 'react-i18next';
import { fetchAvailableLocales } from './metadataService';
import { baseAddress, staticSite } from './backendConfiguration';
import { isNumber } from '../util/isNumber.ts';
import { useMemo } from 'react';

/**
 * A locale system for localizing the website.
 */
export const localeService = {
    /**
     * @function
     * Localizes an element.
     * @param {Element} element Element to localize
     * @param {Object} [options] Options
     */
    localize: {},

    /**
     * The current default language reported by the server.
     * @type {string}
     * @readonly
     */
    defaultLanguage: '',

    /**
     * The current available languages reported by the server.
     * @type {Object.<string, string>}
     * @readonly
     */
    availableLanguages: {},
    clientLocale: '',

    /**
     * Initializes the locale system. Gets the default & available languages from `/v1/locale`, and initializes i18next.
     */
    init: async function () {
        const { data } = await fetchAvailableLocales();
        if (data !== undefined) {
            this.defaultLanguage = data.defaultLanguage;
            this.availableLanguages = data.languages;
            this.languageVersions = data.languageVersions;
        } else {
            this.defaultLanguage = 'en';
            this.availableLanguages = {};
            this.languageVersions = [];
        }

        this.clientLocale = window.localStorage.getItem('locale');
        if (!this.clientLocale) {
            this.clientLocale = this.defaultLanguage;
        }
        let loadPath = baseAddress + '/v1/locale/{{lng}}';
        if (staticSite) loadPath = baseAddress + '/locale/{{lng}}.json';
        let localeLoadingError;
        const onFailedLoading = (language, namespace, error) => {
            localeLoadingError = new Error(
                `Failed to load ${namespace} translations for ${language}: ${error}`,
            );
        };
        i18next.on('failedLoading', onFailedLoading);
        try {
            await i18next
                .use(I18NextChainedBackend)
                .use(initReactI18next)
                .init({
                    debug: false,
                    lng: this.clientLocale,
                    fallbackLng: false,
                    supportedLngs: Object.keys(this.availableLanguages),
                    showSupportNotice: false,
                    backend: {
                        backends: [
                            I18NextLocalStorageBackend,
                            I18NextHttpBackend,
                        ],
                        backendOptions: [
                            {
                                expirationTime: 7 * 24 * 60 * 60 * 1000, // 7 days
                                versions: this.languageVersions,
                            },
                            {
                                loadPath: loadPath,
                            },
                        ],
                    },
                });
        } finally {
            i18next.off('failedLoading', onFailedLoading);
        }
        if (localeLoadingError) throw localeLoadingError;
    },

    /**
     * Loads a locale and translates the page.
     *
     * @param {string} langCode The two-character code for the language to be loaded, e.g. EN
     * @throws Error if an invalid langCode is given
     * @see /v1/language endpoint for available language codes
     */
    loadLocale: async function (langCode) {
        if (i18next.language === langCode) {
            return;
        }
        if (!(langCode in this.availableLanguages)) {
            throw new Error(`The locale ${langCode} isn't available!`);
        }

        window.localStorage.setItem('locale', langCode);
        await i18next.changeLanguage(langCode);
        this.clientLocale = langCode;
    },

    getLanguages: function () {
        let languages = Object.fromEntries(
            Object.entries(this.availableLanguages).sort((a, b) =>
                a[0].localeCompare(b[0]),
            ),
        );
        if ('CUSTOM' in languages) {
            // Move "Custom" to first in list
            delete languages['CUSTOM'];
            languages = { CUSTOM: 'Custom', ...languages };
        }

        return Object.entries(languages).map((entry) => {
            return { name: entry[0], displayName: entry[1] };
        });
    },

    getIntlFriendlyLocale: () => {
        if (localeService.clientLocale === 'CUSTOM') return 'en';
        return localeService.clientLocale === 'CN'
            ? 'zh-cn'
            : localeService.clientLocale.toLocaleLowerCase().replace('_', '-');
    },

    localizePing: (value) => {
        if (isNumber(value)) {
            return new Intl.DurationFormat(
                localeService.getIntlFriendlyLocale(),
                {
                    style: 'narrow',
                },
            )
                .format({ milliseconds: 1 })
                .replace('1', value);
        }
        return value;
    },
};

const generateGeolocationMap = () => {
    const regions = new Intl.DisplayNames(['en'], { type: 'region' });
    const map = {};
    for (let i = 0; i < 26; i++) {
        for (let j = 0; j < 26; j++) {
            let code =
                String.fromCodePoint(97 + i) + String.fromCodePoint(97 + j);
            const result = regions.of(`${code}`);
            map[result] = code;
        }
    }
    return map;
};
export const reverseRegionLookupMap = generateGeolocationMap();

export const useI18nFriendlyLanguage = () => {
    const { i18n } = useTranslation();

    return useMemo(() => {
        if (!i18n.language || i18n.language === 'CUSTOM') return 'en';
        return i18n.language === 'CN'
            ? 'zh-cn'
            : i18n.language.toLocaleLowerCase().replace('_', '-');
    }, [i18n.language]);
};
