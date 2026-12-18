package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.nightsafe.model.SesizarePericol;
import ro.nightsafe.model.StatusModerare;

import java.util.List;
import java.util.Set;

public interface SesizarePericolRepository extends JpaRepository<SesizarePericol, Long> {

    List<SesizarePericol> findByStatusModerareOrderByDataRaportariiDesc(StatusModerare status);

    List<SesizarePericol> findAllByOrderByDataRaportariiDesc();

    @Query("select s.cheieExterna from SesizarePericol s where s.cheieExterna is not null")
    Set<String> findAllExternalKeys();
}
