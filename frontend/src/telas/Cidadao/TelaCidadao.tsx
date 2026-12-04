import { useEffect, useRef, useState } from 'react';
import { api, sair } from '../../api/cliente';
import { AgendamentoView, Catalogo, PainelCidadao } from '../../api/tipos';
import { usePolling } from '../../componentes/usePolling';
import { Cadeado, Casa, Chama, Check, Estrela, Folha, Medalha, Mais, Perfil, Pessoas, Presente } from '../../componentes/Icones';
import { decimal1, diaMes, inteiro, kg, materiais } from '../../formato';
import FolhaAgendar from './FolhaAgendar';

type Aba = 'inicio' | 'missoes' | 'recompensas' | 'perfil';

const CIRCUNF = 2 * Math.PI * 44;

/** Ícone e cor de fundo de cada conquista, como nos mockups. */
function discoConquista(codigo: string, obtida: boolean) {
  if (!obtida) return { fundo: 'var(--papel-2)', icone: <Cadeado /> };
  if (codigo.startsWith('OFENSIVA')) return { fundo: '#FAE0D4', icone: <Chama t={21} /> };
  if (codigo.endsWith('_KG') || codigo === 'QUATRO_MATERIAIS') return { fundo: 'var(--broto-cl)', icone: <Folha cor="#5B7A26" /> };
  return { fundo: '#FBEFC9', icone: <Medalha /> };
}

function iconeMissao(tipo: string, concluida: boolean) {
  if (tipo === 'MATERIAIS_DISTINTOS' || concluida) return { fundo: 'var(--broto-cl)', icone: <Check /> };
  if (tipo === 'KG_ENTREGUES') return { fundo: 'var(--verde-cl)', icone: <Folha /> };
  return { fundo: '#FBEFC9', icone: <Pessoas /> };
}

function textoProgresso(tipo: string, progresso: number, meta: number) {
  return tipo === 'KG_ENTREGUES' ? `${decimal1(progresso)}/${inteiro(meta)} kg` : `${inteiro(progresso)}/${inteiro(meta)}`;
}

