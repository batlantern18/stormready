import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { useRouter } from 'expo-router';
import { OnboardingPage } from '../../onboarding/ui';
import { Action, Body, Card, Pill, Row } from '../../ui';
import { useAppTheme } from '../../theme';

const STEPS = [
  { symbol: '1', title: 'Household details', detail: 'People, pets, and any access or medical needs.' },
  { symbol: '2', title: 'A kit sized for you', detail: 'Quantities with the basis and official source for every line.' },
  { symbol: '3', title: 'Your evacuation zone', detail: 'Automatic in Florida; entered and verified by you elsewhere.' },
  { symbol: '4', title: 'Everything stays here', detail: 'No account. No analytics. No location permission during setup.' },
];

export default function Welcome() {
  const { colors, locale, systemLocale } = useAppTheme();
  const router = useRouter();
  // F10: the Spanish first-run prompt only appears when the system locale is
  // Spanish and no explicit choice is stored yet.
  const nextStep = systemLocale === 'es' && locale === 'system' ? '/onboarding/language' : '/onboarding/household';
  return <OnboardingPage
    step={1}
    eyebrow="Welcome to StormReady"
    title="Ready starts with a few quiet minutes."
    subtitle="Build a household plan you can use offline, then keep it close when the weather changes."
    footer={<Action title="Start my plan" onPress={() => router.push(nextStep)} />}
  >
    <Card style={{ backgroundColor: colors.navy, borderColor: colors.navy }}>
      <Row style={{ alignItems: 'flex-start' }}>
        <View style={{ flex: 1, gap: 6 }}>
          <Text style={[styles.cardEyebrow, { color: colors.forestMuted }]}>READY KIT · V1.1</Text>
          <Text style={[styles.cardTitle, { color: colors.lime }]}>A plan, a kit, and a zone — all on this device.</Text>
        </View>
        <Pill tone="green">LOCAL ONLY</Pill>
      </Row>
      <Body style={{ color: colors.forestMuted }}>StormReady is a preparedness organizer. It does not replace official alerts or instructions from local authorities.</Body>
    </Card>

    <View style={{ gap: 10 }}>
      {STEPS.map(step => <View key={step.symbol} style={[styles.step, { borderColor: colors.outlineVariant, backgroundColor: colors.surfaceContainerLowest }]}>
        <View style={[styles.badge, { backgroundColor: colors.primaryContainer }]}><Text style={[styles.badgeText, { color: colors.primary }]}>{step.symbol}</Text></View>
        <View style={{ flex: 1, gap: 2 }}>
          <Text style={[styles.stepTitle, { color: colors.onSurface }]}>{step.title}</Text>
          <Text style={[styles.stepDetail, { color: colors.onSurfaceVariant }]}>{step.detail}</Text>
        </View>
      </View>)}
    </View>

    <Body>You can skip setup at any time. Every choice can be changed later in Prepare or Settings.</Body>
  </OnboardingPage>;
}

const styles = StyleSheet.create({
  cardEyebrow: { fontSize: 10, fontWeight: '800', letterSpacing: 1 },
  cardTitle: { fontSize: 19, lineHeight: 24, fontWeight: '800', letterSpacing: -0.4 },
  step: { minHeight: 62, flexDirection: 'row', alignItems: 'center', gap: 11, padding: 11, borderRadius: 10, borderWidth: 1 },
  badge: { width: 30, height: 30, borderRadius: 8, alignItems: 'center', justifyContent: 'center' },
  badgeText: { fontSize: 14, fontWeight: '900' },
  stepTitle: { fontSize: 13, fontWeight: '800' },
  stepDetail: { fontSize: 12, lineHeight: 17 },
});
