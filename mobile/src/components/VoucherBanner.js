import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, radius } from '../theme';

/** Promo banner that opens the Hubble voucher store. */
export default function VoucherBanner({ title, subtitle, cta = 'Explore vouchers', onPress, compact = false }) {
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [styles.banner, compact && styles.compact, pressed && styles.pressed]}
    >
      <View style={styles.textBlock}>
        <Text style={styles.eyebrow}>VOUCHER STORE</Text>
        <Text style={styles.title}>{title}</Text>
        {subtitle ? <Text style={styles.subtitle}>{subtitle}</Text> : null}
      </View>
      <View style={styles.cta}>
        <Text style={styles.ctaText}>{cta} →</Text>
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  banner: {
    backgroundColor: colors.primary,
    borderRadius: radius.lg,
    padding: 18,
    gap: 14,
  },
  compact: {
    padding: 14,
    gap: 10,
  },
  pressed: {
    opacity: 0.88,
  },
  textBlock: {
    gap: 4,
  },
  eyebrow: {
    color: '#c9c5ff',
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 1,
  },
  title: {
    color: '#ffffff',
    fontSize: 18,
    fontWeight: '700',
  },
  subtitle: {
    color: '#e4e2ff',
    fontSize: 14,
    lineHeight: 20,
  },
  cta: {
    alignSelf: 'flex-start',
    backgroundColor: '#ffffff',
    borderRadius: 999,
    paddingHorizontal: 14,
    paddingVertical: 8,
  },
  ctaText: {
    color: colors.primary,
    fontWeight: '700',
    fontSize: 14,
  },
});
