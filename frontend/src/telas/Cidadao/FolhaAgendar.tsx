import { useEffect, useState } from 'react';
import { api } from '../../api/cliente';
import { Endereco, Material } from '../../api/tipos';
import { NOME_MATERIAL, diaMes, hojeIso, somarDias } from '../../formato';

const MATERIAIS: Material[] = ['PAPEL', 'PLASTICO', 'VIDRO', 'METAL', 'ORGANICO'];
const JANELAS = [
  { valor: '08:00-12:00', rotulo: 'Manhã · 8h–12h' },
  { valor: '13:00-17:00', rotulo: 'Tarde · 13h–17h' },
];

/** Agendamento de coleta (C2): data, janela e materiais. */
export default function FolhaAgendar({ onFechar, onAgendado }: { onFechar: () => void; onAgendado: (data: string) => void }) {
  const [enderecos, setEnderecos] = useState<Endereco[]>([]);
  const [enderecoId, setEnderecoId] = useState<number | null>(null);
  const datas = [1, 2, 3, 4].map((d) => somarDias(hojeIso(), d));
  const [data, setData] = useState(datas[0]);
  const [janela, setJanela] = useState(JANELAS[0].valor);
  const [mats, setMats] = useState<Material[]>(['PAPEL', 'PLASTICO']);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    api.get<Endereco[]>('/api/cidadao/enderecos').then((e) => {
      setEnderecos(e);
      if (e.length) setEnderecoId(e[0].id);
    });
  }, []);

  const alternar = (m: Material) => setMats(mats.includes(m) ? mats.filter((x) => x !== m) : [...mats, m]);

  async function confirmar() {
    if (!enderecoId) return;
    setEnviando(true);
    setErro(null);
    try {
      await api.post('/api/cidadao/agendamentos', { enderecoId, data, janela, materiais: mats });
      onAgendado(data);
    } catch (e) {
      setErro((e as Error).message);
      setEnviando(false);
    }
  }

  const semana = (iso: string) => {
    const [a, m, d] = iso.split('-').map(Number);
    return new Date(a, m - 1, d).toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', '');
  };

  return (
    <div className="veu" onClick={onFechar}>
      <div className="folha" onClick={(e) => e.stopPropagation()}>
        <div className="alca" />
        <h3 className="serif">Agendar coleta</h3>
        {enderecos[0] && <p style={{ fontSize: 12, color: 'var(--musgo)', marginTop: 4 }}>{enderecos[0].logradouro}, {enderecos[0].numero} · {enderecos[0].bairro}</p>}

        <p className="rot" style={{ marginTop: 16 }}>Dia</p>
        <div className="chips">
          {datas.map((d) => (
            <button key={d} className={`chip${d === data ? ' on' : ''}`} onClick={() => setData(d)}>{semana(d)} {diaMes(d)}</button>
          ))}
        </div>

        <p className="rot" style={{ marginTop: 14 }}>Janela</p>
        <div className="chips">
          {JANELAS.map((j) => (
            <button key={j.valor} className={`chip${j.valor === janela ? ' on' : ''}`} onClick={() => setJanela(j.valor)}>{j.rotulo}</button>
          ))}
        </div>

        <p className="rot" style={{ marginTop: 14 }}>Materiais separados</p>
        <div className="chips">
          {MATERIAIS.map((m) => (
            <button key={m} className={`chip${mats.includes(m) ? ' on' : ''}`} onClick={() => alternar(m)}>
              {NOME_MATERIAL[m].charAt(0).toUpperCase() + NOME_MATERIAL[m].slice(1)}
            </button>
          ))}
        </div>

        {erro && <p className="erro">{erro}</p>}
        <button className="btn" style={{ marginTop: 20 }} disabled={enviando || mats.length === 0 || !enderecoId} onClick={confirmar}>
          {enviando ? 'Agendando…' : 'Confirmar agendamento'}
        </button>
      </div>
    </div>
  );
}
