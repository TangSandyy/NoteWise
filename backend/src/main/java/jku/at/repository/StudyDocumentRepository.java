package jku.at.repository;

import jku.at.entity.StudyDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudyDocumentRepository extends JpaRepository<StudyDocument, Long> {

    List<StudyDocument> findByCourseId(Long courseId);

    // alle Dokumente aus den Kursen eines Users
    List<StudyDocument> findByCourseUserId(Long userId);

    // findet das Dokument nur, wenn sein Kurs auch diesem User gehört
    Optional<StudyDocument> findByIdAndCourseUserId(Long id, Long userId);
}
