package br.com.restaurante.services;

import br.com.restaurante.dto.EnderecoDTO;
import br.com.restaurante.exceptions.RegraNegocioException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/** Consulta de CEP no ViaCEP (https://viacep.com.br). */
@Service
public class ViaCepService {

    private static final Logger log = LoggerFactory.getLogger(ViaCepService.class);

    private final RestClient restClient;

    public ViaCepService(RestClient.Builder builder, @Value("${viacep.url}") String url) {
        this.restClient = builder.baseUrl(url).build();
    }

    /** Remove tudo que não é dígito. Retorna vazio se não sobrarem exatamente 8 dígitos. */
    public static Optional<String> normalizarCep(String cep) {
        String digitos = cep == null ? "" : cep.replaceAll("\\D", "");
        return digitos.length() == 8 ? Optional.of(digitos) : Optional.empty();
    }

    /**
     * @return o endereço, ou vazio se o CEP não existir
     * @throws RegraNegocioException se o CEP for mal formado ou o ViaCEP estiver fora do ar
     */
    public Optional<EnderecoDTO> buscar(String cep) {
        String digitos = normalizarCep(cep)
                .orElseThrow(() -> new RegraNegocioException("CEP inválido: '" + cep + "'. Informe 8 dígitos, ex.: 40010-000."));
        try {
            RespostaViaCep resposta = restClient.get()
                    .uri("/{cep}/json/", digitos)
                    .retrieve()
                    .body(RespostaViaCep.class);
            if (resposta == null || Boolean.TRUE.equals(resposta.erro())) {
                return Optional.empty();
            }
            return Optional.of(new EnderecoDTO(resposta.cep(), resposta.logradouro(), resposta.bairro(),
                    resposta.localidade(), resposta.uf()));
        } catch (RestClientException e) {
            log.warn("Falha ao consultar o ViaCEP para {}: {}", digitos, e.getMessage());
            throw new RegraNegocioException("Não consegui consultar o CEP agora. Tente novamente em instantes.");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespostaViaCep(String cep, String logradouro, String bairro, String localidade, String uf, Boolean erro) {
    }
}
