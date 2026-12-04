import { useEffect, useRef, useState } from 'react';
import { api, sair, sessaoAtual } from '../../api/cliente';
import { BairroView, CooperativaView, IndicadoresPrefeitura } from '../../api/tipos';
import { usePolling } from '../../componentes/usePolling';
import { centavos, decimal1, inteiro, kg, mesCurto, mesPorExtenso, pct, reais, toneladas } from '../../formato';

interface Dados { ind: IndicadoresPrefeitura; bairros: BairroView[]; coops: CooperativaView[]; lidoEm: Date }

const TONS = ['var(--folha)', '#3F8A5C', '#5A9E6B', '#74B07B'];

function Variacao({ v, menorEhMelhor = false }: { v: number | null; menorEhMelhor?: boolean }) {
  if (v == null) return null;
  const sobe = v >= 0;
  const bom = menorEhMelhor ? !sobe : sobe;
  return <em className={bom ? '' : 'ruim'}>{sobe ? '▲' : '▼'} {inteiro(Math.abs(v))}%</em>;
}

export default function TelaPrefeitura() {
  const sessao = sessaoAtual()!;
  const { dados } = usePolling<Dados>(async () => {
    const [ind, bairros, coops] = await Promise.all([
      api.get<IndicadoresPrefeitura>('/api/prefeitura/indicadores'),
      api.get<BairroView[]>('/api/prefeitura/bairros'),
      api.get<CooperativaView[]>('/api/prefeitura/cooperativas'),
    ]);
    return { ind, bairros, coops, lidoEm: new Date() };
  }, 3000);
  const [exportando, setExportando] = useState(false);
  const [pulsa, setPulsa] = useState(false);
  const hojeAnterior = useRef<number | null>(null);

  // destaca quando chega massa nova registrada hoje (evento propagado até os indicadores)
  useEffect(() => {
    if (!dados) return;
    const h = dados.ind.massaHojeKg;
    if (hojeAnterior.current != null && h > hojeAnterior.current) {
      setPulsa(true);
      window.setTimeout(() => setPulsa(false), 2500);
    }
    hojeAnterior.current = h;
  }, [dados]);

  async function exportar() {
    setExportando(true);
    try {
      await api.baixar('/api/prefeitura/relatorio/consema', `consema-massa-recuperada-${dados?.ind.mesRef ?? ''}.csv`);
    } finally {
      setExportando(false);
    }
  }

  const ind = dados?.ind;
  const maxMassa = Math.max(1, ...(dados?.bairros.map((b) => b.massaKg) ?? [1]));
  const historico = ind?.historicoCusto.filter((h) => h.custoPorTonelada != null) ?? [];
  const maxCusto = Math.max(1, ...historico.map((h) => h.custoPorTonelada!));
  const anterior = (() => {
    if (!ind) return '';
    const [a, m] = ind.mesRef.split('-').map(Number);
    const d = new Date(a, m - 2, 1);
    return d.toLocaleDateString('pt-BR', { month: 'long' });
  })();

  return (
    <div className="tela desk grao t3">
      <aside className="lateral">
        <p className="marca">EcoGestão</p>
        <div className="perfil"><b>Prefeitura</b><span>São Leopoldo · RS</span></div>
        <nav className="menu">
          <a className="on"><em></em>Painel</a><a><em></em>Cobertura territorial</a><a><em></em>Cooperativas</a>
          <a><em></em>Custo operacional</a><a><em></em>Relatórios</a>
        </nav>
        <button className="sair" onClick={sair} title={sessao.nome}>Sair</button>
      </aside>

      <main className="area">
        <div className="cab">
          <div>
            <h1 className="serif">Painel de gestão</h1>
            <p>{ind ? mesPorExtenso(ind.mesRef) : '…'}{dados ? ` · atualizado às ${dados.lidoEm.toLocaleTimeString('pt-BR')}` : ''}</p>
          </div>
          <button className="pill" onClick={exportar} disabled={exportando}>
            {exportando ? 'Exportando…' : 'Exportar relatório CONSEMA'}
          </button>
        </div>

        {ind && dados && (
          <div className="corpo-pref">
            <div className="kpis">
              <div className="k">
                <p className="rot2">Massa recuperada</p>
                <b className="serif">{toneladas(ind.massaKg)}</b>
                <span><Variacao v={ind.variacaoMassaPct} /> {ind.variacaoMassaPct != null ? `frente a ${anterior}` : 'no mês'}</span>
                <span className={`hoje${pulsa ? ' pulsa' : ''}`}>+{kg(ind.massaHojeKg)} hoje · {ind.coletasHoje} {ind.coletasHoje === 1 ? 'coleta' : 'coletas'}</span>
              </div>
              <div className="k">
                <p className="rot2">Cobertura</p>
                <b className="serif">{ind.coberturaPct != null ? pct(ind.coberturaPct) : '—'}</b>
                <span>dos domicílios dos {ind.bairrosAtendidos} bairros</span>
              </div>
              <div className="k">
                <p className="rot2">Custo por tonelada</p>
                <b className="serif">{ind.custoPorTonelada != null ? reais(ind.custoPorTonelada) : '—'}</b>
                <span><Variacao v={ind.variacaoCustoPct} menorEhMelhor /> {ind.variacaoCustoPct != null ? `frente a ${anterior}` : ''}</span>
              </div>
              <div className="k">
                <p className="rot2">Cidadãos ativos</p>
                <b className="serif">{inteiro(ind.cidadaosAtivos)}</b>
                <span>com crédito de pontos no mês</span>
              </div>
            </div>

            <div className="duo">
              <div className="cartao graf">
                <p className="rot2">Massa recuperada por bairro · toneladas</p>
                <div className="barras">
                  {dados.bairros.map((b, i) => (
                    <div className="b" key={b.bairro}>
                      <s style={b.atendido ? undefined : { color: 'var(--sombra)' }}>{b.atendido ? decimal1(b.massaKg / 1000) : '—'}</s>
                      <i style={{ height: `${b.atendido ? Math.max(6, (b.massaKg / maxMassa) * 72) : 6}%`, background: b.atendido ? TONS[i % TONS.length] : '#D3D5C3' }}></i>
                      <u>{b.bairro}</u>
                    </div>
                  ))}
                </div>
                <p className="nota">Bairros em cinza ainda não atendidos pelo programa.</p>
              </div>
              <div className="cartao tab">
                <p className="rot2">Cooperativas conveniadas</p>
                <table>
                  <thead><tr><th>Cooperativa</th><th>Coletas</th><th>Massa</th></tr></thead>
                  <tbody>
                    {dados.coops.map((c) => (
                      <tr key={c.cooperativaId}><td>{c.nome.replace(/^Coop\. /, '')}</td><td>{inteiro(c.coletas)}</td><td>{toneladas(c.massaKg)}</td></tr>
                    ))}
                  </tbody>
                </table>
                <p className="nota">Os dados alimentam automaticamente o relatório de massa recuperada exigido pela Resolução CONSEMA 500/2023.</p>
              </div>
            </div>

            <div className="duo" style={{ marginTop: 15 }}>
              <div className="cartao" style={{ flex: 1 }}>
                <p className="rot2">Participação dos domicílios por bairro</p>
                {dados.bairros.filter((b) => b.atendido).map((b) => (
                  <div className="pb" key={b.bairro}>
                    <span>{b.bairro}</span>
                    <i><u style={{ width: `${b.participacaoPct ?? 0}%` }}></u></i>
                    <b>{b.participacaoPct != null ? pct(b.participacaoPct) : '—'}</b>
                  </div>
                ))}
              </div>
              <div className="cartao" style={{ flex: 1 }}>
                <p className="rot2">Custo por tonelada · últimos {historico.length} meses</p>
                <div className="mini-barras">
                  {historico.map((h, i) => (
                    <div key={h.mes}>
                      <i style={{ height: `${(h.custoPorTonelada! / maxCusto) * 72}%`, background: i === historico.length - 1 ? '#2F7A4F' : undefined }}></i>
                      <u>{mesCurto(h.mes)}</u>
                    </div>
                  ))}
                </div>
                {historico.length > 1 && (
                  <p className="nota" style={{ marginTop: 12 }}>
                    {reais(historico[0].custoPorTonelada!)} em {mesCurto(historico[0].mes)} · {reais(historico[historico.length - 1].custoPorTonelada!)} em {mesCurto(historico[historico.length - 1].mes)}.
                    Estimativa com R$ {centavos(ind.custoKmReferencia)} por km rodado (parâmetro de referência).
                  </p>
                )}
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
