package com.projectx.backend.provider;

import com.projectx.backend.dto.BadgeDTO;
import com.projectx.backend.dto.LanguageStat;
import com.projectx.backend.dto.LeetCodeStats;
import com.projectx.backend.dto.RecentSubmission;
import com.projectx.backend.dto.TopicStat;
import com.projectx.backend.model.DataProvenance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Slf4j
@Component
public class LeetCodePublicGraphQLProvider implements LeetCodeDataProvider {

    private static final String LEETCODE_GRAPHQL_URL = "https://leetcode.com/graphql";
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier;

    @org.springframework.beans.factory.annotation.Autowired
    public LeetCodePublicGraphQLProvider(ObjectMapper objectMapper, com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier) {
        this.objectMapper = objectMapper;
        this.failureClassifier = failureClassifier != null ? failureClassifier : new com.projectx.backend.sync.service.SynchronizationFailureClassifier();
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public LeetCodePublicGraphQLProvider(ObjectMapper objectMapper) {
        this(objectMapper, new com.projectx.backend.sync.service.SynchronizationFailureClassifier());
    }

    @Override
    public LeetCodeStats fetchStats(String username) throws Exception {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("LeetCode username cannot be blank");
        }

        String cleanUsername = username.trim();
        String query = """
            query getUserProfileComplete($username: String!) {
              matchedUser(username: $username) {
                username
                profile {
                  ranking
                  userAvatar
                  realName
                }
                submitStatsGlobal {
                  acSubmissionNum {
                    difficulty
                    count
                    submissions
                  }
                  totalSubmissionNum {
                    difficulty
                    count
                    submissions
                  }
                }
                userCalendar {
                  activeYears
                  streak
                  totalActiveDays
                  submissionCalendar
                }
                badges {
                  id
                  name
                  displayName
                  icon
                }
                languageProblemCount {
                  languageName
                  problemsSolved
                }
                tagProblemCounts {
                  advanced {
                    tagName
                    problemsSolved
                  }
                  intermediate {
                    tagName
                    problemsSolved
                  }
                  fundamental {
                    tagName
                    problemsSolved
                  }
                }
              }
              userContestRanking(username: $username) {
                attendedContestsCount
                rating
                globalRanking
                totalParticipants
                topPercentage
              }
              allQuestionsCount {
                difficulty
                count
              }
              recentAcSubmissionList(username: $username, limit: 10) {
                id
                title
                titleSlug
                timestamp
              }
            }
            """;

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("query", query);
        requestBody.put("variables", Map.of("username", cleanUsername));

        String jsonPayload = objectMapper.writeValueAsString(requestBody);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(LEETCODE_GRAPHQL_URL))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Origin", "https://leetcode.com")
                .header("Referer", "https://leetcode.com/" + cleanUsername)
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();

