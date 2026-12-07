package jku.at.controller;

import jakarta.validation.Valid;
import jku.at.dto.ChatRequest;
import jku.at.dto.ChatResponse;
import jku.at.service.DocumentChatService;
import jku.at.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/courses/{courseId}/chat")
public class DocumentChatController {
    private final DocumentChatService documentChatService;
    private final UserService userService;

    public DocumentChatController(DocumentChatService documentChatService, UserService userService) {
        this.documentChatService = documentChatService;
        this.userService = userService;
    }

    @PostMapping("/start")
    public ChatResponse startChat(@PathVariable Long courseId,
                                  @AuthenticationPrincipal Jwt jwt) {
        return documentChatService.startChat(courseId, userService.getCurrentUser(jwt));
    }

    @PostMapping
    public ChatResponse ask(@PathVariable Long courseId,
                            @Valid @RequestBody ChatRequest request,
                            @AuthenticationPrincipal Jwt jwt) {
        return documentChatService.ask(courseId, request.question(), userService.getCurrentUser(jwt));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endChat(@PathVariable Long courseId,
                        @AuthenticationPrincipal Jwt jwt) {
        documentChatService.endChat(courseId, userService.getCurrentUser(jwt));
    }
}
