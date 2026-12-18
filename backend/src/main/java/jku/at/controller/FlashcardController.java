package jku.at.controller;

import jakarta.validation.Valid;
import jku.at.dto.FlashcardProgressResponse;
import jku.at.dto.FlashcardResponse;
import jku.at.dto.FlashcardStatusRequest;
import jku.at.entity.User;
import jku.at.service.FlashcardDeckService;
import jku.at.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Karteikarten gehören immer zu einem Dokument, deshalb stehen Kurs- und Dokument-ID in der URL
@RestController
@RequestMapping("/api/courses/{courseId}/documents/{documentId}/flashcards")
public class FlashcardController {

    private final FlashcardDeckService flashcardDeckService;
    private final UserService userService;

    public FlashcardController(FlashcardDeckService flashcardDeckService, UserService userService) {
        this.flashcardDeckService = flashcardDeckService;
        this.userService = userService;
    }

    // GET /api/courses/5/documents/3/flashcards
    @GetMapping
    public List<FlashcardResponse> getFlashcards(@PathVariable Long courseId, @PathVariable Long documentId,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return flashcardDeckService.getFlashcards(courseId, documentId, currentUser(jwt));
    }

    // POST /api/courses/5/documents/3/flashcards (erzeugt die Karten mit  KI)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<FlashcardResponse> generateFlashcards(@PathVariable Long courseId, @PathVariable Long documentId,
                                                      @AuthenticationPrincipal Jwt jwt) {
        return flashcardDeckService.generateFlashcards(courseId, documentId, currentUser(jwt));
    }

    // GET /api/courses/5/documents/3/flashcards/progress  -> { total, correct, wrong, notAnswered }
    @GetMapping("/progress")
    public FlashcardProgressResponse getProgress(@PathVariable Long courseId, @PathVariable Long documentId,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return flashcardDeckService.getProgress(courseId, documentId, currentUser(jwt));
    }

    // POST /api/courses/5/documents/3/flashcards/reset  (alle Karten wieder auf NOT_ANSWERED)
    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetProgress(@PathVariable Long courseId, @PathVariable Long documentId,
                              @AuthenticationPrincipal Jwt jwt) {
        flashcardDeckService.resetProgress(courseId, documentId, currentUser(jwt));
    }

    // PATCH /api/courses/5/documents/3/flashcards/12  { "status": "CORRECT" }  (CORRECT, WRONG oder NOT_ANSWERED)
    @PatchMapping("/{flashcardId}")
    public FlashcardResponse updateStatus(@PathVariable Long courseId, @PathVariable Long documentId,
                                          @PathVariable Long flashcardId,
                                          @Valid @RequestBody FlashcardStatusRequest request,
                                          @AuthenticationPrincipal Jwt jwt) {
        return flashcardDeckService.updateStatus(courseId, documentId, flashcardId, request.status(),
                currentUser(jwt));
    }

    // DELETE /api/courses/5/documents/3/flashcards  (löscht den ganzen Stapel)
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFlashcards(@PathVariable Long courseId, @PathVariable Long documentId,
                                 @AuthenticationPrincipal Jwt jwt) {
        flashcardDeckService.deleteFlashcards(courseId, documentId, currentUser(jwt));
    }

    private User currentUser(Jwt jwt) {
        return userService.getCurrentUser(jwt);
    }
}
