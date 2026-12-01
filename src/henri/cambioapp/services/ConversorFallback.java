package henri.cambioapp.services;

import henri.cambioapp.exception.CambioException;

public class ConversorFallback implements ConversorMoeda {

    private final ConversorMoeda primario;
    private final ConversorMoeda secundario;
    private String ultimoProvedorUtilizado;

    public ConversorFallback(ConversorMoeda primario, ConversorMoeda secundario) {
        this.primario = primario;
        this.secundario = secundario;
        this.ultimoProvedorUtilizado = primario.getNomeProvedor();
    }

    @Override
    public double converter(double valor, String moedaOrigem, String moedaDestino) throws CambioException {
        try {
            double resultado = primario.converter(valor, moedaOrigem, moedaDestino);
            this.ultimoProvedorUtilizado = primario.getNomeProvedor();
            return resultado;
        } catch (CambioException e) {
            System.out.println("[AVISO] Provedor principal indisponível (" + e.getMessage() + ").");
            System.out.println("[FALLBACK] Alternando automaticamente para cotação Offline...");
            double resultado = secundario.converter(valor, moedaOrigem, moedaDestino);
            this.ultimoProvedorUtilizado = secundario.getNomeProvedor() + " (Fallback)";
            return resultado;
        }
    }

    @Override
    public String getNomeProvedor() {
        return ultimoProvedorUtilizado;
    }
}
