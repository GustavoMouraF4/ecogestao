# EcoGestão — Especificação do MVP

> **Para quem lê isto primeiro (humano ou agente):** este documento especifica um MVP
> executável do EcoGestão, com um objetivo único e concreto — **rodar os seis cenários de
> prova de conceito descritos no artigo de TCC e permitir a gravação de uma demonstração
> real do sistema**. Não é a especificação do produto final. Leia a seção 2 antes de
> escolher qualquer tecnologia: ela define deliberadamente um escopo menor do que o artigo
> descreve, e explica por quê.

---

## 1. Contexto e objetivo

O EcoGestão é uma aplicação web de gestão de coleta seletiva que conecta três perfis —
**cidadão**, **cooperativa de catadores** e **prefeitura** — em um único ambiente. O
trabalho acadêmico já está escrito; o que falta é o artefato executável.

**O MVP é considerado pronto quando:**

1. Os seis cenários C1–C6 (seção 10) executam de ponta a ponta sem intervenção manual.
2. O módulo de roteirização, sobre a base sintética fornecida, produz **34,9 km** na
   condição otimizada — o mesmo número publicado no Quadro 7 do artigo.
3. As três telas estão navegáveis e visualmente fiéis aos mockups já aprovados.
4. É possível gravar 30 a 60 segundos de uso contínuo sem erro visível na interface.

**Restrição dominante: tempo.** O alvo é poucos dias de trabalho, não semanas. Toda decisão
de arquitetura abaixo foi tomada contra esse relógio. Onde houver dúvida entre "mais
correto" e "demonstrável antes do prazo", escolha o segundo e registre a dívida.

---

## 2. Divergências assumidas em relação ao artigo

O artigo descreve microsserviços em Java/Spring Boot comunicando-se por Apache Kafka, com
PostgreSQL/PostGIS, MongoDB, Redis e Keycloak. **Construir isso inteiro antes do prazo não
é realista, e tentar vai custar a gravação.** O MVP implementa uma fatia vertical fiel na
forma e reduzida na implantação.

| O artigo descreve | O MVP implementa | Como sustentar na banca |
|---|---|---|
| Cinco microsserviços independentes | Um monolito modular, com os **mesmos cinco contextos delimitados** em módulos isolados, sem acesso cruzado a tabelas | "Os limites de domínio são os mesmos; o que não foi feito foi a separação em processos, que é decisão de implantação, não de modelagem." |
| Barramento Kafka | Interface `EventPublisher` com implementação **in-process**; implementação Kafka opcional atrás de um profile | "O código publica eventos contra uma abstração. Trocar o publisher por Kafka não altera nenhum produtor nem consumidor." |
| MongoDB para histórico e agregações | PostgreSQL com tabelas de agregação | "A persistência poliglota não se justificava no volume do protótipo." |
| Keycloak (OAuth2/OIDC) | Spring Security com JWT próprio e três papéis | "A autorização por papel está implementada; o provedor de identidade externo não." |
| Redis como cache | Cache em memória do Spring (`@Cacheable`, `ConcurrentMapCacheManager`) | "O ponto de cache está no mesmo lugar da arquitetura; só o backend é mais simples." |

**Regra de honestidade — vale para o código e para a fala:** o MVP não mede desempenho. Não
instrumente latência, taxa de acerto de cache ou vazão de eventos, e **não exiba esses
números em lugar nenhum da interface**. O artigo declara explicitamente que essas métricas
não foram apuradas; a interface não pode contradizer o artigo.

### 2.1 Tier 2 — opcional, só se sobrar tempo

Se o Tier 1 fechar com folga, a extração de **um único módulo** (gamificação) para um
processo separado consumindo Kafka via `docker-compose` demonstra a arquitetura orientada a
eventos de verdade, a um custo muito menor do que extrair os cinco. Faça apenas esse, ou
nenhum.

---

## 3. Stack

