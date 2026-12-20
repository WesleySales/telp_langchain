package br.com.restaurante.services;

import br.com.restaurante.entities.Usuario;
import br.com.restaurante.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** Retorna o usuário com este telefone ou cria um novo. O telefone é guardado só com dígitos. */
    @Transactional
    public Usuario entrar(String nome, String telefone) {
        String digitos = telefone.replaceAll("\\D", "");
        return usuarioRepository.findByTelefone(digitos)
                .orElseGet(() -> usuarioRepository.save(new Usuario(nome.strip(), digitos)));
    }
}
