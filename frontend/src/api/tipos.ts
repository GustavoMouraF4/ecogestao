// Espelho dos DTOs do back-end.

export type Material = 'PAPEL' | 'PLASTICO' | 'VIDRO' | 'METAL' | 'ORGANICO';

export interface PainelCidadao {
  cidadaoId: number;
  nome: string;
  pontos: number;
  pontosDisponiveis: number;
  nivel: { numero: number; titulo: string; inicio: number; proximo: number; faltam: number; progresso: number };
  kgAcumulado: number;
  coletas: number;
  ofensivaDias: number;
  missoes: { id: number; titulo: string; tipo: string; meta: number; progresso: number; recompensa: number; concluida: boolean }[];
  missoesConcluidas: number;
  conquistas: { codigo: string; titulo: string; descricao: string; obtida: boolean }[];
  conquistasObtidas: number;
  ranking: {
    bairro: string | null;
    posicao: number | null;
    participantes: number;
    seuKg: number;
    lideres: { posicao: number; nome: string; kg: number; voce: boolean }[];
  };
}

export interface Endereco { id: number; logradouro: string; numero: string; bairro: string; lat: number; lon: number }

export interface AgendamentoView {
  id: number; data: string; janela: string; status: string; materiais: Material[];
  pesoEstimadoKg: number | null; endereco: string | null; bairro: string | null;
}

export interface Catalogo {
  pontosDisponiveis: number;
  recompensas: { id: number; titulo: string; descricao: string; custoPontos: number; parceiro: string; disponivel: boolean }[];
}

export interface ParadaView {
  paradaId: number; ordem: number; agendamentoId: number; endereco: string; bairro: string;
  materiais: Material[]; pesoEstimadoKg: number | null; lat: number; lon: number; status: string;
}

export interface RotaView {
  rotaId: number; veiculoId: number; placa: string; numeroVeiculo: number; distanciaKm: number; status: string;
  paradas: ParadaView[]; geometria: [number, number][];
}

export interface RotaDoDia {
  data: string;
  deposito: { nome: string; lat: number; lon: number };
  pendentes: number; totalParadas: number; coletadas: number; veiculos: number; distanciaTotalKm: number;
  rotas: RotaView[];
}

export interface IndicadoresPrefeitura {
  mesRef: string; massaKg: number; variacaoMassaPct: number | null; coberturaPct: number | null; bairrosAtendidos: number;
  custoPorTonelada: number | null; variacaoCustoPct: number | null; cidadaosAtivos: number; coletas: number;
  massaHojeKg: number; coletasHoje: number; custoKmReferencia: number;
  historicoCusto: { mes: string; custoPorTonelada: number | null }[];
}

export interface BairroView { bairro: string; massaKg: number; domiciliosAtendidos: number; domiciliosTotal: number; participacaoPct: number | null; atendido: boolean }
export interface CooperativaView { cooperativaId: number; nome: string; coletas: number; massaKg: number }
