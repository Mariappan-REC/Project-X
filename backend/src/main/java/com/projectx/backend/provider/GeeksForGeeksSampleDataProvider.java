package com.projectx.backend.provider;

import com.projectx.backend.dto.*;
import com.projectx.backend.model.DataProvenance;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Component
public class GeeksForGeeksSampleDataProvider implements GeeksForGeeksDataProvider {

    @Override
    public GeeksForGeeksStats fetchStats(String username) {
        String effectiveUsername = (username != null && !username.isBlank()) ? username : "user_projectx";

        // Generate synthetic rolling 365-day submission calendar for demonstration
        Map<String, Integer> sampleCalendar = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        Random rng = new Random(84); // Deterministic seed

        int activeDays = 0;
        int currentStreak = 0;
        int maxStreak = 0;
        int tempStreak = 0;

        for (int i = 365; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long epochSecond = day.atStartOfDay(ZoneOffset.UTC).toEpochSecond();

            // Simulate ~45% active days
            boolean isActive = rng.nextDouble() < 0.45;
            if (isActive) {
                int count = 1 + rng.nextInt(5);
                sampleCalendar.put(String.valueOf(epochSecond), count);
                activeDays++;
                tempStreak++;
                maxStreak = Math.max(maxStreak, tempStreak);
            } else {
                tempStreak = 0;
            }
        }
        currentStreak = tempStreak;

        return GeeksForGeeksStats.builder()
                .username(effectiveUsername)
                .displayName("Demo Geek")
                .profileUrl("https://www.geeksforgeeks.org/user/" + effectiveUsername + "/")
                .avatarUrl("https://media.geeksforgeeks.org/auth/profile/default.png")
                .institution("Geeks Institute of Technology")
                .instituteRank(12)
                .globalRank(14500)
                // Coding Metrics
                .solved(320)
                .score(1450)
                .monthlyScore(85)
                .practicePoints(1450)
                // Difficulty Distribution (45 + 85 + 110 + 65 + 15 = 320)
                .schoolSolved(45)
                .basicSolved(85)
                .easySolved(110)
                .mediumSolved(65)
                .hardSolved(15)
                // Activity & Streak
                .totalActiveDays(activeDays > 0 ? activeDays : 164)
                .currentStreak(currentStreak)
                .maxStreak(maxStreak > 0 ? maxStreak : 42)
                .potdStreak(18)
                .activeYears(List.of(today.getYear(), today.getYear() - 1))
                .submissionCalendar(sampleCalendar)
                // Badges
                .badgesCount(3)
                .badges(List.of(
                        new BadgeDTO("gfg-b1", "POTD Badge", "100 Days Problem of the Day", "https://media.geeksforgeeks.org/auth/profile/badge-potd-100.png"),
                        new BadgeDTO("gfg-b2", "Streak Badge", "Geek Streak 30", "https://media.geeksforgeeks.org/auth/profile/badge-streak-30.png"),
                        new BadgeDTO("gfg-b3", "Contributor", "Campus Mantri", "")
                ))
                // Languages
                .languages(List.of(
                        new LanguageStat("Java", 180),
                        new LanguageStat("C++", 95),
                        new LanguageStat("Python", 45)
                ))
                // Topic Stats
                .topicStats(List.of(
                        new TopicStat("Array", 95),
                        new TopicStat("Strings", 60),
                        new TopicStat("Hashing", 45),
                        new TopicStat("Tree", 35),
                        new TopicStat("Dynamic Programming", 30),
                        new TopicStat("Graph", 25),
                        new TopicStat("Searching", 30)
                ))
                // Recent Submissions
                .recentSubmissions(List.of(
                        new RecentSubmission("Kadane's Algorithm", "kadanes-algorithm", "3 hours ago", "Accepted", "Java"),
                        new RecentSubmission("Parenthesis Checker", "parenthesis-checker", "1 day ago", "Accepted", "Java"),
                        new RecentSubmission("Detect Loop in Linked List", "detect-loop-in-linked-list", "2 days ago", "Accepted", "C++"),
                        new RecentSubmission("Subarray with Given Sum", "subarray-with-given-sum", "3 days ago", "Accepted", "Java"),
                        new RecentSubmission("Check for BST", "check-for-bst", "5 days ago", "Accepted", "Java")
                ))
                // Metadata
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
