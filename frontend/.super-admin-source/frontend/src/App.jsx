import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { StoreProvider } from './context/DemoStore';
import Login from './pages/auth/Login';
import Layout from './layouts/SuperAdminLayout';

export default function App() {
  return <BrowserRouter><StoreProvider><Routes><Route path="/login" element={<Login/>}/><Route path="/admin/:page" element={<Layout/>}/><Route path="/" element={<Navigate to="/admin/overview" replace/>}/><Route path="*" element={<Navigate to="/admin/overview" replace/>}/></Routes></StoreProvider></BrowserRouter>;
}