export default function TelaCidadao() {
  const { dados: p } = usePolling(() => api.get<PainelCidadao>('/api/cidadao/painel'), 3000);
  const [aba, setAba] = useState<Aba>('inicio');
  const [agendando, setAgendando] = useState(false);
  const [toast, setToast] = useState<{ titulo: string; texto: string } | null>(null);
  const [pulsa, setPulsa] = useState(false);
  const anterior = useRef<PainelCidadao | null>(null);

  // Quando os pontos sobem entre duas leituras, o crédito chegou pelo evento: avisa sem ação do usuário.
  useEffect(() => {
    const a = anterior.current;
    if (p && a && p.pontos > a.pontos) {
      const ganho = p.pontos - a.pontos;
      const missao = p.missoes.find((m) => m.concluida && !a.missoes.find((x) => x.id === m.id)?.concluida);
      const nivel = p.nivel.numero > a.nivel.numero ? ` · nível ${p.nivel.numero}!` : '';
      setToast({
        titulo: `+${inteiro(ganho)} pontos`,
        texto: `Sua coleta foi registrada pela cooperativa${missao ? ` · missão “${missao.titulo}” concluída` : ''}${nivel}`,
      });
      setPulsa(true);
      window.setTimeout(() => setPulsa(false), 2500);
      window.setTimeout(() => setToast(null), 6500);
    }
    if (p) anterior.current = p;
  }, [p]);

  if (!p) return <div className="palco-movel"><div className="t1 tela" /></div>;

  const conquistasMostradas = (() => {
    const base = ['PRIMEIRA_COLETA', '50_KG', 'OFENSIVA_10', 'BAIRRO_CAMPEAO'];
    return base.map((c) => p.conquistas.find((x) => x.codigo === c)!).filter(Boolean);
  })();

  const ranking = p.ranking;
  const linhasRanking = (() => {
    const top = ranking.lideres.slice(0, 2).map((l) => ({ ...l }));
    const voceNoTop = ranking.lideres.slice(0, 2).some((l) => l.voce);
    if (!voceNoTop && ranking.posicao) top.push({ posicao: ranking.posicao, nome: 'Você', kg: ranking.seuKg, voce: true });
    return top.map((l) => (l.voce ? { ...l, nome: 'Você' } : l));
  })();

  return (
    <div className="palco-movel">
      <div className="t1 tela grao">
        <header className="topo">
          <div className="barra-topo">
            <p className="marca">EcoGestão</p>
            <div className="ofensiva"><Chama /><b>{p.ofensivaDias} {p.ofensivaDias === 1 ? 'dia' : 'dias'}</b></div>
          </div>
          <div className="heroi">
            <div className="anel">
              <svg width="98" height="98" viewBox="0 0 98 98">
                <circle cx="49" cy="49" r="44" fill="none" stroke="rgba(244,242,231,.16)" strokeWidth="8" />
                <circle className="prog" cx="49" cy="49" r="44" fill="none" stroke="#8CC63F" strokeWidth="8" strokeLinecap="round"
                        strokeDasharray={`${Math.max(0.02, p.nivel.progresso) * CIRCUNF} ${CIRCUNF}`} transform="rotate(-90 49 49)" />
              </svg>
              <div className="nv"><u>Nível</u><b>{p.nivel.numero}</b></div>
            </div>
            <div className="heroi-txt">
              <p className="tit">{p.nivel.titulo}</p>
              <p className="sub"><b className={pulsa ? 'pulsa' : ''}>{inteiro(p.pontos)} pontos</b> · {inteiro(p.kgAcumulado)} kg desviados do aterro</p>
              <div className="xp">
                <div className="trilho"><i style={{ width: `${Math.min(100, p.nivel.progresso * 100)}%` }}></i></div>
                <span>{inteiro(p.nivel.faltam)} XP</span>
              </div>
            </div>
          </div>
        </header>

        <div className="corpo">
          {toast && (
            <div className="toast" role="status">
              <b>{toast.titulo}</b><span>{toast.texto}</span>
            </div>
          )}

          {aba === 'inicio' && <>
            <div>
              <p className="rot">Missões da semana <em>{p.missoesConcluidas} de {p.missoes.length}</em></p>
              <div className="cx">
                {p.missoes.map((m) => {
                  const ic = iconeMissao(m.tipo, m.concluida);
                  return (
                    <div className="missao" key={m.id}>
                      <div className="mi" style={{ background: ic.fundo }}>{ic.icone}</div>
                      <div className="mtx">
                        <h5>{m.titulo.replace(' diferentes', '')}</h5>
                        <div className="prog">
                          <div className="trilho"><i style={{ width: `${Math.min(100, (m.progresso / m.meta) * 100)}%` }}></i></div>
                          <span>{textoProgresso(m.tipo, m.progresso, m.meta)}</span>
                        </div>
                      </div>
                      {m.concluida
                        ? <div className="feito"><Check cor="#FFF" t={12} espessura={3.4} /></div>
                        : <div className="xp-pill">+{m.recompensa} XP</div>}
                    </div>
                  );
                })}
              </div>
            </div>

            <div>
              <p className="rot">Conquistas <em>{p.conquistasObtidas} de {p.conquistas.length}</em></p>
              <div className="medalhas">
                {conquistasMostradas.map((c) => {
                  const d = discoConquista(c.codigo, c.obtida);
                  const [l1, ...resto] = c.titulo.split(' ');
                  return (
                    <div className={`med${c.obtida ? '' : ' trava'}`} key={c.codigo} title={c.descricao}>
                      <div className="disco" style={{ background: d.fundo }}>{d.icone}</div>
                      <span>{l1}<br />{resto.join(' ')}</span>
                    </div>
                  );
                })}
              </div>
            </div>

            <div>
              <p className="rot">Ranking do bairro <em>{ranking.bairro ?? '—'}</em></p>
              <div className="cx" style={{ padding: '11px 14px' }}>
                {linhasRanking.map((l) => (
                  <div className={`lin${l.voce ? ' voce' : ''}`} key={`${l.posicao}-${l.nome}`}>
                    <span className="pos" style={l.posicao === 1 && !l.voce ? { background: '#FBEFC9', color: '#8A6400' } : undefined}>{l.posicao}</span>
                    <h5>{l.nome}</h5><span className="kg">{kg(l.kg)}</span>
                  </div>
                ))}
                {ranking.posicao && (
                  <p style={{ fontSize: 10.5, color: 'var(--sombra)', marginTop: 6 }}>
                    {ranking.posicao}º de {inteiro(ranking.participantes)} no {ranking.bairro} · kg entregues no mês
                  </p>
                )}
              </div>
            </div>

            <button className="btn" onClick={() => setAgendando(true)}><Mais />Agendar coleta</button>
          </>}

          {aba === 'missoes' && <AbaMissoes p={p} />}
          {aba === 'recompensas' && <AbaRecompensas />}
          {aba === 'perfil' && <AbaPerfil nome={p.nome} />}

        </div>

        <nav className="nav">
          <button className={aba === 'inicio' ? 'on' : ''} onClick={() => setAba('inicio')}><Casa />Início</button>
          <button className={aba === 'missoes' ? 'on' : ''} onClick={() => setAba('missoes')}><Estrela />Missões</button>
          <button className={aba === 'recompensas' ? 'on' : ''} onClick={() => setAba('recompensas')}><Presente />Recompensas</button>
          <button className={aba === 'perfil' ? 'on' : ''} onClick={() => setAba('perfil')}><Perfil />Perfil</button>
        </nav>

        {agendando && <FolhaAgendar onFechar={() => setAgendando(false)}
                                      onAgendado={(data) => {
                                        setAgendando(false);
                                        setToast({ titulo: 'Coleta agendada', texto: `Para ${diaMes(data)} · a cooperativa recebe na fila do dia` });
                                        window.setTimeout(() => setToast(null), 5000);
                                      }} />}
      </div>
    </div>
  );
}

