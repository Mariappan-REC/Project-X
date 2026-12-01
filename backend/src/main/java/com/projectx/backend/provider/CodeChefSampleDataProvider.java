package com.projectx.backend.provider;

import com.projectx.backend.dto.BadgeDTO;
import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.dto.CodeChefStats;
import com.projectx.backend.model.DataProvenance;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Component
public class CodeChefSampleDataProvider implements CodeChefDataProvider {

    @Override
    public CodeChefStats fetchStats(String username) {
        String effectiveUsername = (username != null && !username.isBlank()) ? username : "user_projectx";

        // Generate synthetic rolling 365-day submission calendar for demonstration
        Map<String, Integer> sampleCalendar = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        Random rng = new Random(42); // Deterministic seed

        int activeDays = 0;
        int currentStreak = 0;
        int maxStreak = 0;
        int tempStreak = 0;

        for (int i = 365; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long epochSecond = day.atStartOfDay(ZoneOffset.UTC).toEpochSecond();

            // Simulate ~30% active days
            boolean isActive = rng.nextDouble() < 0.30;
            if (isActive) {
                int count = 1 + rng.nextInt(4);
                sampleCalendar.put(String.valueOf(epochSecond), count);
                activeDays++;
                tempStreak++;
                maxStreak = Math.max(maxStreak, tempStreak);
            } else {
                tempStreak = 0;
            }
        }
        currentStreak = tempStreak;

        List<CodeChefRatingHistory> sampleHistory = List.of(
                CodeChefRatingHistory.builder()
                        .contestCode("START105")
                        .contestName("Starters 105 Division 3")
                        .rating(1420)
                        .rank(3412)
                        .date("2024-10-18")
                        .timestamp(1729276800L)
                        .ratingChange(null)
                        .build(),
                CodeChefRatingHistory.builder()
                        .contestCode("START110")
                        .contestName("Starters 110 Division 3")
                        .rating(1485)
                        .rank(2190)
                        .date("2024-11-22")
                        .timestamp(1732300800L)
                        .ratingChange(65)
                        .build(),
                CodeChefRatingHistory.builder()
                        .contestCode("START115")
                        .contestName("Starters 115 Division 3")
                        .rating(1560)
                        .rank(1840)
                        .date("2024-12-27")
                        .timestamp(1735324800L)
                        .ratingChange(75)
                        .build(),
                CodeChefRatingHistory.builder()
                        .contestCode("START120")
                        .contestName("Starters 120 Division 2")
                        .rating(1630)
                        .rank(1240)
                        .date("2025-01-31")
                        .timestamp(1738348800L)
                        .ratingChange(70)
                        .build(),
                CodeChefRatingHistory.builder()
                        .contestCode("START125")
                        .contestName("Starters 125 Division 2")
                        .rating(1680)
                        .rank(980)
                        .date("2025-02-28")
                        .timestamp(1740768000L)
                        .ratingChange(50)
                        .build()
        );

        Map<String, Integer> diffMap = new LinkedHashMap<>();
        diffMap.put("School", 35);
        diffMap.put("Easy", 65);
        diffMap.put("Medium", 55);
        diffMap.put("Hard", 25);

        return CodeChefStats.builder()
                .username(effectiveUsername)
                .displayName("Demo Chef")
                .profileUrl("https://www.codechef.com/users/" + effectiveUsername)
                .avatarUrl("https://cdn.codechef.com/sites/all/themes/abessive/images/user_default_thumb.jpg")
                .country("India")
                .countryFlag("https://cdn.codechef.com/download/flags/24/in.png")
                .institution("National Institute of Technology")
                // Competitive Standings
                .rating(1680)
                .maxRating(1740)
                .stars("3★")
                .division("Div 2")
                .globalRank(9420)
                .countryRank(2150)
                .totalContests(14)
                // Problem Solving
                .solved(180)
                .practiceSolved(125)
                .contestSolved(55)
                .byDifficulty(diffMap)
                // Activity & Streak
                .totalActiveDays(activeDays > 0 ? activeDays : 112)
                .totalSubmissions(320)
                .currentStreak(currentStreak > 0 ? currentStreak : 6)
                .streak(currentStreak > 0 ? currentStreak : 6)
                .maxStreak(maxStreak > 0 ? maxStreak : 28)
                .activeYears(List.of(today.getYear(), today.getYear() - 1))
                .submissionCalendar(sampleCalendar)
                .ratingHistory(sampleHistory)
                .badgesCount(2)
                .badges(List.of(
                        new BadgeDTO("cc-b1", "Starters Knight", "Participated in 10+ Starters", "https://cdn.codechef.com/badges/starters.png"),
                        new BadgeDTO("cc-b2", "3-Star Coder", "Achieved 1600+ Rating", "https://cdn.codechef.com/badges/3star.png")
                ))
                .provenance(DataProvenance.SAMPLE)
                .lastRetrieved(Instant.now().toString())
                .errorMessage(null)
                .build();
    }

    @Override
    public String getProviderName() {
        return "SAMPLE";
    }
}
