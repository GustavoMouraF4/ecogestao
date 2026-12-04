-- Catálogo fixo da gamificação: 12 conquistas (SPEC, seção 7) e recompensas de parceiros.
-- Os parceiros são ilustrativos (protótipo): nenhum convênio real é afirmado.

INSERT INTO conquista (codigo, titulo, descricao, ordem) VALUES
    ('PRIMEIRA_COLETA',  'Primeira coleta',    'Teve a primeira coleta registrada pela cooperativa.',      1),
    ('50_KG',            '50 kg desviados',    'Acumulou 50 kg de recicláveis entregues.',                  2),
    ('OFENSIVA_10',      'Ofensiva de 10',     'Manteve 10 dias seguidos de atividade.',                    3),
    ('BAIRRO_CAMPEAO',   'Bairro campeão',     'Terminou o mês em 1º lugar no ranking do bairro.',          4),
    ('CINCO_COLETAS',    'Cinco coletas',      'Teve 5 coletas registradas.',                               5),
    ('OFENSIVA_7',       'Ofensiva de 7',      'Manteve 7 dias seguidos de atividade.',                     6),
    ('QUATRO_MATERIAIS', 'Separação completa', 'Entregou 4 tipos diferentes de material.',                  7),
    ('PRIMEIRA_MISSAO',  'Primeira missão',    'Concluiu a primeira missão semanal.',                       8),
    ('DEZ_COLETAS',      'Dez coletas',        'Teve 10 coletas registradas.',                              9),
    ('100_KG',           '100 kg desviados',   'Acumulou 100 kg de recicláveis entregues.',                10),
    ('OFENSIVA_30',      'Ofensiva de 30',     'Manteve 30 dias seguidos de atividade.',                   11),
    ('PRIMEIRO_RESGATE', 'Primeiro resgate',   'Trocou pontos por uma recompensa pela primeira vez.',      12);

INSERT INTO recompensa (titulo, descricao, custo_pontos, parceiro, ativo) VALUES
    ('Muda de árvore nativa',    'Retire uma muda de ipê ou araçá no viveiro parceiro.',      300, 'Viveiro parceiro (exemplo)',  TRUE),
    ('Passagem de ônibus',       'Crédito de uma passagem no cartão de transporte urbano.',   450, 'Transporte urbano (exemplo)', TRUE),
    ('Desconto de 10% na feira', 'Cupom de desconto na feira ecológica do sábado.',          600, 'Feira ecológica (exemplo)',   TRUE),
    ('Ingresso cultural',        'Entrada gratuita em um equipamento cultural parceiro.',     900, 'Espaço cultural (exemplo)',   TRUE);
