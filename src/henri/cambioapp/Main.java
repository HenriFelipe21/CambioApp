package henri.cambioapp;

import henri.cambioapp.exception.CambioException;
import henri.cambioapp.exception.SaldoInsuficienteException;
import henri.cambioapp.modelo.ContaCrypto;
import henri.cambioapp.modelo.ContaInternacional;
import henri.cambioapp.modelo.ContaPadrao;
import henri.cambioapp.modelo.ContaPremium;
import henri.cambioapp.modelo.Movimentacao;
import henri.cambioapp.services.ConversorAwesomeAPI;
import henri.cambioapp.services.ConversorFallback;
import henri.cambioapp.services.ConversorMoeda;
import henri.cambioapp.services.ConversorOffline;
import henri.cambioapp.services.GerenciadorCarteiras;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {
    private static final GerenciadorCarteiras gerenciador = GerenciadorCarteiras.getInstance();
    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        inicializarDadosDemonstracao();

        int opcao = -1;
        while (opcao != 0) {
            exibirMenu();
            try {
                opcao = Integer.parseInt(scanner.nextLine().trim());
                processarOpcao(opcao);
            } catch (NumberFormatException e) {
                System.out.println("\n[ERRO] Digite um número válido para a opção.");
            }
        }
        scanner.close();
    }

    private static void inicializarDadosDemonstracao() {
        try {
            gerenciador.cadastrarConta(new ContaPadrao("1001", "Henri Felipe", "BRL", 5000.00));
            gerenciador.cadastrarConta(new ContaPadrao("1002", "Conta Secundaria", "USD", 1000.00));
            gerenciador.cadastrarConta(new ContaPremium("2001", "Henri Felipe", "BRL", 25000.00));
            gerenciador.cadastrarConta(new ContaCrypto("3001", "Henri Felipe", "BTC", 0.05000000, "Bitcoin Mainnet"));
        } catch (CambioException e) {
            System.out.println("Erro ao carregar contas iniciais: " + e.getMessage());
        }
    }

    private static void exibirMenu() {
        System.out.println("\n================================================");
        System.out.println("CAMBIOAPP - SISTEMA DE CÂMBIO FINANCEIRO");
        System.out.println("================================================");
        System.out.println("\n1. Listar carteiras cadastradas");
        System.out.println("2. Criar nova carteira (Padrão / Premium / Crypto)");
        System.out.println("3. Depositar");
        System.out.println("4. Sacar");
        System.out.println("5. Transferência internacional / Câmbio");
        System.out.println("6. Aplicar rendimento (Exclusivo Conta Premium)");
        System.out.println("7. Consultar extrato detalhado");
        System.out.println("8. Simular cotação entre moedas");
        System.out.println("9. Exportar extrato para arquivo (.txt)");
        System.out.println("0. Sair");
        System.out.print("\nEscolha uma opção: ");
    }

    private static void processarOpcao(int opcao) {
        try {
            switch (opcao) {
                case 1 -> listarContas();
                case 2 -> criarConta();
                case 3 -> depositar();
                case 4 -> sacar();
                case 5 -> transferir();
                case 6 -> aplicarRendimento();
                case 7 -> consultarExtrato();
                case 8 -> simularCotacao();
                case 9 -> exportarExtratoTxt();
                case 0 -> System.out.println("\nEncerrando CambioApp...");
                default -> System.out.println("\n[AVISO] Opção inválida.");
            }
        } catch (CambioException | SaldoInsuficienteException | IllegalArgumentException e) {
            System.out.println("\n[OPERACAO RECUSADA] " + e.getMessage());
        }
    }

    private static ConversorMoeda selecionarProvedor() throws CambioException {
        System.out.println("Provedor de Câmbio: [1] Automático (AwesomeAPI + Fallback Offline) | [2] AwesomeAPI | [3] Offline");
        System.out.print("Escolha o provedor: ");
        int escolhaApi = Integer.parseInt(scanner.nextLine().trim());

        return switch (escolhaApi) {
            case 1 -> new ConversorFallback(new ConversorAwesomeAPI(), new ConversorOffline());
            case 2 -> new ConversorAwesomeAPI();
            case 3 -> new ConversorOffline();
            default -> throw new CambioException("Provedor de câmbio inválido.");
        };
    }

    private static void listarContas() {
        System.out.println("\n- CARTEIRAS ATIVAS -");
        for (ContaInternacional conta : gerenciador.listarContas()) {
            System.out.println("  " + conta);
        }
    }

    private static void criarConta() throws CambioException {
        System.out.println("\nTipo de Conta: [1] Padrão (Taxa 1.5%, sem Crypto) | [2] Premium (Taxa 0%, Rendimento) | [3] Crypto (Taxa 1%)");
        System.out.print("Tipo: ");
        int tipo = Integer.parseInt(scanner.nextLine().trim());

        System.out.print("Número da conta: ");
        String numero = scanner.nextLine();

        System.out.print("Nome do titular: ");
        String titular = scanner.nextLine();

        System.out.print("Moeda (ex: BRL, USD, EUR ou BTC, ETH): ");
        String moeda = scanner.nextLine();

        System.out.print("Saldo inicial: ");
        double saldo = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        ContaInternacional novaConta;
        if (tipo == 1) {
            novaConta = new ContaPadrao(numero, titular, moeda, saldo);
        } else if (tipo == 2) {
            novaConta = new ContaPremium(numero, titular, moeda, saldo);
        } else if (tipo == 3) {
            System.out.print("Rede Blockchain (ex: Bitcoin Mainnet, Ethereum ERC-20): ");
            String rede = scanner.nextLine();
            novaConta = new ContaCrypto(numero, titular, moeda, saldo, rede);
        } else {
            throw new IllegalArgumentException("Tipo de conta inválido.");
        }

        gerenciador.cadastrarConta(novaConta);
        System.out.println("\n[SUCESSO] Carteira criada: " + novaConta);
    }

    private static void depositar() throws CambioException {
        System.out.print("\nNúmero da conta: ");
        String numero = scanner.nextLine();
        ContaInternacional conta = gerenciador.buscarConta(numero);

        System.out.print("Valor do depósito (" + conta.getMoeda() + "): ");
        double valor = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        conta.depositar(valor);
        System.out.println("\n[SUCESSO] Novo saldo: " + conta.getSaldoFormatado());
    }

    private static void sacar() throws CambioException, SaldoInsuficienteException {
        System.out.print("\nNúmero da conta: ");
        String numero = scanner.nextLine();
        ContaInternacional conta = gerenciador.buscarConta(numero);

        System.out.print("Valor do saque (" + conta.getMoeda() + "): ");
        double valor = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        conta.sacar(valor);
        System.out.println("\n[SUCESSO] Saque efetuado. Novo saldo: " + conta.getSaldoFormatado());
    }

    private static void transferir() throws CambioException, SaldoInsuficienteException {
        System.out.print("\nConta de origem: ");
        String origem = scanner.nextLine();

        System.out.print("Conta de destino: ");
        String destino = scanner.nextLine();

        System.out.print("Valor a transferir (na moeda de origem): ");
        double valor = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        ConversorMoeda conversor = selecionarProvedor();

        System.out.println("\nProcessando câmbio...");
        String comprovante = gerenciador.transferir(origem, destino, valor, conversor);
        System.out.println("[SUCESSO] " + comprovante);
    }

    private static void aplicarRendimento() throws CambioException {
        System.out.print("\nNúmero da Conta Premium: ");
        String numero = scanner.nextLine();
        ContaInternacional conta = gerenciador.buscarConta(numero);

        if (!(conta instanceof ContaPremium premium)) {
            throw new CambioException("Apenas contas do tipo PREMIUM possuem rendimento automático.");
        }

        System.out.print("Percentual de rendimento (ex: 1.5 para 1,5%): ");
        double percentual = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        premium.aplicarRendimento(percentual);
        System.out.println("\n[SUCESSO] Rendimento aplicado. Novo saldo: " + premium.getSaldoFormatado());
    }

    private static void consultarExtrato() throws CambioException {
        System.out.print("\nNúmero da conta: ");
        String numero = scanner.nextLine();
        ContaInternacional conta = gerenciador.buscarConta(numero);

        System.out.println("\n- EXTRATO: " + conta + " -");
        for (Movimentacao mov : conta.getHistorico()) {
            System.out.println("  " + mov);
        }
    }

    private static void simularCotacao() throws CambioException {
        System.out.print("\nMoeda de origem (ex: USD, BRL, EUR, BTC): ");
        String origem = scanner.nextLine().trim().toUpperCase();

        System.out.print("Moeda de destino (ex: BRL, USD, EUR, BTC): ");
        String destino = scanner.nextLine().trim().toUpperCase();

        System.out.print("Valor para simular (" + origem + "): ");
        double valor = Double.parseDouble(scanner.nextLine().trim().replace(",", "."));

        if (valor <= 0) {
            throw new IllegalArgumentException("O valor para simulação deve ser maior que zero.");
        }

        ConversorMoeda conversor = selecionarProvedor();
        double convertido = conversor.converter(valor, origem, destino);
        double taxaUnitaria = convertido / valor;

        System.out.println("\n- RESULTADO DA SIMULAÇÃO -");
        System.out.printf("  Cotação unitária: 1 %s = %.6f %s%n", origem, taxaUnitaria, destino);
        System.out.printf("  Valor simulado:   %.4f %s = %.6f %s%n", valor, origem, convertido, destino);
    }

    private static void exportarExtratoTxt() throws CambioException {
        System.out.print("\nNúmero da conta para exportar extrato: ");
        String numero = scanner.nextLine();
        ContaInternacional conta = gerenciador.buscarConta(numero);

        StringBuilder conteudo = new StringBuilder();
        conteudo.append("==================================================\n");
        conteudo.append("           EXTRATO CAMBIOAPP - CONTA ").append(conta.getNumeroConta()).append("\n");
        conteudo.append("==================================================\n");
        conteudo.append("Conta: ").append(conta).append("\n\n");
        conteudo.append("MOVIMENTAÇÕES:\n");

        for (Movimentacao mov : conta.getHistorico()) {
            conteudo.append(" - ").append(mov).append("\n");
        }

        Path arquivo = Path.of("extrato_conta_" + conta.getNumeroConta() + ".txt");
        try {
            Files.writeString(arquivo, conteudo.toString(), StandardCharsets.UTF_8);
            System.out.println("\n[SUCESSO] Extrato exportado para: " + arquivo.toAbsolutePath());
        } catch (IOException e) {
            throw new CambioException("Falha ao gravar arquivo de extrato: " + e.getMessage());
        }
    }
}