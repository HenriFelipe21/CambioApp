package henri.cambioapp.test;

import henri.cambioapp.exception.CambioException;
import henri.cambioapp.exception.SaldoInsuficienteException;
import henri.cambioapp.modelo.ContaCrypto;
import henri.cambioapp.modelo.ContaInternacional;
import henri.cambioapp.modelo.ContaPadrao;
import henri.cambioapp.modelo.ContaPremium;
import henri.cambioapp.services.ConversorMoeda;
import henri.cambioapp.services.ConversorOffline;
import henri.cambioapp.services.GerenciadorCarteiras;

public class CambioAppTest {

    private static final double EPSILON = 0.0001;

    public static void main(String[] args) throws Exception {
        verificarAssertsHabilitados();

        System.out.println("Iniciando suíte de testes do CambioApp...\n");

        testSingletonGerenciador();
        testCadastroBuscaEDuplicidade();
        testDepositoSaqueETaxasPolimorficas();
        testSaldoInsuficienteConsiderandoTaxa();
        testRendimentoContaPremium();
        testTransferenciaFiatComConversorOffline();
        testBloqueioCryptoParaContaPadrao();
        testTransferenciaPermitidaPremiumParaCrypto();
        testEstornoAutomaticoEmFalhaNoDestino();
        testValidacoesTransferencia();

        System.out.println("\n[OK] Todos os 10 testes passaram com sucesso!");
    }

    private static void verificarAssertsHabilitados() {
        boolean assertsAtivos = false;
        assert assertsAtivos = true;
        if (!assertsAtivos) {
            throw new IllegalStateException("Execute os testes com a flag -ea (ex: java -ea -cp out henri.cambioapp.test.CambioAppTest).");
        }
    }

    private static boolean aproxIgual(double a, double b) {
        return Math.abs(a - b) < EPSILON;
    }

    private static void testSingletonGerenciador() {
        GerenciadorCarteiras g1 = GerenciadorCarteiras.getInstance();
        GerenciadorCarteiras g2 = GerenciadorCarteiras.getInstance();

        assert g1 == g2 : "GerenciadorCarteiras deve retornar sempre a mesma instância (Singleton).";
        System.out.println("  [PASSOU] testSingletonGerenciador");
    }

    private static void testCadastroBuscaEDuplicidade() throws CambioException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        ContaPadrao conta = new ContaPadrao("1001", "Henri", "BRL", 500.0);
        gerenciador.cadastrarConta(conta);

        ContaInternacional encontrada = gerenciador.buscarConta("1001");
        assert encontrada == conta : "Deve recuperar exatamente a conta cadastrada.";
        assert gerenciador.listarContas().size() == 1 : "Deve haver 1 conta cadastrada.";

        boolean lancouDuplicidade = false;
        try {
            gerenciador.cadastrarConta(new ContaPadrao("1001", "Outro", "USD", 100.0));
        } catch (CambioException e) {
            lancouDuplicidade = true;
        }
        assert lancouDuplicidade : "Deve lançar CambioException ao cadastrar número de conta duplicado.";

        boolean lancouNaoEncontrada = false;
        try {
            gerenciador.buscarConta("9999");
        } catch (CambioException e) {
            lancouNaoEncontrada = true;
        }
        assert lancouNaoEncontrada : "Deve lançar CambioException ao buscar conta inexistente.";

