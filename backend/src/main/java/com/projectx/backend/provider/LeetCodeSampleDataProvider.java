package com.projectx.backend.provider;

import com.projectx.backend.dto.*;
import com.projectx.backend.model.DataProvenance;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Component
public class LeetCodeSampleDataProvider implements LeetCodeDataProvider {

    @Override
    public LeetCodeStats fetchStats(String username) {
        String effectiveUsername = (username != null && !username.isBlank()) ? username : "user_projectx";

        // Generate synthetic rolling 365-day submission calendar for demonstration
        Map<String, Integer> sampleCalendar = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        Random rng = new Random(42); // Deterministic seed for sample stability

        int activeDays = 0;
        int currentStreak = 0;
        int maxStreak = 0;
        int tempStreak = 0;
        int pastYearSubmissions = 0;

        for (int i = 365; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long epochSecond = day.atStartOfDay(ZoneOffset.UTC).toEpochSecond();

            // Simulate realistic coding activity (~50% active days)
            boolean isActive = rng.nextDouble() < 0.52;
            if (isActive) {
                int count = 1 + rng.nextInt(6); // 1 to 6 submissions
                sampleCalendar.put(String.valueOf(epochSecond), count);
                activeDays++;
                pastYearSubmissions += count;
                tempStreak++;
                maxStreak = Math.max(maxStreak, tempStreak);
            } else {
                tempStreak = 0;
            }
        }
        currentStreak = tempStreak;

        return LeetCodeStats.builder()
                .username(effectiveUsername)
                .solved(450)
                .easySolved(180)
                .mediumSolved(210)
                .hardSolved(60)
                .ranking(24500)
                .avatarUrl("https://assets.leetcode.com/users/default_avatar.jpg")
                .profileUrl("https://leetcode.com/" + effectiveUsername)
                // Submissions & Acceptance Rate (Accepted Submissions / Total Submissions * 100)
                .acceptedSubmissions(550)
                .totalSubmissions(820)
                .pastYearSubmissions(pastYearSubmissions)
                .acceptanceRate(67.07)
                .easyAcceptedSubmissions(220)
                .easyTotalSubmissions(280)
                .easyAcceptanceRate(78.57)
                .mediumAcceptedSubmissions(250)
                .mediumTotalSubmissions(420)
                .mediumAcceptanceRate(59.52)
                .hardAcceptedSubmissions(80)
                .hardTotalSubmissions(120)
                .hardAcceptanceRate(66.67)
                // Total available platform questions
                .totalAvailableQuestions(4123)
                .easyAvailableQuestions(978)
                .mediumAvailableQuestions(2152)
                .hardAvailableQuestions(993)
                // Contest
                .contestRating(1684.50)
                .contestGlobalRanking(32100)
                .contestParticipationCount(14)
                // Activity & Calendar
                .streak(currentStreak)
                .maxStreak(maxStreak)
                .totalActiveDays(activeDays)
                .activeYears(List.of(today.getYear()))
                .submissionCalendar(sampleCalendar)
                // Badges
                .badgesCount(3)
                .badges(List.of(
                        new BadgeDTO("b1", "Annual Badge", "100 Days Badge 2026", "https://assets.leetcode.com/static_assets/others/100_1080_1080.png"),
                        new BadgeDTO("b2", "Annual Badge", "50 Days Badge 2026", "https://assets.leetcode.com/static_assets/others/50_1080_1080.png"),
                        new BadgeDTO("b3", "Study Plan", "Top Interview 150", "")
                ))
                .languages(List.of(
                        new LanguageStat("Java", 280),
                        new LanguageStat("Python", 110),
                        new LanguageStat("C++", 60)
                ))
                .topicStats(List.of(
                        new TopicStat("Array", 145),
                        new TopicStat("Dynamic Programming", 82),
                        new TopicStat("String", 76),
                        new TopicStat("Tree", 64),
                        new TopicStat("Graph", 48),
                        new TopicStat("Binary Search", 35)
                ))
                .recentSubmissions(List.of(
                        new RecentSubmission("Two Sum", "two-sum", "2 hours ago", "Accepted", "Java"),
                        new RecentSubmission("Longest Substring Without Repeating Characters", "longest-substring", "1 day ago", "Accepted", "Java"),
                        new RecentSubmission("Trapping Rain Water", "trapping-rain-water", "2 days ago", "Accepted", "Java"),
                        new RecentSubmission("Median of Two Sorted Arrays", "median-arrays", "3 days ago", "Accepted", "C++")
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
