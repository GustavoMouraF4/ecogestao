import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import 'leaflet/dist/leaflet.css';
import './estilo.css';
import { Papel, ROTA, sessaoAtual } from './api/cliente';
import Login from './telas/Login';
import TelaCidadao from './telas/Cidadao/TelaCidadao';
import TelaCooperativa from './telas/Cooperativa/TelaCooperativa';
import TelaPrefeitura from './telas/Prefeitura/TelaPrefeitura';

function Protegida({ papel, children }: { papel: Papel; children: JSX.Element }) {
  const s = sessaoAtual();
  if (!s) return <Navigate to={`/?destino=${papel}`} replace />;
  if (s.papel !== papel) return <Navigate to={ROTA[s.papel]} replace />;
  return children;
}

function Inicio() {
  const s = sessaoAtual();
  return s ? <Navigate to={ROTA[s.papel]} replace /> : <Login />;
}

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Inicio />} />
        <Route path="/cidadao" element={<Protegida papel="CIDADAO"><TelaCidadao /></Protegida>} />
        <Route path="/cooperativa" element={<Protegida papel="COOPERATIVA"><TelaCooperativa /></Protegida>} />
        <Route path="/prefeitura" element={<Protegida papel="PREFEITURA"><TelaPrefeitura /></Protegida>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  </React.StrictMode>,
);