function AbaMissoes({ p }: { p: PainelCidadao }) {
  return (
    <div>
      <p className="rot">Conquistas <em>{p.conquistasObtidas} de {p.conquistas.length}</em></p>
      <div className="cx">
        {p.conquistas.map((c) => {
          const d = discoConquista(c.codigo, c.obtida);
          return (
            <div className="missao" key={c.codigo} style={{ opacity: c.obtida ? 1 : 0.55 }}>
              <div className="mi" style={{ background: d.fundo, borderRadius: '50%' }}>{d.icone}</div>
              <div className="mtx"><h5>{c.titulo}</h5><p style={{ fontSize: 11, color: 'var(--sombra)', marginTop: 3 }}>{c.descricao}</p></div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

function AbaRecompensas() {
  const [cat, setCat] = useState<Catalogo | null>(null);
  const [codigo, setCodigo] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const carregar = () => api.get<Catalogo>('/api/cidadao/recompensas').then(setCat);
  useEffect(() => { carregar(); }, []);

  async function resgatar(id: number) {
    setErro(null);
    try {
      const r = await api.post<{ codigo: string; recompensa: string }>(`/api/cidadao/recompensas/${id}/resgatar`);
      setCodigo(`${r.recompensa}: ${r.codigo}`);
      carregar();
    } catch (e) {
      setErro((e as Error).message);
    }
  }

  if (!cat) return null;
  return (
    <div>
      <p className="saldo-disp" style={{ marginBottom: 10 }}><b>{inteiro(cat.pontosDisponiveis)}</b> pontos disponíveis</p>
      {codigo && <p className="cx" style={{ marginBottom: 10, fontSize: 12.5 }}>Resgate confirmado · <b>{codigo}</b></p>}
      {erro && <p className="erro">{erro}</p>}
      <div className="cx">
        {cat.recompensas.map((r) => (
          <div className="recompensa" key={r.id}>
            <div style={{ flex: 1 }}><h5>{r.titulo}</h5><p>{r.descricao}<br />{r.parceiro}</p></div>
            <button className="btn-sec" disabled={!r.disponivel} style={{ opacity: r.disponivel ? 1 : 0.5 }}
                    onClick={() => resgatar(r.id)}>{inteiro(r.custoPontos)} pts</button>
          </div>
        ))}
      </div>
    </div>
  );
}

function AbaPerfil({ nome }: { nome: string }) {
  const [ag, setAg] = useState<{ proximo: AgendamentoView | null; historico: AgendamentoView[] } | null>(null);
  useEffect(() => { api.get<typeof ag>('/api/cidadao/agendamentos').then(setAg); }, []);
  const STATUS: Record<string, string> = { PENDENTE: 'Pendente', ROTEIRIZADO: 'Na rota', ATENDIDO: 'Coletado', CANCELADO: 'Cancelado' };
  return (
    <div>
      <p className="rot">{nome} <em><button onClick={sair} style={{ color: 'var(--terra)', fontWeight: 700 }}>Sair</button></em></p>
      <p className="rot" style={{ marginTop: 8 }}>Meus agendamentos</p>
      <div className="cx">
        {ag?.historico.length === 0 && <p style={{ fontSize: 12.5, color: 'var(--sombra)' }}>Nenhum agendamento ainda.</p>}
        {ag?.historico.map((a) => (
          <div className="recompensa" key={a.id}>
            <div style={{ flex: 1 }}>
              <h5>{diaMes(a.data)} · {a.janela.replace(/:00/g, 'h').replace('-', '–')}</h5>
              <p>{a.endereco} · {materiais(a.materiais)}</p>
            </div>
            <span className="xp-pill" style={a.status === 'ATENDIDO' ? { background: 'var(--broto-cl)', color: '#4E6B1F' } : undefined}>
              {STATUS[a.status] ?? a.status}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
}
