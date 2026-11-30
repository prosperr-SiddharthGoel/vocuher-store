import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { EmployeeProvider } from './EmployeeContext.jsx';
import CategoryPage from './pages/CategoryPage.jsx';
import HistoryPage from './pages/HistoryPage.jsx';
import HomePage from './pages/HomePage.jsx';
import StorePage from './pages/StorePage.jsx';

export default function App() {
  return (
    <EmployeeProvider>
      <BrowserRouter>
        <div className="app-frame">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/category/:categoryKey" element={<CategoryPage />} />
            <Route path="/store" element={<StorePage />} />
            <Route path="/vouchers" element={<HistoryPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </div>
      </BrowserRouter>
    </EmployeeProvider>
  );
}
