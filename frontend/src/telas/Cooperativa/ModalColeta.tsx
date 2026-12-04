import { FormEvent, useState } from 'react';
import { api } from '../../api/cliente';
import { Material, ParadaView } from '../../api/tipos';
import { NOME_MATERIAL, decimal1 } from '../../formato';

const TODOS: Material[] = ['PAPEL', 'PLASTICO', 'VIDRO', 'METAL', 'ORGANICO'];

/** Registro da coleta com peso por material (C4). Pesos sugeridos a partir do peso estimado. */
export default function ModalColeta({ parada, onFechar, onRegistrada }: {
  parada: ParadaView;
  onFechar: () => void;
  onRegistrada: () => void;
}) {
  const sugestao = parada.pesoEstimadoKg ? parada.pesoEstimadoKg / parada.materiais.length : 0;
  const [pesos, setPesos] = useState<Record<string, string>>(() =>
    Object.fromEntries(TODOS.map((m) => [m, parada.materiais.includes(m) && sugestao ? decimal1(sugestao) : ''])),
  );
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  const itens = TODOS
    .map((m) => ({ material: m, pesoKg: Number((pesos[m] || '0').replace(',', '.')) }))
    .filter((i) => i.pesoKg > 0);
  const total = itens.reduce((s, i) => s + i.pesoKg, 0);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true);
    setErro(null);
    try {
      await api.post(`/api/cooperativa/paradas/${parada.paradaId}/coletar`, { itens });
      onRegistrada();
    } catch (x) {
      setErro((x as Error).message);
      setEnviando(false);
    }
  }

  return (
    <div className="veu-desk" onClick={onFechar}>
      <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={enviar}>
        <p className="rot2">Registro de coleta · parada {parada.ordem}</p>
        <h3 className="serif" style={{ marginTop: 6 }}>{parada.endereco}</h3>
        <p className="sub">{parada.bairro} · peso por material, em kg</p>
        {TODOS.map((m) => (
          <div className="linha-peso" key={m}>
            <span style={{ color: parada.materiais.includes(m) ? 'var(--mata)' : 'var(--sombra)' }}>
              {NOME_MATERIAL[m].charAt(0).toUpperCase() + NOME_MATERIAL[m].slice(1)}
            </span>
            <input inputMode="decimal" value={pesos[m]} placeholder="0"
                   onChange={(e) => setPesos({ ...pesos, [m]: e.target.value })} />
          </div>
        ))}
        <p className="sub" style={{ marginTop: 14 }}>Total: <b>{decimal1(total)} kg</b></p>
        {erro && <p className="erro">{erro}</p>}
        <div className="acoes">
          <button type="button" className="btn-sec" onClick={onFechar}>Cancelar</button>
          <button className="btn-acao" disabled={enviando || itens.length === 0}>Registrar coleta</button>
        </div>
      </form>
    </div>
  );
}
