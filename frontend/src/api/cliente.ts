// Cliente HTTP. O token fica em sessionStorage: cada aba mantém a própria sessão, o que permite
// deixar cidadão, cooperativa e prefeitura autenticados ao mesmo tempo em três abas (SPEC, seção 13).

export type Papel = 'CIDADAO' | 'COOPERATIVA' | 'PREFEITURA';

export const ROTA: Record<Papel, string> = { CIDADAO: '/cidadao', COOPERATIVA: '/cooperativa', PREFEITURA: '/prefeitura' };

export interface Sessao {
  token: string;
  papel: Papel;
  nome: string;
  usuarioId: number;
}

const CHAVE = 'ecogestao.sessao';

export function sessaoAtual(): Sessao | null {
  const s = sessionStorage.getItem(CHAVE);
  return s ? (JSON.parse(s) as Sessao) : null;
}

export function guardarSessao(s: Sessao) {
  sessionStorage.setItem(CHAVE, JSON.stringify(s));
}

export function sair() {
  sessionStorage.removeItem(CHAVE);
  window.location.href = '/';
}

export class ErroApi extends Error {
  constructor(public status: number, mensagem: string) {
    super(mensagem);
  }
}

async function requisicao<T>(metodo: string, caminho: string, corpo?: unknown): Promise<T> {
  const s = sessaoAtual();
  const headers: Record<string, string> = {};
  if (corpo !== undefined) headers['Content-Type'] = 'application/json';
  if (s) headers['Authorization'] = `Bearer ${s.token}`;
  const r = await fetch(caminho, { method: metodo, headers, body: corpo === undefined ? undefined : JSON.stringify(corpo) });
  if (r.status === 401 && s) {
    sair();
  }
  if (!r.ok) {
    let msg = `erro ${r.status}`;
    try {
      const p = await r.json();
      msg = p.detail ?? msg;
    } catch { /* corpo vazio */ }
    throw new ErroApi(r.status, msg);
  }
  const tipo = r.headers.get('content-type') ?? '';
  return (tipo.includes('json') ? r.json() : r.text()) as Promise<T>;
}

export const api = {
  get: <T>(c: string) => requisicao<T>('GET', c),
  post: <T>(c: string, corpo?: unknown) => requisicao<T>('POST', c, corpo ?? {}),
  async baixar(caminho: string, nomeArquivo: string) {
    const s = sessaoAtual();
    const r = await fetch(caminho, { headers: s ? { Authorization: `Bearer ${s.token}` } : {} });
    if (!r.ok) throw new ErroApi(r.status, 'falha ao exportar');
    const url = URL.createObjectURL(await r.blob());
    const a = document.createElement('a');
    a.href = url;
    a.download = nomeArquivo;
    a.click();
    URL.revokeObjectURL(url);
  },
};

export async function entrar(email: string, senha: string): Promise<Sessao> {
  const s = await requisicao<Sessao>('POST', '/api/auth/login', { email, senha });
  guardarSessao(s);
  return s;
}
