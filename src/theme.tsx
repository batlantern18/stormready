import React, { createContext, createElement, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { keys, type LocalePreference } from './storage/keys';
import { load, save } from './storage/store';

/**
 * Compact monochrome design system: crisp black, white, and neutral grays with
 * a single restrained amber used only for warnings. Legacy semantic token names
 * are kept so every screen shares one palette (and both palettes keep the same
 * WCAG AA text / 3:1 control contrast).
 *
 * Role map:
 *  - primary, teal, tealDark, ink, blue  → black (light) / white (dark)
 *  - navy                                → dark inverted hero surface (both modes)
 *  - lime, onPrimary on navy             → white text/tint on hero surfaces
 *  - forestMuted, muted, onSurfaceVariant→ secondary text
 *  - mint, sand, soft                    → subtle neutral card fills
 *  - amber, amberBg, warning             → muted warning semantics only
 */
export const lightColors = {
  primary: '#0A0A0A', onPrimary: '#FFFFFF', primaryContainer: '#E8E8E8', onPrimaryContainer: '#0A0A0A',
  secondary: '#2B2B2B', onSecondary: '#FFFFFF', secondaryContainer: '#EDEDED', onSecondaryContainer: '#0A0A0A',
  tertiary: '#0A0A0A', onTertiary: '#FFFFFF', tertiaryContainer: '#EAEAEA', error: '#B42318', onError: '#FFFFFF',
  surface: '#FFFFFF', onSurface: '#0A0A0A', onSurfaceVariant: '#525252', surfaceContainerLowest: '#FFFFFF',
  surfaceContainerLow: '#F6F6F6', surfaceContainer: '#F1F1F1', surfaceContainerHigh: '#E9E9E9',
  surfaceContainerHighest: '#E2E2E2', outline: '#595959', outlineVariant: '#D4D4D4', inverseSurface: '#0A0A0A',
  inverseOnSurface: '#FFFFFF', warning: '#8A5A00', warningContainer: '#FBF1DE', success: '#0A0A0A',
  ink: '#0A0A0A', teal: '#0A0A0A', tealDark: '#0A0A0A', mint: '#F3F3F3', paper: '#FFFFFF', canvas: '#FFFFFF',
  muted: '#525252', line: '#D4D4D4', amber: '#8A5A00', amberBg: '#FBF1DE', red: '#B42318', blue: '#0A0A0A',
  navy: '#0D0D0D', soft: '#F6F6F6', lime: '#FFFFFF', forestMuted: '#B8B8B8', sand: '#F7F7F7',
} as const;

export const darkColors: Record<keyof typeof lightColors, string> = {
  primary: '#FFFFFF', onPrimary: '#0A0A0A', primaryContainer: '#262626', onPrimaryContainer: '#F5F5F5',
  secondary: '#D4D4D4', onSecondary: '#0A0A0A', secondaryContainer: '#202020', onSecondaryContainer: '#F5F5F5',
  tertiary: '#FFFFFF', onTertiary: '#0A0A0A', tertiaryContainer: '#242424', error: '#FF8A80', onError: '#3B0000',
  surface: '#0A0A0A', onSurface: '#F5F5F5', onSurfaceVariant: '#A8A8A8', surfaceContainerLowest: '#000000',
  surfaceContainerLow: '#141414', surfaceContainer: '#1A1A1A', surfaceContainerHigh: '#222222',
  surfaceContainerHighest: '#2C2C2C', outline: '#8A8A8A', outlineVariant: '#363636', inverseSurface: '#F5F5F5',
  inverseOnSurface: '#0A0A0A', warning: '#F5C769', warningContainer: '#36290D', success: '#FFFFFF',
  ink: '#F5F5F5', teal: '#FFFFFF', tealDark: '#F5F5F5', mint: '#171717', paper: '#141414', canvas: '#0A0A0A',
  muted: '#A8A8A8', line: '#363636', amber: '#F5C769', amberBg: '#36290D', red: '#FF8A80', blue: '#FFFFFF',
  navy: '#212121', soft: '#141414', lime: '#FFFFFF', forestMuted: '#C4C4C4', sand: '#161616',
};

export type Palette = typeof lightColors;
export const colors: Palette = lightColors;
type ThemeContextValue = {
  dark: boolean;
  colors: Palette;
  setDark: (value: boolean) => void;
  /** F10: 'system' | 'en' | 'es', applied immediately, stored locally. */
  locale: LocalePreference;
  systemLocale: LocalePreference;
  effectiveLocale: Exclude<LocalePreference, 'system'>;
  setLocale: (value: LocalePreference) => void;
};

const ThemeContext = createContext<ThemeContextValue>({
  dark: false,
  colors: lightColors,
  setDark: () => {},
  locale: 'system',
  systemLocale: 'en',
  effectiveLocale: 'en',
  setLocale: () => {},
});

function detectSystemLocale(): LocalePreference {
  try {
    const tags = [
      (Intl as unknown as { DateTimeFormat?: { resolvedOptions?: () => { locale?: string } } }).DateTimeFormat
        ?.resolvedOptions?.().locale,
      typeof navigator !== 'undefined' ? (navigator as { language?: string }).language : undefined,
    ];
    for (const tag of tags) {
      if (tag && tag.toLowerCase().startsWith('es')) return 'es';
      if (tag) return 'en';
    }
  } catch {
    // Older runtimes without Intl — default to English.
  }
  return 'en';
}

export function ThemeProvider({ children }: React.PropsWithChildren) {
  const [dark, setDarkState] = useState(false);
  const [locale, setLocaleState] = useState<LocalePreference>('system');
  const [systemLocale, setSystemLocale] = useState<LocalePreference>('en');
  const [ready, setReady] = useState(false);
  useEffect(() => {
    let active = true;
    load(keys.theme)
      .then(preference => {
        if (!active) return;
        setDarkState(preference.dark);
        setLocaleState(preference.locale ?? 'system');
      })
      .catch(() => {})
      .finally(() => {
        if (!active) return;
        setSystemLocale(detectSystemLocale());
        setReady(true);
      });
    return () => { active = false; };
  }, []);
  useEffect(() => {
    if (ready) save(keys.theme, { dark, locale });
  }, [dark, locale, ready]);
  const setDark = useCallback((value: boolean) => setDarkState(value), []);
  const setLocale = useCallback((value: LocalePreference) => setLocaleState(value), []);
  const value = useMemo<ThemeContextValue>(() => ({
    dark,
    colors: (dark ? darkColors : lightColors) as Palette,
    setDark,
    locale,
    systemLocale,
    effectiveLocale: (locale === 'system' ? systemLocale : locale) === 'es' ? 'es' : 'en',
    setLocale,
  }), [dark, setDark, locale, systemLocale, setLocale]);
  return createElement(ThemeContext.Provider, { value }, children);
}

export function useAppTheme() { return useContext(ThemeContext); }
