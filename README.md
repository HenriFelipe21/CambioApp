# CambioApp — Sistema de Câmbio Financeiro

O CambioApp é um sistema de gerenciamento financeiro de moedas variadas. Focado em transferências internacionais, conversão cambial em tempo real e administração de fundos. O sistema permite cadastrar contas fiduciárias e de criptoativos, realizar depósitos, saques, transferências internacionais com conversão em tempo real, aplicar rendimentos, simular cotações e exportar extratos em arquivo `.txt`.

## Sumário

* [Como Compilar e Executar](#como-compilar-e-executar)

* [Funcionalidades](#funcionalidades)

* [Justificativa dos Padrões de Projeto](#justificativa-dos-padrões-de-projeto)

* [Testes Unitários](#testes-unitários)

## Como Compilar e Executar

Versao do JDK utilizada: `java 25.0.4.1`

Ao abrir a pasta do projeto dentro do terminal, execute:

```
javac -d out src/henri/cambioapp/exception/*.java src/henri/cambioapp/modelo/*.java src/henri/cambioapp/services/*.java src/henri/cambioapp/Main.java

java -cp out henri.cambioapp.Main

```

## Funcionalidades

* **Listar carteiras cadastradas:** Lista as carteiras cadastradas no sistema, já inicia com 4 carteiras para testes.

* **Criar nova carteira:** Permite criação de contas Padrão (taxa de 1,5%, sem acesso a criptoativos), Premium (taxa 0%, rendimento e acesso a criptoativos) e Crypto (criptoativos, taxa de 1%,).

* **Depositar:** Permite depositar quantia na moeda original da carteira escolhida

* **Sacar:** Opção de sacar quantia de carteira escolhida, sujeito as taxas específicas de cada tipo de conta.

* **Transferência internacional / câmbio:** Permite transferir valores entre duas carteiras cadastradas no sistema, realizando a conversão automática entre moedas fiduciárias e/ou criptoativos. Suporte a cotação em tempo real via **AwesomeAPI**, cotação local (**Offline**) e modo com fallback automático.

* **Aplicar Rendimento:**  Exclusivo da conta Premium, aplica uma taxa de rendimento à quantia presente na carteira.

* **Consultar extrato:** Permite consultar o histórico das movimentações de uma carteira específica.

* **Simular cotação entre moedas:** Consulta de conversão simulada entre moedas sem efetuar movimentação financeira.

* **Exportar extrato para arquivo** `.txt`**:** Registra, com tempo específico, todas as operações e exporta para arquivo `extrato_conta_<numero>.txt`.

## Justificativa dos Padrões de Projeto

### Singleton (GerenciadorCarteiras)

* Garante uma única instância global do repositório de carteiras em memória durante a execução do programa e evita que diferentes partes da aplicação manipulem repositórios separados e causem inconsistência de saldos ou contas duplicadas. O acesso é controlado via `GerenciadorCarteiras.getInstance()` com construtor privado. 

### Strategy (ConversorMoeda)

* Evita vários if/else ao permitir trocar a forma de obter a cotação (API ou offline) sem precisar alterar o código de GerenciadorCarteiras, é só passar o conversor desejado na hora da transferência.

### Decorator (ConversorFallback)

* Caso a AwesomeAPI falhe por ausência de internet ou erro inesperado, o sistema alterna automaticamente para a cotação offline sem exigir alteração no `GerenciadorCarteiras`. Ao tentar converter com a API e capturar `CambioException` para acionar automaticamente o offline, o sistema continua funcionando.

## Testes Unitários

 1. testSingletonGerenciador - Garantia de instância única no Singleton em `GerenciadorCarteiras`.

 2. testCadastroBuscaEDuplicidade - Cadastro, busca, duplicidade de conta e conta inexistente.

 3. testDepositoSaqueETaxasPolimorficas - Depósito, saque e cobrança de taxas. 

 4. testSaldoInsuficienteConsiderandoTaxa - Bloqueio por `SaldoInsuficienteException` considerando valor + taxa. 

 5. testRendimentoContaPremium - Tese de rendimento exclusivo da conta Premium.

 6. testTransferenciaFiatComConversorOffline - Transferência internacional entre moedas fiduciárias no conversor offline.

 7. testBloqueioCryptoParaContaPadrao - Tenta transferir de conta Padrão para Crypto e vice-versa.

 8. testTransferenciaPermitidaPremiumParaCrypto - Testa se Premium consegue transferir para Crypto.

 9. testEstornoAutomaticoEmFalhaNoDestino - Verifica se há estorno automático em caso de falha inesperada no crédito de destino.

10. testValidacoesTransferencia - Validações de transferência (mesma conta, valor menor ou igual a zero e conversor nulo).

### Como executar os testes:

Após abrir a pasta do projeto no terminal:

```
javac -d out src/henri/cambioapp/exception/*.java src/henri/cambioapp/modelo/*.java src/henri/cambioapp/services/*.java src/henri/cambioapp/Main.java src/henri/cambioapp/test/CambioAppTest.java

java -ea -cp out henri.cambioapp.test.CambioAppTest
```