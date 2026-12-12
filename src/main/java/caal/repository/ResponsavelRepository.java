package caal.repository;

import caal.entity.Responsavel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResponsavelRepository
        extends JpaRepository<Responsavel, Long> {
    Optional<Responsavel> findByUsuarioId(Long usuarioId);

    boolean existsByUsuarioIdAndResponsavelUsuarioId(Long usuarioId, Long ResponsavelUsuarioId);
}