package jku.at.controller;

import jku.at.dto.ChatResponse;
import jku.at.service.DocumentChatService;
import jku.at.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/{courseId}/documents/{documentId}chat")
public class DocumentChatController {
    private final DocumentChatService documentChatService;
    private final UserService userService;

    public DocumentChatController(DocumentChatService documentChatService, UserService userService) {
        this.documentChatService = documentChatService;
        this.userService = userService;
    }

    @PostMapping("/start")
    public ChatResponse startChat(@PathVariable Long courseId,
                                  @PathVariable Long documentId,
                                  @AuthenticationPrincipal Jwt jwt) {
        return documentChatService.startChat(courseId, documentId, userService.getCurrentUser(jwt));
    }


}
