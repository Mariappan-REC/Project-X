package com.projectx.backend.provider;

import com.projectx.backend.dto.*;
import com.projectx.backend.model.DataProvenance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Map;

@Slf4j
@Component
public class GeeksForGeeksManualImportProvider implements GeeksForGeeksDataProvider {

    private final ObjectMapper objectMapper;
    private final Path storagePath;

    @Autowired
    public GeeksForGeeksManualImportProvider(
            ObjectMapper objectMapper,
            @Value("${projectx.gfg.import-path:data/gfg-import.json}") String importPath) {
        this.objectMapper = objectMapper;
        this.storagePath = Paths.get(importPath);
    }

    public GeeksForGeeksManualImportProvider(ObjectMapper objectMapper) {
        this(objectMapper, "data/gfg-import.json");
    }

    public GeeksForGeeksManualImportProvider(ObjectMapper objectMapper, Path storagePath) {
        this.objectMapper = objectMapper;
        this.storagePath = storagePath;
    }

    @Override
    public GeeksForGeeksStats fetchStats(String username) {
        if (!hasImportedData()) {
            return null;
        }

        try {
            GeeksForGeeksStats stats = objectMapper.readValue(storagePath.toFile(), GeeksForGeeksStats.class);
            if (username != null && !username.isBlank() && !username.equalsIgnoreCase(stats.getUsername())) {
                log.info("Imported GFG data is for username '{}', but requested username is '{}'. Ignoring imported data to prevent contamination.", stats.getUsername(), username);
                return null;
            }
            stats.setProvenance(DataProvenance.IMPORTED);
            return stats;
        } catch (Exception e) {
            log.warn("Failed to read imported GeeksforGeeks stats from {}: {}", storagePath, e.getMessage());
            return null;
        }
    }

    public GeeksForGeeksStats saveImport(GeeksForGeeksImportRequest request) throws IOException {
        if (storagePath.getParent() != null) {
            Files.createDirectories(storagePath.getParent());
        }

        int school = request.getSchoolSolved() != null ? request.getSchoolSolved() : 0;
        int basic = request.getBasicSolved() != null ? request.getBasicSolved() : 0;
        int easy = request.getEasySolved() != null ? request.getEasySolved() : 0;
        int medium = request.getMediumSolved() != null ? request.getMediumSolved() : 0;
        int hard = request.getHardSolved() != null ? request.getHardSolved() : 0;

        int solved = request.getSolved() != null ? request.getSolved() : 0;
        if (solved == 0 && (school + basic + easy + medium + hard) > 0) {
            solved = school + basic + easy + medium + hard;
        }

        int score = request.getScore() != null ? request.getScore() : 0;
        int monthlyScore = request.getMonthlyScore() != null ? request.getMonthlyScore() : 0;
        int practicePoints = request.getPracticePoints() != null ? request.getPracticePoints() : score;

        String username = (request.getUsername() != null && !request.getUsername().isBlank())
                ? request.getUsername().trim()
                : "user_projectx";

        String profileUrl = (request.getProfileUrl() != null && !request.getProfileUrl().isBlank())
                ? request.getProfileUrl().trim()
                : "https://www.geeksforgeeks.org/user/" + username + "/";

        Map<String, Integer> calendar = request.getSubmissionCalendar();
        int maxStreak = request.getMaxStreak() != null ? request.getMaxStreak() : 0;
        if (maxStreak == 0 && calendar != null && !calendar.isEmpty()) {
            maxStreak = LeetCodePublicGraphQLProvider.calculateMaxStreakFromTimestamps(calendar);
        }

        Integer streak = request.getCurrentStreak() != null ? request.getCurrentStreak() : request.getStreak();
        if (streak == null && calendar != null && !calendar.isEmpty()) {
            streak = LeetCodePublicGraphQLProvider.calculateCurrentStreakFromTimestamps(calendar);
        }

        int totalActiveDays = request.getTotalActiveDays() != null
                ? request.getTotalActiveDays()
                : (calendar != null ? calendar.size() : 0);

        GeeksForGeeksStats stats = GeeksForGeeksStats.builder()
                .username(username)
                .displayName(request.getDisplayName() != null ? request.getDisplayName() : username)
                .profileUrl(profileUrl)
                .avatarUrl(request.getAvatarUrl() != null ? request.getAvatarUrl() : "https://media.geeksforgeeks.org/auth/profile/default.png")
                .institution(request.getInstitution())
                .instituteRank(request.getInstituteRank())
                .globalRank(request.getGlobalRank())
                .solved(solved)
                .score(score)
                .monthlyScore(monthlyScore)
                .practicePoints(practicePoints)
                .schoolSolved(school)
                .basicSolved(basic)
                .easySolved(easy)
                .mediumSolved(medium)
                .hardSolved(hard)
                .totalActiveDays(totalActiveDays > 0 ? totalActiveDays : null)
                .currentStreak(streak != null ? streak : 0)
                .maxStreak(maxStreak > 0 ? maxStreak : (streak != null ? streak : 0))
                .potdStreak(request.getPotdStreak())
                .activeYears(request.getActiveYears())
                .submissionCalendar(calendar)
                .badgesCount(request.getBadges() != null ? request.getBadges().size() : 0)
                .badges(request.getBadges())
                .languages(request.getLanguages())
                .topicStats(request.getTopicStats())
                .recentSubmissions(request.getRecentSubmissions())
                .provenance(DataProvenance.IMPORTED)
                .lastRetrieved(Instant.now().toString())
                .errorMessage(null)
                .build();

        objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), stats);
        log.info("Saved imported GeeksforGeeks statistics for '{}'", username);
        return stats;
    }

    public boolean hasImportedData() {
        File file = storagePath.toFile();
        return file.exists() && file.isFile() && file.length() > 0;
    }

    public void clearImportedData() {
        try {
            Files.deleteIfExists(storagePath);
        } catch (IOException e) {
            log.warn("Failed to delete imported GFG file {}: {}", storagePath, e.getMessage());
        }
    }

    @Override
    public String getProviderName() {
        return "IMPORTED";
    }
}
