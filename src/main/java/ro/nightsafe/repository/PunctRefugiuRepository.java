package ro.nightsafe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.nightsafe.model.PunctRefugiu;

import java.util.Optional;

public interface PunctRefugiuRepository extends JpaRepository<PunctRefugiu, Long> {

    Optional<PunctRefugiu> findByGooglePlaceId(String googlePlaceId);

    long countByGooglePlaceIdIsNotNull();
}
