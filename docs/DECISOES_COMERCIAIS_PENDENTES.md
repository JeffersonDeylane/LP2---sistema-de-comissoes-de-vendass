# Decisões comerciais pendentes

## Decisões confirmadas — P1-03

- Estado histórico só é carregado de exportação oficial que contenha `ITEM_ID`
  da base e `STATUS` explícito. Campos como `DataInstalacao` e indicadores não
  são equivalentes a estados internos e não serão usados para inferi-los.
- Vendas avulsas ficam fora do ciclo por item, histórico, cancelamento,
  reativação e elegibilidade operacional; mantêm apenas o ciclo da venda.

## Decisões confirmadas — P2-02

- **RN07: nenhuma exceção comercial será autorizada.** Não existe catálogo,
  perfil ou evidência externa capaz de liberar uma operação que viole uma
  invariante comercial.
- A revisão normal continua disponível como aprovação ou recusa por campo,
  exigindo conta ativa, perfil Apoio ou Administrador, solicitação de outro
  usuário, motivo obrigatório e revalidação dos valores vigentes.
- Conflitos de origem, vínculo ambíguo, mudanças concorrentes, transições
  inválidas e dependências entre campos continuam bloqueados. Eles devem ser
  corrigidos na origem e submetidos novamente à revisão como pedido normal.
- A decisão registrada não autoriza qualquer ressalva informal. Nenhum revisor
  pode aprovar uma exceção fora dos campos e fluxos já implementados.
- Evidência obrigatória da revisão: identificador do pedido, solicitante,
  perfil, campo, valores anterior/proposto, revisor, data/hora, resultado e
  motivo. Esses dados já são persistidos no histórico de solicitações.

| ID | Regra | Pergunta | Comportamento atual | Alternativas |
|---|---|---|---|---|
| DC01 | RN06 | Qual é a comissão da TV sem VIRTUA fora dos combos TV isolada e TV + um CHIP? | Ficam sem comissão de TV todas as demais combinações sem VIRTUA: TV + FONE, TV + Mesh ou outro adicional, e qualquer TV com dois ou mais outros itens. As comissões individuais conhecidas dos demais itens são calculadas em separado. | Tabela por combinação, regra base com adicionais ou revisão manual. |
| DC02 | RN05, RN06 | Como tratar TV ou VIRTUA repetidos? | A comissão de TV fica indefinida em qualquer combo com duas ou mais TVs, ou com TV e duas ou mais VIRTUA. O produto principal é resolvido pelo menor ITEM_ID entre os empatados. Categorias sem política própria permanecem sem valor de comissão. | Manter o menor ITEM_ID como unidade principal ou usar parametrização futura. |
| DC03 | RN06 | Quais valores e vigências usar para os demais VIRTUA? | O código reconhece os nomes exatos de VIRTUA 600 MB comum e SOLAR 600 MB. No catálogo restam SOLAR 1 GB, VIRTUA EMP 600 MB, 800 MB e 1 GB, VIRTUA EMP IP fixo 150 MB, 300 MB, 600 MB e 1 GB, VIRTUA 500 MB e 350 MB. Os rótulos do catálogo com mensalidade anexada não são chaves de comissão. | Aprovar códigos estáveis e tabela por modalidade e vigência. Confirmar se EMP 600 MB usa a regra comum ou uma própria. |
| DC04 | RN06 | Quais valores e vigências usar para CHIP? | Nenhum CHIP tem comissão confirmada no código. O catálogo lista CONT 40 GB, SOLAR CONT 40 GB, PÓS 60 GB, SOLAR PÓS 60 GB, PÓS 200 GB, Combo Móvel e Dependente Móvel. | Tabela por plano e modalidade ou revisão manual enquanto faltar referência. |
| DC05 | RN01, RN03 | Qual chave e identificador externo usar para associar empresa, contrato, cliente e item? | A chave é global. Contratos de origens RDT e VNA conflitantes ficam pendentes. Na aba Analítico, há `Contrato`, `Proposta`, `IdVenda`, `IdCliente`, `Cliente`, `TipoCliente`, `TipoPacote`, `ComTV` e `Produtos`. Esses campos descrevem a linha ou o pacote, sem ID local de item. A aba de produtos tem `IdVendedor`, `Vendedor`, `GrupoProduto`, `Produto` e `Qtd`, sem contrato. | Confirmar contrato global ou adotar empresa + número após migração. Fornecer de-para de cliente e item, ou manter curadoria manual. |
| DC07 | RN06, RN10 | Qual valor entra na apuração quando a comissão aprovada difere da calculada? | Revisão conserva importada e aprovada em separado. O cálculo e a elegibilidade seguem as políticas existentes. `Valor` do analítico externo só gera proposta com item inequívoco. A fotografia aceita valores preparados pelo processo de fechamento. | Definir precedência por tipo de operação, aprovação para cada diferença ou bloqueio até conciliação. |
| DC08 | RN08, RN10 | Quem fecha, quais datas definem o período e como evitar dupla apuração? | O repositório preserva uma fotografia imutável por ID, com período, responsável e itens. Ainda não há comando para selecionar elegíveis e fechar operacionalmente. | Definir perfis, data de competência, inclusão de ajustes e política para períodos sobrepostos e reprocessamento. |
| DC09 — resolvida | RN10 | Critério de secundários, pagamentos e estornos confirmado por Marcone. | Principal e item precisam estar instalados. Vendedor registra as próprias comissões; Apoio/ADM registram para a equipe. Pagamento integral por item ou Mudança de Tecnologia, sem duplicidade. Cancelamento preserva o pagamento; estorno integral exige ADM e motivo, com registro separado. | Pagamento usa a comissão aprovada vigente, quando houver, ou a calculada elegível. Valor revalidado ao registrar. Sem valor conhecido ou elegibilidade não há pagamento. Apurações fechadas não são alteradas. |
| DC12 | Recomendação por idade | Que dados, faixas e critérios podem alimentar a recomendação? | Cliente não tem idade ou data de nascimento. Faltam faixas, referência de idade, período histórico e definição de venda que conta. | Definir fonte e uso autorizado de data ou faixa, referência temporal, população e agregação por tipo de produto, com critério para amostras insuficientes. |

Os nomes de planos foram consultados apenas nas categorias VIRTUA e CHIP do catálogo local. Seus preços de catálogo não foram usados como comissão. O levantamento cobre as lacunas observáveis no código e nas fontes atuais. [Regras do projeto](regras/REGRAS_DE_NEGOCIO.md) · [Auditoria](AUDITORIA_FINAL.md)
