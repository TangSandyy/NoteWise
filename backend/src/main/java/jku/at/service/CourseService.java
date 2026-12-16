package jku.at.service;

import jku.at.dto.CourseRequest;
import jku.at.dto.CourseResponse;
import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.CourseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CourseService {

    private final CourseRepository courseRepository;
    private final DocumentIndexingService indexingService;
    private final FileStorageService fileStorageService;

    public CourseService(CourseRepository courseRepository, DocumentIndexingService indexingService,
                         FileStorageService fileStorageService) {
        this.courseRepository = courseRepository;
        this.indexingService = indexingService;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> getCourses(User user) {
        return courseRepository.findByUserId(user.getId()).stream()
                .map(CourseResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CourseResponse getCourse(Long id, User user) {
        return CourseResponse.from(findOwnCourse(id, user));
    }

    public CourseResponse createCourse(CourseRequest request, User user) {
        Course course = new Course();
        applyRequest(course, request);
        course.setUser(user);

        return CourseResponse.from(courseRepository.save(course));
    }

    public CourseResponse updateCourse(Long id, CourseRequest request, User user) {
        Course course = findOwnCourse(id, user);
        applyRequest(course, request);
        return CourseResponse.from(course);
    }

    // Die Dokumente werden über cascade mitgelöscht, ihre Chunks und PDFs liegen aber außerhalb der Tabellen
    public void deleteCourse(Long id, User user) {
        Course course = findOwnCourse(id, user);
        List<String> storagePaths = course.getDocuments().stream()
                .map(StudyDocument::getStoragePath)
                .toList();
        course.getDocuments().forEach(document -> indexingService.removeFromIndex(document.getId()));

        courseRepository.delete(course);
        courseRepository.flush();
        storagePaths.forEach(fileStorageService::delete);
    }

    // Übernimmt die Felder aus der Anfrage, damit Anlegen und Bearbeiten gleich funktionieren
    private void applyRequest(Course course, CourseRequest request) {
        course.setName(request.name());
        course.setCourseNumber(request.courseNumber());
        course.setSemester(request.semester());
    }

    // Kurse von anderen Usern gibt es für einen selbst nicht, deshalb 404 statt 403
    private Course findOwnCourse(Long id, User user) {
        return courseRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Kurs mit ID " + id + " nicht gefunden"));
    }
}
