package com.projectx.backend.provider;

import com.projectx.backend.dto.LeetCodeImportRequest;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.model.DataProvenance;
import lombok.extern.slf4j.Slf4j;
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
public class LeetCodeManualImportProvider implements LeetCodeDataProvider {

    private final ObjectMapper objectMapper;
    private final Path storagePath;

    @org.springframework.beans.factory.annotation.Autowired
    public LeetCodeManualImportProvider(
            ObjectMapper objectMapper,
            @org.springframework.beans.factory.annotation.Value("${projectx.leetcode.import-path:data/leetcode-import.json}") String importPath) {
        this.objectMapper = objectMapper;
        this.storagePath = Paths.get(importPath);
    }

    public LeetCodeManualImportProvider(ObjectMapper objectMapper) {
        this(objectMapper, "data/leetcode-import.json");
    }

    public LeetCodeManualImportProvider(ObjectMapper objectMapper, Path storagePath) {
        this.objectMapper = objectMapper;
        this.storagePath = storagePath;
    }

    @Override
    public LeetCodeStats fetchStats(String username) {
        if (!hasImportedData()) {
            return null;
        }

        try {
            LeetCodeStats stats = objectMapper.readValue(storagePath.toFile(), LeetCodeStats.class);
            if (username != null && !username.isBlank() && !username.equalsIgnoreCase(stats.getUsername())) {
                log.info("Imported data is for username '{}', requested username is '{}'", stats.getUsername(), username);
            }
            stats.setProvenance(DataProvenance.IMPORTED);
            return stats;
        } catch (Exception e) {
            log.warn("Failed to read imported LeetCode stats from {}: {}", storagePath, e.getMessage());
            return null;
        }
    }

    public LeetCodeStats saveImport(LeetCodeImportRequest request) throws IOException {
        Files.createDirectories(storagePath.getParent());

        int solved = request.getSolved() != null ? request.getSolved() : 0;
        int easy = request.getEasySolved() != null ? request.getEasySolved() : 0;
        int medium = request.getMediumSolved() != null ? request.getMediumSolved() : 0;
        int hard = request.getHardSolved() != null ? request.getHardSolved() : 0;

        if (solved == 0 && (easy + medium + hard) > 0) {
            solved = easy + medium + hard;
        }

        int ranking = request.getRanking() != null ? request.getRanking() : 0;
        String username = (request.getUsername() != null && !request.getUsername().isBlank())
                ? request.getUsername().trim()
                : "user_projectx";

        // Acceptance Rate calculation if not explicitly provided
        Double acceptanceRate = request.getAcceptanceRate();
        Integer acceptedSubmissions = request.getAcceptedSubmissions();
        Integer totalSubmissions = request.getTotalSubmissions();

        if (acceptanceRate == null && acceptedSubmissions != null && totalSubmissions != null && totalSubmissions > 0) {
            double rate = ((double) acceptedSubmissions / totalSubmissions) * 100.0;
            acceptanceRate = Math.round(rate * 100.0) / 100.0;
        }

        Map<String, Integer> calendar = request.getSubmissionCalendar();
        int maxStreak = request.getMaxStreak() != null ? request.getMaxStreak() : 0;
        if (maxStreak == 0 && calendar != null && !calendar.isEmpty()) {
            maxStreak = LeetCodePublicGraphQLProvider.calculateMaxStreakFromTimestamps(calendar);
        }

        int totalActiveDays = request.getTotalActiveDays() != null
                ? request.getTotalActiveDays()
                : (calendar != null ? calendar.size() : 0);

        Integer streak = request.getStreak();
        if (streak == null && calendar != null && !calendar.isEmpty()) {
            streak = LeetCodePublicGraphQLProvider.calculateCurrentStreakFromTimestamps(calendar);
        }
        Integer effectiveMaxStreak = (maxStreak > 0) ? Integer.valueOf(maxStreak) : (request.getMaxStreak() != null ? request.getMaxStreak() : null);

        LeetCodeStats stats = LeetCodeStats.builder()
                .username(username)
                .solved(solved)
                .easySolved(easy)
                .mediumSolved(medium)
                .hardSolved(hard)
                .ranking(ranking)
                .avatarUrl(request.getAvatarUrl())
                .profileUrl("https://leetcode.com/" + username)
                // Submissions & Acceptance Rate
                .acceptedSubmissions(acceptedSubmissions)
                .totalSubmissions(totalSubmissions)
                .pastYearSubmissions(request.getPastYearSubmissions() != null ? request.getPastYearSubmissions() : totalSubmissions)
                .acceptanceRate(acceptanceRate)
                // Available questions
                .totalAvailableQuestions(request.getTotalAvailableQuestions())
                .easyAvailableQuestions(request.getEasyAvailableQuestions())
                .mediumAvailableQuestions(request.getMediumAvailableQuestions())
                .hardAvailableQuestions(request.getHardAvailableQuestions())
                // Contest
                .contestRating(request.getContestRating())
                .contestGlobalRanking(request.getContestGlobalRanking())
                .contestParticipationCount(request.getContestParticipationCount())
                // Activity & Calendar
                .streak(streak)
                .maxStreak(effectiveMaxStreak)
                .totalActiveDays(totalActiveDays > 0 ? totalActiveDays : null)
                .activeYears(request.getActiveYears())
                .submissionCalendar(calendar)
                // Badges, Languages, Topics, Recent
                .badgesCount(request.getBadgesCount() != null ? request.getBadgesCount() : (request.getBadges() != null ? request.getBadges().size() : 0))
                .badges(request.getBadges())
                .languages(request.getLanguages())
                .topicStats(request.getTopicStats())
                .recentSubmissions(request.getRecentSubmissions())
                // Metadata
                .provenance(DataProvenance.IMPORTED)
                .lastRetrieved(Instant.now().toString())
                .errorMessage(null)
                .build();

        objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), stats);
        log.info("Saved imported LeetCode statistics for '{}' with calendar entries: {}", username, calendar != null ? calendar.size() : 0);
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
            log.warn("Failed to delete imported file {}: {}", storagePath, e.getMessage());
        }
    }

    @Override
    public String getProviderName() {
        return "IMPORTED";
    }
}
