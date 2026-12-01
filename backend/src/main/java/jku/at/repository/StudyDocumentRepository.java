package jku.at.repository;

import jku.at.entity.StudyDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudyDocumentRepository extends JpaRepository<StudyDocument, Long> {

    List<StudyDocument> findByCourseId(Long courseId);

    Optional<StudyDocument> findByIdAndCourseId(Long id, Long courseId);
}