**Back-end**
- Java 21, Spring Boot 3.3+
- Spring Web, Spring Data JPA, Spring Security (JWT), Spring Validation
- Spring Modulith (opcional, mas ajuda a impor os limites entre módulos)
- PostgreSQL 16 + extensão **PostGIS** (necessária: há consultas por proximidade)
- Flyway para migrações
- Maven

**Front-end**
- React 18 + TypeScript + Vite
- React Router
- Leaflet + react-leaflet, com tiles do OpenStreetMap
- CSS puro com variáveis — **sem framework de UI**. O visual já existe (seção 9).

**Infra local**
- `docker-compose.yml` com PostgreSQL/PostGIS. Nada mais no Tier 1.

---

## 4. Arquitetura

```
ecogestao/
├─ backend/
│  └─ src/main/java/br/unisinos/ecogestao/
│     ├─ EcogestaoApplication.java
│     ├─ shared/            # EventPublisher, JWT, exceções, GeoUtils
│     ├─ cadastro/          # usuários, endereços, autenticação, papéis
│     ├─ agendamento/       # solicitações de coleta do cidadão
│     ├─ rotas/             # roteirização e execução da rota do dia
│     ├─ coleta/            # registro de coleta com peso por material
│     ├─ gamificacao/       # pontos, níveis, ofensiva, missões, conquistas
│     └─ indicadores/       # agregações e painéis dos três perfis
└─ frontend/
   └─ src/
      ├─ telas/{Cidadao,Cooperativa,Prefeitura}/
      ├─ componentes/
      └─ api/
```

**Regra de isolamento (importante):** nenhum módulo lê tabela de outro módulo. A
comunicação entre módulos é **somente por evento** ou por uma porta pública explícita
(`cadastro.api.UsuarioQuery`, por exemplo). Essa regra é o que torna defensável a afirmação
de que os contextos são os mesmos do artigo.

### 4.1 Eventos

```java
public interface EventPublisher { void publish(DomainEvent evento); }
```

| Evento | Publicado por | Consumido por | Efeito |
|---|---|---|---|
| `ColetaRegistrada` | coleta | gamificacao | credita pontos, atualiza ofensiva, avalia missões e conquistas |
| `ColetaRegistrada` | coleta | indicadores | atualiza agregações de massa, cobertura e custo |
| `ColetaRegistrada` | coleta | agendamento | marca o agendamento como atendido |
| `AgendamentoCriado` | agendamento | rotas | entra na fila de pendentes do dia seguinte |
| `PontosCreditados` | gamificacao | indicadores | atualiza contagem de cidadãos ativos |

**Idempotência obrigatória:** cada evento carrega `eventoId` (UUID). O consumidor de
gamificação grava `eventoId` em tabela de controle antes de creditar, com restrição de
unicidade. Reprocessar o mesmo evento **não pode** creditar pontos duas vezes — isso é
afirmado no artigo e é verificado no cenário C5.

---

## 5. Modelo de dados

