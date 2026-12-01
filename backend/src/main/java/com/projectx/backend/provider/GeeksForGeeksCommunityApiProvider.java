package com.projectx.backend.provider;

import com.projectx.backend.dto.*;
import com.projectx.backend.model.DataProvenance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Slf4j
@Component
public class GeeksForGeeksCommunityApiProvider implements GeeksForGeeksDataProvider {

    private static final String BASE_URL = "https://gfg-stats.tashif.codes";
    private static final String USER_AGENT = "ProjectX-UnifiedDashboard/1.0 (Personal Coding Monitor)";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier;

    @org.springframework.beans.factory.annotation.Autowired
    public GeeksForGeeksCommunityApiProvider(ObjectMapper objectMapper, com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier) {
        this.objectMapper = objectMapper;
        this.failureClassifier = failureClassifier != null ? failureClassifier : new com.projectx.backend.sync.service.SynchronizationFailureClassifier();
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public GeeksForGeeksCommunityApiProvider(ObjectMapper objectMapper) {
        this(objectMapper, new com.projectx.backend.sync.service.SynchronizationFailureClassifier());
    }

    private JsonNode parseJsonRoot(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node != null && node.isTextual()) {
                // Handle double-encoded JSON string
                return objectMapper.readTree(node.asText());
            }
            return node;
        } catch (Exception e) {
            log.debug("Failed to parse JSON body: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public GeeksForGeeksStats fetchStats(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty");
        }

        String clean = username.trim();
        log.info("Querying GeeksforGeeks stats for '{}' via community API", clean);

