package jku.at.controller;

import jakarta.validation.Valid;
import jku.at.dto.ChatRequest;
import jku.at.dto.ChatResponse;
import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.User;
import jku.at.service.DocumentChatService;
import jku.at.service.StudyDocumentService;
import jku.at.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Alle Endpoints arbeiten nur mit den Dokumenten vom eingeloggten User
@RestController
@RequestMapping("/api/documents")
public class StudyDocumentController {

    private final StudyDocumentService studyDocumentService;
    private final DocumentChatService documentChatService;
    private final UserService userService;

    public StudyDocumentController(StudyDocumentService studyDocumentService,
                                   DocumentChatService documentChatService,
                                   UserService userService) {
        this.studyDocumentService = studyDocumentService;
        this.documentChatService = documentChatService;
        this.userService = userService;
    }

    // GET /api/documents  -> eigene Dokumente, um die ID für den Chat zu finden
    @GetMapping
    public List<StudyDocumentResponse> getDocuments(@AuthenticationPrincipal Jwt jwt) {
        return studyDocumentService.getDocuments(currentUser(jwt));
    }

    // POST /api/documents/5/index  -> Dokument für den Chat vorbereiten (einmal pro Dokument)
    @PostMapping("/{id}/index")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void indexDocument(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        studyDocumentService.index(id, currentUser(jwt));
    }

    // POST /api/documents/5/chat  { "question": "Was ist BPMN?" }
    @PostMapping("/{id}/chat")
    public ChatResponse chat(@PathVariable Long id, @Valid @RequestBody ChatRequest request,
                             @AuthenticationPrincipal Jwt jwt) {
        String answer = documentChatService.ask(id, request.question(), currentUser(jwt));
        return new ChatResponse(answer);
    }

    // DELETE /api/documents/5/chat  -> Gesprächsverlauf zu diesem Dokument vergessen
    @DeleteMapping("/{id}/chat")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetChat(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        documentChatService.resetConversation(id, currentUser(jwt));
    }

    private User currentUser(Jwt jwt) {
        return userService.getCurrentUser(jwt);
    }
}
