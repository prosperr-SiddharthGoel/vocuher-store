import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { StatusBar } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { EmployeeProvider } from './context/EmployeeContext';
import FbpCategoryScreen from './screens/FbpCategoryScreen';
import HomeScreen from './screens/HomeScreen';
import VoucherHistoryScreen from './screens/VoucherHistoryScreen';
import VoucherStoreScreen from './screens/VoucherStoreScreen';
import { colors } from './theme';

const Stack = createNativeStackNavigator();

export default function App() {
  return (
    <SafeAreaProvider>
      <EmployeeProvider>
        <NavigationContainer>
          <StatusBar barStyle="dark-content" backgroundColor={colors.background} />
          <Stack.Navigator
            screenOptions={{
              headerStyle: { backgroundColor: colors.background },
              headerShadowVisible: false,
              headerTintColor: colors.text,
              contentStyle: { backgroundColor: colors.background },
            }}
          >
            <Stack.Screen name="Home" component={HomeScreen} options={{ title: 'Prosperr Benefits' }} />
            <Stack.Screen name="FbpCategory" component={FbpCategoryScreen} options={{ title: 'Category' }} />
            <Stack.Screen
              name="VoucherStore"
              component={VoucherStoreScreen}
              // Hubble's SDK draws its own header and back button and fires "close" to exit.
              // Swipe-back is disabled so it doesn't fight in-store navigation.
              options={{ headerShown: false, gestureEnabled: false, animation: 'slide_from_bottom' }}
            />
            <Stack.Screen name="VoucherHistory" component={VoucherHistoryScreen} options={{ title: 'My vouchers' }} />
          </Stack.Navigator>
        </NavigationContainer>
      </EmployeeProvider>
    </SafeAreaProvider>
  );
}