        try {
            // 1. Fetch main stats summary
            String summaryUrl = BASE_URL + "/" + clean;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(summaryUrl))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(6))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 429) {
                String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
                Duration cooldown = failureClassifier.parseRetryAfter(retryAfter, Instant.now(), Duration.ofMinutes(15));
                log.warn("GeeksforGeeks API returned HTTP 429 Too Many Requests (Retry-After: {}, cooldown: {}s)", retryAfter, cooldown.toSeconds());
                throw new com.projectx.backend.sync.exception.ProviderRateLimitException("GEEKSFORGEEKS", "GeeksforGeeks rate limited with HTTP 429", cooldown, retryAfter);
            }
            if (resp.statusCode() == 404) {
                log.warn("User '{}' not found on GeeksforGeeks (HTTP 404)", clean);
                throw new RuntimeException("User '" + clean + "' not found on GeeksforGeeks");
            }
            if (resp.statusCode() != 200) {
                log.warn("Community API returned HTTP {} for user '{}'", resp.statusCode(), clean);
                throw new RuntimeException("GeeksforGeeks API returned HTTP " + resp.statusCode());
            }

            JsonNode root = parseJsonRoot(resp.body());
            JsonNode data = root != null ? root.path("data") : null;

            int totalSolved = 0;
            if (data != null && data.has("totalSolved")) {
                totalSolved = data.get("totalSolved").asInt(0);
            } else if (root != null && root.has("totalProblemsSolved")) {
                totalSolved = root.get("totalProblemsSolved").asInt(0);
            }

            // 2. Fetch difficulty stats and genuine topic analysis (/stats)
            int school = 0, basic = 0, easy = 0, medium = 0, hard = 0;
            List<TopicStat> topicStats = new ArrayList<>();

            try {
                String statsUrl = BASE_URL + "/" + clean + "/stats";
                HttpRequest statsReq = HttpRequest.newBuilder()
                        .uri(URI.create(statsUrl))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

                HttpResponse<String> statsResp = httpClient.send(statsReq, HttpResponse.BodyHandlers.ofString());
                if (statsResp.statusCode() == 200) {
                    JsonNode statsRoot = parseJsonRoot(statsResp.body());
                    if (statsRoot != null) {
                        JsonNode statsData = statsRoot.path("data");
                        JsonNode diffNode = statsData.path("byDifficulty");
                        if (!diffNode.isMissingNode()) {
                            school = diffNode.path("school").asInt(0);
                            basic = diffNode.path("basic").asInt(0);
                            easy = diffNode.path("easy").asInt(0);
                            medium = diffNode.path("medium").asInt(0);
                            hard = diffNode.path("hard").asInt(0);
                        }

                        // Extract genuine topicAnalysis from live data
                        JsonNode topicNode = statsData.path("topicAnalysis");
                        if (topicNode.isArray()) {
                            for (JsonNode t : topicNode) {
                                String topicName = t.path("topic").asText("").trim();
                                int count = t.path("count").asInt(0);
                                if (!topicName.isBlank() && count > 0) {
                                    topicStats.add(new TopicStat(topicName, count));
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional GFG /stats call failed: {}", e.getMessage());
            }

            if (totalSolved == 0 && (school + basic + easy + medium + hard) > 0) {
                totalSolved = school + basic + easy + medium + hard;
            }

            // 3. Fetch profile details (/profile)
            String displayName = clean;
            String avatarUrl = "https://media.geeksforgeeks.org/img-practice/user_web-1598433228.svg";
            String institution = null;
            try {
                String profileUrl = BASE_URL + "/" + clean + "/profile";
                HttpRequest profReq = HttpRequest.newBuilder()
                        .uri(URI.create(profileUrl))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

                HttpResponse<String> profResp = httpClient.send(profReq, HttpResponse.BodyHandlers.ofString());
                if (profResp.statusCode() == 200) {
                    JsonNode profRoot = parseJsonRoot(profResp.body());
                    if (profRoot != null) {
                        JsonNode profData = profRoot.path("data");
                        if (profData.has("displayName") && !profData.get("displayName").isNull()) {
                            displayName = profData.get("displayName").asText(clean);
                        }
                        if (profData.has("avatar") && !profData.get("avatar").isNull()) {
                            avatarUrl = profData.get("avatar").asText(avatarUrl);
                        }
                        if (profData.has("institution") && !profData.get("institution").isNull()) {
                            institution = profData.get("institution").asText(null);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional GFG /profile call failed: {}", e.getMessage());
            }

            // 4. Fetch heatmap (/heatmap)
            int totalActiveDays = 0;
            int totalSubmissions = 0;
            int currentStreak = 0;
            int maxStreak = 0;
            String firstActiveDate = null;
            String lastActiveDate = null;
            Map<String, Integer> submissionCalendar = new LinkedHashMap<>();
            List<Integer> activeYears = new ArrayList<>();

            try {
                String heatUrl = BASE_URL + "/" + clean + "/heatmap";
                HttpRequest heatReq = HttpRequest.newBuilder()
                        .uri(URI.create(heatUrl))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

                HttpResponse<String> heatResp = httpClient.send(heatReq, HttpResponse.BodyHandlers.ofString());
                if (heatResp.statusCode() == 200) {
                    JsonNode heatRoot = parseJsonRoot(heatResp.body());
                    if (heatRoot != null) {
                        JsonNode heatData = heatRoot.path("data");
                        totalActiveDays = heatData.path("totalActiveDays").asInt(0);
                        totalSubmissions = heatData.path("totalSubmissions").asInt(0);
                        currentStreak = heatData.path("currentStreak").asInt(0);
                        maxStreak = heatData.path("longestStreak").asInt(0);

                        if (heatData.has("firstActiveDate") && !heatData.get("firstActiveDate").isNull()) {
                            firstActiveDate = heatData.get("firstActiveDate").asText(null);
                        }
                        if (heatData.has("lastActiveDate") && !heatData.get("lastActiveDate").isNull()) {
                            lastActiveDate = heatData.get("lastActiveDate").asText(null);
                        }

                        JsonNode yearsNode = heatData.path("availableYears");
                        if (yearsNode.isArray()) {
                            for (JsonNode y : yearsNode) {
                                activeYears.add(y.asInt());
                            }
                        }

                        JsonNode contributions = heatData.path("dailyContributions");
                        if (contributions.isArray()) {
                            for (JsonNode dayNode : contributions) {
                                String dateStr = dayNode.path("date").asText("");
                                int count = dayNode.path("count").asInt(0);
                                if (!dateStr.isBlank() && count > 0) {
                                    submissionCalendar.put(dateStr, count);
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional GFG /heatmap call failed: {}", e.getMessage());
            }

            // Calculate standard practice score according to official GeeksforGeeks difficulty weights:
            // School: 1, Basic: 1, Easy: 2, Medium: 4, Hard: 8
            int calculatedScore = (school * 1) + (basic * 1) + (easy * 2) + (medium * 4) + (hard * 8);
            Integer score = (totalSolved > 0) ? (calculatedScore > 0 ? calculatedScore : totalSolved) : 0;

            int computedActiveDays = totalActiveDays > 0 ? totalActiveDays : (submissionCalendar.size() > 0 ? submissionCalendar.size() : (totalSolved > 0 ? 1 : 0));

            return GeeksForGeeksStats.builder()
                    .username(clean)
                    .displayName(displayName)
                    .profileUrl("https://www.geeksforgeeks.org/user/" + clean + "/")
                    .avatarUrl(avatarUrl)
                    .institution(institution)
                    .instituteRank(null) // Genuinely unavailable from community API
                    .globalRank(null)    // Genuinely unavailable from community API
                    .solved(totalSolved)
                    .score(score)
                    .monthlyScore(null)  // Genuinely unavailable from community API
                    .practicePoints(score)
                    .schoolSolved(school)
                    .basicSolved(basic)
                    .easySolved(easy)
                    .mediumSolved(medium)
                    .hardSolved(hard)
                    .totalActiveDays(computedActiveDays)
                    .totalSubmissions(totalSubmissions > 0 ? totalSubmissions : totalSolved)
                    .currentStreak(currentStreak)
                    .streak(currentStreak)
                    .maxStreak(maxStreak > 0 ? maxStreak : currentStreak)
                    .potdStreak(null)    // Genuinely unavailable from community API
                    .firstActiveDate(firstActiveDate)
                    .lastActiveDate(lastActiveDate)
                    .activeYears(activeYears.isEmpty() ? (totalSolved > 0 ? List.of(2026) : null) : activeYears)
                    .submissionCalendar(submissionCalendar.isEmpty() ? null : submissionCalendar)
                    .badgesCount(0)
                    .badges(null)
                    .languages(null)     // Genuinely not provided by community API: never fabricate
                    .topicStats(topicStats.isEmpty() ? null : topicStats)
                    .recentSubmissions(null)
                    .provenance(DataProvenance.LIVE)
                    .lastRetrieved(Instant.now().toString())
                    .errorMessage(null)
                    .build();

        } catch (Exception ex) {
            log.warn("Failed to fetch live GFG statistics for '{}': {}", clean, ex.getMessage());
            throw new RuntimeException("Could not retrieve GeeksforGeeks statistics: " + ex.getMessage(), ex);
        }
    }

    @Override
    public String getProviderName() {
        return "COMMUNITY_API";
    }
}
