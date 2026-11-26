package hei.school.domain;

/** A published grade out of 20, with what the student must be told about it. */
public record Grade(double value, boolean late, String exerciseTitle, String feedback) {
}
