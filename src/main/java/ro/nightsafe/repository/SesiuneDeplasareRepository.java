package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.SesiuneDeplasare;
import ro.nightsafe.model.StatusSesiune;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SesiuneDeplasareRepository extends JpaRepository<SesiuneDeplasare, Long> {

    Optional<SesiuneDeplasare> findByTokenLink(String tokenLink);

    List<SesiuneDeplasare> findByStatusIn(Collection<StatusSesiune> statusuri);

    Optional<SesiuneDeplasare> findFirstByUtilizatorIdAndStatusInOrderByOraPlecareDesc(Long idUtilizator,
                                                                                      Collection<StatusSesiune> statusuri);
}
