const nf = (min: number, max: number) => new Intl.NumberFormat('pt-BR', { minimumFractionDigits: min, maximumFractionDigits: max });

export const inteiro = (n: number) => nf(0, 0).format(n);
export const decimal1 = (n: number) => nf(1, 1).format(n);
export const kg = (n: number) => `${nf(0, 1).format(n)} kg`;
export const km = (n: number) => `${decimal1(n)} km`;
export const toneladas = (kgs: number) => `${decimal1(kgs / 1000)} t`;
export const reais = (n: number) => `R$ ${inteiro(n)}`;
export const centavos = (n: number) => nf(2, 2).format(n);
export const pct = (n: number) => `${inteiro(n)}%`;

export const NOME_MATERIAL: Record<string, string> = {
  PAPEL: 'papel', PLASTICO: 'plástico', VIDRO: 'vidro', METAL: 'metal', ORGANICO: 'orgânico',
};

export function materiais(lista: string[]) {
  return lista.map((m) => NOME_MATERIAL[m] ?? m.toLowerCase()).join(', ');
}

function dataLocal(iso: string) {
  const [a, m, d] = iso.split('-').map(Number);
  return new Date(a, m - 1, d);
}

/** "Quinta-feira, 12 de dezembro" */
export function dataPorExtenso(iso: string) {
  const s = dataLocal(iso).toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' });
  return s.charAt(0).toUpperCase() + s.slice(1);
}

/** "Dezembro de 2026" */
export function mesPorExtenso(iso: string) {
  const s = dataLocal(iso).toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' });
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export const mesCurto = (iso: string) => dataLocal(iso).toLocaleDateString('pt-BR', { month: 'short' }).replace('.', '');
export const diaMes = (iso: string) => dataLocal(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });

export function hojeIso() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function somarDias(iso: string, dias: number) {
  const d = dataLocal(iso);
  d.setDate(d.getDate() + dias);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
