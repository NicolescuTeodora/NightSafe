package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.Rol;
import ro.nightsafe.model.Utilizator;

import java.util.Optional;

public interface UtilizatorRepository extends JpaRepository<Utilizator, Long> {

    Optional<Utilizator> findByEmailIgnoreCase(String email);

    Optional<Utilizator> findByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByRol(Rol rol);
}
