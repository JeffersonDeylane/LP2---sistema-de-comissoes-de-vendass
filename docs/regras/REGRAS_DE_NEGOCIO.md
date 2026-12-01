# Regras de negócio de telecomunicações — RN01–RN11

Este é o estado atual das regras acordadas e da implementação. Evidências de
execução e pendências comerciais estão na [auditoria final](../AUDITORIA_FINAL.md)
e em [decisões comerciais pendentes](../DECISOES_COMERCIAIS_PENDENTES.md).

## RN01 — Aprovação de alterações em contratos

Contrato existente é identificado globalmente pelo número normalizado,
independentemente da empresa. Zeros à esquerda são preservados. Divergências
importadas não atualizam os dados automaticamente: Apoio/ADM decide, campo a
campo; rejeição preserva o valor atual. Conflitos de empresa, cliente ou
vínculo externo ambíguo ficam pendentes, sem associação automática.

**Estado no código:** Importação padronizada e analíticos RDT/VNA integrados à revisão persistida de cliente, atividade e estado explícito do item. Comissões identificadas por item também passam por revisão, com valor anterior, origem e decisão. Apoio ou ADM confirma, por arquivo exclusivo, o vínculo de origem, empresa, contrato e identificador externo com um item confirmado. A base mantém autoria e motivo, impede vínculos conflitantes e reutiliza o vínculo nas importações seguintes.

## RN02 — Perfis e permissões

Vendedor consulta seu escopo, sugere correções e pede reativação, mas não aprova nem reativa. Apoio revisa solicitações e pode reativar vendas. ADM tem acesso completo, gerencia usuários e gera relatórios gerais.

**Estado no código:** Perfis e escopo aplicados nos serviços ativos, com segregação de usuários e revisão de terceiros.

## RN03 — Contratos com múltiplos produtos

Um contrato reúne vários itens (por exemplo, VIRTUA, TV, CHIP, FONE ou Wi-Fi Mesh), cada qual com quantidade, estado e comissão próprios. Contagem de contratos não se confunde com contagem de itens.

**Estado no código:** Vínculos, quantidades, estados e valores calculados por item disponíveis. Vendas, contratos e itens têm contagens próprias.

## RN04 — Ciclo de vida de cada item

Estados: CADASTRADA, AGENDADA, INSTALADA e CANCELADA. Fluxo normal: CADASTRADA → AGENDADA → INSTALADA. Pode cancelar a partir de qualquer um dos três estados não cancelados; reativar retorna a CADASTRADA. Apoio/ADM reativa; Vendedor solicita.

**Estado no código:** A carga inicial exige uma fonte confiável com `STATUS` explícito e item confirmado, identificado por `ITEM_ID` ou vínculo externo conciliado. Em produção, a homologação depende da exportação oficial. Dados indiretos não viram estados. Para correção operacional, uma linha manual com evidência explícita segue a revisão, as transições normais e o registro de autor, arquivo e motivo. Vendas avulsas ficam fora do ciclo por item e da elegibilidade operacional.

## RN05 — Produto principal e status geral

O principal é escolhido por prioridade VIRTUA > TV > CHIP > FONE, e seu estado define o estado geral do contrato. Entre itens da mesma prioridade, o menor `ITEM_ID` define o principal. Quando não há nenhum dos quatro produtos, o adicional com menor `ITEM_ID` é o principal.

**Estado no código:** Prioridade aplicada, desempate pelo menor `ITEM_ID` e estado geral derivado do principal, inclusive em contratos somente com adicionais.

## RN06 — Comissões dos vendedores

Os valores importados são comissões, não preços ao cliente, e devem ficar separados do cálculo. Regras fornecidas: VIRTUA 600MB = R$ 79,90 (comum) ou R$ 99,90 (SOLAR); CHIP tem valor fixo por plano/modalidade; FONE = R$ 35,00; TV = R$ 89,00 isolada ou com CHIP sem VIRTUA, R$ 119,00 com VIRTUA e R$ 139,00 com VIRTUA e outro produto; Wi-Fi Mesh = R$ 15,00 por unidade; Mudança de Tecnologia = R$ 5,00 por operação. Divergências passam por RN01. Tabela completa de planos, vigência e combos — incluindo TV com FONE — ainda depende de confirmação.

