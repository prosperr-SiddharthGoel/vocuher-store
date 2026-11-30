import { useFocusEffect } from '@react-navigation/native';
import { useCallback, useState } from 'react';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import Card, { formatInr } from '../components/Card';
import { useEmployee } from '../context/EmployeeContext';
import { getOrders } from '../services/api';
import { colors, radius } from '../theme';

const STATUS_STYLE = {
  COMPLETED: { label: 'Delivered', color: colors.success, background: colors.successSoft },
  FAILED: { label: 'Failed', color: colors.danger, background: colors.dangerSoft },
  REVERSED: { label: 'Refunded', color: colors.warning, background: colors.warningSoft },
};

/** Orders recorded by our backend from Hubble's transaction-status webhooks. */
export default function VoucherHistoryScreen({ navigation }) {
  const { employee } = useEmployee();
  const [orders, setOrders] = useState([]);
  const [state, setState] = useState({ loading: true, error: null });

  const load = useCallback(async () => {
    if (!employee) {
      return;
    }
    setState((current) => ({ ...current, loading: true }));
    try {
      setOrders(await getOrders(employee.id));
      setState({ loading: false, error: null });
    } catch (error) {
      setState({ loading: false, error: error.message });
    }
  }, [employee]);

  // Refresh whenever the screen comes into focus (e.g. after returning from the store).
  useFocusEffect(
    useCallback(() => {
      load();
    }, [load]),
  );

  const openHubbleHistory = () =>
    navigation.navigate('VoucherStore', { route: '/transactions', params: { exitOnBack: 'true' } });

  return (
    <FlatList
      data={orders}
      keyExtractor={(order) => order.transactionReferenceId}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={state.loading} onRefresh={load} />}
      ListHeaderComponent={
        <View style={styles.headerBlock}>
          <Pressable style={styles.hubbleButton} onPress={openHubbleHistory}>
            <Text style={styles.hubbleButtonText}>View codes & PINs in the voucher store</Text>
          </Pressable>
          {state.error ? <Text style={styles.error}>{state.error}</Text> : null}
        </View>
      }
      ListEmptyComponent={
        !state.loading && !state.error ? (
          <Text style={styles.empty}>No vouchers yet. Purchases appear here once Hubble confirms them.</Text>
        ) : null
      }
      renderItem={({ item }) => <OrderCard order={item} />}
    />
  );
}

function OrderCard({ order }) {
  const status = STATUS_STYLE[order.status] ?? { label: order.status, color: colors.muted, background: colors.border };
  return (
    <Card style={styles.card}>
      <View style={styles.row}>
        <Text style={styles.brand}>{order.brandName ?? 'Voucher'}</Text>
        <View style={[styles.badge, { backgroundColor: status.background }]}>
          <Text style={[styles.badgeText, { color: status.color }]}>{status.label}</Text>
        </View>
      </View>
      <View style={styles.row}>
        <Text style={styles.muted}>Amount</Text>
        <Text style={styles.value}>{formatInr(order.amount)}</Text>
      </View>
      {order.discountAmount ? (
        <View style={styles.row}>
          <Text style={styles.muted}>You saved</Text>
          <Text style={[styles.value, { color: colors.success }]}>{formatInr(order.discountAmount)}</Text>
        </View>
      ) : null}
      {order.vouchers.map((voucher) => (
        <View key={voucher.id ?? voucher.cardNumberMasked} style={styles.voucher}>
          <Text style={styles.voucherText}>
            {voucher.cardNumberMasked ?? 'Voucher'} · {formatInr(voucher.amount)}
          </Text>
          {voucher.validTill ? <Text style={styles.muted}>Valid till {voucher.validTill}</Text> : null}
        </View>
      ))}
      <Text style={styles.reference}>
        Ref {order.transactionReferenceId} · {new Date(order.createdAt).toLocaleString('en-IN')}
      </Text>
    </Card>
  );
}

const styles = StyleSheet.create({
  content: {
    padding: 16,
    gap: 12,
    paddingBottom: 40,
  },
  headerBlock: {
    gap: 12,
    marginBottom: 4,
  },
  hubbleButton: {
    backgroundColor: colors.primary,
    borderRadius: 999,
    alignItems: 'center',
    paddingVertical: 12,
  },
  hubbleButtonText: {
    color: '#ffffff',
    fontWeight: '700',
  },
  error: {
    color: colors.danger,
  },
  empty: {
    color: colors.muted,
    textAlign: 'center',
    marginTop: 32,
    lineHeight: 20,
  },
  card: {
    gap: 8,
  },
  row: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  brand: {
    color: colors.text,
    fontSize: 16,
    fontWeight: '700',
  },
  badge: {
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  badgeText: {
    fontSize: 12,
    fontWeight: '700',
  },
  muted: {
    color: colors.muted,
    fontSize: 13,
  },
  value: {
    color: colors.text,
    fontWeight: '600',
  },
  voucher: {
    backgroundColor: colors.background,
    borderRadius: radius.sm,
    padding: 10,
    gap: 2,
  },
  voucherText: {
    color: colors.text,
    fontWeight: '600',
  },
  reference: {
    color: colors.muted,
    fontSize: 11,
  },
});
