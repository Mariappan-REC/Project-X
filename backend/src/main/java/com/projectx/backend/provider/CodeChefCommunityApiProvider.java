package com.projectx.backend.provider;

import com.projectx.backend.dto.BadgeDTO;
import com.projectx.backend.dto.CodeChefRatingHistory;
import com.projectx.backend.dto.CodeChefStats;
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
public class CodeChefCommunityApiProvider implements CodeChefDataProvider {

    private static final String BASE_URL = "https://codechef-stats.tashif.codes";
    private static final String USER_AGENT = "ProjectX-UnifiedDashboard/1.0 (Personal Coding Monitor)";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier;

    @org.springframework.beans.factory.annotation.Autowired
    public CodeChefCommunityApiProvider(ObjectMapper objectMapper, com.projectx.backend.sync.service.SynchronizationFailureClassifier failureClassifier) {
        this.objectMapper = objectMapper;
        this.failureClassifier = failureClassifier != null ? failureClassifier : new com.projectx.backend.sync.service.SynchronizationFailureClassifier();
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public CodeChefCommunityApiProvider(ObjectMapper objectMapper) {
        this(objectMapper, new com.projectx.backend.sync.service.SynchronizationFailureClassifier());
    }

    public static String computeStarsFromRating(int rating) {
        if (rating <= 0) return null;
        if (rating >= 2500) return "7★";
        if (rating >= 2200) return "6★";
        if (rating >= 2000) return "5★";
        if (rating >= 1800) return "4★";
        if (rating >= 1600) return "3★";
        if (rating >= 1400) return "2★";
        return "1★";
    }

    public static String computeDivisionFromRating(int rating) {
        if (rating <= 0) return null;
        if (rating >= 2000) return "Div 1";
        if (rating >= 1600) return "Div 2";
        if (rating >= 1400) return "Div 3";
        return "Div 4";
    }

    private JsonNode parseJsonRoot(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node != null && node.isTextual()) {
                return objectMapper.readTree(node.asText());
            }
            return node;
        } catch (Exception e) {
            log.debug("Failed to parse CodeChef JSON body: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public CodeChefStats fetchStats(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty");
        }

        String clean = username.trim();
        log.info("Querying CodeChef stats for '{}' via community API", clean);

        try {
            // 1. Fetch main summary (/{handle})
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
                log.warn("CodeChef API returned HTTP 429 Too Many Requests (Retry-After: {}, cooldown: {}s)", retryAfter, cooldown.toSeconds());
                throw new com.projectx.backend.sync.exception.ProviderRateLimitException("CODECHEF", "CodeChef rate limited with HTTP 429", cooldown, retryAfter);
            }
            if (resp.statusCode() == 404) {
                log.warn("User '{}' not found on CodeChef (HTTP 404)", clean);
                throw new RuntimeException("User '" + clean + "' not found on CodeChef");
            }
            if (resp.statusCode() != 200) {
                log.warn("Community API returned HTTP {} for CodeChef user '{}'", resp.statusCode(), clean);
                throw new RuntimeException("CodeChef API returned HTTP " + resp.statusCode());
            }

            JsonNode root = parseJsonRoot(resp.body());
            JsonNode data = root != null ? root.path("data") : null;

            int currentRating = 0;
            Integer maxRating = null;
            String stars = null;
            int totalSolved = 0;
            int totalActiveDays = 0;
            int totalContests = 0;
            int badgesCount = 0;

            if (data != null && !data.isMissingNode()) {
                currentRating = (int) Math.round(data.path("currentRating").asDouble(0.0));
                if (data.has("maxRating") && !data.get("maxRating").isNull()) {
                    int mr = (int) Math.round(data.get("maxRating").asDouble(currentRating));
                    if (mr > 0) {
                        maxRating = mr;
                    }
                }
                if (data.has("rank") && !data.get("rank").isNull() && !data.get("rank").asText("").isBlank()) {
                    String rnk = data.get("rank").asText("");
                    if (rnk.toLowerCase().contains("star") || rnk.contains("★")) {
                        stars = rnk;
                    } else if (currentRating > 0) {
                        stars = computeStarsFromRating(currentRating);
                    } else {
                        stars = null;
                    }
                } else if (currentRating > 0) {
                    stars = computeStarsFromRating(currentRating);
                } else {
                    stars = null;
                }
                totalSolved = data.path("totalSolved").asInt(0);
                totalActiveDays = data.path("totalActiveDays").asInt(0);
                totalContests = data.path("totalContests").asInt(0);
                badgesCount = data.path("badgesCount").asInt(0);
            }

