package br.com.restaurante.dto;

/** Endereço retornado pelo ViaCEP. */
public record EnderecoDTO(String cep, String logradouro, String bairro, String cidade, String uf) {

    public String formatado() {
        StringBuilder sb = new StringBuilder();
        if (logradouro != null && !logradouro.isBlank()) {
            sb.append(logradouro).append(", ");
        }
        if (bairro != null && !bairro.isBlank()) {
            sb.append(bairro).append(", ");
        }
        sb.append(cidade).append(" - ").append(uf).append(", CEP ").append(cep);
        return sb.toString();
    }
}
