# Dicionário de dados

## Leituras

| Campo | Tipo | Significado e validação |
|---|---|---|
| `id` | `Long` | Identificador da leitura no banco. |
| `maquina_id` | `Long` | Máquina de origem; deve existir antes da importação. |
| `inicio_intervalo` | data/hora ISO-8601 | Início do intervalo de produção; deve anteceder o fim. |
| `fim_intervalo` | data/hora ISO-8601 | Fim do intervalo de produção. |
| `quantidade` | `BigDecimal` | Produção no intervalo; não pode ser negativa. |
| `unidade` | texto | Unidade da quantidade, como `peças/min`; obrigatória. |
| `chave_evento` | texto, até 64 caracteres | Identificador de origem usado para impedir duplicação; gerado se ausente. |
| `criado_em` | data/hora | Momento em que a API registrou a leitura. |
| `responsavel_edicao_id` | `Long`, opcional | Trabalhador que realizou uma edição manual. |

O CSV de importação exige `maquina_id`, `inicio_intervalo`, `fim_intervalo`,
`quantidade` e `unidade`; `chave_evento` é opcional. Colunas adicionais são
aceitas. Cada registro inválido é apresentado com seu número e motivo.

## Máquinas

| Campo | Tipo | Significado |
|---|---|---|
| `id` | `Long` | Identificador da máquina. |
| `nome` | texto | Nome operacional, obrigatório. |
| `unidade` | texto | Unidade de produção, obrigatória. |
| `limite_min` | `BigDecimal` | Produção mínima esperada, maior que zero. |
| `intervalo_seg` | `BigDecimal` | Intervalo de produção em segundos, no mínimo um segundo. |
| `limite_superproducao` | `BigDecimal`, opcional | Limite máximo que dispara alerta quando ultrapassado. |
| `manutencao_programada_em` | data, opcional | Data local prevista para manutenção. |
| `antecedencia_manutencao_dias` | inteiro | Dias de antecedência para o alerta de manutenção. |

## Alertas

Um alerta referencia uma máquina e uma regra (`LIMITE_MINIMO`,
`AUSENCIA_DADOS`, `MANUTENCAO_PROGRAMADA` ou `SUPERPRODUCAO`). Seu estado é
`ABERTO`, `RECONHECIDO`, `EM_MANUTENCAO` ou `RESOLVIDO`. Ações manuais registram
o trabalhador responsável e, quando aplicável, observações.

## Configurações

O arquivo binário guarda a janela de indicadores, o limite de ausência, e por
máquina o ID, nome, unidade, limite mínimo, intervalo e limite de
superprodução. Ele possui assinatura e versão; a versão atual é 2 e a leitura
da versão 1 é mantida por compatibilidade.

## Convenção temporal

Os valores de domínio usam `LocalDateTime` e são interpretados no fuso
`America/Sao_Paulo`. O importador também aceita timestamps ISO-8601 com offset
ou `Z` e os normaliza para esse fuso. Timestamps locais sem offset no CSV e na
API seguem a mesma convenção. A precisão preservada é a fornecida no valor de
entrada; a simulação gera horários com precisão de segundos.