        System.out.println("  [PASSOU] testCadastroBuscaEDuplicidade");
    }

    private static void testDepositoSaqueETaxasPolimorficas() throws SaldoInsuficienteException {
        ContaPadrao padrao = new ContaPadrao("1001", "Henri", "BRL", 1000.0);
        ContaPremium premium = new ContaPremium("2001", "Henri", "BRL", 1000.0);
        ContaCrypto crypto = new ContaCrypto("3001", "Henri", "BTC", 1.0, "Bitcoin Mainnet");

        padrao.depositar(200.0);
        assert aproxIgual(padrao.getSaldo(), 1200.0) : "Depósito na ContaPadrao incorreto.";

        //ContaPadrao: taxa de 1.5% -> saque de 200 debita 203
        padrao.sacar(200.0);
        assert aproxIgual(padrao.getSaldo(), 997.0) : "Saque com taxa 1.5% na ContaPadrao incorreto.";

        //ContaPremium: taxa 0% -> saque de 200 debita 200
        premium.sacar(200.0);
        assert aproxIgual(premium.getSaldo(), 800.0) : "Saque isento na ContaPremium incorreto.";

        //ContaCrypto: taxa de 1% -> saque de 0.5 debita 0.505
        crypto.sacar(0.5);
        assert aproxIgual(crypto.getSaldo(), 0.495) : "Saque com taxa 1% na ContaCrypto incorreto.";

        assert padrao.getHistorico().size() >= 2 : "Histórico de movimentações deve registrar depósito e saque.";
        System.out.println("  [PASSOU] testDepositoSaqueETaxasPolimorficas");
    }

    private static void testSaldoInsuficienteConsiderandoTaxa() {
        ContaPadrao padrao = new ContaPadrao("1001", "Henri", "BRL", 100.0);

        boolean lancouExcecao = false;
        try {
            //valor 100 + taxa 1.5% (1.50) = 101.50 > 100.00
            padrao.sacar(100.0);
        } catch (SaldoInsuficienteException e) {
            lancouExcecao = true;
        }

        assert lancouExcecao : "Deve lançar SaldoInsuficienteException quando saldo não cobre valor + taxa.";
        assert aproxIgual(padrao.getSaldo(), 100.0) : "Saldo não pode ser alterado após saque recusado.";
        System.out.println("  [PASSOU] testSaldoInsuficienteConsiderandoTaxa");
    }

    private static void testRendimentoContaPremium() {
        ContaPremium premium = new ContaPremium("2001", "Henri", "BRL", 1000.0);
        int historicoAntes = premium.getHistorico().size();

        premium.aplicarRendimento(5.0);

        assert aproxIgual(premium.getSaldo(), 1050.0) : "Rendimento de 5% sobre 1000 deve resultar em 1050.";
        assert premium.getHistorico().size() == historicoAntes + 1 : "Rendimento deve ser registrado no histórico.";
        System.out.println("  [PASSOU] testRendimentoContaPremium");
    }

    private static void testTransferenciaFiatComConversorOffline() throws CambioException, SaldoInsuficienteException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        ContaPadrao origem = new ContaPadrao("1001", "Henri", "BRL", 2000.0);
        ContaPadrao destino = new ContaPadrao("1002", "Maria", "USD", 100.0);
        gerenciador.cadastrarConta(origem);
        gerenciador.cadastrarConta(destino);

        ConversorMoeda offline = new ConversorOffline();
        double valorEnviado = 500.0;
        double esperadoConvertido = offline.converter(valorEnviado, "BRL", "USD");
        double taxaEsperada = origem.calcularTaxaOperacao(valorEnviado);

        String comprovante = gerenciador.transferir("1001", "1002", valorEnviado, offline);

        assert comprovante != null && !comprovante.isBlank() : "Comprovante da transferência não pode ser vazio.";
        assert aproxIgual(origem.getSaldo(), 2000.0 - valorEnviado - taxaEsperada) : "Saldo de origem após transferência incorreto.";
        assert aproxIgual(destino.getSaldo(), 100.0 + esperadoConvertido) : "Saldo de destino após conversão incorreto.";
        System.out.println("  [PASSOU] testTransferenciaFiatComConversorOffline");
    }

    private static void testBloqueioCryptoParaContaPadrao() throws CambioException, SaldoInsuficienteException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        ContaPadrao padrao = new ContaPadrao("1001", "Henri", "BRL", 5000.0);
        ContaCrypto crypto = new ContaCrypto("3001", "Henri", "BTC", 1.0, "Bitcoin Mainnet");
        gerenciador.cadastrarConta(padrao);
        gerenciador.cadastrarConta(crypto);

        ConversorMoeda offline = new ConversorOffline();

        boolean bloqueouEnvio = false;
        try {
            gerenciador.transferir("1001", "3001", 1000.0, offline);
        } catch (CambioException e) {
            bloqueouEnvio = true;
        }
        assert bloqueouEnvio : "ContaPadrao não pode transferir para ContaCrypto.";

        boolean bloqueouRecebimento = false;
        try {
            gerenciador.transferir("3001", "1001", 0.01, offline);
        } catch (CambioException e) {
            bloqueouRecebimento = true;
        }
        assert bloqueouRecebimento : "ContaCrypto não pode transferir para ContaPadrao.";

        assert aproxIgual(padrao.getSaldo(), 5000.0) : "Saldo da ContaPadrao deve permanecer intacto.";
        assert aproxIgual(crypto.getSaldo(), 1.0) : "Saldo da ContaCrypto deve permanecer intacto.";
        System.out.println("  [PASSOU] testBloqueioCryptoParaContaPadrao");
    }

    private static void testTransferenciaPermitidaPremiumParaCrypto() throws CambioException, SaldoInsuficienteException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        ContaPremium premium = new ContaPremium("2001", "Henri", "BRL", 10000.0);
        ContaCrypto crypto = new ContaCrypto("3001", "Henri", "BTC", 0.0, "Bitcoin Mainnet");
        gerenciador.cadastrarConta(premium);
        gerenciador.cadastrarConta(crypto);

        ConversorMoeda offline = new ConversorOffline();
        double esperadoBtc = offline.converter(5000.0, "BRL", "BTC");

        gerenciador.transferir("2001", "3001", 5000.0, offline);

        assert aproxIgual(premium.getSaldo(), 5000.0) : "ContaPremium deve debitar sem taxa.";
        assert aproxIgual(crypto.getSaldo(), esperadoBtc) : "ContaCrypto deve receber o valor convertido em BTC.";
        System.out.println("  [PASSOU] testTransferenciaPermitidaPremiumParaCrypto");
    }

    private static void testEstornoAutomaticoEmFalhaNoDestino() throws CambioException, SaldoInsuficienteException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        ContaPadrao origem = new ContaPadrao("1001", "Henri", "BRL", 1000.0);
        //conta destino que simula falha inesperada no momento do crédito
        ContaPadrao destinoComFalha = new ContaPadrao("1002", "Falha", "USD", 50.0) {
            @Override
            public void creditarTransferencia(double valor, String contaOrigem) {
                throw new RuntimeException("Falha simulada no sistema de destino.");
            }
        };

        gerenciador.cadastrarConta(origem);
        gerenciador.cadastrarConta(destinoComFalha);

        int historicoAntes = origem.getHistorico().size();
        boolean lancouCambioException = false;

        try {
            gerenciador.transferir("1001", "1002", 200.0, new ConversorOffline());
        } catch (CambioException e) {
            lancouCambioException = true;
        }

        assert lancouCambioException : "Falha no destino deve ser encapsulada em CambioException.";
        assert aproxIgual(origem.getSaldo(), 1000.0) : "Valor e taxa devem ser estornados integralmente na origem.";
        assert origem.getHistorico().size() == historicoAntes + 2 : "Histórico deve conter o débito e o estorno automático.";
        System.out.println("  [PASSOU] testEstornoAutomaticoEmFalhaNoDestino");
    }

    private static void testValidacoesTransferencia() throws CambioException, SaldoInsuficienteException {
        GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
        gerenciador.limparContas();

        gerenciador.cadastrarConta(new ContaPadrao("1001", "Henri", "BRL", 1000.0));
        gerenciador.cadastrarConta(new ContaPadrao("1002", "Maria", "USD", 500.0));
        ConversorMoeda offline = new ConversorOffline();

        boolean erroMesmaConta = false;
        try {
            gerenciador.transferir("1001", "1001", 100.0, offline);
        } catch (CambioException e) {
            erroMesmaConta = true;
        }
        assert erroMesmaConta : "Não deve permitir transferência para a mesma conta.";

        boolean erroValorInvalido = false;
        try {
            gerenciador.transferir("1001", "1002", -50.0, offline);
        } catch (CambioException e) {
            erroValorInvalido = true;
        }
        assert erroValorInvalido : "Não deve permitir transferência com valor menor ou igual a zero.";

        boolean erroConversorNulo = false;
        try {
            gerenciador.transferir("1001", "1002", 50.0, null);
        } catch (CambioException e) {
            erroConversorNulo = true;
        }
        assert erroConversorNulo : "Não deve permitir transferência sem provedor de câmbio.";

        System.out.println("  [PASSOU] testValidacoesTransferencia");
    }
}
