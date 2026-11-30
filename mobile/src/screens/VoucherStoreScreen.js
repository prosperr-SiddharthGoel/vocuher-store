import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  AppState,
  BackHandler,
  Linking,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { WebView } from 'react-native-webview';
import { useEmployee } from '../context/EmployeeContext';
import { decideNavigation, isHubbleOrPaymentHost, parseBridgeMessage, toOpenableUrl } from '../sdk/navigationPolicy';
import { createSdkSession, sendAnalyticsEvent } from '../services/api';
import { colors } from '../theme';

const READY_FALLBACK_MS = 4000;

/**
 * Hosts Hubble's SDK in a WebView.
 * route/params come from the entry point (home banner, category banner, category tab, history).
 * A fresh session URL (60s single-use JWT) is fetched on every open and every retry.
 */
export default function VoucherStoreScreen({ navigation, route }) {
  const { employee } = useEmployee();
  const sdkRoute = route.params?.route ?? '/';
  const sdkParams = route.params?.params;

  const webViewRef = useRef(null);
  const canGoBackRef = useRef(false);
  const readyFallbackTimer = useRef(null);
  const appState = useRef(AppState.currentState);

  const [sessionUrl, setSessionUrl] = useState(null);
  const [attempt, setAttempt] = useState(0);
  const [phase, setPhase] = useState('session'); // session | loading | ready | error
  const [errorMessage, setErrorMessage] = useState('');
  const [showReload, setShowReload] = useState(false);

  const close = useCallback(() => {
    if (navigation.canGoBack()) {
      navigation.goBack();
    } else {
      navigation.navigate('Home');
    }
  }, [navigation]);

  // Fetch a new SDK URL whenever the screen opens or the user retries.
  useEffect(() => {
    if (!employee) {
      setPhase('error');
      setErrorMessage('No employee selected.');
      return undefined;
    }
    let cancelled = false;
    setPhase('session');
    setSessionUrl(null);
    createSdkSession(employee.id, sdkRoute, sdkParams)
      .then((session) => {
        if (!cancelled) {
          setSessionUrl(session.url);
          setPhase('loading');
        }
      })
      .catch((error) => {
        if (!cancelled) {
          setErrorMessage(error.message);
          setPhase('error');
        }
      });
    return () => {
      cancelled = true;
    };
    // sdkParams is a plain object from navigation params; stringify keeps the effect stable.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [employee, sdkRoute, JSON.stringify(sdkParams ?? null), attempt]);

  useEffect(() => () => clearTimeout(readyFallbackTimer.current), []);

  // Android hardware back: go back inside the store first, then leave it.
  useEffect(() => {
    const subscription = BackHandler.addEventListener('hardwareBackPress', () => {
      if (canGoBackRef.current && webViewRef.current) {
        webViewRef.current.goBack();
      } else {
        close();
      }
      return true;
    });
    return () => subscription.remove();
  }, [close]);

  // iOS: after returning from a UPI app the payment page can look stuck; offer a reload.
  useEffect(() => {
    const subscription = AppState.addEventListener('change', (next) => {
      const returning = appState.current.match(/inactive|background/) && next === 'active';
      appState.current = next;
      if (returning && Platform.OS === 'ios' && phase === 'ready') {
        setShowReload(true);
        setTimeout(() => setShowReload(false), 10000);
      }
    });
    return () => subscription.remove();
  }, [phase]);

  const retry = useCallback(() => {
    setErrorMessage('');
    setAttempt((value) => value + 1);
  }, []);

  const openExternally = useCallback(async (url) => {
    const target = toOpenableUrl(url);
    try {
      await Linking.openURL(target);
    } catch {
      const isUpi = /^(upi|phonepe|tez|gpay|paytmmp|paytm|cred|bhim):/i.test(target);
      Alert.alert(
        isUpi ? 'UPI app not found' : 'Cannot open link',
        isUpi ? 'Install a UPI app (Google Pay, PhonePe, Paytm, ...) or choose another UPI option.' : target,
      );
    }
  }, []);

  const onShouldStartLoadWithRequest = useCallback(
    (request) => {
      const decision = decideNavigation(request.url, request.isTopFrame !== false);
      if (decision === 'webview') {
        return true;
      }
      openExternally(request.url);
      return false;
    },
    [openExternally],
  );

  // window.open from the SDK (setSupportMultipleWindows). Hubble/Razorpay pages stay in this WebView.
  const onOpenWindow = useCallback(
    (event) => {
      const url = event.nativeEvent.targetUrl;
      if (isHubbleOrPaymentHost(url)) {
        webViewRef.current?.injectJavaScript(`window.location.href = ${JSON.stringify(url)}; true;`);
      } else {
        openExternally(url);
      }
    },
    [openExternally],
  );

  const onMessage = useCallback(
    (event) => {
      const message = parseBridgeMessage(event.nativeEvent.data);
      if (!message) {
        return;
      }
      if (message.kind === 'analytics') {
        sendAnalyticsEvent(employee?.id, message.event, message.properties).catch(() => {});
        return;
      }
      switch (message.action) {
        case 'app_ready':
          clearTimeout(readyFallbackTimer.current);
          setPhase('ready');
          break;
        case 'close':
          close();
          break;
        case 'error':
          setErrorMessage('The voucher store reported an error. Retry to start a new session.');
          setPhase('error');
          break;
        default:
          break;
      }
    },
    [close, employee],
  );

  const onLoadEnd = useCallback(() => {
    // app_ready normally arrives first; this only unblocks the UI if it never does.
    clearTimeout(readyFallbackTimer.current);
    readyFallbackTimer.current = setTimeout(() => {
      setPhase((current) => (current === 'loading' ? 'ready' : current));
    }, READY_FALLBACK_MS);
  }, []);

  const onLoadError = useCallback((event) => {
    const { description, url } = event.nativeEvent;
    // Only fail the whole screen if the SDK page itself failed (not a sub-resource or external link).
    if (!url || isHubbleOrPaymentHost(url)) {
      setErrorMessage(description || 'Could not load the voucher store. Check your connection.');
      setPhase('error');
    }
  }, []);

  const onHttpError = useCallback((event) => {
    const { statusCode, url } = event.nativeEvent;
    if (statusCode >= 500 && isHubbleOrPaymentHost(url)) {
      setErrorMessage(`The voucher store is unavailable (HTTP ${statusCode}).`);
      setPhase('error');
    }
  }, []);

  return (
    <SafeAreaView style={styles.container} edges={['top', 'bottom']}>
      {sessionUrl && phase !== 'error' ? (
        <WebView
          // A new key per attempt forces a brand-new WebView, as Hubble recommends.
          key={`hubble-${attempt}`}
          ref={webViewRef}
          source={{ uri: sessionUrl }}
          originWhitelist={['*']}
          javaScriptEnabled
          domStorageEnabled
          cacheEnabled={false}
          startInLoadingState={false}
          setSupportMultipleWindows
          javaScriptCanOpenWindowsAutomatically
          mixedContentMode="always"
          allowsBackForwardNavigationGestures
          allowsInlineMediaPlayback
          sharedCookiesEnabled
          onShouldStartLoadWithRequest={onShouldStartLoadWithRequest}
          onOpenWindow={onOpenWindow}
          onMessage={onMessage}
          onLoadEnd={onLoadEnd}
          onError={onLoadError}
          onHttpError={onHttpError}
          onNavigationStateChange={(state) => {
            canGoBackRef.current = state.canGoBack;
          }}
          onContentProcessDidTerminate={() => webViewRef.current?.reload()}
          onRenderProcessGone={() => retry()}
          style={styles.webview}
        />
      ) : null}

      {phase === 'session' || phase === 'loading' ? (
        <View style={styles.overlay} pointerEvents="none">
          <ActivityIndicator size="large" color={colors.primary} />
          <Text style={styles.overlayText}>Opening voucher store…</Text>
        </View>
      ) : null}

      {phase === 'error' ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorTitle}>Voucher store unavailable</Text>
          <Text style={styles.errorText}>{errorMessage}</Text>
          <View style={styles.errorActions}>
            <Pressable style={styles.primaryButton} onPress={retry}>
              <Text style={styles.primaryButtonText}>Retry</Text>
            </Pressable>
            <Pressable style={styles.secondaryButton} onPress={close}>
              <Text style={styles.secondaryButtonText}>Close</Text>
            </Pressable>
          </View>
        </View>
      ) : null}

      {showReload ? (
        <Pressable
          style={styles.reloadPill}
          onPress={() => {
            setShowReload(false);
            webViewRef.current?.reload();
          }}
        >
          <Text style={styles.reloadText}>Payment screen stuck? Tap to reload</Text>
        </Pressable>
      ) : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.surface,
  },
  webview: {
    flex: 1,
  },
  overlay: {
    ...StyleSheet.absoluteFillObject,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.surface,
    gap: 12,
  },
  overlayText: {
    color: colors.muted,
    fontSize: 15,
  },
  errorBox: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
    gap: 12,
  },
  errorTitle: {
    color: colors.text,
    fontSize: 18,
    fontWeight: '700',
  },
  errorText: {
    color: colors.muted,
    fontSize: 14,
    textAlign: 'center',
    lineHeight: 20,
  },
  errorActions: {
    flexDirection: 'row',
    gap: 12,
    marginTop: 8,
  },
  primaryButton: {
    backgroundColor: colors.primary,
    borderRadius: 999,
    paddingHorizontal: 22,
    paddingVertical: 11,
  },
  primaryButtonText: {
    color: '#ffffff',
    fontWeight: '700',
  },
  secondaryButton: {
    borderColor: colors.border,
    borderWidth: 1,
    borderRadius: 999,
    paddingHorizontal: 22,
    paddingVertical: 11,
  },
  secondaryButtonText: {
    color: colors.text,
    fontWeight: '600',
  },
  reloadPill: {
    position: 'absolute',
    bottom: 32,
    alignSelf: 'center',
    backgroundColor: colors.text,
    borderRadius: 999,
    paddingHorizontal: 16,
    paddingVertical: 10,
  },
  reloadText: {
    color: '#ffffff',
    fontWeight: '600',
  },
});
