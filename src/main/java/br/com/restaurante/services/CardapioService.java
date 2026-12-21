package br.com.restaurante.services;

import br.com.restaurante.entities.Prato;
import br.com.restaurante.exceptions.RegraNegocioException;
import br.com.restaurante.repository.PratoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CardapioService {

    private final PratoRepository pratoRepository;

    public CardapioService(PratoRepository pratoRepository) {
        this.pratoRepository = pratoRepository;
    }

    public List<Prato> pratosDisponiveis() {
        return pratoRepository.findByDisponivelTrueOrderByNomeAsc();
    }

    /**
     * Encontra um prato pelo nome dito pelo cliente, ignorando maiúsculas e acentos.
     * Primeiro tenta o nome exato; depois um único prato que contenha o trecho.
     */
    public Prato encontrar(String nome) {
        String procurado = Textos.normalizar(nome);
        if (procurado.isEmpty()) {
            throw new RegraNegocioException("Informe o nome do prato.");
        }
        List<Prato> todos = pratoRepository.findAll();

        List<Prato> exatos = todos.stream().filter(p -> Textos.normalizar(p.getNome()).equals(procurado)).toList();
        List<Prato> candidatos = exatos.isEmpty()
                ? todos.stream().filter(p -> Textos.normalizar(p.getNome()).contains(procurado)).toList()
                : exatos;

        if (candidatos.isEmpty()) {
            throw new RegraNegocioException("O prato '" + nome + "' não existe no cardápio.");
        }
        if (candidatos.size() > 1) {
            throw new RegraNegocioException("'" + nome + "' pode ser: "
                    + String.join(", ", candidatos.stream().map(Prato::getNome).toList()) + ". Qual deles?");
        }
        Prato prato = candidatos.getFirst();
        if (!prato.isDisponivel()) {
            throw new RegraNegocioException("O prato '" + prato.getNome() + "' está indisponível hoje.");
        }
        return prato;
    }
}
