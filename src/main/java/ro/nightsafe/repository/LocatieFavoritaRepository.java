package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.LocatieFavorita;

import java.util.List;

public interface LocatieFavoritaRepository extends JpaRepository<LocatieFavorita, Long> {

    List<LocatieFavorita> findByUtilizatorIdOrderByIdAsc(Long idUtilizator);
}
