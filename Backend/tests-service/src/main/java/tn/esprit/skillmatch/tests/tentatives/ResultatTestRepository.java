package tn.esprit.skillmatch.tests.tentatives;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ResultatTestRepository extends MongoRepository<ResultatTest, Long> {
    int countByTestIdAndCandidatId(Long testId, Long candidatId);

    Optional<ResultatTest> findFirstByTestIdAndCandidatIdAndReussiTrueOrderByTentativeAsc(Long testId, Long candidatId);

    List<ResultatTest> findByCandidatIdOrderByDateDescIdDesc(Long candidatId);

    List<ResultatTest> findByTestIdOrderByDateDescIdDesc(Long testId);

    boolean existsByTestId(Long testId);

    long countByCandidatId(Long candidatId);

    long deleteByCandidatId(Long candidatId);
}