```sql
-- cadastro
usuario(id, nome, email UNIQUE, senha_hash, papel, bairro, criado_em)
  -- papel ∈ ('CIDADAO','COOPERATIVA','PREFEITURA')
endereco(id, usuario_id FK, logradouro, numero, bairro, localizacao GEOGRAPHY(POINT,4326))

-- agendamento
agendamento(id, cidadao_id FK, endereco_id FK, data_solicitada, janela_inicio, janela_fim,
            status, criado_em)
  -- status ∈ ('PENDENTE','ROTEIRIZADO','ATENDIDO','CANCELADO')
agendamento_material(agendamento_id FK, material)
  -- material ∈ ('PAPEL','PLASTICO','VIDRO','METAL','ORGANICO')

-- rotas
veiculo(id, cooperativa_id FK, placa, capacidade_kg)
rota(id, cooperativa_id FK, veiculo_id FK, data, distancia_km, status, gerada_em)
parada(id, rota_id FK, agendamento_id FK, ordem, status)
  -- status ∈ ('PENDENTE','COLETADO','NAO_ATENDIDO')

-- coleta
coleta(id, parada_id FK, cooperativa_id FK, registrada_em, peso_total_kg)
coleta_item(coleta_id FK, material, peso_kg)

-- gamificacao
saldo_cidadao(cidadao_id PK, pontos, nivel, kg_acumulado, ofensiva_dias, ultima_atividade)
evento_processado(evento_id PK, processado_em)      -- idempotência
missao(id, titulo, tipo, meta, pontos_recompensa, semana_ref)
missao_progresso(cidadao_id FK, missao_id FK, progresso, concluida_em)
conquista(id, codigo, titulo, descricao)
conquista_obtida(cidadao_id FK, conquista_id FK, obtida_em)
recompensa(id, titulo, descricao, custo_pontos, parceiro, ativo)
resgate(id, cidadao_id FK, recompensa_id FK, resgatado_em, codigo)

-- indicadores
agregado_bairro(bairro, mes_ref, massa_kg, domicilios_atendidos, domicilios_total)
agregado_cooperativa(cooperativa_id FK, mes_ref, coletas, massa_kg)
```

---

## 6. Roteirização — especificação exata

> **Esta seção não admite interpretação livre.** O artigo publica números derivados deste
> algoritmo. Implementar diferente faz o sistema contradizer o trabalho escrito.

Arquivo de referência: `ecogestao_base_sintetica.json` (fornecido junto com esta spec).

**Distância entre dois pontos**

```
d(a,b) = haversine(a, b) × 1.30        # raio da Terra 6371 km; 1.30 = fator de circuidade urbana
```

**Partição entre veículos** — k-means geográfico sobre as coordenadas, `k = nº de veículos`,
**semente fixa 20260101**, no máximo 60 iterações. A partição é a mesma em todas as
condições comparadas.

**Sequenciamento otimizado** — vizinho mais próximo a partir do depósito, seguido de
refinamento **2-opt** até não haver melhora. Toda rota começa e termina no depósito.

**Custo de uma rota** — `d(depósito, p1) + Σ d(pi, pi+1) + d(pn, depósito)`

**Condições de comparação** (necessárias para reproduzir o Quadro 7):

| Condição | Ordem de visita |
|---|---|
| `ORDEM_AGENDAMENTO` | ordem de id do agendamento, dentro de cada bairro, concluindo um bairro antes do seguinte |
| `VARREDURA` | ângulo polar em torno do depósito |
| `OTIMIZADA` | vizinho mais próximo + 2-opt |

**Saída esperada, que deve ser verificada por teste automatizado:**

```
ORDEM_AGENDAMENTO → 79,1 km
VARREDURA         → 60,7 km
OTIMIZADA         → 34,9 km   (13 + 27 paradas, 2 veículos, 40 pontos)
redução vs ordem de agendamento → 55,8 %
redução vs varredura            → 42,5 %
```

Tolerância: ±0,2 km. Se o teste não fechar, **o bug está na implementação, não no número**.

---

## 7. Gamificação — regras

As regras abaixo são calibradas para que o cidadão de demonstração chegue exatamente ao
estado mostrado nos mockups (1.240 pontos, nível 3, faltando 260 para o nível 4).

- **Pontos** — `10 × kg entregues + 40 × coletas concluídas`, mais as recompensas de missão.
- **Nível** — o nível *N* começa em `500 × (N−1)` pontos. 1.240 pontos ⇒ nível 3, faltando
  260 para os 1.500 do nível 4.
- **Ofensiva** — dias consecutivos com pelo menos uma coleta registrada **ou** uma missão
  concluída. Zera após 48 h sem atividade.
- **Missões** — três por semana, com progresso parcial visível:
  1. *Separar 3 materiais diferentes* — meta 3, recompensa 100
  2. *Entregar 10 kg no mês* — meta 10, recompensa 150
  3. *Convidar um vizinho* — meta 1, recompensa 200
