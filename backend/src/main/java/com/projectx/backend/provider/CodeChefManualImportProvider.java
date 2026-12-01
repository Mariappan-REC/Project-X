package com.projectx.backend.provider;

import com.projectx.backend.dto.CodeChefImportRequest;
import com.projectx.backend.dto.CodeChefStats;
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
public class CodeChefManualImportProvider implements CodeChefDataProvider {

    private final ObjectMapper objectMapper;
    private final Path storagePath;

    @Autowired
    public CodeChefManualImportProvider(
            ObjectMapper objectMapper,
            @Value("${projectx.codechef.import-path:data/codechef-import.json}") String importPath) {
        this.objectMapper = objectMapper;
        this.storagePath = Paths.get(importPath);
    }

    public CodeChefManualImportProvider(ObjectMapper objectMapper) {
        this(objectMapper, "data/codechef-import.json");
    }

    public CodeChefManualImportProvider(ObjectMapper objectMapper, Path storagePath) {
        this.objectMapper = objectMapper;
        this.storagePath = storagePath;
    }

    @Override
    public CodeChefStats fetchStats(String username) {
        if (!hasImportedData()) {
            return null;
        }

        try {
            CodeChefStats stats = objectMapper.readValue(storagePath.toFile(), CodeChefStats.class);
            if (username != null && !username.isBlank() && !username.equalsIgnoreCase(stats.getUsername())) {
                log.info("Imported CodeChef data is for username '{}', but requested username is '{}'. Ignoring imported data.", stats.getUsername(), username);
                return null;
            }
            stats.setProvenance(DataProvenance.IMPORTED);
            return stats;
        } catch (Exception e) {
            log.warn("Failed to read imported CodeChef stats from {}: {}", storagePath, e.getMessage());
            return null;
        }
    }

    public CodeChefStats saveImport(CodeChefImportRequest request) throws IOException {
        if (storagePath.getParent() != null) {
            Files.createDirectories(storagePath.getParent());
        }

        String username = (request.getUsername() != null && !request.getUsername().isBlank())
                ? request.getUsername().trim()
                : "user_projectx";

        Integer rating = (request.getRating() != null && request.getRating() > 0) ? request.getRating() : null;
        Integer maxRating = request.getMaxRating() != null && request.getMaxRating() > 0 ? request.getMaxRating() : rating;
        String stars = request.getStars() != null && !request.getStars().isBlank() 
                ? request.getStars() 
                : (rating != null ? CodeChefCommunityApiProvider.computeStarsFromRating(rating) : null);
        String division = request.getDivision() != null && !request.getDivision().isBlank()
                ? request.getDivision()
                : (rating != null ? CodeChefCommunityApiProvider.computeDivisionFromRating(rating) : null);

        int solved = request.getSolved() != null ? request.getSolved() : 0;
        int practice = request.getPracticeSolved() != null ? request.getPracticeSolved() : solved;
        int contest = request.getContestSolved() != null ? request.getContestSolved() : 0;

        Map<String, Integer> calendar = request.getSubmissionCalendar();
        int totalActiveDays = request.getTotalActiveDays() != null
                ? request.getTotalActiveDays()
                : (calendar != null ? calendar.size() : (solved > 0 ? 1 : 0));

        Integer streak = request.getCurrentStreak() != null ? request.getCurrentStreak() : request.getStreak();
        int maxStreak = request.getMaxStreak() != null ? request.getMaxStreak() : (streak != null ? streak : 0);

        CodeChefStats stats = CodeChefStats.builder()
                .username(username)
                .displayName(request.getDisplayName() != null ? request.getDisplayName() : username)
                .profileUrl(request.getProfileUrl() != null ? request.getProfileUrl() : "https://www.codechef.com/users/" + username)
                .avatarUrl(request.getAvatarUrl() != null ? request.getAvatarUrl() : "https://cdn.codechef.com/sites/all/themes/abessive/images/user_default_thumb.jpg")
                .country(request.getCountry())
                .countryFlag(request.getCountryFlag())
                .institution(request.getInstitution())
                .rating(rating)
                .maxRating(maxRating)
                .stars(stars)
                .division(division)
                .globalRank(request.getGlobalRank() != null ? request.getGlobalRank() : 0)
                .countryRank(request.getCountryRank())
                .totalContests(request.getTotalContests() != null ? request.getTotalContests() : (request.getRatingHistory() != null ? request.getRatingHistory().size() : 0))
                .solved(solved)
                .practiceSolved(practice)
                .contestSolved(contest)
                .byDifficulty(request.getByDifficulty())
                .totalActiveDays(totalActiveDays)
                .totalSubmissions(request.getTotalSubmissions() != null ? request.getTotalSubmissions() : solved)
                .currentStreak(streak != null ? streak : 0)
                .streak(streak != null ? streak : 0)
                .maxStreak(maxStreak)
                .activeYears(request.getActiveYears())
                .submissionCalendar(calendar)
                .ratingHistory(request.getRatingHistory())
                .badgesCount(request.getBadges() != null ? request.getBadges().size() : 0)
                .badges(request.getBadges())
                .provenance(DataProvenance.IMPORTED)
                .lastRetrieved(Instant.now().toString())
                .errorMessage(null)
                .build();

        objectMapper.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), stats);
        log.info("Saved imported CodeChef statistics for '{}'", username);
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
            log.warn("Failed to delete imported CodeChef file {}: {}", storagePath, e.getMessage());
        }
    }

    @Override
    public String getProviderName() {
        return "IMPORTED";
    }
}
