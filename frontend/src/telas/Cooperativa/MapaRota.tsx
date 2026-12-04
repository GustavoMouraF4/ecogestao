import { useEffect, useMemo } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import L from 'leaflet';
import { MapContainer, Marker, Polyline, TileLayer, Tooltip, ZoomControl, useMap } from 'react-leaflet';
import { RotaDoDia } from '../../api/tipos';
import { CasaSede } from '../../componentes/Icones';

export const CORES = [
  { linha: '#2F9E63', escura: '#1B5B3A' },
  { linha: '#D59A3C', escura: '#95641B' },
  { linha: '#5A7FB8', escura: '#2E4C7A' },
];

function pino(numero: number, cor: { linha: string; escura: string }, coletado: boolean) {
  const bolha = coletado
    ? `background:${cor.linha};border-color:#fff;color:#fff`
    : `border-color:${cor.linha};color:${cor.escura}`;
  return L.divIcon({
    className: '',
    iconSize: [22, 26],
    iconAnchor: [11, 25],
    html: `<div class="pino${coletado ? ' coletado' : ''}" style="color:${cor.escura}"><i class="ponta"></i><div class="bolha" style="${bolha}">${coletado ? '✓' : numero}</div></div>`,
  });
}

const iconeSede = L.divIcon({
  className: '',
  iconSize: [30, 30],
  iconAnchor: [15, 15],
  html: `<div class="sede">${renderToStaticMarkup(<CasaSede />)}</div>`,
});

function Enquadrar({ pontos }: { pontos: [number, number][] }) {
  const mapa = useMap();
  const chave = pontos.length;
  useEffect(() => {
    if (pontos.length > 1) {
      mapa.fitBounds(L.latLngBounds(pontos), { padding: [36, 36] });
    }
    // re-enquadra só quando o conjunto de pontos muda de tamanho (rota gerada)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [chave, mapa]);
  return null;
}

export default function MapaRota({ rota, veiculoFoco }: { rota: RotaDoDia | null; veiculoFoco: number }) {
  const pontos = useMemo<[number, number][]>(() => {
    if (!rota) return [];
    const p: [number, number][] = [[rota.deposito.lat, rota.deposito.lon]];
    rota.rotas.forEach((r) => r.paradas.forEach((x) => p.push([x.lat, x.lon])));
    return p;
  }, [rota]);

  const centro: [number, number] = rota ? [rota.deposito.lat, rota.deposito.lon] : [-29.7689, -51.1503];

  return (
    <MapContainer center={centro} zoom={14} zoomControl={false} scrollWheelZoom>
      <ZoomControl position="topright" />
      <TileLayer
        attribution='&copy; colaboradores do <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      <Enquadrar pontos={pontos} />
      {rota?.rotas.map((r, i) => {
        const cor = CORES[i % CORES.length];
        const foco = r.numeroVeiculo === veiculoFoco;
        return (
          <Polyline key={`s${r.rotaId}`} positions={r.geometria}
                    pathOptions={{ color: cor.escura, weight: foco ? 10 : 8, opacity: foco ? 0.85 : 0.5, lineJoin: 'round', lineCap: 'round' }} />
        );
      })}
      {rota?.rotas.map((r, i) => {
        const cor = CORES[i % CORES.length];
        const foco = r.numeroVeiculo === veiculoFoco;
        return (
          <Polyline key={`l${r.rotaId}`} positions={r.geometria}
                    pathOptions={{ color: cor.linha, weight: foco ? 6 : 5, opacity: foco ? 1 : 0.7, lineJoin: 'round', lineCap: 'round' }} />
        );
      })}
      {rota?.rotas.map((r, i) =>
        r.paradas.map((p) => (
          <Marker key={p.paradaId} position={[p.lat, p.lon]} icon={pino(p.ordem, CORES[i % CORES.length], p.status === 'COLETADO')}
                  zIndexOffset={r.numeroVeiculo === veiculoFoco ? 500 : 0}>
            <Tooltip direction="top" offset={[0, -24]}>
              Veículo {r.numeroVeiculo} · parada {p.ordem}<br />{p.endereco}
            </Tooltip>
          </Marker>
        )),
      )}
      {rota && (
        <Marker position={[rota.deposito.lat, rota.deposito.lon]} icon={iconeSede} zIndexOffset={1000}>
          <Tooltip direction="top" offset={[0, -14]}>{rota.deposito.nome} · sede</Tooltip>
        </Marker>
      )}
    </MapContainer>
  );
}
