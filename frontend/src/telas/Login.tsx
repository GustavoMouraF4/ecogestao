import { FormEvent, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Papel, ROTA, entrar } from '../api/cliente';

// Contas da carga de demonstração (profile "demo" do back-end). Senha: eco123.
const CONTAS: Record<Papel, { email: string; rotulo: string }> = {
  CIDADAO: { email: 'cidadao@ecogestao.dev', rotulo: 'Cidadão' },
  COOPERATIVA: { email: 'cooperativa@ecogestao.dev', rotulo: 'Cooperativa' },
  PREFEITURA: { email: 'prefeitura@ecogestao.dev', rotulo: 'Prefeitura' },
};

export default function Login() {
  const [params] = useSearchParams();
  const inicial = (params.get('destino') as Papel | null) ?? 'CIDADAO';
  const [email, setEmail] = useState(CONTAS[inicial]?.email ?? '');
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const navegar = useNavigate();

  async function acessar(e: string, s: string) {
    setEnviando(true);
    setErro(null);
    try {
      const sessao = await entrar(e, s);
      navegar(ROTA[sessao.papel], { replace: true });
    } catch (x) {
      setErro((x as Error).message);
    } finally {
      setEnviando(false);
    }
  }

  function enviar(ev: FormEvent) {
    ev.preventDefault();
    acessar(email, senha);
  }

  return (
    <div className="login tela grao">
      <form className="login-cartao" onSubmit={enviar}>
        <p className="marca">EcoGestão</p>
        <h1 className="serif">Entrar</h1>
        <p className="sub">Coleta seletiva de São Leopoldo · cidadão, cooperativa e prefeitura</p>
        <div className="campo">
          <label htmlFor="email">E-mail</label>
          <input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="username" />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <input id="senha" type="password" value={senha} onChange={(e) => setSenha(e.target.value)} autoComplete="current-password" />
        </div>
        {erro && <p className="erro">{erro}</p>}
        <button className="btn-acao btn-largo" disabled={enviando}>Entrar</button>
        <p className="sub" style={{ marginTop: 18 }}>Acesso rápido (dados de demonstração):</p>
        <div className="atalhos">
          {(Object.keys(CONTAS) as Papel[]).map((p) => (
            <button type="button" key={p} className="btn-sec" disabled={enviando}
                    onClick={() => acessar(CONTAS[p].email, 'eco123')}>
              {CONTAS[p].rotulo}
            </button>
          ))}
        </div>
      </form>
    </div>
  );
}
