package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.ContactUrgenta;

import java.util.List;

public interface ContactUrgentaRepository extends JpaRepository<ContactUrgenta, Long> {

    List<ContactUrgenta> findByUtilizatorIdOrderByIdAsc(Long idUtilizator);
}