**Estado no código:** Estratégias por plano, combo, quantidade e operação consultam `TABELA_COMISSOES` na data da venda, com vigência e sem sobreposição. A tabela padrão contém só os valores confirmados. Os planos e combos indefinidos ficam sem comissão até o ADM cadastrá-los. A comissão aprovada na revisão prevalece sobre a calculada.

## RN07 — Confirmação humana de conflitos comerciais

Conflitos comerciais são apresentados ao Apoio ou Administrador apenas para
aprovação ou recusa por campo dentro das regras vigentes. Não existe exceção
comercial: a confirmação não ignora autenticação, escopo ou invariantes.

**Estado no código:** Revisão exige decisão explícita e motivo. P2-02 confirma que nenhuma exceção comercial será autorizada: Apoio/ADM revisam pedidos normais por campo, mas não podem liberar origem inválida, vínculo ambíguo ou transição que viole invariantes. Motivo e histórico são obrigatórios.

## RN08 — Histórico obrigatório

Alterações em contratos/itens, cancelamentos em cascata e reativações registram responsável, perfil, data/hora, campo, valores anterior/novo, motivo e autorizações aplicáveis. O histórico é preservado.

**Estado no código:** Histórico persistido de cadastros importados, transições, decisões e Mudanças de Tecnologia. O ADM fecha a apuração e a fotografia preserva responsável, perfil, data, período e itens.

## RN09 — Mudança de tecnologia separada de venda

Mudança de Tecnologia gera comissão de R$ 5,00 por operação, não aumenta o número de vendas comerciais e aparece separadamente nos relatórios.

**Estado no código:** Mudança de Tecnologia tem persistência e relatório separados com R$ 5,00 por operação.

## RN10 — Elegibilidade para pagamento

Comissão comercial exige principal e próprio item instalados; cadastrada, agendada ou cancelada não é elegível. Mudança de Tecnologia é elegível desde CADASTRADA e deixa de ser se cancelada. Vendedor registra pagamentos no próprio escopo; Apoio/ADM registram para a equipe. Pagamento integral por comissão, sem duplicidade. Cancelamento preserva pagamentos anteriores; somente ADM autoriza estorno integral, com motivo e registro vinculado ao original. Comissão calculada, elegibilidade, apuração e pagamento são valores distintos.

**Estado no código:** Comissão calculada, aprovada, elegibilidade, fotografia de
apuração e pagamento são distintos. Para pagamento comercial, principal e
próprio item precisam estar instalados; Mudança de Tecnologia é elegível desde
CADASTRADA até ser cancelada. Vendedor atua no próprio escopo; Apoio/ADM podem
registrar para a equipe. Pagamento é integral e não duplicado. Cancelamento
preserva o pagamento; estorno integral exige ADM e motivo e mantém o original.
Apuração fechada é imutável e não equivale a pagamento. Revisão de comissão
pendente bloqueia o fechamento, conforme DC07; pagamento usa a aprovação
vigente, se houver, ou a comissão calculada elegível, conforme DC09.

## RN11 — reativação em cascata

Reativar a origem do produto restaura somente os itens daquele grupo ainda
cancelados por aquela origem, para CADASTRADA. Apoio/ADM executa; alterações
concorrentes posteriores não devem ser desfeitas. Somente a raiz altera os
outros produtos, sem reativar itens que já estavam cancelados antes do grupo.

## recomendação do professor

Vendedor venda: mostrar os produtos que tem para vender. Quando cadastrar um cliente, colocar os produtos com mais vendas na a faixa etária dele, criar uma classe nova para isso. Dividir por idades e somar o os tipos de produto.
(regra de sempre quando registrar. mostrar recomendação) 

fazer o registro de alteração do jeito que faby falou

