import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { getEmployees, logoutSdkSession } from './api.js';

const EmployeeContext = createContext(null);
const STORAGE_KEY = 'prosperr-demo-employee';

/** Demo stand-in for the logged-in Prosperr employee. */
export function EmployeeProvider({ children }) {
  const [employees, setEmployees] = useState([]);
  const [employee, setEmployee] = useState(null);
  const [status, setStatus] = useState({ loading: true, error: null });
  const currentId = useRef(null);

  const load = useCallback(async () => {
    setStatus({ loading: true, error: null });
    try {
      const list = await getEmployees();
      const savedId = window.localStorage.getItem(STORAGE_KEY);
      setEmployees(list);
      setEmployee((current) => list.find((item) => item.id === (current?.id ?? savedId)) ?? list[0] ?? null);
      setStatus({ loading: false, error: null });
    } catch (error) {
      setStatus({ loading: false, error: error.message });
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    currentId.current = employee?.id ?? null;
    if (employee) {
      window.localStorage.setItem(STORAGE_KEY, employee.id);
    }
  }, [employee]);

  const switchEmployee = useCallback((next) => {
    const previousId = currentId.current;
    if (!next || next.id === previousId) {
      return;
    }
    if (previousId) {
      // End the previous user's Hubble session (skipped by the backend if no partner secret is set).
      logoutSdkSession(previousId).catch(() => {});
    }
    setEmployee(next);
  }, []);

  const value = useMemo(
    () => ({ employees, employee, switchEmployee, reload: load, ...status }),
    [employees, employee, switchEmployee, load, status],
  );
  return <EmployeeContext.Provider value={value}>{children}</EmployeeContext.Provider>;
}

export function useEmployee() {
  const context = useContext(EmployeeContext);
  if (!context) {
    throw new Error('useEmployee must be used inside EmployeeProvider');
  }
  return context;
}
