package jku.at.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Daten, die das Frontend zum Anlegen oder Bearbeiten eines Kurses schickt.
// Nummer und Semester sind optional, nur der Name muss ausgefüllt sein.
public record CourseRequest(
        @NotBlank String name,
        @Size(max = 20) String courseNumber,
        @Size(max = 20) String semester) {
}
