package hei.school;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import hei.school.domain.FixedDeadline;
import hei.school.domain.TimeLimit;

public class Exercise {

    private Long id;
    private Long teacherId;
    private String title;
    private String description;
    private double maxPoints;
    private LocalDate deadline;
    private Integer durationMinutes;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(Long teacherId) {
        this.teacherId = teacherId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getMaxPoints() {
        return maxPoints;
    }

    public void setMaxPoints(double maxPoints) {
        this.maxPoints = maxPoints;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public boolean hasTimeLimit() {
        return durationMinutes != null;
    }

    /** An exercise has windows, instead of being a special kind of exercise: it can have both. */
    public TimeLimit timeLimit(LocalDateTime startedAt) {
        return new TimeLimit(startedAt, Duration.ofMinutes(durationMinutes));
    }

    public boolean isLate(LocalDateTime submittedAt) {
        return deadline != null && new FixedDeadline(deadline).isLate(submittedAt);
    }
}
