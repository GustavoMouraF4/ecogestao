# EcoGestão — MVP

MVP executável do EcoGestão, especificado em [docs/SPEC.md](docs/SPEC.md). É um monolito modular
(Spring Boot 3.5, Java 21, PostgreSQL 16 + PostGIS) com front-end React + TypeScript + Leaflet. Ele roda
os seis cenários de prova de conceito do artigo e reproduz o Quadro 7.

## Como rodar

Pré-requisitos: Java 21, Maven, Node 20+ e Docker.

```bash
# 1. banco (PostGIS) — porta 5433 no host
docker compose up -d --wait

# 2. back-end com a carga de demonstração — porta 8081
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo

# 3. front-end — http://localhost:5173 (o Vite repassa /api para a 8081)
cd frontend
npm install
npm run dev
```

As portas fogem das padrão (5432 e 8080) porque, nesta máquina, já há um PostgreSQL e um Apache
ocupando essas portas. Para trocá-las, use as variáveis `ECOGESTAO_DB_URL` e `ECOGESTAO_PORTA`, e ajuste o proxy
em `frontend/vite.config.ts`.

**Contas de demonstração** (senha `eco123`; a tela de login tem atalhos para elas):

| Perfil | E-mail |
|---|---|
| Cidadão | `cidadao@ecogestao.dev` |
| Cooperativa | `cooperativa@ecogestao.dev` |
| Prefeitura | `prefeitura@ecogestao.dev` |

A sessão fica em `sessionStorage`. Assim, cada aba do navegador mantém um perfil diferente, e os três
podem ficar autenticados ao mesmo tempo.

## Gravação (SPEC, seção 13)

A carga cria os 40 agendamentos da base sintética **para o dia em que o back-end sobe pela primeira vez**.
Para cada ensaio ou gravação, zere o banco antes:

```bash
docker compose down -v && docker compose up -d --wait   # depois suba o back-end de novo
```

Abra três abas, uma por perfil, e siga o roteiro:

1. **Cidadão** (`/cidadao`): *Agendar coleta*, escolher dia, janela e materiais, e confirmar.
2. **Cooperativa** (`/cooperativa`): *Gerar rota do dia*. O mapa desenha os dois percursos, e o resumo
   mostra 40 paradas e **34,9 km**.
3. **Cooperativa**: aba *Veículo 2*, parada 1 (**Rua Tiradentes, 866**, que é a casa do cidadão de
   demonstração). Clicar em *Registrar*, conferir os pesos e confirmar.
4. **Cidadão**: em até 3 s, e sem nenhum clique, aparece "+272 pontos". O saldo vai de 1.240 para
   1.512, o nível vai de 3 para 4 e a missão "Entregar 10 kg" é concluída.
5. **Prefeitura** (`/prefeitura`): o cartão de massa mostra "+8,2 kg hoje · 1 coleta".

Os números do passo 4 valem para os pesos sugeridos (8,2 kg no total). Com outros pesos, o valor muda.

## Testes

```bash
cd backend
mvn test     # Quadro 7 (sem banco) + verificação de modularidade (Spring Modulith)
mvn verify   # + cenários C1–C6 de ponta a ponta, com PostGIS via Testcontainers (exige Docker)
```

- `RoteirizacaoQuadro7Test` confere 79,1 / 60,7 / 34,9 km, a partição em 13 + 27 paradas e as reduções de
  55,8 % e 42,5 %.
- `ModularidadeTest` falha se um módulo usar um tipo interno de outro ou se houver dependência
  cíclica. Também gera diagramas dos módulos em `backend/target/spring-modulith-docs`.
- `CenariosIT` executa C1 → C6 encadeados, como no artigo: a coleta de C4 é a que credita os pontos de C5
  e aparece nos painéis de C6. O C5 republica o mesmo evento e verifica que o saldo não muda.

## Arquitetura

```
backend/src/main/java/br/unisinos/ecogestao/
  shared/        contrato de eventos, EventPublisher (in-process), JWT e papéis, erros
  cadastro/      usuários, endereços (GEOGRAPHY), autenticação — porta pública UsuarioQuery
  agendamento/   solicitações do cidadão
  rotas/         fila de pendentes, roteirização, rota do dia — porta pública ParadaQuery
  coleta/        registro de coleta com peso por material
  gamificacao/   pontos, nível, ofensiva, missões, conquistas, ranking, recompensas
  indicadores/   agregações e painel da prefeitura, CSV CONSEMA
```

