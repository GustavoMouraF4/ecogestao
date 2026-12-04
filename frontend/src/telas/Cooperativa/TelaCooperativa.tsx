import { useState } from 'react';
import { api, sair, sessaoAtual } from '../../api/cliente';
import { ParadaView, RotaDoDia } from '../../api/tipos';
import { usePolling } from '../../componentes/usePolling';
import { Seta } from '../../componentes/Icones';
import { dataPorExtenso, decimal1, hojeIso, inteiro, km, materiais } from '../../formato';
import MapaRota, { CORES } from './MapaRota';
import ModalColeta from './ModalColeta';

export default function TelaCooperativa() {
  const sessao = sessaoAtual()!;
  const { dados: rota, recarregar } = usePolling(() => api.get<RotaDoDia>('/api/cooperativa/rotas/hoje'), 5000);
  const [veiculo, setVeiculo] = useState(1);
  const [gerando, setGerando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [coletando, setColetando] = useState<ParadaView | null>(null);

  const temRota = !!rota && rota.rotas.length > 0;
  const rv = rota?.rotas.find((r) => r.numeroVeiculo === veiculo) ?? rota?.rotas[0];
  const proxima = rv?.paradas.find((p) => p.status === 'PENDENTE');

  async function gerar() {
    setGerando(true);
    setErro(null);
    try {
      await api.post('/api/cooperativa/rotas/gerar', { data: hojeIso() });
      await recarregar();
    } catch (e) {
      setErro((e as Error).message);
    } finally {
      setGerando(false);
    }
  }

  return (
    <div className="tela desk grao t2">
      <aside className="lateral">
        <p className="marca">EcoGestão</p>
        <div className="perfil"><b>{sessao.nome}</b><span>Perfil cooperativa</span></div>
        <nav className="menu">
          <a className="on"><em></em>Rota do dia</a><a><em></em>Agendamentos</a><a><em></em>Registro de coleta</a>
          <a><em></em>Produtividade</a><a><em></em>Equipe</a>
        </nav>
        <button className="sair" onClick={sair}>Sair</button>
      </aside>

      <main className="area">
        <div className="cab">
          <div>
            <h1 className="serif">Rota do dia</h1>
            <p>{rota ? dataPorExtenso(rota.data) : '…'}{temRota ? ' · sequência otimizada' : ''}</p>
          </div>
          {temRota
            ? <span className="pill">{rota!.coletadas} de {rota!.totalParadas} paradas coletadas</span>
            : <span className="pill">{rota ? inteiro(rota.pendentes) : '…'} agendamentos pendentes</span>}
        </div>

        <div className="duo">
          <section className="mapa cartao">
            <p className="rot2">Sequência de coleta · São Leopoldo</p>
            <div className="tela-mapa">
              <MapaRota rota={rota} veiculoFoco={veiculo} />
              {temRota && proxima && (
                <div className="nav-topo">
                  <div className="nav-seta" style={{ background: CORES[(rv!.numeroVeiculo - 1) % CORES.length].linha }}><Seta /></div>
                  <div className="nav-txt">
                    <b>Próxima: {proxima.endereco}</b>
                    <span>Veículo {rv!.numeroVeiculo} · parada {proxima.ordem} de {rv!.paradas.length}</span>
                  </div>
                </div>
              )}
              {temRota && (
                <div className="nav-eta"><b>{km(rota!.distanciaTotalKm)}</b><span>percurso planejado · {rota!.veiculos} veículos</span></div>
              )}
              {gerando && <div className="gerando">Roteirizando {rota?.pendentes} pontos…</div>}
            </div>
            <div className="legenda">
              {temRota
                ? rota!.rotas.map((r, i) => (
                    <span key={r.rotaId}><i style={{ background: CORES[i % CORES.length].linha }}></i>Veículo {r.numeroVeiculo} · {r.paradas.length} paradas</span>
                  ))
                : <span>Nenhuma rota gerada para hoje</span>}
              <span><i style={{ background: 'var(--terra)' }}></i>Sede da cooperativa</span>
            </div>
          </section>

          <section className="lista">
            <div className="resumo">
              <div className="rz"><b className="serif">{temRota ? rota!.totalParadas : rota?.pendentes ?? '–'}</b><span>{temRota ? 'paradas' : 'pendentes'}</span></div>
              <div className="rz"><b className="serif">{temRota ? km(rota!.distanciaTotalKm) : '–'}</b><span>percurso</span></div>
              <div className="rz"><b className="serif">{temRota ? rota!.veiculos : '–'}</b><span>veículos</span></div>
            </div>

            {!temRota ? (
              <div className="cartao paradas vazio">
                <b>{rota?.pendentes ?? '–'}</b>
                <span>agendamentos aguardando roteirização para hoje</span>
                <button className="btn-acao" onClick={gerar} disabled={gerando || !rota?.pendentes}>
                  {gerando ? 'Gerando…' : 'Gerar rota do dia'}
                </button>
                {erro && <p className="erro">{erro}</p>}
              </div>
            ) : (
              <div className="cartao paradas">
                <div className="abas">
                  {rota!.rotas.map((r, i) => (
                    <button key={r.rotaId} className={`aba${r.numeroVeiculo === veiculo ? ' on' : ''}`} onClick={() => setVeiculo(r.numeroVeiculo)}>
                      <i style={{ background: CORES[i % CORES.length].linha }}></i>Veículo {r.numeroVeiculo} · {decimal1(r.distanciaKm)} km
                    </button>
                  ))}
                </div>
                <p className="rot2" style={{ margin: '8px 0 4px' }}>Veículo {rv!.numeroVeiculo} · {rv!.placa} · paradas</p>
                {rv!.paradas.map((p) => (
                  <div key={p.paradaId} className={`pd${p === proxima ? ' foco' : ''}`}>
                    <span className="n">{p.ordem}</span>
                    <div>
                      <h5>{p.endereco}</h5>
                      <p>{p.bairro} · {materiais(p.materiais)}</p>
                    </div>
                    {p.status === 'COLETADO'
                      ? <span className="ok">Coletado</span>
                      : <>
                          <span className="kg">{p.pesoEstimadoKg != null ? `~${inteiro(p.pesoEstimadoKg)} kg` : ''}</span>
                          <button className="registrar" onClick={() => setColetando(p)}>Registrar</button>
                        </>}
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      </main>

      {coletando && (
        <ModalColeta parada={coletando} onFechar={() => setColetando(null)}
                     onRegistrada={async () => { setColetando(null); await recarregar(); }} />
      )}
    </div>
  );
}
