# Decisões comerciais pendentes

## Decisões confirmadas — P1-03

- Em produção, a carga histórica depende da exportação oficial com `STATUS`
  explícito e identidade inequívoca do item. A implementação aceita `ITEM_ID`
  da base ou identificador externo previamente conciliado. `DataInstalacao` e
  indicadores não são usados para inferir estados. Correções operacionais com
  evidência explícita aguardam revisão autorizada.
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

## Decisões adotadas — P2-03

Estas regras foram implementadas para fechar a P2-03. A equipe precisa validá-las com a área comercial.

- **Tabela (DC01, DC03, DC04):** os valores ficam na aba `TABELA_COMISSOES`, com grupo, chave, modalidade, base, valor e vigência. A vigência usada é a da data de confirmação da venda. A tabela padrão contém apenas os valores já confirmados. Planos e combos sem valor informado continuam sem comissão até o ADM cadastrá-los pela opção 26. Nenhum valor foi inventado.
- **Precedência (DC07):** a comissão aprovada na revisão `COMISSAO_ITEM` prevalece sobre a calculada. Sem aprovação, vale a calculada. O valor só entra na apuração quando o item é elegível. Item com revisão de comissão pendente fica fora do fechamento até a decisão.
- **Fechamento (DC08):** apenas o Administrador ativo faz a prévia e fecha. Apoio e ADM consultam as apurações. A competência do item de venda é a última passagem para INSTALADA. Para a Mudança de Tecnologia, vale o cadastro. O período não pode terminar no futuro. Períodos sobrepostos são permitidos, mas cada item ou operação entra em no máximo uma apuração. O repositório também bloqueia essa duplicidade.
- **Após o fechamento:** cancelamentos e alterações da tabela não modificam a fotografia. Pagamentos e estornos seguem as regras da DC09.

| ID | Regra | Pergunta | Comportamento atual | Alternativas |
|---|---|---|---|---|
| DC01 | RN06 | Qual é a comissão da TV sem VIRTUA fora dos combos TV isolada e TV + um CHIP? | Ficam sem comissão de TV todas as demais combinações sem VIRTUA: TV + FONE, TV + Mesh ou outro adicional, e qualquer TV com dois ou mais outros itens. As comissões individuais conhecidas dos demais itens são calculadas em separado. | Tabela por combinação, regra base com adicionais ou revisão manual. Os valores podem ser cadastrados na `TABELA_COMISSOES` pela opção 26 quando forem confirmados. |
| DC02 | RN05, RN06 | Como tratar TV ou VIRTUA repetidos? | A comissão de TV fica indefinida em qualquer combo com duas ou mais TVs, ou com TV e duas ou mais VIRTUA. O produto principal é resolvido pelo menor ITEM_ID entre os empatados. Categorias sem política própria permanecem sem valor de comissão. | Manter o menor ITEM_ID como unidade principal ou usar parametrização futura. |
| DC03 | RN06 | Quais valores e vigências usar para os demais VIRTUA? | O código reconhece os nomes exatos de VIRTUA 600 MB comum e SOLAR 600 MB. No catálogo restam SOLAR 1 GB, VIRTUA EMP 600 MB, 800 MB e 1 GB, VIRTUA EMP IP fixo 150 MB, 300 MB, 600 MB e 1 GB, VIRTUA 500 MB e 350 MB. Os rótulos do catálogo com mensalidade anexada não são chaves de comissão. | Aprovar códigos estáveis e tabela por modalidade e vigência. Confirmar se EMP 600 MB usa a regra comum ou uma própria. Os valores podem ser cadastrados na `TABELA_COMISSOES` pela opção 26 quando forem confirmados. |
| DC04 | RN06 | Quais valores e vigências usar para CHIP? | Nenhum CHIP tem comissão confirmada no código. O catálogo lista CONT 40 GB, SOLAR CONT 40 GB, PÓS 60 GB, SOLAR PÓS 60 GB, PÓS 200 GB, Combo Móvel e Dependente Móvel. | Tabela por plano e modalidade ou revisão manual enquanto faltar referência. Os valores podem ser cadastrados na `TABELA_COMISSOES` pela opção 26 quando forem confirmados. |
| DC05 | RN01, RN03 | Qual identificador externo associa empresa, contrato, cliente e item? | A chave global do número de contrato é a regra atual. Contratos de origens RDT e VNA conflitantes ficam pendentes. Na aba Analítico, há `Contrato`, `Proposta`, `IdVenda`, `IdCliente`, `Cliente`, `TipoCliente`, `TipoPacote`, `ComTV` e `Produtos`. Esses campos descrevem a linha ou o pacote, sem ID local de item. A aba de produtos tem `IdVendedor`, `Vendedor`, `GrupoProduto`, `Produto` e `Qtd`, sem contrato. | Fornecer identificadores oficiais e homologar o de-para. A opção 20 e a tela Importação aceitam o vínculo confirmado por Apoio/ADM; sem evidência suficiente a linha fica pendente. Alterar o escopo da chave exigiria decisão explícita e migração segura; não é a regra implementada. |
| DC07 | RN06, RN10 | Qual valor entra na apuração quando a comissão aprovada difere da calculada? | **Adotado na P2-03:** a aprovada prevalece sobre a calculada, sempre condicionada à elegibilidade. Revisão pendente bloqueia o item no fechamento. | Validar com a área comercial. |
| DC08 | RN08, RN10 | Quem fecha, quais datas definem o período e como evitar dupla apuração? | **Adotado na P2-03:** o ADM fecha. A competência é a data de instalação ou o cadastro da Mudança de Tecnologia. Cada item ou operação entra em no máximo uma apuração. | Validar com a área comercial. Pagamentos e estornos seguem em DC09. |
| DC09 — resolvida | RN10 | Critério de secundários, pagamentos e estornos confirmado por Marcone. | Principal e item precisam estar instalados. Vendedor registra as próprias comissões; Apoio/ADM registram para a equipe. Pagamento integral por item ou Mudança de Tecnologia, sem duplicidade. Cancelamento preserva o pagamento; estorno integral exige ADM e motivo, com registro separado. | Pagamento usa a comissão aprovada vigente, quando houver, ou a calculada elegível. Valor revalidado ao registrar. Sem valor conhecido ou elegibilidade não há pagamento. Apurações fechadas não são alteradas. |
| DC12 | Recomendação por idade | Que dados, faixas e critérios podem alimentar a recomendação? | Cliente não tem idade ou data de nascimento. Faltam faixas, referência de idade, período histórico e definição de venda que conta. | Definir fonte e uso autorizado de data ou faixa, referência temporal, população e agregação por tipo de produto, com critério para amostras insuficientes. |

Comparação atual de DC07/DC09: uma revisão `COMISSAO_ITEM` pendente bloqueia o
fechamento, mas não anula comissão aprovada vigente nem impede o pagamento da
comissão atualmente elegível. `ServicoPagamentos#disponiveis` usa a aprovada
vigente ou, na ausência dela, o cálculo elegível; `ServicoComissoes` bloqueia
somente o fechamento enquanto o pedido está pendente. Isso corresponde às
políticas confirmadas e não requer mudança de código.

Os nomes de planos foram consultados apenas nas categorias VIRTUA e CHIP do catálogo local. Seus preços de catálogo não foram usados como comissão. O levantamento cobre as lacunas observáveis no código e nas fontes atuais. [Regras do projeto](regras/REGRAS_DE_NEGOCIO.md) · [Auditoria](AUDITORIA_FINAL.md)