- **Conquistas** — 12 no total, 7 obtidas pelo usuário de demonstração. Mínimo necessário:
  `PRIMEIRA_COLETA`, `50_KG`, `OFENSIVA_10`, e `BAIRRO_CAMPEAO` deliberadamente **não
  obtida** (a interface mostra o cadeado).
- **Ranking** — por kg acumulado no mês, **restrito ao bairro do cidadão**. O usuário de
  demonstração é o 7º entre 310.

---

## 8. API

Todas as rotas sob `/api`. Autenticação por `Authorization: Bearer <jwt>`, exceto o login.
O papel no token determina o escopo dos dados — **um perfil nunca enxerga dados de outro**,
e isso é verificado no cenário C1.

```
POST   /api/auth/login                     → { token, papel, nome }
POST   /api/auth/registrar                 → cria cidadão

# cidadão
GET    /api/cidadao/painel                 → saldo, nível, ofensiva, missões, conquistas, ranking
POST   /api/cidadao/agendamentos           → { enderecoId, data, janela, materiais[] }
GET    /api/cidadao/agendamentos           → histórico e próximo agendamento
GET    /api/cidadao/recompensas            → catálogo com custo em pontos
POST   /api/cidadao/recompensas/{id}/resgatar

# cooperativa
POST   /api/cooperativa/rotas/gerar        → { data } ⇒ roteiriza os pendentes
GET    /api/cooperativa/rotas/hoje         → rota, paradas ordenadas, distância, geometria
POST   /api/cooperativa/paradas/{id}/coletar → { itens: [{ material, pesoKg }] }

# prefeitura
GET    /api/prefeitura/indicadores         → massa, cobertura, custo/t, cidadãos ativos
GET    /api/prefeitura/bairros             → massa e participação por bairro
GET    /api/prefeitura/cooperativas        → coletas e massa por cooperativa
GET    /api/prefeitura/relatorio/consema   → CSV de massa recuperada
```

---

## 9. Front-end — fidelidade visual

**O visual já está definido e aprovado.** O arquivo `EcoGestao_telas.html` (entregue junto)
contém as três telas completas em HTML e CSS, com a tipografia embutida. **Use-o como fonte
da verdade**: extraia as variáveis de cor, os tokens de espaçamento, os componentes
(cartões, barras de progresso, pílulas de XP, pinos do mapa) e a estrutura de cada tela.
Não redesenhe.

Paleta, já definida: `--mata:#14301F` · `--folha:#2F7A4F` · `--limao:#8CC63F` ·
`--papel:#F4F2E7` · `--carta:#FCFBF5` · `--terra:#C0683C`.
Tipografia: **Fraunces** (números e títulos) e **Hanken Grotesk** (interface).

**Três telas:**

1. **Cidadão** (mobile, 390 px) — anel de nível, ofensiva, missões com progresso,
   conquistas, ranking do bairro, botão de agendar.
2. **Cooperativa** (desktop) — mapa Leaflet com a rota do dia dos dois veículos, resumo
   (paradas, km, veículos), lista de paradas com peso estimado e ação de registrar coleta.
   No mockup o mapa é um SVG desenhado; **no MVP use Leaflet com tiles reais do
   OpenStreetMap** e desenhe a rota como polyline.
3. **Prefeitura** (desktop) — quatro indicadores, massa por bairro, cooperativas
   conveniadas, participação por bairro, botão de exportar o relatório CONSEMA.

---

## 10. Critérios de aceite — os seis cenários

São os cenários publicados no artigo. **Implemente cada um como teste de integração
automatizado**, além de executá-los manualmente na gravação.

