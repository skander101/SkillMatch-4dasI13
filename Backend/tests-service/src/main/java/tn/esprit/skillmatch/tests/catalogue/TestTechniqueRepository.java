package tn.esprit.skillmatch.tests.catalogue;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TestTechniqueRepository extends MongoRepository<TestTechnique, Long> {

    List<TestTechnique> findAllByCompetenceIgnoreCaseOrderByIdAsc(String competence);
}
