package jku.at.repository;

import jku.at.entity.Flashcard;
import jku.at.entity.FlashcardStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FlashcardRepository extends JpaRepository<Flashcard, Long> {

    List<Flashcard> findByStudyDocumentId(Long studyDocumentId);

    List<Flashcard> findByStudyDocumentIdOrderByIdAsc(Long studyDocumentId);

    boolean existsByStudyDocumentId(Long studyDocumentId);

    void deleteByStudyDocumentId(Long studyDocumentId);

    Optional<Flashcard> findByIdAndStudyDocumentId(Long id, Long studyDocumentId);

    long countByStudyDocumentId(Long studyDocumentId);

    long countByStudyDocumentIdAndStatus(Long studyDocumentId, FlashcardStatus status);

    // Setzt alle Karten eines Dokuments mit einem einzigen UPDATE auf einen Status (für den Reset)
    @Modifying
    @Query("update Flashcard f set f.status = :status where f.studyDocument.id = :studyDocumentId")
    int updateStatusForDocument(@Param("studyDocumentId") Long studyDocumentId,
                                @Param("status") FlashcardStatus status);
}
