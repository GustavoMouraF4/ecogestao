"""
Simulacao da roteirizacao sobre a base sintetica descrita no capitulo 7.
Parametros vindos do texto: 3 bairros de Sao Leopoldo, 40 pontos de coleta,
2 veiculos, deposito na sede da cooperativa.

Comparacao:
  - ordem manual  : visita na ordem de agendamento (sem criterio de proximidade),
                    particionada entre os 2 veiculos em blocos consecutivos
  - ordem otimizada: particao por k-means geografico + vizinho mais proximo + 2-opt

Distancia: haversine * fator de circuidade urbana (1.30)
Semente fixa para reprodutibilidade.
"""
import math, random

SEMENTE = 20260101
FATOR_CIRCUIDADE = 1.30
N_PONTOS = 40
N_VEICULOS = 2

# centroides aproximados de tres bairros de Sao Leopoldo
BAIRROS = [
    ("Centro",       -29.7604, -51.1472, 0.010),
    ("Campina",      -29.7352, -51.1601, 0.013),
    ("Scharlau",     -29.7901, -51.1703, 0.012),
]
DEPOSITO = (-29.7689, -51.1503)   # sede da cooperativa


def haversine(a, b):
    R = 6371.0
    la1, lo1 = math.radians(a[0]), math.radians(a[1])
    la2, lo2 = math.radians(b[0]), math.radians(b[1])
    h = math.sin((la2-la1)/2)**2 + math.cos(la1)*math.cos(la2)*math.sin((lo2-lo1)/2)**2
    return 2*R*math.asin(math.sqrt(h))


def dist(a, b):
    return haversine(a, b) * FATOR_CIRCUIDADE


def gerar_pontos():
    rnd = random.Random(SEMENTE)
    pts = []
    for i in range(N_PONTOS):
        nome, clat, clon, raio = BAIRROS[i % len(BAIRROS)]   # agendamentos intercalados
        lat = clat + rnd.uniform(-raio, raio)
        lon = clon + rnd.uniform(-raio, raio)
        pts.append({"id": i, "bairro": nome, "xy": (lat, lon)})
    return pts


def custo_rota(seq):
    if not seq:
        return 0.0
    d = dist(DEPOSITO, seq[0]["xy"])
    for a, b in zip(seq, seq[1:]):
        d += dist(a["xy"], b["xy"])
    d += dist(seq[-1]["xy"], DEPOSITO)
    return d


def vizinho_mais_proximo(pontos):
    restantes = list(pontos)
    atual = DEPOSITO
    ordem = []
    while restantes:
        p = min(restantes, key=lambda q: dist(atual, q["xy"]))
        ordem.append(p)
        restantes.remove(p)
        atual = p["xy"]
    return ordem


def dois_opt(seq):
    melhor = list(seq)
    melhorou = True
    while melhorou:
        melhorou = False
        for i in range(len(melhor) - 1):
            for j in range(i + 2, len(melhor)):
                cand = melhor[:i+1] + melhor[i+1:j+1][::-1] + melhor[j+1:]
                if custo_rota(cand) < custo_rota(melhor) - 1e-9:
                    melhor = cand
                    melhorou = True
    return melhor


def kmeans(pontos, k, iters=60):
    rnd = random.Random(SEMENTE)
    cent = [p["xy"] for p in rnd.sample(pontos, k)]
    for _ in range(iters):
        grupos = [[] for _ in range(k)]
        for p in pontos:
            idx = min(range(k), key=lambda c: haversine(cent[c], p["xy"]))
            grupos[idx].append(p)
        novo = []
        for g, c in zip(grupos, cent):
            if g:
                novo.append((sum(p["xy"][0] for p in g)/len(g),
                             sum(p["xy"][1] for p in g)/len(g)))
            else:
                novo.append(c)
        if novo == cent:
            break
        cent = novo
    return grupos


pontos = gerar_pontos()

# As duas condicoes usam a MESMA particao de pontos entre os veiculos (setorizacao
# geografica, que a prefeitura ja pratica). O que varia e somente a ordem de visita,
# que e exatamente o que o modulo de otimizacao decide.
grupos = kmeans(pontos, N_VEICULOS)

# --- condicao 1: ordem manual = rota fixa. A equipe conclui um bairro antes de passar
# ao seguinte, mas dentro do bairro visita na ordem de agendamento, sem criterio de
# proximidade entre enderecos. E o zigue-zague intrabairro que a roteirizacao ataca.
ORDEM_BAIRRO = {b[0]: i for i, b in enumerate(BAIRROS)}
manual = [sorted(g, key=lambda p: (ORDEM_BAIRRO[p["bairro"]], p["id"])) for g in grupos]
d_manual = sum(custo_rota(r) for r in manual)

# --- condicao 1b: planejador experiente. Aproxima o que uma pessoa faz sobre o mapa:
# varre o setor em torno do deposito por angulo polar (algoritmo de varredura), o que
# evita cruzamentos grosseiros mas nao otimiza a sequencia.
def varredura(g):
    def ang(p):
        return math.atan2(p["xy"][0] - DEPOSITO[0], p["xy"][1] - DEPOSITO[1])
    return sorted(g, key=ang)

planejado = [varredura(g) for g in grupos]
d_planejado = sum(custo_rota(r) for r in planejado)

# --- condicao 2: ordem otimizada = vizinho mais proximo + 2-opt ---
otim = [dois_opt(vizinho_mais_proximo(g)) for g in grupos]
d_otim = sum(custo_rota(r) for r in otim)

reducao = (d_manual - d_otim) / d_manual * 100

print(f"pontos atendidos (manual)   : {sum(len(r) for r in manual)}")
print(f"pontos atendidos (otimizada): {sum(len(r) for r in otim)}")
print(f"veiculos                    : {N_VEICULOS}")
print()
print(f"distancia manual            : {d_manual:.1f} km")
for i, r in enumerate(manual, 1):
    print(f"   veiculo {i}: {custo_rota(r):5.1f} km  ({len(r)} pontos)")
print(f"distancia planejada (varredura): {d_planejado:.1f} km")
for i, r in enumerate(planejado, 1):
    print(f"   veiculo {i}: {custo_rota(r):5.1f} km  ({len(r)} pontos)")
print(f"distancia otimizada         : {d_otim:.1f} km")
for i, r in enumerate(otim, 1):
    print(f"   veiculo {i}: {custo_rota(r):5.1f} km  ({len(r)} pontos)")
print()
print(f"reducao vs ordem de agendamento : {reducao:.1f}%   (limite superior)")
print(f"reducao vs planejador experiente: {(d_planejado-d_otim)/d_planejado*100:.1f}%   (conservador)")
