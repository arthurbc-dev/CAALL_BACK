package caal.repository;

import caal.entity.Saude;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SaudeRepository extends JpaRepository<Saude, Long> {

    Optional<Saude> findByUsuarioId(Long usuarioId);
}