        log.debug("Dispatching complete GraphQL query for LeetCode user '{}'", cleanUsername);

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 429) {
            String retryAfter = response.headers().firstValue("Retry-After").orElse(null);
            Duration cooldown = failureClassifier.parseRetryAfter(retryAfter, Instant.now(), Duration.ofMinutes(15));
            log.warn("LeetCode GraphQL endpoint returned HTTP 429 Too Many Requests (Retry-After: {}, cooldown: {}s)", retryAfter, cooldown.toSeconds());
            throw new com.projectx.backend.sync.exception.ProviderRateLimitException("LEETCODE", "LeetCode rate limited with HTTP 429", cooldown, retryAfter);
        }

        if (response.statusCode() != 200) {
            log.warn("LeetCode GraphQL endpoint responded with HTTP status {}", response.statusCode());
            throw new IOException("LeetCode API returned HTTP status " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());

        if (root.has("errors") && !root.get("errors").isEmpty()) {
            String errorMsg = root.get("errors").get(0).path("message").asText("GraphQL error");
            log.warn("LeetCode GraphQL returned error: {}", errorMsg);
            throw new IOException("LeetCode GraphQL error: " + errorMsg);
        }

        JsonNode data = root.path("data");
        JsonNode matchedUser = data.path("matchedUser");

        if (matchedUser.isMissingNode() || matchedUser.isNull()) {
            throw new IllegalArgumentException("LeetCode user '" + cleanUsername + "' not found.");
        }

        JsonNode profile = matchedUser.path("profile");
        int ranking = profile.path("ranking").asInt(0);
        String avatarUrl = profile.path("userAvatar").asText(null);

        // 1. Parse Submissions & Solved Counts (Distinguishing unique solved from submission counts)
        int totalSolved = 0;
        int easySolved = 0;
        int mediumSolved = 0;
        int hardSolved = 0;

        int acceptedSubmissions = 0;
        int easyAcceptedSubmissions = 0;
        int mediumAcceptedSubmissions = 0;
        int hardAcceptedSubmissions = 0;

        int totalSubmissions = 0;
        int easyTotalSubmissions = 0;
        int mediumTotalSubmissions = 0;
        int hardTotalSubmissions = 0;

        JsonNode submitStats = matchedUser.has("submitStatsGlobal") && !matchedUser.get("submitStatsGlobal").isNull()
                ? matchedUser.path("submitStatsGlobal")
                : matchedUser.path("submitStats");

        JsonNode acSubmissions = submitStats.path("acSubmissionNum");
        if (acSubmissions.isArray()) {
            for (JsonNode item : acSubmissions) {
                String diff = item.path("difficulty").asText("");
                int uniqueCount = item.path("count").asInt(0);
                int subCount = item.path("submissions").asInt(0);

                switch (diff.toLowerCase()) {
                    case "all" -> {
                        totalSolved = uniqueCount;
                        acceptedSubmissions = subCount;
                    }
                    case "easy" -> {
                        easySolved = uniqueCount;
                        easyAcceptedSubmissions = subCount;
                    }
                    case "medium" -> {
                        mediumSolved = uniqueCount;
                        mediumAcceptedSubmissions = subCount;
                    }
                    case "hard" -> {
                        hardSolved = uniqueCount;
                        hardAcceptedSubmissions = subCount;
                    }
                }
            }
        }

        JsonNode allSubmissions = submitStats.path("totalSubmissionNum");
        if (allSubmissions.isArray()) {
            for (JsonNode item : allSubmissions) {
                String diff = item.path("difficulty").asText("");
                int subCount = item.path("submissions").asInt(0);

                switch (diff.toLowerCase()) {
                    case "all" -> totalSubmissions = subCount;
                    case "easy" -> easyTotalSubmissions = subCount;
                    case "medium" -> mediumTotalSubmissions = subCount;
                    case "hard" -> hardTotalSubmissions = subCount;
                }
            }
        }

        // Calculate Acceptance Rates (Accepted Submissions / Total Submissions * 100) with two decimal places
        Double acceptanceRate = calculateRate(acceptedSubmissions, totalSubmissions);
        Double easyAcceptanceRate = calculateRate(easyAcceptedSubmissions, easyTotalSubmissions);
        Double mediumAcceptanceRate = calculateRate(mediumAcceptedSubmissions, mediumTotalSubmissions);
        Double hardAcceptanceRate = calculateRate(hardAcceptedSubmissions, hardTotalSubmissions);

        // 2. Parse Available Questions count
        int totalAvailable = 0;
        int easyAvailable = 0;
        int mediumAvailable = 0;
        int hardAvailable = 0;

        JsonNode allQuestions = data.path("allQuestionsCount");
        if (allQuestions.isArray()) {
            for (JsonNode q : allQuestions) {
                String diff = q.path("difficulty").asText("");
                int count = q.path("count").asInt(0);
                switch (diff.toLowerCase()) {
                    case "all" -> totalAvailable = count;
                    case "easy" -> easyAvailable = count;
                    case "medium" -> mediumAvailable = count;
                    case "hard" -> hardAvailable = count;
                }
            }
        }

        // 3. Parse Calendar & Heatmap Activity
        Integer recordedMaxStreak = null;
        Integer totalActiveDays = null;
        List<Integer> activeYears = new ArrayList<>();
        Map<String, Integer> submissionCalendar = new LinkedHashMap<>();
        int maxStreak = 0;

        JsonNode userCalendar = matchedUser.path("userCalendar");
        if (!userCalendar.isMissingNode() && !userCalendar.isNull()) {
            if (userCalendar.has("streak") && !userCalendar.get("streak").isNull()) {
                recordedMaxStreak = userCalendar.get("streak").asInt(0);
            }
            if (userCalendar.has("totalActiveDays") && !userCalendar.get("totalActiveDays").isNull()) {
                totalActiveDays = userCalendar.get("totalActiveDays").asInt(0);
            }

            JsonNode yearsNode = userCalendar.path("activeYears");
            if (yearsNode.isArray()) {
                for (JsonNode y : yearsNode) {
                    activeYears.add(y.asInt());
                }
            }

            String calJsonStr = userCalendar.path("submissionCalendar").asText("");
            if (calJsonStr != null && !calJsonStr.isBlank() && !calJsonStr.equals("{}")) {
                try {
                    JsonNode calNode = objectMapper.readTree(calJsonStr);
                    Iterator<Map.Entry<String, JsonNode>> fields = calNode.properties().iterator();
                    while (fields.hasNext()) {
                        Map.Entry<String, JsonNode> entry = fields.next();
                        submissionCalendar.put(entry.getKey(), entry.getValue().asInt(0));
                    }
                    maxStreak = calculateMaxStreakFromTimestamps(submissionCalendar);
                } catch (Exception e) {
                    log.warn("Failed to parse submissionCalendar JSON string: {}", e.getMessage());
                }
            }
        }

        // Calculate true current streak from submission calendar timestamps
        int currentStreak = calculateCurrentStreakFromTimestamps(submissionCalendar);
        int effectiveMaxStreak = Math.max(maxStreak, recordedMaxStreak != null ? recordedMaxStreak : 0);

        // 4. Parse Contest Metrics
        Double contestRating = null;
        Integer contestGlobalRanking = null;
        Integer contestParticipationCount = null;

        JsonNode contest = data.path("userContestRanking");
        if (!contest.isMissingNode() && !contest.isNull()) {
            if (contest.has("rating") && !contest.get("rating").isNull()) {
                contestRating = Math.round(contest.get("rating").asDouble() * 100.0) / 100.0;
            }
            if (contest.has("globalRanking") && !contest.get("globalRanking").isNull()) {
                contestGlobalRanking = contest.get("globalRanking").asInt();
            }
            if (contest.has("attendedContestsCount") && !contest.get("attendedContestsCount").isNull()) {
                contestParticipationCount = contest.get("attendedContestsCount").asInt();
            }
        }

        // 5. Parse Badges
        List<BadgeDTO> badges = new ArrayList<>();
        JsonNode badgesNode = matchedUser.path("badges");
        if (badgesNode.isArray()) {
            for (JsonNode b : badgesNode) {
                badges.add(BadgeDTO.builder()
                        .id(b.path("id").asText(""))
                        .name(b.path("name").asText(""))
                        .displayName(b.path("displayName").asText(b.path("name").asText("Badge")))
                        .icon(b.path("icon").asText(""))
                        .build());
            }
        }

        // 6. Parse Languages Used
        List<LanguageStat> languages = new ArrayList<>();
        JsonNode langNode = matchedUser.path("languageProblemCount");
        if (langNode.isArray()) {
            for (JsonNode l : langNode) {
                languages.add(new LanguageStat(
                        l.path("languageName").asText("Unknown"),
                        l.path("problemsSolved").asInt(0)
                ));
            }
        }

        // 7. Parse Topics (advanced, intermediate, fundamental)
        List<TopicStat> topicStats = new ArrayList<>();
        JsonNode tagCounts = matchedUser.path("tagProblemCounts");
        if (!tagCounts.isMissingNode() && !tagCounts.isNull()) {
            collectTopicStats(tagCounts.path("advanced"), topicStats);
            collectTopicStats(tagCounts.path("intermediate"), topicStats);
            collectTopicStats(tagCounts.path("fundamental"), topicStats);
            // Sort topics by solved count descending
            topicStats.sort((a, b) -> Integer.compare(b.getSolvedCount(), a.getSolvedCount()));
        }

        // 8. Parse Recent Submissions
        List<RecentSubmission> recentSubmissions = new ArrayList<>();
        JsonNode recentList = data.path("recentAcSubmissionList");
        if (recentList.isArray()) {
            for (JsonNode sub : recentList) {
                String title = sub.path("title").asText("");
                String slug = sub.path("titleSlug").asText("");
                String tsRaw = sub.path("timestamp").asText("");
                String formattedTime = formatTimestamp(tsRaw);

                recentSubmissions.add(RecentSubmission.builder()
                        .title(title)
                        .titleSlug(slug)
                        .timestamp(formattedTime)
                        .statusDisplay("Accepted")
                        .lang("Solution")
                        .build());
            }
        }

        return LeetCodeStats.builder()
                .username(cleanUsername)
                .solved(totalSolved)
                .easySolved(easySolved)
                .mediumSolved(mediumSolved)
                .hardSolved(hardSolved)
                .ranking(ranking)
                .avatarUrl(avatarUrl)
                .profileUrl("https://leetcode.com/" + cleanUsername)
                // Submissions & Accuracy
                .acceptedSubmissions(acceptedSubmissions > 0 ? acceptedSubmissions : null)
                .totalSubmissions(totalSubmissions > 0 ? totalSubmissions : null)
                .pastYearSubmissions(totalSubmissions > 0 ? totalSubmissions : null)
                .acceptanceRate(acceptanceRate)
                .easyAcceptedSubmissions(easyAcceptedSubmissions > 0 ? easyAcceptedSubmissions : null)
                .easyTotalSubmissions(easyTotalSubmissions > 0 ? easyTotalSubmissions : null)
                .easyAcceptanceRate(easyAcceptanceRate)
                .mediumAcceptedSubmissions(mediumAcceptedSubmissions > 0 ? mediumAcceptedSubmissions : null)
                .mediumTotalSubmissions(mediumTotalSubmissions > 0 ? mediumTotalSubmissions : null)
                .mediumAcceptanceRate(mediumAcceptanceRate)
                .hardAcceptedSubmissions(hardAcceptedSubmissions > 0 ? hardAcceptedSubmissions : null)
                .hardTotalSubmissions(hardTotalSubmissions > 0 ? hardTotalSubmissions : null)
                .hardAcceptanceRate(hardAcceptanceRate)
                // Available questions
                .totalAvailableQuestions(totalAvailable > 0 ? totalAvailable : null)
                .easyAvailableQuestions(easyAvailable > 0 ? easyAvailable : null)
                .mediumAvailableQuestions(mediumAvailable > 0 ? mediumAvailable : null)
                .hardAvailableQuestions(hardAvailable > 0 ? hardAvailable : null)
                // Contests
                .contestRating(contestRating)
                .contestGlobalRanking(contestGlobalRanking)
                .contestParticipationCount(contestParticipationCount)
                // Activity & Heatmap
                .streak(currentStreak)
                .maxStreak(effectiveMaxStreak > 0 ? effectiveMaxStreak : null)
                .totalActiveDays(totalActiveDays)
                .activeYears(activeYears.isEmpty() ? null : activeYears)
                .submissionCalendar(submissionCalendar.isEmpty() ? null : submissionCalendar)
                // Badges, Languages, Topics, Recent
                .badgesCount(badges.size())
                .badges(badges)
                .languages(languages)
                .topicStats(topicStats)
                .recentSubmissions(recentSubmissions)
                // Metadata
                .provenance(DataProvenance.LIVE)
                .lastRetrieved(Instant.now().toString())
                .errorMessage(null)
                .build();
    }

    private static Double calculateRate(int accepted, int total) {
        if (total <= 0 || accepted <= 0) return null;
        double rate = ((double) accepted / total) * 100.0;
        return Math.round(rate * 100.0) / 100.0;
    }

    private static void collectTopicStats(JsonNode node, List<TopicStat> list) {
        if (node.isArray()) {
            for (JsonNode t : node) {
                String name = t.path("tagName").asText("");
                int count = t.path("problemsSolved").asInt(0);
                if (!name.isBlank() && count > 0) {
                    list.add(new TopicStat(name, count));
                }
            }
        }
    }

    public static int calculateCurrentStreakFromTimestamps(Map<String, Integer> calendar) {
        if (calendar == null || calendar.isEmpty()) return 0;

        Set<Long> days = new HashSet<>();
        for (String tsStr : calendar.keySet()) {
            try {
                long ts = Long.parseLong(tsStr);
                days.add(ts / 86400L);
            } catch (NumberFormatException ignored) {}
        }

        if (days.isEmpty()) return 0;

        long todayDay = Instant.now().getEpochSecond() / 86400L;
        long checkDay = todayDay;

        // If no submission today, check if yesterday was active
        if (!days.contains(todayDay)) {
            checkDay = todayDay - 1L;
            if (!days.contains(checkDay)) {
                return 0; // Current streak is 0
            }
        }

        int currentStreak = 0;
        while (days.contains(checkDay)) {
            currentStreak++;
            checkDay--;
        }

        return currentStreak;
    }

    public static int calculateMaxStreakFromTimestamps(Map<String, Integer> calendar) {
        if (calendar == null || calendar.isEmpty()) return 0;

        List<Long> days = new ArrayList<>();
        for (String tsStr : calendar.keySet()) {
            try {
                long ts = Long.parseLong(tsStr);
                // Normalize timestamp to start of day in UTC (86400 seconds)
                long dayNumber = ts / 86400L;
                days.add(dayNumber);
            } catch (NumberFormatException ignored) {
            }
        }

        if (days.isEmpty()) return 0;
        Collections.sort(days);

        int maxStreak = 1;
        int currentStreak = 1;

        for (int i = 1; i < days.size(); i++) {
            long diff = days.get(i) - days.get(i - 1);
            if (diff == 1L) {
                currentStreak++;
                maxStreak = Math.max(maxStreak, currentStreak);
            } else if (diff > 1L) {
                currentStreak = 1;
            }
        }

        return maxStreak;
    }

    private static String formatTimestamp(String tsStr) {
        try {
            long epochSeconds = Long.parseLong(tsStr);
            Instant instant = Instant.ofEpochSecond(epochSeconds);
            Duration diff = Duration.between(instant, Instant.now());

            long days = diff.toDays();
            if (days > 30) {
                return (days / 30) + " months ago";
            } else if (days > 0) {
                return days + (days == 1 ? " day ago" : " days ago");
            }

            long hours = diff.toHours();
            if (hours > 0) {
                return hours + (hours == 1 ? " hour ago" : " hours ago");
            }

            long minutes = diff.toMinutes();
            return Math.max(1, minutes) + " minutes ago";
        } catch (Exception e) {
            return "Recently";
        }
    }

    @Override
    public String getProviderName() {
        return "LIVE";
    }
}