| Evento | Publicado por | Consumido por |
|---|---|---|
| `AgendamentoCriado` | agendamento | rotas (fila de pendentes da data) |
| `RotaGerada` | rotas | agendamento (ROTEIRIZADO), indicadores (km rodados) |
| `ColetaRegistrada` | coleta | gamificação, indicadores, agendamento (ATENDIDO), rotas (parada COLETADO) |
| `PontosCreditados` | gamificação | indicadores (cidadãos ativos) |

Os consumidores usam `@TransactionalEventListener`: o evento só é entregue depois que a transação do
produtor confirma. Os consumidores de gamificação e de indicadores gravam o `eventoId` numa tabela de
controle, na mesma transação do efeito, e por isso reprocessar o mesmo evento não tem efeito.

## Divergências e decisões (registro honesto)

Além das divergências assumidas na seção 2 da SPEC (monolito modular no lugar de microsserviços, publisher
in-process no lugar do Kafka, PostgreSQL no lugar do MongoDB, JWT próprio no lugar do Keycloak, cache em
memória no lugar do Redis):

1. **Base sintética e ordem de agendamento.** No `ecogestao_base_sintetica.json` original, os `id` dos
   pontos estavam numerados na ordem da rota otimizada. Usá-los como "ordem de agendamento" dava
   **40,1 km**, e não os 79,1 km do Quadro 7. A ordem original é recuperável sem ambiguidade: cada ponto
   do JSON casa, por coordenada e bairro, com exatamente um ponto gerado por
   `docs/simulacao_roteirizacao.py`. Foi acrescentado o campo `ordem_agendamento` (1..40) com essa ordem,
   **sem alterar lat/lon**. A carga cria os agendamentos nessa ordem, e o resultado fecha 79,1 / 60,7 / 34,9 km.
2. **Gerador aleatório.** A partição k-means depende de `random.Random(20260101).sample(...)` do Python. Para
   que a semente fixa sorteie os mesmos centroides, o MVP reimplementa o Mersenne Twister e o `sample` do
   CPython (`rotas/roteirizacao/PythonRandom.java`), validado contra valores gerados pelo próprio Python.
3. **Geometria da rota.** O mapa desenha segmentos retos entre as paradas, sobre tiles reais do OpenStreetMap,
   porque o MVP não usa serviço de roteamento viário. A distância exibida é a do algoritmo: haversine × 1,30
   (fator de circuidade).
4. **Tabelas além da seção 5** (marcadas com `(+)` em `V1__schema.sql`): são projeções e controles internos
   de cada módulo, como a fila de rotas, o ranking mensal, as agregações por material e por dia e as
   tabelas de idempotência. Também há a coluna `peso_estimado_kg` em `agendamento`, usada na lista de
   paradas da cooperativa.
5. **Histórico sintético da prefeitura.** O profile `demo` carrega seis meses de histórico **sintético** nos
   indicadores (38,4 t no mês e custo/t de R$ 556 a R$ 412), nos valores dos mockups, para que o painel
   tenha contexto. Não são dados medidos. As coletas registradas no sistema somam-se a esse histórico
   pelos eventos; o "+X kg hoje" mostra só o que foi registrado de fato.
6. **Custo por tonelada** = km rodados × R$ 6,50 ÷ toneladas. O R$ 6,50/km é um parâmetro de referência
   (`ecogestao.indicadores.custo-km-reais`), não medido, e a tela informa isso.
7. **Cobertura.** O painel calcula a cobertura a partir dos dados: 63 %, ponderada pelos domicílios dos três
   bairros (72 %, 64 % e 51 %). O mockup mostrava 68 %, valor que não é coerente com os percentuais por
   bairro do próprio mockup.
8. **Estado do cidadão de demonstração.** O cidadão começa com 1.240 pontos, nível 3, ofensiva de 12 dias,
   7 de 12 conquistas, missões em 3/3 · 7,2/10 kg · 0/1 e 7º lugar entre 310 no Centro. Os 1.240 pontos são
   coerentes com a regra: 10 × 84 kg + 40 × 5 coletas + 2 missões de 100. O mockup desenhava o anel de nível
   em 74 %; o MVP mostra o progresso real, 48 % do nível 3.
9. **Conquista "Bairro campeão".** Depende do fechamento do mês, que não é executado no MVP. Fica
   bloqueada, como pede a SPEC.
10. **Parceiros das recompensas.** São ilustrativos e estão marcados como "(exemplo)": nenhum convênio real
    é afirmado.
11. **Desempenho.** Nenhuma métrica de latência, cache ou vazão é medida ou exibida (regra de honestidade
    da SPEC).
