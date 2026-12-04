package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.shared.Papel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("select u.id from Usuario u where u.papel = ?1 order by u.id")
    List<Long> idsPorPapel(Papel papel);
}
