package jku.at.controller;

import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.User;
import jku.at.service.StudyDocumentService;
import jku.at.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// Dokumente hängen immer an einem Kurs, deshalb steht die Kurs-ID mit in der URL
@RestController
@RequestMapping("/api/courses/{courseId}/documents")
public class StudyDocumentController {

    private final StudyDocumentService documentService;
    private final UserService userService;

    public StudyDocumentController(StudyDocumentService documentService, UserService userService) {
        this.documentService = documentService;
        this.userService = userService;
    }

    // GET /api/courses/5/documents
    @GetMapping
    public List<StudyDocumentResponse> getDocuments(@PathVariable Long courseId, @AuthenticationPrincipal Jwt jwt) {
        return documentService.getDocuments(courseId, currentUser(jwt));
    }

    // GET /api/courses/5/documents/3
    @GetMapping("/{documentId}")
    public StudyDocumentResponse getDocument(@PathVariable Long courseId, @PathVariable Long documentId,
                                             @AuthenticationPrincipal Jwt jwt) {
        return documentService.getDocument(courseId, documentId, currentUser(jwt));
    }

    // POST /api/courses/5/documents  (Formular mit dem PDF im Feld "file")
    // multipart/form-data, damit Swagger einen Button zum Datei auswählen anzeigt
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public StudyDocumentResponse uploadDocument(@PathVariable Long courseId, @RequestParam("file") MultipartFile file,
                                                @AuthenticationPrincipal Jwt jwt) {
        return documentService.uploadDocument(courseId, file, currentUser(jwt));
    }

    // DELETE /api/courses/5/documents/3
    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long courseId, @PathVariable Long documentId,
                               @AuthenticationPrincipal Jwt jwt) {
        documentService.deleteDocument(courseId, documentId, currentUser(jwt));
    }

    private User currentUser(Jwt jwt) {
        return userService.getCurrentUser(jwt);
    }
}
