package jku.at.repository;

import jku.at.entity.Flashcard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FlashcardRepository extends JpaRepository<Flashcard, Long> {

    List<Flashcard> findByStudyDocumentId(Long studyDocumentId);

    List<Flashcard> findByStudyDocumentIdOrderByIdAsc(Long studyDocumentId);

    boolean existsByStudyDocumentId(Long studyDocumentId);

    void deleteByStudyDocumentId(Long studyDocumentId);
}
