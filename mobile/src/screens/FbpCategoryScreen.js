import { useLayoutEffect, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import Card, { formatInr } from '../components/Card';
import VoucherBanner from '../components/VoucherBanner';
import { findCategory, storeTargetFor } from '../config/categoryMap';
import { colors, radius } from '../theme';

// Mock logbook entries so the screen resembles the real FBP category page.
const MOCK_LOGBOOK = [
  { id: '1', title: 'Bill uploaded', date: '22 Nov', amount: 650 },
  { id: '2', title: 'Bill uploaded', date: '14 Nov', amount: 480 },
  { id: '3', title: 'Bill uploaded', date: '03 Nov', amount: 320 },
];

export default function FbpCategoryScreen({ navigation, route }) {
  const category = findCategory(route.params?.categoryKey);
  const hasVouchers = Boolean(category?.hubbleCategory);
  const [tab, setTab] = useState('logbook');

  useLayoutEffect(() => {
    navigation.setOptions({ title: category?.title ?? 'Category' });
  }, [navigation, category]);

  if (!category) {
    return (
      <View style={styles.centered}>
        <Text style={styles.muted}>Unknown category.</Text>
      </View>
    );
  }

  const openStore = (brand) => navigation.navigate('VoucherStore', storeTargetFor(category, brand));
  const remaining = category.monthlyLimit - category.claimed;

  return (
    <ScrollView contentContainerStyle={styles.content}>
      <Card>
        <Text style={styles.limitLabel}>Monthly limit</Text>
        <Text style={styles.limitValue}>{formatInr(category.monthlyLimit)}</Text>
        <Text style={styles.muted}>
          {formatInr(category.claimed)} claimed · {formatInr(remaining)} left
        </Text>
      </Card>

      {/* Claim reminder */}
      <View style={styles.reminder}>
        <Text style={styles.reminderTitle}>Claim reminder</Text>
        <Text style={styles.reminderText}>
          Upload bills worth {formatInr(remaining)} before month end to save tax on this category.
        </Text>
      </View>

      {/* Entry point 2: voucher banner below the claim reminder */}
      {hasVouchers ? (
        <VoucherBanner compact title={category.voucherPitch} cta="Buy vouchers" onPress={() => openStore()} />
      ) : null}

      {/* Entry point 3: a Vouchers tab next to Logbook */}
      <View style={styles.tabs}>
        <TabButton label="Logbook" active={tab === 'logbook'} onPress={() => setTab('logbook')} />
        {hasVouchers ? <TabButton label="Vouchers" active={tab === 'vouchers'} onPress={() => setTab('vouchers')} /> : null}
      </View>

      {tab === 'logbook' || !hasVouchers ? (
        <Card>
          {MOCK_LOGBOOK.map((entry) => (
            <View key={entry.id} style={styles.logRow}>
              <View>
                <Text style={styles.logTitle}>{entry.title}</Text>
                <Text style={styles.muted}>{entry.date}</Text>
              </View>
              <Text style={styles.logAmount}>{formatInr(entry.amount)}</Text>
            </View>
          ))}
          {!hasVouchers ? <Text style={styles.muted}>Vouchers are not available for this category yet.</Text> : null}
        </Card>
      ) : (
        <Card title={`${category.title} vouchers`}>
          {category.brands.map((brand) => (
            <Pressable
              key={brand.name}
              style={({ pressed }) => [styles.brandRow, pressed && styles.pressed]}
              onPress={() => openStore(brand)}
            >
              <Text style={styles.brandName}>{brand.name}</Text>
              <Text style={styles.brandCta}>{brand.brandId ? 'Buy' : 'View'} ›</Text>
            </Pressable>
          ))}
          <Pressable style={styles.allButton} onPress={() => openStore()}>
            <Text style={styles.allButtonText}>See all {category.title.toLowerCase()} vouchers</Text>
          </Pressable>
          <Pressable onPress={() => navigation.navigate('VoucherHistory')}>
            <Text style={styles.link}>My vouchers ›</Text>
          </Pressable>
        </Card>
      )}
    </ScrollView>
  );
}

function TabButton({ label, active, onPress }) {
  return (
    <Pressable onPress={onPress} style={[styles.tab, active && styles.tabActive]}>
      <Text style={[styles.tabText, active && styles.tabTextActive]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  content: {
    padding: 16,
    gap: 16,
    paddingBottom: 40,
  },
  centered: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  muted: {
    color: colors.muted,
    fontSize: 13,
  },
  limitLabel: {
    color: colors.muted,
    fontSize: 12,
    textTransform: 'uppercase',
    letterSpacing: 0.6,
  },
  limitValue: {
    color: colors.text,
    fontSize: 26,
    fontWeight: '800',
  },
  reminder: {
    backgroundColor: colors.warningSoft,
    borderRadius: radius.md,
    padding: 14,
    gap: 4,
  },
  reminderTitle: {
    color: colors.warning,
    fontWeight: '700',
  },
  reminderText: {
    color: colors.text,
    fontSize: 13,
    lineHeight: 19,
  },
  tabs: {
    flexDirection: 'row',
    backgroundColor: colors.border,
    borderRadius: 999,
    padding: 4,
  },
  tab: {
    flex: 1,
    alignItems: 'center',
    paddingVertical: 9,
    borderRadius: 999,
  },
  tabActive: {
    backgroundColor: colors.surface,
  },
  tabText: {
    color: colors.muted,
    fontWeight: '600',
  },
  tabTextActive: {
    color: colors.text,
  },
  logRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 6,
  },
  logTitle: {
    color: colors.text,
    fontWeight: '600',
  },
  logAmount: {
    color: colors.text,
    fontWeight: '700',
  },
  brandRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 10,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: colors.border,
  },
  brandName: {
    color: colors.text,
    fontSize: 15,
    fontWeight: '600',
  },
  brandCta: {
    color: colors.primary,
    fontWeight: '700',
  },
  allButton: {
    backgroundColor: colors.primarySoft,
    borderRadius: 999,
    alignItems: 'center',
    paddingVertical: 11,
  },
  allButtonText: {
    color: colors.primary,
    fontWeight: '700',
  },
  link: {
    color: colors.primary,
    fontWeight: '600',
    textAlign: 'center',
  },
  pressed: {
    opacity: 0.7,
  },
});
