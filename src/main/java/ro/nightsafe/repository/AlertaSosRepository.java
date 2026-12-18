package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.AlertaSos;
import ro.nightsafe.model.TipDeclansare;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AlertaSosRepository extends JpaRepository<AlertaSos, Long> {

    boolean existsBySesiuneIdAndTipDeclansare(Long idSesiune, TipDeclansare tip);

    Optional<AlertaSos> findFirstBySesiuneIdOrderByTimestampDeclansareDesc(Long idSesiune);

    List<AlertaSos> findTop50ByOrderByTimestampDeclansareDesc();

    List<AlertaSos> findBySesiuneId(Long idSesiune);

    List<AlertaSos> findByTipDeclansareInAndTimestampDeclansareAfter(Collection<TipDeclansare> types,
                                                                     LocalDateTime after);
}