            String division = currentRating > 0 ? computeDivisionFromRating(currentRating) : null;

            // 2. Fetch Profile details (/{handle}/profile)
            String displayName = clean;
            String avatarUrl = "https://cdn.codechef.com/sites/all/themes/abessive/images/user_default_thumb.jpg";
            String country = null;
            String countryFlag = null;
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
                        if (profData.has("country") && !profData.get("country").isNull()) {
                            country = profData.get("country").asText(null);
                        }
                        if (profData.has("countryFlag") && !profData.get("countryFlag").isNull()) {
                            countryFlag = profData.get("countryFlag").asText(null);
                        }
                        if (profData.has("institution") && !profData.get("institution").isNull()) {
                            institution = profData.get("institution").asText(null);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional CodeChef /profile call failed: {}", e.getMessage());
            }

            // 3. Fetch Problem Stats (/{handle}/stats)
            Map<String, Integer> byDifficulty = new LinkedHashMap<>();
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
                        if (totalSolved == 0 && statsData.has("totalSolved")) {
                            totalSolved = statsData.get("totalSolved").asInt(0);
                        }
                        JsonNode diffNode = statsData.path("byDifficulty");
                        if (diffNode.isObject()) {
                            Iterator<Map.Entry<String, JsonNode>> fields = diffNode.properties().iterator();
                            while (fields.hasNext()) {
                                Map.Entry<String, JsonNode> entry = fields.next();
                                byDifficulty.put(entry.getKey(), entry.getValue().asInt(0));
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional CodeChef /stats call failed: {}", e.getMessage());
            }

            // 4. Fetch Heatmap (/{handle}/heatmap)
            int totalSubmissions = 0;
            int currentStreak = 0;
            int maxStreak = 0;
            String firstActiveDate = null;
            String lastActiveDate = null;
            List<Integer> activeYears = new ArrayList<>();
            Map<String, Integer> submissionCalendar = new LinkedHashMap<>();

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
                        totalSubmissions = heatData.path("totalSubmissions").asInt(0);
                        int heatActiveDays = heatData.path("totalActiveDays").asInt(0);
                        if (heatActiveDays > 0) {
                            totalActiveDays = heatActiveDays;
                        }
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
                log.debug("Optional CodeChef /heatmap call failed: {}", e.getMessage());
            }

