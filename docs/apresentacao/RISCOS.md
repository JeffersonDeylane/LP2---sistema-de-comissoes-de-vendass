# Cinco situações de risco para explicar

Base: seção de riscos do README atual e exigência das páginas 3 e 6 do PDF.
Cada integrante deve conseguir relacionar o caso ao método real e dizer qual
proteção existe e qual melhoria ainda não foi implementada.

## 1. Vendedor tenta revisar a própria solicitação

- Situação: demo.vendedor pede uma alteração ou reativação e tenta executar a revisão.
- Problema: confiar somente no menu permitiria uma chamada direta ao serviço sem permissão.
- Impacto: uma pessoa aplicaria sua própria alteração e poderia modificar contrato fora de seu escopo.
- Mitigação existente: ServicoImportacao.revisar revalida conta, perfil e autoria;
  ServicoCancelamento revalida o responsável antes de gravar.
- Classes: ServicoAutorizacao, ServicoImportacao, ServicoCancelamento e Usuario.
- Evidência: pedido criado por vendedor e decidido por Apoio; teste que impede decisão própria.

## 2. Valor legado inválido vira zero

- Situação: o analítico traz `1.234,56` ou texto no campo Valor.
- Problema: TabelaDados.numero pode falhar na conversão e devolver zero.
- Impacto: GeradorRelatorios apresenta um total menor, sem distinguir ausência de valor de erro.
- Mitigação proposta: validar o formato monetário por origem e recusar ou identificar
  a linha inválida antes de somar. BigDecimal já é usado no domínio comercial,
  mas isso não corrige automaticamente a conversão do processamento legado.
- Classes: TabelaDados, GeradorRelatorios e PlanilhasIO.
- Evidência: abrir TabelaDados.numero e apontar o retorno em caso de conversão inválida.

## 3. Arquivo VNA é interpretado como RDT

- Situação: alguém renomeia a planilha VNA e retira a indicação de origem do nome.
- Problema: a classificação do processamento pode assumir RDT e aplicar filtros do parceiro errado.
- Impacto: vendas podem ser atribuídas incorretamente ou excluídas do relatório.
- Mitigação: a conciliação comercial já informa conflitos de origem e vínculos;
  conferir a origem do lote antes de aplicar o processamento legado e explicitar a
  classificação continua sendo necessário.
- Classes: ProcessadorPlanilhas, TratadorAnalitico e ComplementadorClaro.
- Evidência: explicar a separação entre a opção 3 e a importação comercial da opção 20.

## 4. Reprocessamento substitui um resultado anterior

- Situação: a opção 3 é executada duas vezes para a mesma empresa e data.
- Problema: a pasta de saída é limpa e os nomes dos analíticos são reutilizados.
- Impacto: o relatório anterior pode ser perdido. Troca atômica não é histórico de versões.
- Mitigação: fazer cópias identificadas por execução e definir retenção dos resultados.
  O ensaio já usa uma pasta nova a cada preparação e preserva as execuções anteriores.
- Classes: ProcessadorPlanilhas e PlanilhasIO.
- Evidência: mostrar que a execução trabalha dentro de apresentacao-local/execucoes,
  além dos testes da P3-03 para preservar a base comercial quando uma gravação falha.

## 5. Base complementar não tem uma coluna necessária

- Situação: uma aba de claro.xlsx chega sem a coluna de parceiro ou código usada pelo filtro.
- Problema: selecionarColunas pode preencher a coluna ausente com null e reduzir a efetividade dos filtros.
- Impacto: um resultado pode parecer completo, embora o recorte por parceiro não tenha sido respeitado.
- Mitigação proposta: validar o esquema obrigatório de cada aba, interromper ou
  sinalizar o lote incompleto e levar o aviso ao resultado final. Não afirmar que
  todos os layouts reais já foram homologados.
- Classes: ComplementadorClaro, TabelaDados e CruzadorContratos.
- Evidência: abrir os métodos de seleção e complementação; distinguir os testes fictícios da validação de arquivos reais.
