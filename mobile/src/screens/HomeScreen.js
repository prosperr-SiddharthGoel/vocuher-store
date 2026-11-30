import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import Card, { formatInr } from '../components/Card';
import VoucherBanner from '../components/VoucherBanner';
import { FBP_CATEGORIES } from '../config/categoryMap';
import { useEmployee } from '../context/EmployeeContext';
import { apiBaseUrl } from '../services/api';
import { colors, radius } from '../theme';

export default function HomeScreen({ navigation }) {
  const { employees, employee, switchEmployee, loading, error, reload } = useEmployee();

  if (loading && !employee) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  if (error && !employee) {
    return (
      <View style={styles.centered}>
        <Text style={styles.errorTitle}>Cannot reach the backend</Text>
        <Text style={styles.errorText}>{error}</Text>
        <Text style={styles.errorHint}>API base URL: {apiBaseUrl}</Text>
        <Pressable style={styles.retry} onPress={reload}>
          <Text style={styles.retryText}>Retry</Text>
        </Pressable>
      </View>
    );
  }

  const totalLimit = FBP_CATEGORIES.reduce((sum, category) => sum + category.monthlyLimit, 0);
  const totalClaimed = FBP_CATEGORIES.reduce((sum, category) => sum + category.claimed, 0);
  const firstName = employee?.name?.split(' ')[0] ?? 'there';

  return (
    <ScrollView contentContainerStyle={styles.content}>
      {/* Welcome header */}
      <View style={styles.header}>
        <Text style={styles.greeting}>Hi {firstName} 👋</Text>
        <Text style={styles.company}>{employee?.company}</Text>
      </View>

      {/* Demo-only: choose which employee is "logged in" */}
      <View style={styles.pickerRow}>
        <Text style={styles.pickerLabel}>Demo employee</Text>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
          {employees.map((item) => {
            const selected = item.id === employee?.id;
            return (
              <Pressable
                key={item.id}
                onPress={() => switchEmployee(item)}
                style={[styles.chip, selected && styles.chipSelected]}
              >
                <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{item.name}</Text>
              </Pressable>
            );
          })}
        </ScrollView>
      </View>

      {/* Entry point 1: promo slot below the welcome header, above the FBP summary */}
      <VoucherBanner
        title="Shop brand vouchers at a discount"
        subtitle="Amazon, Flipkart, Myntra, Zomato, MakeMyTrip and more. Pay by UPI, get the voucher instantly."
        onPress={() => navigation.navigate('VoucherStore', { route: '/' })}
      />

      <Card title="Monthly FBP summary">
        <View style={styles.summaryRow}>
          <View>
            <Text style={styles.summaryValue}>{formatInr(totalClaimed)}</Text>
            <Text style={styles.summaryLabel}>claimed this month</Text>
          </View>
          <View style={styles.alignRight}>
            <Text style={styles.summaryValue}>{formatInr(totalLimit - totalClaimed)}</Text>
            <Text style={styles.summaryLabel}>left to claim</Text>
          </View>
        </View>
        <View style={styles.progressTrack}>
          <View style={[styles.progressFill, { width: `${Math.round((totalClaimed / totalLimit) * 100)}%` }]} />
        </View>
      </Card>

      <Card title="FBP categories">
        {FBP_CATEGORIES.map((category) => (
          <Pressable
            key={category.key}
            style={({ pressed }) => [styles.categoryRow, pressed && styles.pressed]}
            onPress={() => navigation.navigate('FbpCategory', { categoryKey: category.key })}
          >
            <View style={styles.flex}>
              <Text style={styles.categoryTitle}>{category.title}</Text>
              <Text style={styles.categoryMeta}>
                {formatInr(category.claimed)} of {formatInr(category.monthlyLimit)}
                {category.hubbleCategory ? '  ·  Vouchers available' : ''}
              </Text>
            </View>
            <Text style={styles.chevron}>›</Text>
          </Pressable>
        ))}
      </Card>

      <Pressable
        style={({ pressed }) => [styles.historyLink, pressed && styles.pressed]}
        onPress={() => navigation.navigate('VoucherHistory')}
      >
        <Text style={styles.historyText}>My vouchers</Text>
        <Text style={styles.chevron}>›</Text>
      </Pressable>
    </ScrollView>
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
    padding: 24,
    gap: 8,
  },
  errorTitle: {
    color: colors.text,
    fontSize: 18,
    fontWeight: '700',
  },
  errorText: {
    color: colors.danger,
    textAlign: 'center',
  },
  errorHint: {
    color: colors.muted,
    fontSize: 12,
  },
  retry: {
    marginTop: 8,
    backgroundColor: colors.primary,
    borderRadius: 999,
    paddingHorizontal: 20,
    paddingVertical: 10,
  },
  retryText: {
    color: '#ffffff',
    fontWeight: '700',
  },
  header: {
    gap: 2,
  },
  greeting: {
    color: colors.text,
    fontSize: 24,
    fontWeight: '800',
  },
  company: {
    color: colors.muted,
    fontSize: 14,
  },
  pickerRow: {
    gap: 6,
  },
  pickerLabel: {
    color: colors.muted,
    fontSize: 12,
    fontWeight: '600',
    textTransform: 'uppercase',
    letterSpacing: 0.6,
  },
  chips: {
    gap: 8,
  },
  chip: {
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.surface,
    paddingHorizontal: 12,
    paddingVertical: 7,
  },
  chipSelected: {
    backgroundColor: colors.primarySoft,
    borderColor: colors.primary,
  },
  chipText: {
    color: colors.text,
    fontSize: 13,
  },
  chipTextSelected: {
    color: colors.primary,
    fontWeight: '700',
  },
  summaryRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
  },
  alignRight: {
    alignItems: 'flex-end',
  },
  summaryValue: {
    color: colors.text,
    fontSize: 20,
    fontWeight: '700',
  },
  summaryLabel: {
    color: colors.muted,
    fontSize: 12,
  },
  progressTrack: {
    height: 8,
    borderRadius: 4,
    backgroundColor: colors.border,
    overflow: 'hidden',
  },
  progressFill: {
    height: 8,
    backgroundColor: colors.success,
  },
  categoryRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 10,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: colors.border,
  },
  flex: {
    flex: 1,
  },
  categoryTitle: {
    color: colors.text,
    fontSize: 15,
    fontWeight: '600',
  },
  categoryMeta: {
    color: colors.muted,
    fontSize: 12,
    marginTop: 2,
  },
  chevron: {
    color: colors.muted,
    fontSize: 22,
    marginLeft: 8,
  },
  historyLink: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.border,
    padding: 16,
  },
  historyText: {
    color: colors.text,
    fontSize: 16,
    fontWeight: '700',
  },
  pressed: {
    opacity: 0.7,
  },
});