            // 5. Fetch Contest Performance & Rating History (/{handle}/contests)
            List<CodeChefRatingHistory> ratingHistory = new ArrayList<>();
            try {
                String contestUrl = BASE_URL + "/" + clean + "/contests";
                HttpRequest contestReq = HttpRequest.newBuilder()
                        .uri(URI.create(contestUrl))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

                HttpResponse<String> contestResp = httpClient.send(contestReq, HttpResponse.BodyHandlers.ofString());
                if (contestResp.statusCode() == 200) {
                    JsonNode contestRoot = parseJsonRoot(contestResp.body());
                    if (contestRoot != null && contestRoot.path("data").isArray()) {
                        Integer prevRating = null;
                        for (JsonNode item : contestRoot.path("data")) {
                            String name = item.path("name").asText(item.path("contestName").asText("Contest"));
                            String date = item.path("date").asText(null);
                            Long ts = item.has("timestamp") && !item.get("timestamp").isNull() ? item.get("timestamp").asLong() : null;
                            Integer r = item.has("rating") && !item.get("rating").isNull() ? (int) Math.round(item.get("rating").asDouble()) : null;
                            Integer rank = item.has("ranking") && !item.get("ranking").isNull() ? item.get("ranking").asInt() : null;

                            Integer change = null;
                            if (r != null && prevRating != null) {
                                change = r - prevRating;
                            }
                            if (r != null) {
                                prevRating = r;
                            }

                            ratingHistory.add(CodeChefRatingHistory.builder()
                                    .contestName(name)
                                    .date(date)
                                    .timestamp(ts)
                                    .rating(r)
                                    .rank(rank)
                                    .ratingChange(change)
                                    .build());
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Optional CodeChef /contests call failed: {}", e.getMessage());
            }

            // Fallback to /rating if /contests was empty
            if (ratingHistory.isEmpty()) {
                try {
                    String ratingUrl = BASE_URL + "/" + clean + "/rating";
                    HttpRequest ratingReq = HttpRequest.newBuilder()
                            .uri(URI.create(ratingUrl))
                            .header("User-Agent", USER_AGENT)
                            .header("Accept", "application/json")
                            .timeout(Duration.ofSeconds(5))
                            .GET()
                            .build();

                    HttpResponse<String> ratingResp = httpClient.send(ratingReq, HttpResponse.BodyHandlers.ofString());
                    if (ratingResp.statusCode() == 200) {
                        JsonNode ratingRoot = parseJsonRoot(ratingResp.body());
                        if (ratingRoot != null) {
                            JsonNode ratingData = ratingRoot.path("data");
                            if (currentRating == 0 && ratingData.has("current")) {
                                currentRating = (int) Math.round(ratingData.path("current").asDouble(0.0));
                            }
                            if (maxRating == null && ratingData.has("max")) {
                                maxRating = (int) Math.round(ratingData.path("max").asDouble(currentRating));
                            }
                            JsonNode historyNode = ratingData.path("history");
                            if (historyNode.isArray()) {
                                Integer prevRating = null;
                                for (JsonNode h : historyNode) {
                                    String cName = h.path("contestName").asText("Contest");
                                    Long ts = h.has("timestamp") ? h.get("timestamp").asLong() : null;
                                    Integer r = h.has("rating") ? (int) Math.round(h.get("rating").asDouble()) : null;

                                    Integer change = null;
                                    if (r != null && prevRating != null) {
                                        change = r - prevRating;
                                    }
                                    if (r != null) {
                                        prevRating = r;
                                    }

                                    ratingHistory.add(CodeChefRatingHistory.builder()
                                            .contestName(cName)
                                            .timestamp(ts)
                                            .rating(r)
                                            .ratingChange(change)
                                            .build());
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    log.debug("Optional CodeChef /rating call failed: {}", e.getMessage());
                }
            }

            if (totalContests == 0 && !ratingHistory.isEmpty()) {
                totalContests = ratingHistory.size();
            }

            int computedActiveDays = totalActiveDays > 0 ? totalActiveDays : (submissionCalendar.size() > 0 ? submissionCalendar.size() : (totalSolved > 0 ? 1 : 0));

            return CodeChefStats.builder()
                    .username(clean)
                    .displayName(displayName)
                    .profileUrl("https://www.codechef.com/users/" + clean)
                    .avatarUrl(avatarUrl)
                    .country(country)
                    .countryFlag(countryFlag)
                    .institution(institution)
                    .rating(currentRating > 0 ? currentRating : null)
                    .maxRating(maxRating != null && maxRating > 0 ? maxRating : (currentRating > 0 ? currentRating : null))
                    .stars(stars)
                    .division(division)
                    .globalRank(null) // Unranked / null if unrated
                    .countryRank(null)
                    .totalContests(totalContests)
                    .solved(totalSolved)
                    .practiceSolved(totalSolved > 0 ? totalSolved : 0)
                    .contestSolved(0)
                    .byDifficulty(byDifficulty.isEmpty() ? null : byDifficulty)
                    .totalActiveDays(computedActiveDays)
                    .totalSubmissions(totalSubmissions > 0 ? totalSubmissions : totalSolved)
                    .currentStreak(currentStreak)
                    .streak(currentStreak)
                    .maxStreak(maxStreak > 0 ? maxStreak : currentStreak)
                    .firstActiveDate(firstActiveDate)
                    .lastActiveDate(lastActiveDate)
                    .activeYears(activeYears.isEmpty() ? null : activeYears)
                    .submissionCalendar(submissionCalendar.isEmpty() ? null : submissionCalendar)
                    .ratingHistory(ratingHistory.isEmpty() ? null : ratingHistory)
                    .badgesCount(badgesCount)
                    .badges(null)
                    .provenance(DataProvenance.LIVE)
                    .lastRetrieved(Instant.now().toString())
                    .errorMessage(null)
                    .build();

        } catch (Exception ex) {
            log.warn("Failed to fetch live CodeChef statistics for '{}': {}", clean, ex.getMessage());
            throw new RuntimeException("Could not retrieve CodeChef statistics: " + ex.getMessage(), ex);
        }
    }

    @Override
    public String getProviderName() {
        return "COMMUNITY_API";
    }
}