| ID | Cenário | Saída verificável |
|---|---|---|
| **C1** | Cadastro e autenticação nos três perfis | Três tokens distintos; requisição de um perfil a dado de outro responde **403** |
| **C2** | Agendamento de coleta pelo cidadão | 120 agendamentos persistidos com materiais e janela; visíveis no perfil da cooperativa |
| **C3** | Geração de rota otimizada | Rota sequenciada sobre 40 pontos, **34,9 km**, todas as paradas cobertas |
| **C4** | Registro da coleta com peso por material | Coleta persistida com itens discriminados; evento `ColetaRegistrada` publicado |
| **C5** | Crédito de pontos e resgate | Pontos creditados **pelo consumo do evento de C4**, não por chamada direta; saldo bate com o cálculo; resgate registrado. **Reprocessar o mesmo evento não credita de novo** |
| **C6** | Consulta aos painéis nos três perfis | Cada painel reflete as coletas registradas, restrito ao escopo do seu perfil |

C5 é o cenário que sustenta a afirmação central da arquitetura no artigo: a pontuação é
**consequência automática de um evento operacional**, não uma ação deliberada do usuário.
Não implemente atalho chamando o serviço de gamificação direto do serviço de coleta.

---

## 11. Ordem de implementação

Construída por risco: o que pode dar errado e inviabilizar a gravação vem primeiro.

1. **Roteirização isolada**, com teste que fecha os 34,9 km sobre o JSON da base. Sem banco,
   sem web. É o maior risco técnico e o número que o artigo publica — se não fechar, nada
   mais importa.
2. Esqueleto Spring Boot + PostGIS + Flyway + carga da base sintética.
3. Cadastro e autenticação com os três papéis (C1).
4. Agendamento (C2) e geração da rota via API (C3).
5. Registro de coleta + publicação de evento (C4).
6. Consumidor de gamificação com idempotência (C5).
7. Agregações e painéis (C6).
8. Front-end, nesta ordem: **cooperativa → cidadão → prefeitura**. A cooperativa é a tela
   com o mapa, a que melhor demonstra o sistema em vídeo.
9. Dados de demonstração: um cidadão no estado exato dos mockups.

---

## 12. Fora de escopo — não construa

Cada item abaixo custa tempo e **não aparece na gravação**:

- Kafka, MongoDB, Redis, Keycloak (ver seção 2; Kafka só no Tier 2 opcional)
- Notificações por e-mail, push ou SMS
- Aplicativo móvel nativo — a tela do cidadão é web responsiva
- Recuperação de senha, verificação de e-mail, perfil editável
- Painel administrativo, CRUD de recompensas, gestão de usuários
- Testes de carga, métricas de desempenho, observabilidade
- CI/CD, deploy, HTTPS, domínio
- Internacionalização, tema claro/escuro, acessibilidade além do básico
- Paginação, filtros avançados, busca

---

## 13. Roteiro da gravação

Trinta a sessenta segundos, encaixados no slide "As telas" da apresentação. Um único fluxo,
sem cortes, que fecha o ciclo entre os três perfis:

1. **Cidadão** — agenda uma coleta, escolhendo materiais e janela. *(~8 s)*
2. **Cooperativa** — gera a rota do dia; o mapa desenha o percurso e aparecem 40 paradas e
   34,9 km. *(~12 s)*
3. **Cooperativa** — registra a coleta de uma parada com o peso por material. *(~10 s)*
4. **Cidadão** — o saldo subiu e a missão avançou, **sem nenhuma ação do usuário**. É o
   momento mais importante da gravação: mostra o evento propagando. *(~8 s)*
5. **Prefeitura** — o painel já contabiliza a massa recuperada. *(~8 s)*

Ensaie o caminho antes de gravar e deixe as três abas abertas e autenticadas. Se algo falhar
ao vivo, **não corrija na gravação** — pare e regrave.

---

## 14. Nota final ao agente de implementação

Se durante a construção você identificar que algum número desta spec não fecha com o
comportamento do código, **pare e reporte**, em vez de ajustar o número. Estes valores estão
publicados em um trabalho acadêmico já entregue; silenciosamente acomodá-los ao código
inverteria a relação entre o artigo e o artefato.
