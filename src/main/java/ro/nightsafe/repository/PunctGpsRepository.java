package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.PunctGps;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PunctGpsRepository extends JpaRepository<PunctGps, Long> {

    List<PunctGps> findBySesiuneIdOrderByMarcajTimpAsc(Long idSesiune);

    List<PunctGps> findBySesiuneIdAndMarcajTimpAfterOrderByMarcajTimpAsc(Long idSesiune, LocalDateTime dupa);

    Optional<PunctGps> findFirstBySesiuneIdOrderByMarcajTimpDesc(Long idSesiune);

    long deleteBySesiuneOraRealaSosireBefore(LocalDateTime before);
}
