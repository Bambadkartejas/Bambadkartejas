import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Generate custom dark-theme SVG profile assets for Bambadkartejas's GitHub README.
 *
 * <p>Zero third-party dependencies (pure Java 17 stdlib, single-file source launch):
 * {@code java scripts/GenerateSvgs.java --out-dir assets}
 *
 * <p>Data sources (in priority order):
 * <ol>
 *   <li>{@code --input-dir} with saved {@code repos.json} &amp; {@code contribs.json} snapshots (offline/preview)</li>
 *   <li>GitHub GraphQL API when {@code GH_PROFILE_TOKEN} / {@code GH_TOKEN} / {@code GITHUB_TOKEN} is set</li>
 *   <li>Public GitHub REST API + {@code github-contributions-api.jogruber.de} (zero-setup fallback)</li>
 * </ol>
 */
public class GenerateSvgs {

    // -----------------------------------------------------------------------
    // Profile Configuration (edit here to customize text, links, or work)
    // -----------------------------------------------------------------------

    static final String USERNAME = "Bambadkartejas";
    static final String FIRST_NAME = "Tejas";
    static final String LAST_NAME_ACCENT = "B";
    static final String LAST_NAME_REST = "ambadkar";
    static final String TAGLINE = "Java Full Stack Developer / AI Developer / Senior Engineer";
    static final String PILL_PRIMARY = "@Bambadkartejas";
    static final String PILL_STATUS = "5+ yrs exp · shipping in public";

    static final List<String> ABOUT_HEADLINES = List.of(
            "Turning complex business challenges into scalable full-stack solutions",
            "Java 17 & Spring Boot microservices built for scale & observability",
            "Exploring Spring AI, RAG & LLMs for enterprise Java ecosystems"
    );
    static final List<List<String>> ABOUT_PARAGRAPHS = List.of(
            List.of(
                    "I'm a Full Stack Developer & Senior Engineer at Nagarro with 5+ years of total experience — previously at",
                    "Tata Consultancy Services (TCS) — designing, developing, and maintaining scalable enterprise applications.",
                    "My focus is on building systems that are secure, observable, and built to scale — from Java 17 & Spring Boot",
                    "microservices to Angular 11 frontend workflows."
            ),
            List.of(
                    "I work across the full application lifecycle: building RESTful & SOAP APIs, migrating legacy monoliths to",
                    "microservices, deploying containerized apps in Kubernetes pods, optimizing Oracle SQL & batch-processing",
                    "systems, and driving root cause analysis with Datadog, Elasticsearch/ELK Stack, AppDynamics & SolarWinds."
            )
    );
    static final String ABOUT_STATUS_PREFIX = "Right now:";
    static final String ABOUT_STATUS_HIGHLIGHT_1 = "Spring AI, RAG & GenAI";
    static final String ABOUT_STATUS_MID = "— building intelligent";
    static final String ABOUT_STATUS_HIGHLIGHT_2 = "LLM";
    static final String ABOUT_STATUS_SUFFIX = "platforms for enterprise Java.";

    static final List<LinkItem> LINKS = List.of(
            new LinkItem(
                    "link-linkedin.svg",
                    "LinkedIn",
                    "tejas-bambadkar",
                    "https://www.linkedin.com/in/tejas-bambadkar-1225091a0/",
                    "linkedin",
                    "#0ea5e9"
            ),
            new LinkItem(
                    "link-email.svg",
                    "Email",
                    "tejasbambadkar@gmail.com",
                    "mailto:tejasbambadkar@gmail.com",
                    "mail",
                    "#a855f7"
            ),
            new LinkItem(
                    "link-portfolio.svg",
                    "Portfolio",
                    "tejas-portfolio",
                    "https://github.com/Bambadkartejas/tejas-portfolio",
                    "globe",
                    "#22d3ee"
            )
    );

    static final List<ProjectItem> FEATURED = List.of(
            new ProjectItem(
                    "project-1.svg",
                    "event-ledger",
                    "Event-driven Java & Spring Boot microservices with",
                    "account-service and event-gateway in Docker Compose.",
                    "Java · Docker",
                    "#f89820",
                    "open repo ->",
                    "#f59e0b",
                    "#7c3aed"
            ),
            new ProjectItem(
                    "project-2.svg",
                    "SPOC Portal",
                    "Centralized stakeholder portal with JWT-secured",
                    "Spring Boot REST APIs, JPA & Jenkins CI/CD.",
                    "Spring Boot",
                    "#22d3ee",
                    "live demo ->",
                    "#06b6d4",
                    "#3b82f6"
            ),
            new ProjectItem(
                    "project-3.svg",
                    "Vulnerability Dashboard",
                    "Security monitoring dashboard consolidating",
                    "vulnerability data for proactive risk & compliance.",
                    "Java · REST",
                    "#ef4444",
                    "live demo ->",
                    "#f97316",
                    "#ec4899"
            ),
            new ProjectItem(
                    "project-4.svg",
                    "InfraHelathCheck",
                    "Automated Linux shell scripts for application &",
                    "infrastructure health checks, cutting manual effort.",
                    "Shell · Linux",
                    "#89e051",
                    "open repo ->",
                    "#84cc16",
                    "#0d9488"
            )
    );

    static final String FONT_SANS =
            "'Segoe UI', -apple-system, BlinkMacSystemFont, 'Helvetica Neue', Arial, sans-serif";
    static final String FONT_MONO =
            "'JetBrains Mono', 'Cascadia Code', Consolas, 'Liberation Mono', Menlo, monospace";

    static final Map<String, String> LANG_COLORS = Map.ofEntries(
            Map.entry("Java", "#f89820"),
            Map.entry("HTML", "#e34c26"),
            Map.entry("Shell", "#89e051"),
            Map.entry("Dockerfile", "#384d54"),
            Map.entry("JavaScript", "#f7df1e"),
            Map.entry("TypeScript", "#3178c6"),
            Map.entry("CSS", "#663399"),
            Map.entry("Python", "#3572a5"),
            Map.entry("SQL", "#e38c00"),
            Map.entry("Go", "#00add8"),
            Map.entry("Kotlin", "#a97bff"),
            Map.entry("SCSS", "#c6538c"),
            Map.entry("YAML", "#cb171e")
    );

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // -----------------------------------------------------------------------
    // Data Models
    // -----------------------------------------------------------------------

    record LinkItem(String filename, String title, String subtitle, String url, String icon, String accent) {}

    record ProjectItem(
            String filename,
            String title,
            String desc1,
            String desc2,
            String lang,
            String langColor,
            String cta,
            String glowA,
            String glowB
    ) {}

    record RepoData(String name, boolean fork, int stars, int forks, Map<String, Long> languages) {}

    record DayData(String date, int count, int level, int weekday) {}

    record WeekData(List<DayData> days) {}

    record LangShare(String name, long bytes, double pct, String color) {}

    record Stats(
            int totalContributions,
            int commits,
            int pullRequests,
            int stars,
            int forks,
            int publicRepos,
            List<WeekData> weeks,
            List<DayData> days,
            List<LangShare> languages,
            String scopeLabel
    ) {}

    // -----------------------------------------------------------------------
    // Entrypoint
    // -----------------------------------------------------------------------

    public static void main(String[] args) throws Exception {
        String outDirArg = "assets";
        String inputDirArg = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out-dir" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --out-dir");
                    }
                    outDirArg = args[++i];
                }
                case "--input-dir" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --input-dir");
                    }
                    inputDirArg = args[++i];
                }
                case "-h", "--help" -> {
                    System.out.println("Usage: java scripts/GenerateSvgs.java [--out-dir assets] [--input-dir dir]");
                    return;
                }
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        Path outDir = Path.of(outDirArg);
        Files.createDirectories(outDir);

        String token = firstNonBlank(
                System.getenv("GH_PROFILE_TOKEN"),
                System.getenv("GH_TOKEN"),
                System.getenv("GITHUB_TOKEN")
        );

        Stats stats;
        if (inputDirArg != null) {
            stats = loadFromDir(Path.of(inputDirArg));
            System.out.println("Loaded stats from " + inputDirArg + " (contributions: " + stats.totalContributions() + ")");
        } else {
            Stats loaded = null;
            if (token != null) {
                try {
                    loaded = fetchViaGraphql(USERNAME, token);
                    System.out.println("Fetched via GraphQL API (" + loaded.scopeLabel()
                            + " contributions: " + loaded.totalContributions() + ")");
                } catch (Exception exc) {
                    System.out.println("GraphQL fetch failed (" + exc.getMessage()
                            + "); falling back to public API.");
                }
            }
            if (loaded == null) {
                loaded = fetchPublicFallback(USERNAME, token);
                System.out.println("Fetched via public API (public contributions: "
                        + loaded.totalContributions() + ")");
            }
            stats = loaded;
        }

        Map<String, String> files = new LinkedHashMap<>();
        files.put("hero.svg", renderHero());
        files.put("about.svg", renderAbout());
        files.put("featured-header.svg", renderFeaturedHeader());
        files.put("tools.svg", renderTools());
        files.put("year-in-code.svg", renderYearInCode(stats));
        files.put("fish-tank.svg", renderFishTank(stats));

        for (LinkItem link : LINKS) {
            files.put(link.filename(), renderLinkCard(link));
        }
        for (ProjectItem proj : FEATURED) {
            files.put(proj.filename(), renderProjectCard(proj));
        }

        for (Map.Entry<String, String> entry : files.entrySet()) {
            Path path = outDir.resolve(entry.getKey());
            Files.writeString(path, entry.getValue(), StandardCharsets.UTF_8);
            System.out.println("Wrote " + path);
        }
    }

    // -----------------------------------------------------------------------
    // Data Fetching
    // -----------------------------------------------------------------------

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static String stripBom(String text) {
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private static Object httpJson(String url, String token, String jsonPayload)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Bambadkartejas-Profile-Generator")
                .header("Accept", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (jsonPayload != null) {
            builder.header("Content-Type", "application/json");
            builder.POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8));
        } else {
            builder.GET();
        }
        HttpResponse<String> resp = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IOException("HTTP " + resp.statusCode() + " from " + url);
        }
        return JsonParser.parse(stripBom(resp.body()));
    }

    @SuppressWarnings("unchecked")
    private static Stats fetchViaGraphql(String username, String token)
            throws IOException, InterruptedException {
        String query = """
                query($login: String!, $after: String) {
                  user(login: $login) {
                    name
                    login
                    repositories(ownerAffiliations: OWNER, isFork: false, privacy: PUBLIC, first: 100, after: $after) {
                      totalCount
                      pageInfo { hasNextPage endCursor }
                      nodes {
                        name
                        isFork
                        stargazerCount
                        forkCount
                        languages(first: 10, orderBy: {field: SIZE, direction: DESC}) {
                          edges {
                            size
                            node { name color }
                          }
                        }
                      }
                    }
                    contributionsCollection {
                      totalCommitContributions
                      restrictedContributionsCount
                      totalPullRequestContributions
                      totalIssueContributions
                      contributionCalendar {
                        totalContributions
                        weeks {
                          contributionDays {
                            date
                            contributionCount
                            contributionLevel
                            weekday
                          }
                        }
                      }
                    }
                  }
                }
                """;

        List<RepoData> repos = new ArrayList<>();
        Map<String, String> langColors = new HashMap<>(LANG_COLORS);
        int stars = 0;
        int forks = 0;
        int publicRepos = 0;
        Map<String, Object> cc = null;
        String after = null;

        while (true) {
            String afterJson = after == null ? "null" : jsonString(after);
            String payload = "{\"query\":" + jsonString(query)
                    + ",\"variables\":{\"login\":" + jsonString(username)
                    + ",\"after\":" + afterJson + "}}";

            Map<String, Object> res = (Map<String, Object>) httpJson(
                    "https://api.github.com/graphql", token, payload);
            if (res.get("errors") != null) {
                throw new IOException("GraphQL API error: " + res.get("errors"));
            }
            Map<String, Object> data = (Map<String, Object>) res.get("data");
            if (data == null || data.get("user") == null) {
                throw new IOException("GraphQL response missing data.user");
            }
            Map<String, Object> user = (Map<String, Object>) data.get("user");
            Map<String, Object> reposObj = (Map<String, Object>) user.get("repositories");
            publicRepos = asInt(reposObj.get("totalCount"));
            List<Object> repoNodes = (List<Object>) reposObj.get("nodes");

            for (Object item : repoNodes) {
                Map<String, Object> n = (Map<String, Object>) item;
                Map<String, Long> langs = new LinkedHashMap<>();
                Map<String, Object> langObj = (Map<String, Object>) n.get("languages");
                if (langObj != null && langObj.get("edges") instanceof List<?> edges) {
                    for (Object edgeObj : edges) {
                        Map<String, Object> edge = (Map<String, Object>) edgeObj;
                        Map<String, Object> node = (Map<String, Object>) edge.get("node");
                        String lname = String.valueOf(node.get("name"));
                        Object lcol = node.get("color");
                        if (lcol instanceof String cs && !cs.isBlank()) {
                            langColors.put(lname, cs);
                        }
                        langs.put(lname, asLong(edge.get("size")));
                    }
                }
                int s = asInt(n.get("stargazerCount"));
                int f = asInt(n.get("forkCount"));
                stars += s;
                forks += f;
                repos.add(new RepoData(
                        String.valueOf(n.get("name")),
                        asBoolean(n.get("isFork")),
                        s,
                        f,
                        langs
                ));
            }

            if (cc == null) {
                cc = (Map<String, Object>) user.get("contributionsCollection");
            }
            Map<String, Object> pageInfo = (Map<String, Object>) reposObj.get("pageInfo");
            boolean hasNext = pageInfo != null && asBoolean(pageInfo.get("hasNextPage"));
            if (!hasNext) {
                break;
            }
            after = String.valueOf(pageInfo.get("endCursor"));
        }

        Map<String, Integer> levelMap = Map.of(
                "NONE", 0,
                "FIRST_QUARTILE", 1,
                "SECOND_QUARTILE", 2,
                "THIRD_QUARTILE", 3,
                "FOURTH_QUARTILE", 4
        );

        Map<String, Object> cal = (Map<String, Object>) cc.get("contributionCalendar");
        List<WeekData> weeks = new ArrayList<>();
        List<DayData> days = new ArrayList<>();
        for (Object wObj : (List<Object>) cal.get("weeks")) {
            Map<String, Object> w = (Map<String, Object>) wObj;
            List<DayData> weekDays = new ArrayList<>();
            for (Object dObj : (List<Object>) w.get("contributionDays")) {
                Map<String, Object> d = (Map<String, Object>) dObj;
                String dateStr = String.valueOf(d.get("date"));
                int cnt = asInt(d.get("contributionCount"));
                String levelStr = String.valueOf(d.get("contributionLevel"));
                int wd = d.containsKey("weekday") ? asInt(d.get("weekday")) : weekdayOf(dateStr);
                DayData dd = new DayData(dateStr, cnt, levelMap.getOrDefault(levelStr, levelForCount(cnt)), wd);
                weekDays.add(dd);
                days.add(dd);
            }
            weeks.add(new WeekData(weekDays));
        }

        int totalContribs = asInt(cal.get("totalContributions"));
        int commits = asInt(cc.get("totalCommitContributions"))
                + asInt(cc.get("restrictedContributionsCount"));
        int prs = asInt(cc.get("totalPullRequestContributions"));

        return new Stats(totalContribs, commits, prs, stars, forks, publicRepos,
                weeks, days, aggregateLanguages(repos, langColors), "all");
    }

    @SuppressWarnings("unchecked")
    private static Stats fetchPublicFallback(String username, String token)
            throws IOException, InterruptedException {
        Map<String, Object> user = (Map<String, Object>) httpJson(
                "https://api.github.com/users/" + username, token, null);
        List<Object> rawRepos = (List<Object>) httpJson(
                "https://api.github.com/users/" + username + "/repos?per_page=100", token, null);

        List<RepoData> repos = new ArrayList<>();
        int stars = 0;
        int forks = 0;
        for (Object item : rawRepos) {
            Map<String, Object> r = (Map<String, Object>) item;
            Map<String, Object> rawLangs = (Map<String, Object>) httpJson(
                    String.valueOf(r.get("languages_url")), token, null);
            Map<String, Long> langs = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : rawLangs.entrySet()) {
                langs.put(e.getKey(), asLong(e.getValue()));
            }
            int s = asInt(r.get("stargazers_count"));
            int f = asInt(r.get("forks_count"));
            stars += s;
            forks += f;
            repos.add(new RepoData(
                    String.valueOf(r.get("name")),
                    asBoolean(r.get("fork")),
                    s,
                    f,
                    langs
            ));
        }

        Map<String, Object> contribJson = (Map<String, Object>) httpJson(
                "https://github-contributions-api.jogruber.de/v4/" + username + "?y=last", null, null);
        List<DayData> days = parseContribDays(contribJson);
        int totalContribs = extractLastYearTotal(contribJson, days);

        int prs = 0;
        try {
            Map<String, Object> prRes = (Map<String, Object>) httpJson(
                    "https://api.github.com/search/issues?q=author:" + username + "+type:pr",
                    token, null);
            prs = asInt(prRes.get("total_count"));
        } catch (Exception ignored) {
            prs = 0;
        }

        int publicRepos = user.containsKey("public_repos") ? asInt(user.get("public_repos")) : repos.size();
        return new Stats(totalContribs, totalContribs, prs, stars, forks, publicRepos,
                groupIntoWeeks(days), days, aggregateLanguages(repos, LANG_COLORS), "public");
    }

    @SuppressWarnings("unchecked")
    private static Stats loadFromDir(Path inputDir) throws IOException {
        String reposText = stripBom(Files.readString(inputDir.resolve("repos.json"), StandardCharsets.UTF_8));
        String contribsText = stripBom(Files.readString(inputDir.resolve("contribs.json"), StandardCharsets.UTF_8));
        List<Object> rawRepos = (List<Object>) JsonParser.parse(reposText);
        Map<String, Object> contribJson = (Map<String, Object>) JsonParser.parse(contribsText);

        List<RepoData> repos = new ArrayList<>();
        int stars = 0;
        int forks = 0;
        for (Object item : rawRepos) {
            Map<String, Object> r = (Map<String, Object>) item;
            Map<String, Long> langs = new LinkedHashMap<>();
            if (r.get("languages") instanceof Map<?, ?> langMap) {
                for (Map.Entry<?, ?> e : langMap.entrySet()) {
                    langs.put(String.valueOf(e.getKey()), asLong(e.getValue()));
                }
            }
            int s = asInt(r.get("stars"));
            int f = asInt(r.get("forks"));
            stars += s;
            forks += f;
            repos.add(new RepoData(
                    String.valueOf(r.get("name")),
                    asBoolean(r.get("fork")),
                    s,
                    f,
                    langs
            ));
        }

        List<DayData> days = parseContribDays(contribJson);
        int totalContribs = extractLastYearTotal(contribJson, days);
        int prs = contribJson.containsKey("pull_requests") ? asInt(contribJson.get("pull_requests")) : 0;
        return new Stats(totalContribs, totalContribs, prs, stars, forks, repos.size(),
                groupIntoWeeks(days), days, aggregateLanguages(repos, LANG_COLORS), "public");
    }

    private static int levelForCount(int cnt) {
        return cnt == 0 ? 0 : cnt < 3 ? 1 : cnt < 6 ? 2 : cnt < 10 ? 3 : 4;
    }

    private static int weekdayOf(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return 0;
        }
        try {
            // GitHub GraphQL weekday convention: Sunday = 0 .. Saturday = 6
            return LocalDate.parse(dateStr).getDayOfWeek().getValue() % 7;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static List<WeekData> groupIntoWeeks(List<DayData> days) {
        List<WeekData> weeks = new ArrayList<>();
        List<DayData> curr = new ArrayList<>();
        for (DayData d : days) {
            if (!curr.isEmpty() && d.weekday() == 0) {
                weeks.add(new WeekData(curr));
                curr = new ArrayList<>();
            }
            curr.add(d);
        }
        if (!curr.isEmpty()) {
            weeks.add(new WeekData(curr));
        }
        return weeks;
    }

    @SuppressWarnings("unchecked")
    private static List<DayData> parseContribDays(Map<String, Object> contribJson) {
        List<DayData> days = new ArrayList<>();
        if (contribJson.get("contributions") instanceof List<?> list) {
            for (Object item : list) {
                Map<String, Object> d = (Map<String, Object>) item;
                String dateStr = String.valueOf(d.getOrDefault("date", ""));
                int cnt = asInt(d.get("count"));
                int lvl = d.containsKey("level") ? asInt(d.get("level")) : levelForCount(cnt);
                int wd = d.containsKey("weekday") ? asInt(d.get("weekday")) : weekdayOf(dateStr);
                days.add(new DayData(dateStr, cnt, lvl, wd));
            }
        }
        return days;
    }

    @SuppressWarnings("unchecked")
    private static int extractLastYearTotal(Map<String, Object> contribJson, List<DayData> days) {
        if (contribJson.get("total") instanceof Map<?, ?> totalMap && totalMap.get("lastYear") != null) {
            return asInt(totalMap.get("lastYear"));
        }
        int sum = 0;
        for (DayData d : days) {
            sum += d.count();
        }
        return sum;
    }

    private static int computeBestStreak(List<DayData> days) {
        int best = 0;
        int curr = 0;
        for (DayData d : days) {
            if (d.count() > 0) {
                curr++;
                if (curr > best) {
                    best = curr;
                }
            } else {
                curr = 0;
            }
        }
        return best;
    }

    private static List<LangShare> aggregateLanguages(List<RepoData> repos, Map<String, String> colorMap) {
        Map<String, Long> totals = new HashMap<>();
        for (RepoData repo : repos) {
            if (repo.fork()) {
                continue;
            }
            for (Map.Entry<String, Long> e : repo.languages().entrySet()) {
                totals.merge(e.getKey(), e.getValue(), Long::sum);
            }
        }
        long grand = totals.values().stream().mapToLong(Long::longValue).sum();
        if (grand == 0) {
            return List.of();
        }
        return totals.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .map(e -> new LangShare(
                        e.getKey(),
                        e.getValue(),
                        (e.getValue() * 100.0) / grand,
                        colorMap.getOrDefault(e.getKey(), "#8b949e")))
                .toList();
    }

    // -----------------------------------------------------------------------
    // Color & Geometry Helpers
    // -----------------------------------------------------------------------

    private static String esc(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#x27;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String fmt(String pattern, Object... args) {
        return String.format(Locale.US, pattern, args);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static String lerpHex(String c1, String c2, double t) {
        double ct = Math.max(0.0, Math.min(1.0, t));
        int r1 = Integer.parseInt(c1.substring(1, 3), 16);
        int g1 = Integer.parseInt(c1.substring(3, 5), 16);
        int b1 = Integer.parseInt(c1.substring(5, 7), 16);
        int r2 = Integer.parseInt(c2.substring(1, 3), 16);
        int g2 = Integer.parseInt(c2.substring(3, 5), 16);
        int b2 = Integer.parseInt(c2.substring(5, 7), 16);
        int r = (int) Math.round(lerp(r1, r2, ct));
        int g = (int) Math.round(lerp(g1, g2, ct));
        int b = (int) Math.round(lerp(b1, b2, ct));
        return fmt("#%02x%02x%02x", r, g, b);
    }

    private static String scaleHex(String c, double factor) {
        int r = Math.max(0, Math.min(255, (int) Math.round(Integer.parseInt(c.substring(1, 3), 16) * factor)));
        int g = Math.max(0, Math.min(255, (int) Math.round(Integer.parseInt(c.substring(3, 5), 16) * factor)));
        int b = Math.max(0, Math.min(255, (int) Math.round(Integer.parseInt(c.substring(5, 7), 16) * factor)));
        return fmt("#%02x%02x%02x", r, g, b);
    }

    private static String spectrumColor(double t) {
        double[] stops = {0.00, 0.20, 0.36, 0.50, 0.66, 0.82, 1.00};
        String[] colors = {
                "#a3e635", // acid lime
                "#d9f93d", // yellow-lime
                "#f59e0b", // amber
                "#f43f5e", // coral-rose
                "#ec4899", // hot magenta
                "#8b5cf6", // violet
                "#3b82f6"  // cobalt blue
        };
        double ct = Math.max(0.0, Math.min(1.0, t));
        for (int i = 0; i < stops.length - 1; i++) {
            if (stops[i] <= ct && ct <= stops[i + 1]) {
                return lerpHex(colors[i], colors[i + 1], (ct - stops[i]) / (stops[i + 1] - stops[i]));
            }
        }
        return colors[colors.length - 1];
    }

    private static String pts(double[][] coords) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < coords.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(fmt("%.1f,%.1f", coords[i][0], coords[i][1]));
        }
        return sb.toString();
    }

    private static String isoBar(double x, double y, double w, double d, double h, String color, boolean active) {
        double dx = w * 0.5;
        double dy = w * 0.27;
        double ddx = d * 0.5;
        double ddy = d * 0.27;

        String topColor = active ? scaleHex(color, 1.18) : "#17203a";
        String leftColor = active ? color : "#11182f";
        String rightColor = active ? scaleHex(color, 0.72) : "#0c1224";
        String strokeCol = active ? scaleHex(color, 1.32) : "#233055";
        String strokeOp = active ? "0.55" : "0.45";

        double[] p0 = {x, y};
        double[] p1 = {x + dx, y + dy};
        double[] p2 = {x + dx - ddx, y + dy + ddy};
        double[] p3 = {x - ddx, y + ddy};

        double[] t0 = {p0[0], p0[1] - h};
        double[] t1 = {p1[0], p1[1] - h};
        double[] t2 = {p2[0], p2[1] - h};
        double[] t3 = {p3[0], p3[1] - h};

        return "<polygon points=\"" + pts(new double[][]{t3, t2, p2, p3})
                + "\" fill=\"" + leftColor + "\" stroke=\"" + strokeCol
                + "\" stroke-opacity=\"" + strokeOp + "\" stroke-width=\"0.4\"/>"
                + "<polygon points=\"" + pts(new double[][]{t2, t1, p1, p2})
                + "\" fill=\"" + rightColor + "\" stroke=\"" + strokeCol
                + "\" stroke-opacity=\"" + strokeOp + "\" stroke-width=\"0.4\"/>"
                + "<polygon points=\"" + pts(new double[][]{t0, t1, t2, t3})
                + "\" fill=\"" + topColor + "\" stroke=\"" + strokeCol
                + "\" stroke-opacity=\"" + strokeOp + "\" stroke-width=\"0.4\"/>";
    }

    private static String donutArc(double cx, double cy, double rOuter, double rInner,
                                   double startDeg, double endDeg, String color) {
        double span = endDeg - startDeg;
        if (span <= 0.1) {
            return "";
        }
        if (span >= 359.5) {
            return fmt("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"none\" stroke=\"%s\" stroke-width=\"%.1f\"/>",
                    cx, cy, (rOuter + rInner) / 2.0, color, rOuter - rInner);
        }
        double a0 = Math.toRadians(startDeg - 90.0);
        double a1 = Math.toRadians(endDeg - 90.0);
        int large = span > 180.0 ? 1 : 0;

        double ox0 = cx + rOuter * Math.cos(a0);
        double oy0 = cy + rOuter * Math.sin(a0);
        double ox1 = cx + rOuter * Math.cos(a1);
        double oy1 = cy + rOuter * Math.sin(a1);
        double ix1 = cx + rInner * Math.cos(a1);
        double iy1 = cy + rInner * Math.sin(a1);
        double ix0 = cx + rInner * Math.cos(a0);
        double iy0 = cy + rInner * Math.sin(a0);

        String d = fmt("M %.2f %.2f A %.2f %.2f 0 %d 1 %.2f %.2f L %.2f %.2f A %.2f %.2f 0 %d 0 %.2f %.2f Z",
                ox0, oy0, rOuter, rOuter, large, ox1, oy1, ix1, iy1, rInner, rInner, large, ix0, iy0);
        return "<path d=\"" + d + "\" fill=\"" + color + "\"/>";
    }

    // -----------------------------------------------------------------------
    // SVG Generators
    // -----------------------------------------------------------------------

    static String renderHero() {
        String first = esc(FIRST_NAME);
        String la = esc(LAST_NAME_ACCENT);
        String lr = esc(LAST_NAME_REST);
        String cmd = "whoami";
        double cw = cmd.length() * 8.6;
        double cmdStart = 35.0;
        double cursorEnd = cmdStart + cw + 2.0;

        String[] orbitColors = {"#d4ff3b", "#3de0ff", "#8b6cff", "#ff7a45"};
        int[] orbitRadii = {48, 76, 104, 130};
        int[] orbitDurs = {14, 22, 30, 40};
        StringBuilder rings = new StringBuilder();
        for (int i = 0; i < orbitRadii.length; i++) {
            int r = orbitRadii[i];
            int dir = (i % 2 == 0) ? 360 : -360;
            String dash = (i % 2 == 1) ? " stroke-dasharray=\"3 8\"" : "";
            double dotR = 5.2 - i * 0.7;
            rings.append(fmt("""
                          <g>
                            <circle r="%d" fill="none" stroke="#ffffff" stroke-opacity="0.14" stroke-width="1.2"%s/>
                            <circle cx="%d" cy="0" r="%.1f" fill="%s">
                              <animate attributeName="opacity" values="1;0.45;1" dur="2.4s" begin="%.1fs" repeatCount="indefinite"/>
                            </circle>
                            <animateTransform attributeName="transform" type="rotate" from="%d 0 0" to="%d 0 0" dur="%ds" repeatCount="indefinite"/>
                          </g>
                    """, r, dash, r, dotR, orbitColors[i], i * 0.4, i * 70, i * 70 + dir, orbitDurs[i]));
        }

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="252" viewBox="0 0 900 252" fill="none" role="img" aria-label="%s %s%s hero banner">
                  <defs>
                    <linearGradient id="bg" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#161c4e"/>
                      <stop offset="55%%" stop-color="#0b1030"/>
                      <stop offset="100%%" stop-color="#060a16"/>
                    </linearGradient>
                    <linearGradient id="border" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#4338ca" stop-opacity="0.7"/>
                      <stop offset="50%%" stop-color="#334155" stop-opacity="0.6"/>
                      <stop offset="100%%" stop-color="#0ea5e9" stop-opacity="0.55"/>
                    </linearGradient>
                    <filter id="hblur" x="-50%%" y="-50%%" width="200%%" height="200%%">
                      <feGaussianBlur stdDeviation="48"/>
                    </filter>
                    <linearGradient id="nameShimmer" x1="0" x2="1" y1="0" y2="0">
                      <stop offset="0" stop-color="#f8fafc"/>
                      <stop offset="0.45" stop-color="#f8fafc"/>
                      <stop offset="0.55" stop-color="#d4ff3b">
                        <animate attributeName="offset" values="-0.2;1.2" dur="4.5s" repeatCount="indefinite"/>
                      </stop>
                      <stop offset="0.65" stop-color="#f8fafc">
                        <animate attributeName="offset" values="-0.1;1.3" dur="4.5s" repeatCount="indefinite"/>
                      </stop>
                      <stop offset="1" stop-color="#f8fafc"/>
                    </linearGradient>
                    <clipPath id="typed">
                      <rect x="%.1f" y="42" height="24" width="0">
                        <animate attributeName="width" values="0;0;%.1f;%.1f;0" keyTimes="0;0.08;0.3;0.9;1" dur="7s" repeatCount="indefinite"/>
                      </rect>
                    </clipPath>
                    <radialGradient id="centerGlow" cx="50%%" cy="50%%" r="50%%">
                      <stop offset="0%%" stop-color="#d4ff3b" stop-opacity="0.75"/>
                      <stop offset="50%%" stop-color="#a3e635" stop-opacity="0.18"/>
                      <stop offset="100%%" stop-color="#a3e635" stop-opacity="0"/>
                    </radialGradient>
                    <clipPath id="cardClip">
                      <rect x="1" y="1" width="898" height="250" rx="16"/>
                    </clipPath>
                    <pattern id="hdots" width="20" height="20" patternUnits="userSpaceOnUse">
                      <circle cx="2" cy="2" r="1" fill="#ffffff" fill-opacity="0.07"/>
                    </pattern>
                  </defs>

                  <g clip-path="url(#cardClip)">
                    <rect width="900" height="252" fill="url(#bg)"/>
                    <circle cx="150" cy="40" r="130" fill="#8b6cff" opacity="0.52" filter="url(#hblur)">
                      <animateTransform attributeName="transform" type="translate" values="0 0;50 30;0 0" dur="11s" repeatCount="indefinite" calcMode="spline" keySplines=".45 0 .55 1;.45 0 .55 1"/>
                    </circle>
                    <circle cx="740" cy="210" r="145" fill="#1aa6c4" opacity="0.45" filter="url(#hblur)">
                      <animateTransform attributeName="transform" type="translate" values="0 0;-55 -25;0 0" dur="13s" repeatCount="indefinite" calcMode="spline" keySplines=".45 0 .55 1;.45 0 .55 1"/>
                    </circle>
                    <circle cx="460" cy="270" r="120" fill="#d4ff3b" opacity="0.32" filter="url(#hblur)">
                      <animateTransform attributeName="transform" type="translate" values="0 0;40 -35;0 0" dur="9s" repeatCount="indefinite" calcMode="spline" keySplines=".45 0 .55 1;.45 0 .55 1"/>
                    </circle>
                    <rect width="900" height="252" fill="url(#hdots)"/>

                    <!-- Orbital radar right side -->
                    <g transform="translate(736,126)">
                      <circle r="48" fill="url(#centerGlow)">
                        <animate attributeName="opacity" values="0.7;1;0.7" dur="4s" repeatCount="indefinite"/>
                      </circle>
                %s
                      <circle r="22" fill="#d4ff3b"/>
                      <text x="0" y="6" text-anchor="middle" font-family="%s" font-size="14" font-weight="800" fill="#091020">&lt;/&gt;</text>
                    </g>

                    <!-- Text content -->
                    <g transform="translate(44,0)">
                      <g font-family="%s" font-size="14" font-weight="600" letter-spacing="0.4">
                        <text x="0" y="58" fill="#d4ff3b">~ $</text>
                        <text x="%.1f" y="58" fill="#e8e8ef" clip-path="url(#typed)">%s</text>
                        <rect x="%.1f" y="45" width="8" height="16" fill="#d4ff3b">
                          <animate attributeName="x" values="%.1f;%.1f;%.1f;%.1f;%.1f" keyTimes="0;0.08;0.3;0.9;1" dur="7s" repeatCount="indefinite"/>
                          <animate attributeName="opacity" values="1;0;1" dur="1s" repeatCount="indefinite"/>
                        </rect>
                      </g>

                      <text x="0" y="122" font-family="%s" font-size="52" font-weight="800" letter-spacing="-1.2" fill="url(#nameShimmer)">%s %s%s</text>

                      <text x="0" y="158" font-family="%s" font-size="16" font-weight="400" fill="#cbd5e1">%s</text>

                      <!-- Pill 1 -->
                      <rect x="0" y="184" width="174" height="32" rx="16" fill="#d4ff3b"/>
                      <text x="87" y="205" text-anchor="middle" font-family="%s" font-size="12.5" font-weight="700" fill="#0a0f1f">%s</text>

                      <!-- Pill 2 -->
                      <rect x="186" y="184" width="276" height="32" rx="16" fill="#0f172a" fill-opacity="0.72" stroke="#334155" stroke-width="1"/>
                      <circle cx="206" cy="200" r="4.2" fill="#3ddc84">
                        <animate attributeName="r" values="4.2;6.2;4.2" dur="1.6s" repeatCount="indefinite"/>
                      </circle>
                      <text x="219" y="205" font-family="%s" font-size="12" fill="#e2e8f0">%s</text>
                    </g>
                  </g>

                  <rect x="1" y="1" width="898" height="250" rx="16" stroke="url(#border)" stroke-width="1.4"/>
                </svg>
                """,
                first, la, lr,
                cmdStart - 2.0, cw + 4.0, cw + 4.0,
                rings,
                FONT_MONO,
                FONT_MONO,
                cmdStart, cmd, cmdStart,
                cmdStart, cmdStart, cursorEnd, cursorEnd, cmdStart,
                FONT_SANS, first, la, lr,
                FONT_SANS, esc(TAGLINE),
                FONT_MONO, esc(PILL_PRIMARY),
                FONT_MONO, esc(PILL_STATUS)
        );
    }

    static String renderAbout() {
        StringBuilder lines = new StringBuilder();
        int y = 109;
        for (int pi = 0; pi < ABOUT_PARAGRAPHS.size(); pi++) {
            for (String line : ABOUT_PARAGRAPHS.get(pi)) {
                if (lines.length() > 0) lines.append('\n');
                lines.append("    <text x=\"44\" y=\"").append(y)
                        .append("\" font-family=\"").append(FONT_SANS)
                        .append("\" font-size=\"13.4\" fill=\"#cbd5e1\">")
                        .append(esc(line)).append("</text>");
                y += 20;
            }
            if (pi < ABOUT_PARAGRAPHS.size() - 1) {
                y += 10;
            }
        }
        int statusY = y + 12;
        int height = statusY + 26;

        double step = 3.2;
        double totalT = step * ABOUT_HEADLINES.size();
        StringBuilder rotatingHeads = new StringBuilder();
        for (int i = 0; i < ABOUT_HEADLINES.size(); i++) {
            String hText = esc(ABOUT_HEADLINES.get(i));
            double a = (i * step) / totalT;
            double b = ((i + 1) * step) / totalT;
            double aIn = Math.min(a + 0.03, 0.99);
            double bOut = Math.max(b - 0.03, a + 0.04);
            String kt = fmt("0;%.4f;%.4f;%.4f;%.4f;1", a, aIn, bOut, Math.min(b, 0.9999));
            rotatingHeads.append(fmt("""
                        <text x="44" y="68" font-family="%s" font-size="21.5" font-weight="800" fill="#f8fafc" letter-spacing="-0.4" opacity="0">%s
                          <animate attributeName="opacity" values="0;0;1;1;0;0" keyTimes="%s" dur="%.1fs" repeatCount="indefinite"/>
                          <animateTransform attributeName="transform" type="translate" values="0 14;0 14;0 0;0 0;0 -12;0 -12" keyTimes="%s" dur="%.1fs" repeatCount="indefinite"/>
                        </text>
                    """, FONT_SANS, hText, kt, totalT, kt, totalT));
        }

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="%d" viewBox="0 0 900 %d" fill="none" role="img" aria-label="About %s">
                  <defs>
                    <linearGradient id="abg" x1="0" y1="0" x2="900" y2="%d" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#161c4e"/>
                      <stop offset="55%%" stop-color="#0b1030"/>
                      <stop offset="100%%" stop-color="#060a16"/>
                    </linearGradient>
                    <linearGradient id="aborder" x1="0" y1="0" x2="900" y2="%d" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#334155" stop-opacity="0.7"/>
                      <stop offset="65%%" stop-color="#4338ca" stop-opacity="0.45"/>
                      <stop offset="100%%" stop-color="#0ea5e9" stop-opacity="0.5"/>
                    </linearGradient>
                    <filter id="ablur" x="-50%%" y="-50%%" width="200%%" height="200%%">
                      <feGaussianBlur stdDeviation="48"/>
                    </filter>
                    <pattern id="adots" width="20" height="20" patternUnits="userSpaceOnUse">
                      <circle cx="2" cy="2" r="1" fill="#ffffff" fill-opacity="0.06"/>
                    </pattern>
                    <clipPath id="aclip">
                      <rect x="1" y="1" width="898" height="%d" rx="16"/>
                    </clipPath>
                  </defs>

                  <g clip-path="url(#aclip)">
                    <rect width="900" height="%d" fill="url(#abg)"/>
                    <circle cx="790" cy="40" r="125" fill="#8b6cff" opacity="0.5" filter="url(#ablur)">
                      <animateTransform attributeName="transform" type="translate" values="0 0;-35 28;0 0" dur="12s" repeatCount="indefinite" calcMode="spline" keySplines=".45 0 .55 1;.45 0 .55 1"/>
                    </circle>
                    <circle cx="850" cy="%d" r="115" fill="#1aa6c4" opacity="0.48" filter="url(#ablur)">
                      <animateTransform attributeName="transform" type="translate" values="0 0;-28 -20;0 0" dur="10s" repeatCount="indefinite" calcMode="spline" keySplines=".45 0 .55 1;.45 0 .55 1"/>
                    </circle>
                    <rect width="900" height="%d" fill="url(#adots)"/>

                    <text x="44" y="36" font-family="%s" font-size="12" fill="#d4ff3b" font-weight="600" letter-spacing="0.4">~/about</text>
                %s
                    <rect x="44" y="80" width="64" height="3.5" rx="1.75" fill="#d4ff3b">
                      <animate attributeName="width" values="64;180;64" dur="%.1fs" repeatCount="indefinite"/>
                    </rect>

                %s

                    <circle cx="49" cy="%d" r="4.2" fill="#3ddc84">
                      <animate attributeName="opacity" values="1;0.35;1" dur="1.6s" repeatCount="indefinite"/>
                    </circle>
                    <text x="61" y="%d" font-family="%s" font-size="13" fill="#94a3b8">
                      <tspan>%s </tspan><tspan fill="#f8fafc" font-weight="700">%s</tspan><tspan> %s </tspan><tspan fill="#f8fafc" font-weight="700">%s</tspan><tspan> %s</tspan>
                    </text>
                  </g>

                  <rect x="1" y="1" width="898" height="%d" rx="16" stroke="url(#aborder)" stroke-width="1.3"/>
                </svg>
                """,
                height, height, esc(FIRST_NAME),
                height, height, height - 2,
                height, height, height,
                FONT_MONO,
                rotatingHeads,
                step,
                lines,
                statusY - 4, statusY, FONT_SANS,
                esc(ABOUT_STATUS_PREFIX), esc(ABOUT_STATUS_HIGHLIGHT_1),
                esc(ABOUT_STATUS_MID), esc(ABOUT_STATUS_HIGHLIGHT_2), esc(ABOUT_STATUS_SUFFIX),
                height - 2
        );
    }

    private static String linkIconSvg(String kind, String accent) {
        if ("linkedin".equals(kind)) {
            return fmt("""
                          <circle cx="33" cy="34" r="20" fill="%s" fill-opacity="0.16">
                            <animate attributeName="r" values="18;22;18" dur="2.4s" repeatCount="indefinite"/>
                          </circle>
                          <rect x="19" y="20" width="28" height="28" rx="8" fill="%s" fill-opacity="0.18" stroke="%s" stroke-opacity="0.5" stroke-width="1"/>
                          <text x="33" y="40" text-anchor="middle" font-family="%s" font-size="16" font-weight="800" fill="%s">in</text>""",
                    accent, accent, accent, FONT_SANS, accent);
        }
        if ("mail".equals(kind)) {
            return fmt("""
                          <circle cx="33" cy="34" r="20" fill="%s" fill-opacity="0.16">
                            <animate attributeName="r" values="18;22;18" dur="2.4s" repeatCount="indefinite"/>
                          </circle>
                          <rect x="19" y="20" width="28" height="28" rx="8" fill="%s" fill-opacity="0.18" stroke="%s" stroke-opacity="0.5" stroke-width="1"/>
                          <rect x="24" y="27" width="18" height="14" rx="2.5" stroke="%s" stroke-width="1.7" fill="none"/>
                          <path d="M25 29 L33 35 L41 29" stroke="%s" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" fill="none"/>""",
                    accent, accent, accent, accent, accent);
        }
        return fmt("""
                      <circle cx="33" cy="34" r="20" fill="%s" fill-opacity="0.16">
                        <animate attributeName="r" values="18;22;18" dur="2.4s" repeatCount="indefinite"/>
                      </circle>
                      <rect x="19" y="20" width="28" height="28" rx="8" fill="%s" fill-opacity="0.18" stroke="%s" stroke-opacity="0.5" stroke-width="1"/>
                      <circle cx="33" cy="34" r="8.5" stroke="%s" stroke-width="1.6" fill="none"/>
                      <ellipse cx="33" cy="34" rx="3.8" ry="8.5" stroke="%s" stroke-width="1.3" fill="none"/>
                      <line x1="24.8" y1="34" x2="41.2" y2="34" stroke="%s" stroke-width="1.3"/>""",
                accent, accent, accent, accent, accent, accent);
    }

    static String renderLinkCard(LinkItem item) {
        String subSize = item.subtitle().length() > 18 ? "11.5" : "13";
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="290" height="68" viewBox="0 0 290 68" fill="none" role="img" aria-label="%s: %s">
                  <defs>
                    <linearGradient id="lbg" x1="0" y1="0" x2="290" y2="68" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#161c4e"/>
                      <stop offset="100%%" stop-color="#0b1030"/>
                    </linearGradient>
                    <clipPath id="lclip">
                      <rect x="1" y="1" width="288" height="66" rx="13"/>
                    </clipPath>
                  </defs>
                  <g clip-path="url(#lclip)">
                    <rect width="290" height="68" fill="url(#lbg)"/>
                    %s
                    <text x="64" y="29" font-family="%s" font-size="10.5" fill="#9aa0c4">%s</text>
                    <text x="64" y="47" font-family="%s" font-size="%s" font-weight="700" fill="#f8fafc">%s</text>
                    <text x="274" y="39" text-anchor="end" font-family="%s" font-size="14" font-weight="700" fill="%s">-&gt;</text>
                  </g>
                  <rect x="1" y="1" width="288" height="66" rx="13" stroke="#ffffff" stroke-opacity="0.14" stroke-width="1.2"/>
                </svg>
                """,
                esc(item.title()), esc(item.subtitle()),
                linkIconSvg(item.icon(), item.accent()),
                FONT_MONO, esc(item.title()),
                FONT_SANS, subSize, esc(item.subtitle()),
                FONT_MONO, item.accent()
        );
    }

    static String renderFeaturedHeader() {
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="44" viewBox="0 0 900 44" fill="none" role="img" aria-label="Featured work section header">
                  <defs>
                    <linearGradient id="fhbg" x1="0" y1="0" x2="900" y2="0" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#161c4e"/>
                      <stop offset="100%%" stop-color="#0b1030"/>
                    </linearGradient>
                    <linearGradient id="fhbeam" x1="0" x2="1">
                      <stop offset="0" stop-color="#d4ff3b" stop-opacity="0"/>
                      <stop offset="0.5" stop-color="#d4ff3b" stop-opacity="0.9"/>
                      <stop offset="1" stop-color="#d4ff3b" stop-opacity="0"/>
                    </linearGradient>
                    <clipPath id="fhclip">
                      <rect x="1" y="1" width="898" height="42" rx="12"/>
                    </clipPath>
                  </defs>
                  <g clip-path="url(#fhclip)">
                    <rect width="900" height="44" fill="url(#fhbg)"/>
                    <rect y="41" width="240" height="3" fill="url(#fhbeam)">
                      <animate attributeName="x" values="-240;900" dur="5s" repeatCount="indefinite"/>
                    </rect>
                    <text x="26" y="27" font-family="%s" font-size="12.5" font-weight="600" fill="#d4ff3b">~/featured-work</text>
                    <text x="874" y="27" text-anchor="end" font-family="%s" font-size="11.5" fill="#9aa0c4">things I've built and shipped</text>
                  </g>
                  <rect x="1" y="1" width="898" height="42" rx="12" stroke="#ffffff" stroke-opacity="0.14" stroke-width="1.2"/>
                </svg>
                """, FONT_MONO, FONT_MONO);
    }

    static String renderProjectCard(ProjectItem proj) {
        String acc = proj.glowA();
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="442" height="136" viewBox="0 0 442 136" fill="none" role="img" aria-label="%s">
                  <defs>
                    <linearGradient id="pbg" x1="0" y1="0" x2="442" y2="136" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#161c4e"/>
                      <stop offset="60%%" stop-color="#0b1030"/>
                      <stop offset="100%%" stop-color="#060a16"/>
                    </linearGradient>
                    <linearGradient id="pbeam" x1="0" x2="1">
                      <stop offset="0" stop-color="%s" stop-opacity="0"/>
                      <stop offset="0.5" stop-color="%s" stop-opacity="0.95"/>
                      <stop offset="1" stop-color="%s" stop-opacity="0"/>
                    </linearGradient>
                    <clipPath id="pclip">
                      <rect x="1" y="1" width="440" height="134" rx="14"/>
                    </clipPath>
                  </defs>
                  <g clip-path="url(#pclip)">
                    <rect width="442" height="136" fill="url(#pbg)"/>
                    <circle cx="408" cy="-8" r="88" fill="%s" opacity="0.16"/>
                    <rect y="0" width="180" height="3" fill="url(#pbeam)">
                      <animate attributeName="x" values="-180;442" dur="3.2s" repeatCount="indefinite"/>
                    </rect>

                    <text x="26" y="38" font-family="%s" font-size="19" font-weight="800" fill="#f8fafc" letter-spacing="-0.3">%s</text>
                    <text x="26" y="64" font-family="%s" font-size="13" fill="#cbd5e1">%s</text>
                    <text x="26" y="83" font-family="%s" font-size="13" fill="#cbd5e1">%s</text>

                    <line x1="26" y1="100" x2="416" y2="100" stroke="#334155" stroke-opacity="0.45" stroke-width="1"/>
                    <circle cx="31" cy="117" r="4.2" fill="%s"/>
                    <text x="42" y="121" font-family="%s" font-size="11.5" fill="#d0d0da">%s</text>
                    <text x="416" y="121" text-anchor="end" font-family="%s" font-size="11.5" font-weight="700" fill="%s">%s</text>
                  </g>
                  <rect x="1" y="1" width="440" height="134" rx="14" stroke="#ffffff" stroke-opacity="0.14" stroke-width="1.3"/>
                </svg>
                """,
                esc(proj.title()),
                acc, acc, acc,
                acc,
                FONT_SANS, esc(proj.title()),
                FONT_SANS, esc(proj.desc1()),
                FONT_SANS, esc(proj.desc2()),
                proj.langColor(), FONT_MONO, esc(proj.lang()),
                FONT_MONO, acc, esc(proj.cta())
        );
    }

    static String renderTools() {
        String[][] tools = {
                {"Java", "#f89820", "#1f1308", "<path d=\"M18 31c4 2 10 2 13 0M17 26c5 2 11 2 14-1M24 14c1 3-3 4-1 7M28 13c1 2-2 3-1 6\" stroke=\"#f89820\" stroke-width=\"2\" stroke-linecap=\"round\" fill=\"none\"/><path d=\"M15 34c5 2.4 13 2.4 18 0\" stroke=\"#5382a1\" stroke-width=\"2\" stroke-linecap=\"round\" fill=\"none\"/>"},
                {"Spring Boot", "#6db33f", "#0f1e0e", "<path d=\"M24 12 L34 18 V30 L24 36 L14 30 V18 Z\" stroke=\"#6db33f\" stroke-width=\"2\" fill=\"#6db33f\" fill-opacity=\"0.18\"/><circle cx=\"24\" cy=\"24\" r=\"4.5\" stroke=\"#6db33f\" stroke-width=\"2\" fill=\"none\"/><line x1=\"24\" y1=\"17\" x2=\"24\" y2=\"21.5\" stroke=\"#6db33f\" stroke-width=\"2.2\" stroke-linecap=\"round\"/>"},
                {"Angular", "#dd0031", "#240a11", "<path d=\"M24 11 L35 15 L33.2 29.5 L24 35 L14.8 29.5 L13 15 Z\" fill=\"#dd0031\" fill-opacity=\"0.24\" stroke=\"#ff4567\" stroke-width=\"1.8\"/><path d=\"M24 16 L18.5 28.5 M24 16 L29.5 28.5 M20.5 25 H27.5\" stroke=\"#ffffff\" stroke-width=\"2\" stroke-linecap=\"round\"/>"},
                {"TypeScript", "#3178c6", "#0b1a2e", "<rect x=\"10\" y=\"10\" width=\"28\" height=\"28\" rx=\"5\" fill=\"#3178c6\"/><text x=\"34\" y=\"33\" text-anchor=\"end\" font-family=\"Arial, sans-serif\" font-size=\"15\" font-weight=\"800\" fill=\"#ffffff\">TS</text>"},
                {"JavaScript", "#f7df1e", "#242006", "<rect x=\"10\" y=\"10\" width=\"28\" height=\"28\" rx=\"5\" fill=\"#f7df1e\"/><text x=\"34\" y=\"33\" text-anchor=\"end\" font-family=\"Arial, sans-serif\" font-size=\"15\" font-weight=\"800\" fill=\"#111827\">JS</text>"},
                {"Docker", "#2496ed", "#0a1c2e", "<g fill=\"#38bdf8\"><rect x=\"15\" y=\"21\" width=\"4\" height=\"3.5\" rx=\"0.6\"/><rect x=\"20\" y=\"21\" width=\"4\" height=\"3.5\" rx=\"0.6\"/><rect x=\"25\" y=\"21\" width=\"4\" height=\"3.5\" rx=\"0.6\"/><rect x=\"20\" y=\"16.5\" width=\"4\" height=\"3.5\" rx=\"0.6\"/><rect x=\"25\" y=\"16.5\" width=\"4\" height=\"3.5\" rx=\"0.6\"/><path d=\"M12 26 H34 C33 32 28 35 21 35 C15 35 12 31.5 12 26 Z\"/></g>"},
                {"Kubernetes", "#326ce5", "#0c1732", "<path d=\"M24 11 L35 16.5 L37.2 28 L29.5 36.2 H18.5 L10.8 28 L13 16.5 Z\" fill=\"#326ce5\" fill-opacity=\"0.28\" stroke=\"#60a5fa\" stroke-width=\"1.7\"/><circle cx=\"24\" cy=\"24.5\" r=\"5\" stroke=\"#ffffff\" stroke-width=\"1.6\" fill=\"none\"/><path d=\"M24 15.5 V20 M24 29 V33.5 M16.5 20.5 L20 22.8 M28 26.2 L31.5 28.5 M31.5 20.5 L28 22.8 M20 26.2 L16.5 28.5\" stroke=\"#ffffff\" stroke-width=\"1.4\" stroke-linecap=\"round\"/>"},
                {"Oracle SQL", "#ef4444", "#230c10", "<ellipse cx=\"24\" cy=\"17\" rx=\"10\" ry=\"4\" stroke=\"#f87171\" stroke-width=\"1.8\" fill=\"#ef4444\" fill-opacity=\"0.2\"/><path d=\"M14 17 V31 C14 33.2 18.5 35 24 35 C29.5 35 34 33.2 34 31 V17\" stroke=\"#f87171\" stroke-width=\"1.8\" fill=\"none\"/><path d=\"M14 24 C14 26.2 18.5 28 24 28 C29.5 28 34 26.2 34 24\" stroke=\"#f87171\" stroke-width=\"1.6\" fill=\"none\"/>"},
                {"Elasticsearch / ELK", "#00bfb3", "#071f20", "<path d=\"M15 20 C16 14 23 12 31 14 C33 15 33 20 29 20 H15 Z\" fill=\"#facc15\"/><rect x=\"13\" y=\"22.5\" width=\"21\" height=\"4\" rx=\"2\" fill=\"#00bfb3\"/><path d=\"M15 29 H29 C33 29 33 34 30 35 C22 37 16 34 15 29 Z\" fill=\"#38bdf8\"/>"},
                {"Datadog", "#a855f7", "#1a0f2e", "<path d=\"M15 16 H33 V32 H15 Z\" rx=\"4\" stroke=\"#c084fc\" stroke-width=\"1.8\" fill=\"#632ca6\" fill-opacity=\"0.35\"/><path d=\"M19 27 L23 22 L26 25 L30 19\" stroke=\"#e9d5ff\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" fill=\"none\"/><circle cx=\"30\" cy=\"19\" r=\"2\" fill=\"#d4ff3b\"/>"},
                {"Jenkins", "#f43f5e", "#251018", "<circle cx=\"24\" cy=\"21\" r=\"7\" fill=\"#fde68a\" fill-opacity=\"0.85\" stroke=\"#f87171\" stroke-width=\"1.5\"/><path d=\"M18 16 C20 12 28 12 30 16\" fill=\"#334155\"/><path d=\"M16 35 C17 29 31 29 32 35\" fill=\"#d24939\" fill-opacity=\"0.85\"/><path d=\"M21 29 L24 31 L27 29\" stroke=\"#ffffff\" stroke-width=\"1.5\" fill=\"none\"/>"},
                {"Linux / Shell", "#89e051", "#101f0c", "<rect x=\"11\" y=\"13\" width=\"26\" height=\"22\" rx=\"4\" stroke=\"#89e051\" stroke-width=\"1.8\" fill=\"#89e051\" fill-opacity=\"0.14\"/><path d=\"M16.5 20.5 L21.5 24 L16.5 27.5\" stroke=\"#d4ff3b\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" fill=\"none\"/><line x1=\"23.5\" y1=\"27.5\" x2=\"31\" y2=\"27.5\" stroke=\"#89e051\" stroke-width=\"2\" stroke-linecap=\"round\"/>"},
                {"Git", "#f05032", "#24110b", "<g transform=\"translate(24,24) rotate(45)\"><rect x=\"-10\" y=\"-10\" width=\"20\" height=\"20\" rx=\"3.5\" fill=\"#f05032\" fill-opacity=\"0.24\" stroke=\"#f05032\" stroke-width=\"1.8\"/></g><circle cx=\"24\" cy=\"18\" r=\"2.2\" fill=\"#f8fafc\"/><circle cx=\"24\" cy=\"29.5\" r=\"2.2\" fill=\"#f8fafc\"/><circle cx=\"29.5\" cy=\"24\" r=\"2.2\" fill=\"#f8fafc\"/><path d=\"M24 18 V29.5 M24 20 L29.5 24\" stroke=\"#f8fafc\" stroke-width=\"1.7\"/>"}
        };

        int tileW = 48;
        int gap = 14;
        int totalW = tools.length * tileW + (tools.length - 1) * gap;
        double startX = (900 - totalW) / 2.0;

        StringBuilder icons = new StringBuilder();
        for (int i = 0; i < tools.length; i++) {
            double x = startX + i * (tileW + gap);
            if (i > 0) icons.append('\n');
            icons.append(fmt("""
                        <g transform="translate(%.1f,50)">
                          <title>%s</title>
                          <rect width="48" height="48" rx="11" fill="%s" stroke="%s" stroke-opacity="0.38" stroke-width="1.2"/>
                          %s
                        </g>""",
                    x, esc(tools[i][0]), tools[i][2], tools[i][1], tools[i][3]));
        }

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="118" viewBox="0 0 900 118" fill="none" role="img" aria-label="Tools and technologies">
                  <defs>
                    <linearGradient id="tbg" x1="0" y1="0" x2="900" y2="118" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0b1025"/>
                      <stop offset="50%%" stop-color="#0e122b"/>
                      <stop offset="100%%" stop-color="#0b132b"/>
                    </linearGradient>
                    <radialGradient id="tglow" cx="50%%" cy="60%%" r="55%%">
                      <stop offset="0%%" stop-color="#3b82f6" stop-opacity="0.14"/>
                      <stop offset="100%%" stop-color="#3b82f6" stop-opacity="0"/>
                    </radialGradient>
                  </defs>
                  <rect x="1" y="1" width="898" height="116" rx="16" fill="url(#tbg)" stroke="#263056" stroke-width="1.3"/>
                  <rect x="1" y="1" width="898" height="116" rx="16" fill="url(#tglow)"/>
                  <text x="32" y="30" font-family="%s" font-size="12" fill="#94a3b8">~/tools</text>
                  <text x="868" y="30" text-anchor="end" font-family="%s" font-size="11.5" fill="#94a3b8">what I build with</text>
                %s
                </svg>
                """, FONT_MONO, FONT_MONO, icons);
    }

    // -----------------------------------------------------------------------
    // 3D City (year-in-code.svg) — animated isometric skyline and stats
    // -----------------------------------------------------------------------

    private static final String CITY_FONT = "Segoe UI,Helvetica,Arial,sans-serif";
    private static final String CITY_MONO = "ui-monospace,SFMono-Regular,Menlo,Consolas,monospace";
    private static final String CITY_ACCENT = "#d7ff3c";

    private static String cityCountup(double x, double y, int value, double begin,
                                      int size, String fill, String anchor, int weight, String suffix) {
        int steps = Math.max(2, Math.min(16, value + 1));
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < steps; k++) {
            double frac = 1.0 - Math.pow(1.0 - (k / (double) (steps - 1)), 3.0);
            int v = (int) Math.round(value * frac);
            double t = begin + k * 0.07;
            String nxt = k < steps - 1
                    ? fmt("<set attributeName=\"opacity\" to=\"0\" begin=\"%.2fs\"/>", t + 0.07)
                    : "";
            out.append(fmt(
                    "<text x=\"%s\" y=\"%s\" font-family=\"%s\" font-size=\"%d\" font-weight=\"%d\" fill=\"%s\" text-anchor=\"%s\" opacity=\"0\">%,d%s"
                            + "<set attributeName=\"opacity\" to=\"1\" begin=\"%.2fs\"/>%s</text>",
                    fmtCoord(x), fmtCoord(y), CITY_FONT, size, weight, fill, anchor, v, esc(suffix), t, nxt));
        }
        return out.toString();
    }

    private static String cityAppear(String inner, double begin, double dy) {
        return fmt("<g opacity=\"0\"><animate attributeName=\"opacity\" from=\"0\" to=\"1\" begin=\"%.2fs\" dur=\".5s\" fill=\"freeze\"/>"
                        + "<animateTransform attributeName=\"transform\" type=\"translate\" from=\"0 %s\" to=\"0 0\" begin=\"%.2fs\" dur=\".5s\" fill=\"freeze\"/>%s</g>",
                begin, fmtCoord(dy), begin, inner);
    }

    private static String fmtCoord(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : fmt("%.1f", v);
    }

    private static double[] isoProj(double ox, double oy, double wx, double wy, double dx, double dy,
                                    double c, double r, double h) {
        return new double[]{ox + c * wx + r * dx, oy + c * wy + r * dy - h};
    }

    private static String roundPts(double[]... ps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ps.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(Math.round(ps[i][0])).append(',').append(Math.round(ps[i][1]));
        }
        return sb.toString();
    }

    private static String[] cityFaces(double ox, double oy, double wx, double wy, double dx, double dy,
                                      int c, int r, double hh) {
        double[] a = isoProj(ox, oy, wx, wy, dx, dy, c, r, hh);
        double[] b = isoProj(ox, oy, wx, wy, dx, dy, c + 1, r, hh);
        double[] cc = isoProj(ox, oy, wx, wy, dx, dy, c + 1, r + 1, hh);
        double[] d = isoProj(ox, oy, wx, wy, dx, dy, c, r + 1, hh);
        double[] b0 = isoProj(ox, oy, wx, wy, dx, dy, c + 1, r, 0.0);
        double[] c0 = isoProj(ox, oy, wx, wy, dx, dy, c + 1, r + 1, 0.0);
        double[] d0 = isoProj(ox, oy, wx, wy, dx, dy, c, r + 1, 0.0);
        return new String[]{
                roundPts(a, b, cc, d),
                roundPts(b, cc, c0, b0),
                roundPts(d, cc, c0, d0)
        };
    }

    record CityCell(int c, int r, int cnt, String date) {}

    static String renderYearInCode(Stats stats) {
        int W = 1200;
        int H = 720;
        List<WeekData> weeks = stats.weeks();
        if (weeks.size() > 53) {
            weeks = weeks.subList(weeks.size() - 53, weeks.size());
        }
        int n = Math.max(weeks.size(), 1);
        double wx = 11.2, wy = 6.5, dx = -11.2, dy = 6.5;
        double ox = 236.0, oy = 238.0, HMAX = 118.0;

        List<CityCell> cells = new ArrayList<>();
        int mx = 0;
        int activeDays = 0;
        DayData peak = new DayData("", 0, 0, 0);
        for (int c = 0; c < weeks.size(); c++) {
            for (DayData day : weeks.get(c).days()) {
                cells.add(new CityCell(c, day.weekday(), day.count(), day.date()));
                if (day.count() > mx) mx = day.count();
                if (day.count() > 0) activeDays++;
                if (day.count() > peak.count()) peak = day;
            }
        }
        if (mx <= 0) mx = 1;
        cells.sort(Comparator.comparingInt((CityCell e) -> e.c() + e.r()).thenComparingInt(CityCell::c));

        List<DayData> allDays = stats.days();
        int bestStreak = computeBestStreak(allDays);
        String subLabel = "all".equals(stats.scopeLabel())
                ? "contributions in the last 12 months"
                : "public contributions (last 12 months)";

        StringBuilder o = new StringBuilder(64000);
        o.append(fmt("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\" role=\"img\" aria-label=\"Year in code animated 3D city and stats\">",
                W, H, W, H));
        o.append("<defs>"
                + "<radialGradient id=\"sky\" cx=\"35%\" cy=\"25%\" r=\"95%\">"
                + "<stop offset=\"0\" stop-color=\"#1a1f48\"/>"
                + "<stop offset=\".55\" stop-color=\"#0a0b1f\"/>"
                + "<stop offset=\"1\" stop-color=\"#03030a\"/>"
                + "</radialGradient>"
                + "<linearGradient id=\"shoot\" x1=\"0\" x2=\"1\">"
                + "<stop offset=\"0\" stop-color=\"#fff\" stop-opacity=\"0\"/>"
                + "<stop offset=\"1\" stop-color=\"#fff\"/>"
                + "</linearGradient>"
                + fmt("<radialGradient id=\"halo\"><stop offset=\"0\" stop-color=\"%s\" stop-opacity=\".55\"/><stop offset=\"1\" stop-color=\"%s\" stop-opacity=\"0\"/></radialGradient>",
                CITY_ACCENT, CITY_ACCENT)
                + "</defs>");
        o.append(fmt("<rect width=\"%d\" height=\"%d\" rx=\"18\" fill=\"url(#sky)\"/>", W, H));

        // Sky: 70 twinkling stars and 2 shooting stars
        for (int i = 0; i < 70; i++) {
            int sx = (i * 211 + 37) % W;
            int sy = (i * 97 + 11) % 330;
            double r = 0.7 + (i % 3) * 0.45;
            double dur = 2.5 + (i % 6) * 0.7;
            double beg = (i % 7) * 0.4;
            o.append(fmt("<circle cx=\"%d\" cy=\"%d\" r=\"%s\" fill=\"#fff\" opacity=\".4\">"
                            + "<animate attributeName=\"opacity\" values=\".1;.9;.1\" dur=\"%.1fs\" begin=\"%.1fs\" repeatCount=\"indefinite\"/></circle>",
                    sx, sy, fmtCoord(r), dur, beg));
        }
        int[][] shoots = {{70, 9, 25}, {150, 13, 70}}; // y0, dur, beg*10
        for (int k = 0; k < shoots.length; k++) {
            int y0 = shoots[k][0];
            int dur = shoots[k][1];
            double beg = shoots[k][2] / 10.0;
            o.append(fmt("<g opacity=\"0\"><rect x=\"0\" y=\"0\" width=\"120\" height=\"2\" rx=\"1\" fill=\"url(#shoot)\" transform=\"rotate(20)\"/>"
                            + "<animateTransform attributeName=\"transform\" type=\"translate\" values=\"%d %d;%d %d\" keyTimes=\"0;1\" dur=\"1.1s\" begin=\"%.1fs;shoot%d.end+%ds\" id=\"shoot%d\" fill=\"freeze\"/>"
                            + "<animate attributeName=\"opacity\" values=\"0;1;0\" dur=\"1.1s\" begin=\"%.1fs;shoot%d.end+%ds\"/></g>",
                    200 + k * 300, y0 - 60, 620 + k * 300, y0 + 90,
                    beg, k, dur, k, beg, k, dur));
        }

        // The city: rises as a wave, then a continuous ripple runs across it forever
        double loop = 5.0;
        double rippleStart = 4.2;
        int[] shifts = {0, -12, -21};
        double peakPx = 0.0, peakPy = 0.0, peakBegin = 0.0;
        boolean hasPeak = false;

        for (CityCell cell : cells) {
            int c = cell.c();
            int r = cell.r();
            int cnt = cell.cnt();
            double h = cnt == 0 ? 2.0 : 7.0 + (HMAX - 7.0) * Math.pow(cnt / (double) mx, 0.6);
            double lift = cnt == 0 ? 9.0 : 26.0;
            double hue = ((110.0 - (c / (double) Math.max(n - 1, 1)) * 260.0) % 360.0 + 360.0) % 360.0;
            int lt = cnt == 0 ? 16 : 40 + 6 * levelForCount(cnt);

            String[] flat = cityFaces(ox, oy, wx, wy, dx, dy, c, r, 0.0);
            String[] full = cityFaces(ox, oy, wx, wy, dx, dy, c, r, h);
            String[] up = cityFaces(ox, oy, wx, wy, dx, dy, c, r, h + lift);
            double begin = 0.5 + c * 0.04;
            double p = 0.03 + (c / (double) Math.max(n - 1, 1)) * 0.8;
            String kt = fmt("0;%.3f;%.3f;%.3f;1", p, p + 0.06, p + 0.13);

            for (int i = 0; i < 3; i++) {
                String col = fmt("hsl(%.0f,72%%,%d%%)", hue, Math.max(lt + shifts[i], 6));
                String flash = i == 0
                        ? fmt("<animate attributeName=\"fill\" values=\"%s;%s;hsl(%.0f,100%%,%d%%);%s;%s\" keyTimes=\"%s\" dur=\"%.1fs\" begin=\"%.1fs\" repeatCount=\"indefinite\"/>",
                        col, col, hue, Math.min(lt + 38, 92), col, col, kt, loop, rippleStart)
                        : "";
                o.append(fmt("<polygon points=\"%s\" fill=\"%s\">"
                                + "<animate attributeName=\"points\" from=\"%s\" to=\"%s\" begin=\"%.2fs\" dur=\".7s\" fill=\"freeze\"/>"
                                + "<animate attributeName=\"points\" values=\"%s;%s;%s;%s;%s\" keyTimes=\"%s\" dur=\"%.1fs\" begin=\"%.1fs\" repeatCount=\"indefinite\"/>%s</polygon>",
                        flat[i], col, flat[i], full[i], begin,
                        full[i], full[i], up[i], full[i], full[i], kt, loop, rippleStart, flash));
            }

            if (peak.count() > 0 && peak.date().equals(cell.date())) {
                double[] pt = isoProj(ox, oy, wx, wy, dx, dy, c + 0.5, r + 0.5, h);
                peakPx = pt[0];
                peakPy = pt[1];
                peakBegin = begin;
                hasPeak = true;
            }
        }

        // Best day callout marker
        if (hasPeak && peak.count() > 0) {
            String dayStr = peak.date();
            try {
                dayStr = LocalDate.parse(peak.date())
                        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US));
            } catch (Exception ignored) {
                // keep raw ISO string
            }
            String topText = "best day · " + dayStr;
            String subText = peak.count() + (peak.count() == 1 ? " contribution" : " contributions");
            double badgeW = Math.max(168.0, 24.0 + topText.length() * 7.6);
            boolean left = peakPx > 600.0;
            double lx = left ? peakPx - badgeW - 30.0 : peakPx + 30.0;
            double ly = peakPy - 62.0;
            double lineEndX = lx + (left ? badgeW : 0.0);
            String inner = fmt(
                    "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"26\" fill=\"url(#halo)\"><animate attributeName=\"r\" values=\"18;34;18\" dur=\"2s\" repeatCount=\"indefinite\"/></circle>"
                            + "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"4\" fill=\"%s\"/>"
                            + "<path d=\"M%.1f %.1f L%.1f %.1f\" stroke=\"%s\" stroke-width=\"1.5\" stroke-dasharray=\"3 3\"/>"
                            + "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.0f\" height=\"48\" rx=\"10\" fill=\"#0f0f16\" stroke=\"%s\" stroke-opacity=\".6\"/>"
                            + "<text x=\"%.1f\" y=\"%.1f\" font-family=\"%s\" font-size=\"12\" fill=\"%s\">%s</text>"
                            + "<text x=\"%.1f\" y=\"%.1f\" font-family=\"%s\" font-size=\"15\" font-weight=\"700\" fill=\"#fff\">%s</text>",
                    peakPx, peakPy, peakPx, peakPy, CITY_ACCENT,
                    peakPx, peakPy, lineEndX, ly + 24.0, CITY_ACCENT,
                    lx, ly, badgeW, CITY_ACCENT,
                    lx + 12.0, ly + 20.0, CITY_MONO, CITY_ACCENT, esc(topText),
                    lx + 12.0, ly + 39.0, CITY_FONT, esc(subText));
            o.append(cityAppear(inner, peakBegin + 1.4, 8.0));
        }

        // Headline
        o.append(fmt("<text x=\"44\" y=\"56\" font-family=\"%s\" font-size=\"15\" fill=\"%s\">~/year-in-code</text>",
                CITY_MONO, CITY_ACCENT));
        o.append(cityCountup(44, 108, stats.totalContributions(), 0.4, 46, "#ffffff", "start", 800, ""));
        o.append(cityAppear(fmt(
                "<text x=\"44\" y=\"136\" font-family=\"%s\" font-size=\"17\" fill=\"#a9adc6\">%s · %d active days</text>",
                CITY_FONT, esc(subLabel), activeDays), 1.2, 6.0));

        // 2x3 translucent stat tiles
        String[] tileLabels = {"commits", "pull requests", "stars earned", "forks", "public repos", "best streak"};
        int[] tileVals = {stats.commits(), stats.pullRequests(), stats.stars(), stats.forks(), stats.publicRepos(), bestStreak};
        String[] tileSubs = {"12 months", "12 months", "all repos", "all repos", "owned", "days in a row"};
        int x0 = 870, y0 = 92, tw = 142, th = 84, gap = 12;
        for (int i = 0; i < 6; i++) {
            int x = x0 + (i % 2) * (tw + gap);
            int y = y0 + (i / 2) * (th + gap);
            double b = 1.0 + i * 0.15;
            String inner = fmt(
                    "<rect x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\" rx=\"14\" fill=\"#ffffff\" fill-opacity=\".06\" stroke=\"#ffffff\" stroke-opacity=\".12\"/>"
                            + "<text x=\"%d\" y=\"%d\" font-family=\"%s\" font-size=\"13\" fill=\"#a9adc6\">%s</text>"
                            + "<text x=\"%d\" y=\"%d\" font-family=\"%s\" font-size=\"10.5\" fill=\"#6d7190\">%s</text>",
                    x, y, tw, th,
                    x + 14, y + 24, CITY_FONT, esc(tileLabels[i]),
                    x + 14, y + 74, CITY_MONO, esc(tileSubs[i]));
            o.append(cityAppear(inner, b, 14.0));
            o.append(cityCountup(x + 14, y + 57, tileVals[i], b + 0.3, 28,
                    i < 2 ? CITY_ACCENT : "#ffffff", "start", 800, ""));
        }

        // Languages: donut that draws itself, then turns slowly
        List<LangShare> langs = stats.languages();
        long totalBytes = langs.stream().mapToLong(LangShare::bytes).sum();
        if (totalBytes <= 0) totalBytes = 1;
        List<LangShare> parts = new ArrayList<>(langs.subList(0, Math.min(5, langs.size())));
        long shownBytes = parts.stream().mapToLong(LangShare::bytes).sum();
        long restBytes = totalBytes - shownBytes;
        if (restBytes > 0) {
            parts.add(new LangShare("Other", restBytes, (restBytes * 100.0) / totalBytes, "#5b6078"));
        }

        double cx = 930.0, cy = 560.0, rad = 56.0;
        double circ = 2.0 * Math.PI * rad;
        o.append(cityAppear(fmt(
                "<text x=\"%d\" y=\"%.0f\" font-family=\"%s\" font-size=\"15\" font-weight=\"700\" fill=\"#ffffff\">Top languages</text>"
                        + "<text x=\"%d\" y=\"%.0f\" font-family=\"%s\" font-size=\"10.5\" fill=\"#6d7190\" text-anchor=\"end\">by code size</text>",
                x0, cy - 88, CITY_FONT, x0 + 296, cy - 88, CITY_MONO), 2.0, 6.0));

        StringBuilder seg = new StringBuilder();
        double acc = 0.0;
        for (int i = 0; i < parts.size(); i++) {
            LangShare ls = parts.get(i);
            double ln = (ls.bytes() / (double) totalBytes) * circ;
            double b = 2.2 + i * 0.18;
            seg.append(fmt(
                    "<circle cx=\"%.0f\" cy=\"%.0f\" r=\"%.0f\" fill=\"none\" stroke=\"%s\" stroke-width=\"18\" stroke-dasharray=\"0 %.1f\" stroke-dashoffset=\"%.1f\">"
                            + "<animate attributeName=\"stroke-dasharray\" from=\"0 %.1f\" to=\"%.1f %.1f\" begin=\"%.2fs\" dur=\".6s\" fill=\"freeze\"/></circle>",
                    cx, cy, rad, ls.color(), circ, -acc, circ, Math.max(ln - 2.0, 0.5), circ, b));
            acc += ln;
            double ly = cy - 62.0 + i * 24.0;
            o.append(cityAppear(fmt(
                    "<circle cx=\"%d\" cy=\"%.0f\" r=\"5\" fill=\"%s\"/>"
                            + "<text x=\"%d\" y=\"%.0f\" font-family=\"%s\" font-size=\"13.5\" fill=\"#e8e8ef\">%s</text>"
                            + "<text x=\"%d\" y=\"%.0f\" font-family=\"%s\" font-size=\"12.5\" fill=\"#a9adc6\" text-anchor=\"end\">%.1f%%</text>",
                    x0 + 132, ly - 4, ls.color(),
                    x0 + 144, ly, CITY_FONT, esc(ls.name()),
                    x0 + 296, ly, CITY_MONO, (ls.bytes() * 100.0) / totalBytes), b, 4.0));
        }

        if (parts.isEmpty()) {
            seg.append(fmt("<circle cx=\"%.0f\" cy=\"%.0f\" r=\"%.0f\" fill=\"none\" stroke=\"#334155\" stroke-width=\"18\"/>",
                    cx, cy, rad));
        }
        o.append(fmt("<g transform=\"rotate(-90 %.0f %.0f)\"><g>%s"
                        + "<animateTransform attributeName=\"transform\" type=\"rotate\" from=\"0 %.0f %.0f\" to=\"360 %.0f %.0f\" dur=\"40s\" begin=\"3.5s\" repeatCount=\"indefinite\"/></g></g>",
                cx, cy, seg, cx, cy, cx, cy));
        o.append(fmt("<text x=\"%.0f\" y=\"%.0f\" font-family=\"%s\" font-size=\"17\" font-weight=\"800\" fill=\"#fff\" text-anchor=\"middle\">%d</text>"
                        + "<text x=\"%.0f\" y=\"%.0f\" font-family=\"%s\" font-size=\"10\" fill=\"#a9adc6\" text-anchor=\"middle\">languages</text>",
                cx, cy + 6, CITY_FONT, langs.size(),
                cx, cy + 22, CITY_FONT));

        String updatedStr = ZonedDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US));
        o.append(fmt("<text x=\"44\" y=\"%d\" font-family=\"%s\" font-size=\"11\" fill=\"#6d7190\">one building per day · taller = more contributions · updated %s</text>",
                H - 28, CITY_MONO, updatedStr));
        o.append("</svg>\n");
        return o.toString();
    }

    // -----------------------------------------------------------------------
    // Fish Tank (fish-tank.svg) — BFS empty-day swim path and animated feeding
    // -----------------------------------------------------------------------

    record GridCell(int c, int r) {}

    record SmoothPath(String d, double totalLength, List<Double> at) {}

    private static final int FISH_P = 15;
    private static final int FISH_S = 12;
    private static final int FISH_GX = 34;
    private static final int FISH_GY = 62;
    private static final double FISH_SPEED = 68.0;
    private static final double FISH_SCALE = 1.25;
    private static final String[] FISH_CELLS = {"#ffffff", "#2c4a0e", "#4b7410", "#8cc21a", "#d7ff3c"};
    private static final String FISH_FOOD = "#9fe8ff";

    private static double[] fishCenter(int c, int r) {
        return new double[]{FISH_GX + c * FISH_P + FISH_S / 2.0, FISH_GY + r * FISH_P + FISH_S / 2.0};
    }

    private static double ptDist(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static List<GridCell> routeThroughEmpty(Set<GridCell> empty, double[] startXy) {
        Set<GridCell> left = new HashSet<>(empty);
        GridCell cur = null;
        double bestStart = Double.MAX_VALUE;
        for (GridCell cell : left) {
            double d = ptDist(fishCenter(cell.c(), cell.r()), startXy);
            if (d < bestStart) {
                bestStart = d;
                cur = cell;
            }
        }
        List<GridCell> order = new ArrayList<>();
        order.add(cur);
        left.remove(cur);

        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!left.isEmpty()) {
            Map<GridCell, GridCell> seen = new HashMap<>();
            Deque<GridCell> q = new ArrayDeque<>();
            seen.put(cur, null);
            q.add(cur);
            GridCell found = null;
            while (!q.isEmpty()) {
                GridCell node = q.poll();
                if (left.contains(node)) {
                    found = node;
                    break;
                }
                for (int[] dir : dirs) {
                    GridCell nb = new GridCell(node.c() + dir[0], node.r() + dir[1]);
                    if (empty.contains(nb) && !seen.containsKey(nb)) {
                        seen.put(nb, node);
                        q.add(nb);
                    }
                }
            }
            List<GridCell> hop = new ArrayList<>();
            if (found == null) {
                double[] curXy = fishCenter(cur.c(), cur.r());
                double bestD = Double.MAX_VALUE;
                for (GridCell cell : left) {
                    double d = ptDist(fishCenter(cell.c(), cell.r()), curXy);
                    if (d < bestD) {
                        bestD = d;
                        found = cell;
                    }
                }
                hop.add(found);
            } else {
                GridCell node = found;
                while (!node.equals(cur)) {
                    hop.add(node);
                    node = seen.get(node);
                }
                java.util.Collections.reverse(hop);
            }
            for (GridCell h : hop) {
                order.add(h);
                left.remove(h);
            }
            cur = found;
        }
        return order;
    }

    private static double quadBezierLen(double[] a, double[] b, double[] c) {
        int steps = 12;
        double total = 0.0;
        double[] prev = a;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double omt = 1.0 - t;
            double[] p = {
                    omt * omt * a[0] + 2.0 * omt * t * b[0] + t * t * c[0],
                    omt * omt * a[1] + 2.0 * omt * t * b[1] + t * t * c[1]
            };
            total += ptDist(prev, p);
            prev = p;
        }
        return total;
    }

    private static SmoothPath smoothPath(List<double[]> points, double rc) {
        StringBuilder d = new StringBuilder();
        d.append(fmt("M%.1f %.1f", points.get(0)[0], points.get(0)[1]));
        List<Double> at = new ArrayList<>();
        at.add(0.0);
        double[] pos = points.get(0);
        double dist = 0.0;

        for (int i = 1; i < points.size(); i++) {
            double[] v = points.get(i);
            if (i == points.size() - 1) {
                dist += ptDist(pos, v);
                d.append(fmt(" L%.1f %.1f", v[0], v[1]));
                at.add(dist);
                break;
            }
            double[] a = points.get(i - 1);
            double[] b = points.get(i + 1);
            double lin = ptDist(a, v);
            double lout = ptDist(v, b);
            if (lin == 0.0 || lout == 0.0) {
                at.add(dist);
                continue;
            }
            double r = Math.min(rc, Math.min(lin / 2.0, lout / 2.0));
            double[] p1 = {v[0] + ((a[0] - v[0]) / lin) * r, v[1] + ((a[1] - v[1]) / lin) * r};
            double[] p2 = {v[0] + ((b[0] - v[0]) / lout) * r, v[1] + ((b[1] - v[1]) / lout) * r};
            dist += ptDist(pos, p1);
            d.append(fmt(" L%.1f %.1f", p1[0], p1[1]));
            double ql = quadBezierLen(p1, v, p2);
            at.add(dist + ql / 2.0);
            dist += ql;
            d.append(fmt(" Q%.1f %.1f %.1f %.1f", v[0], v[1], p2[0], p2[1]));
            pos = p2;
        }
        return new SmoothPath(d.toString(), dist, at);
    }

    private static String fishShapeSvg() {
        return "<g><polygon points=\"-21,0 -32,-10 -28,0 -32,10\" fill=\"#ff8a3d\">"
                + "<animateTransform attributeName=\"transform\" type=\"rotate\" values=\"-14 -21 0;14 -21 0;-14 -21 0\" dur=\".7s\" repeatCount=\"indefinite\"/></polygon></g>"
                + "<path d=\"M-15 -6 Q-10 -15 -3 -6 Z M-15 6 Q-10 15 -3 6 Z\" fill=\"#ff8a3d\"/>"
                + "<ellipse cx=\"-10\" cy=\"0\" rx=\"12\" ry=\"8\" fill=\"url(#fb)\"/>"
                + "<path d=\"M-15 -6 Q-12 0 -15 6\" stroke=\"#ffffff\" stroke-opacity=\".45\" stroke-width=\"1.4\" fill=\"none\"/>"
                + "<circle cx=\"-5\" cy=\"0\" r=\"2.6\" fill=\"#ffffff\"/><circle cx=\"-4.4\" cy=\"0\" r=\"1.3\" fill=\"#0d1117\"/>"
                + "<polygon points=\"-2,0 2.5,-1 2.5,1\" fill=\"#0b1630\">"
                + "<animate attributeName=\"points\" values=\"-2,0 2.5,-1 2.5,1;-3,0 2.5,-4.5 2.5,4.5;-2,0 2.5,-1 2.5,1\" dur=\".45s\" repeatCount=\"indefinite\"/></polygon>";
    }

    static String renderFishTank(Stats stats) {
        List<WeekData> weeks = stats.weeks();
        if (weeks.size() > 53) {
            weeks = weeks.subList(weeks.size() - 53, weeks.size());
        }
        int n = Math.max(weeks.size(), 1);
        int W = FISH_GX * 2 + n * FISH_P - (FISH_P - FISH_S);
        int H = FISH_GY + 7 * FISH_P - (FISH_P - FISH_S) + 48;

        Map<GridCell, Integer> days = new LinkedHashMap<>();
        Set<GridCell> empty = new HashSet<>();
        for (int c = 0; c < weeks.size(); c++) {
            for (DayData d : weeks.get(c).days()) {
                GridCell cell = new GridCell(c, d.weekday());
                days.put(cell, d.count());
                if (d.count() == 0) {
                    empty.add(cell);
                }
            }
        }
        int active = days.size() - empty.size();

        double[] entry = {-50.0, FISH_GY + 3 * FISH_P + FISH_S / 2.0};
        List<GridCell> order = empty.isEmpty() ? List.of() : routeThroughEmpty(empty, entry);
        List<double[]> pts = new ArrayList<>();
        pts.add(entry);
        for (GridCell e : order) {
            pts.add(fishCenter(e.c(), e.r()));
        }
        double exitY = order.isEmpty() ? entry[1] : fishCenter(order.get(order.size() - 1).c(), order.get(order.size() - 1).r())[1];
        pts.add(new double[]{W + 50.0, exitY});

        SmoothPath sp = smoothPath(pts, 6.5);
        double move = Math.max(sp.totalLength() / FISH_SPEED, 0.5);
        double totalDur = move + 2.5;
        Map<GridCell, Double> eaten = new LinkedHashMap<>();
        for (int i = 0; i < order.size(); i++) {
            eaten.putIfAbsent(order.get(i), sp.at().get(i + 1) / FISH_SPEED / totalDur);
        }
        double back = (move + 0.4) / totalDur;

        StringBuilder o = new StringBuilder(64000);
        o.append(fmt("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"%d\" viewBox=\"0 0 %d %d\" role=\"img\" aria-label=\"Fish tank: a fish swims through the empty days of the contribution graph and eats the food in them.\">",
                W, H, W, H));
        o.append("<defs>"
                + "<linearGradient id=\"tank\" x1=\"0\" y1=\"0\" x2=\".35\" y2=\"1\">"
                + "<stop offset=\"0\" stop-color=\"#121a46\"/>"
                + "<stop offset=\".6\" stop-color=\"#0a1230\"/>"
                + "<stop offset=\"1\" stop-color=\"#05141c\"/>"
                + "</linearGradient>"
                + "<linearGradient id=\"ray\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">"
                + "<stop offset=\"0\" stop-color=\"#9fe8ff\" stop-opacity=\".09\"/>"
                + "<stop offset=\"1\" stop-color=\"#9fe8ff\" stop-opacity=\"0\"/>"
                + "</linearGradient>"
                + "<linearGradient id=\"fb\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">"
                + "<stop offset=\"0\" stop-color=\"#ffb347\"/>"
                + "<stop offset=\"1\" stop-color=\"#ff6a3d\"/>"
                + "</linearGradient>"
                + fmt("<clipPath id=\"panel\"><rect width=\"%d\" height=\"%d\" rx=\"18\"/></clipPath></defs>", W, H));
        o.append(fmt("<g clip-path=\"url(#panel)\"><rect width=\"%d\" height=\"%d\" fill=\"url(#tank)\"/>", W, H));

        // Swaying light rays
        int[] rayX = {120, 420, 700};
        for (int i = 0; i < rayX.length; i++) {
            int x = rayX[i];
            o.append(fmt("<polygon points=\"%d,0 %d,0 %d,%d %d,%d\" fill=\"url(#ray)\">"
                            + "<animateTransform attributeName=\"transform\" type=\"translate\" values=\"0 0;%d 0;0 0\" dur=\"%ds\" repeatCount=\"indefinite\"/></polygon>",
                    x, x + 70, x + 150, H, x + 20, H, 18 - i * 9, 9 + i * 2));
        }

        // Rising bubbles
        for (int i = 0; i < 9; i++) {
            int x = 40 + (i * 97) % Math.max(W - 80, 1);
            o.append(fmt("<circle cx=\"%d\" cy=\"%d\" r=\"%.1f\" fill=\"none\" stroke=\"#bfefff\" stroke-opacity=\".35\">"
                            + "<animate attributeName=\"cy\" values=\"%d;-10\" dur=\"%.1fs\" begin=\"%.1fs\" repeatCount=\"indefinite\"/></circle>",
                    x, H + 10, 1.6 + (i % 3), H + 10, 7.0 + (i % 4) * 1.5, i * 0.9));
        }

        // Contribution tiles
        for (Map.Entry<GridCell, Integer> entryDay : days.entrySet()) {
            GridCell cell = entryDay.getKey();
            int cnt = entryDay.getValue();
            int x = FISH_GX + cell.c() * FISH_P;
            int y = FISH_GY + cell.r() * FISH_P;
            if (cnt > 0) {
                o.append(fmt("<rect x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\" rx=\"2.5\" fill=\"%s\"/>",
                        x, y, FISH_S, FISH_S, FISH_CELLS[levelForCount(cnt)]));
            } else {
                o.append(fmt("<rect x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\" rx=\"2.5\" fill=\"#ffffff\" fill-opacity=\".05\"/>",
                        x, y, FISH_S, FISH_S));
            }
        }

        // Food dots eaten at exact arrival time
        for (Map.Entry<GridCell, Double> e : eaten.entrySet()) {
            GridCell cell = e.getKey();
            double k = e.getValue();
            double[] cxy = fishCenter(cell.c(), cell.r());
            double g = Math.min(back + (cell.c() / (double) n) * 0.06, 0.985);
            double k2 = Math.min(k + 0.002, g - 0.001);
            if (k2 <= k) k2 = k + 0.0005;
            double g2 = Math.min(g + 0.01, 0.995);
            o.append(fmt("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"1.8\" fill=\"%s\">"
                            + "<animate attributeName=\"opacity\" values=\"1;1;0;0;1;1\" keyTimes=\"0;%.4f;%.4f;%.4f;%.4f;1\" dur=\"%.2fs\" repeatCount=\"indefinite\"/></circle>",
                    cxy[0], cxy[1], FISH_FOOD, k, k2, g, g2, totalDur));
        }

        String motion = fmt("path=\"%s\" rotate=\"auto\" keyPoints=\"0;1;1\" keyTimes=\"0;%.4f;1\" calcMode=\"linear\" dur=\"%.2fs\" repeatCount=\"indefinite\"",
                sp.d(), move / totalDur, totalDur);
        for (int i = 1; i <= 3; i++) {
            double bx = -34.0 * FISH_SCALE - i * 8.0;
            double by = (i % 2 == 0 ? 1 : -1) * 3.0;
            double br = 3.0 - i * 0.6;
            double op = 0.5 - i * 0.1;
            o.append(fmt("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"none\" stroke=\"#ffffff\" stroke-opacity=\"%.2f\" stroke-width=\"1.1\">"
                            + "<animateMotion %s/></circle>",
                    bx, by, br, op, motion));
        }
        o.append(fmt("<g><g transform=\"scale(%s)\">%s</g><animateMotion %s/></g>",
                fmtCoord(FISH_SCALE), fishShapeSvg(), motion));

        o.append(fmt("<text x=\"%d\" y=\"36\" font-family=\"%s\" font-size=\"14\" font-weight=\"600\" fill=\"%s\">~/fish-tank</text>",
                FISH_GX, CITY_MONO, CITY_ACCENT));
        o.append(fmt("<text x=\"%d\" y=\"36\" font-family=\"%s\" font-size=\"12\" fill=\"#8f9bc4\" text-anchor=\"end\">the fish only eats empty days. the commits stay.</text>",
                W - FISH_GX, CITY_MONO));
        o.append(fmt("<text x=\"%d\" y=\"%d\" font-family=\"%s\" font-size=\"12\" fill=\"#8f9bc4\">%d active days · %,d contributions · %d empty days of fish food</text>",
                FISH_GX, H - 18, CITY_MONO, active, stats.totalContributions(), empty.size()));
        o.append(fmt("<text x=\"%d\" y=\"%d\" font-family=\"%s\" font-size=\"12\" fill=\"#5d6890\" text-anchor=\"end\">refilled daily</text>",
                W - FISH_GX, H - 18, CITY_MONO));
        o.append(fmt("</g><rect x=\".75\" y=\".75\" width=\"%.2f\" height=\"%.2f\" rx=\"18\" fill=\"none\" stroke=\"#ffffff\" stroke-opacity=\".12\" stroke-width=\"1.5\"/></svg>\n",
                W - 1.5, H - 1.5));
        return o.toString();
    }

    // -----------------------------------------------------------------------
    // Minimal RFC 8259 JSON Parser (zero external dependencies)
    // -----------------------------------------------------------------------

    private static int asInt(Object o) {
        if (o instanceof Number n) return n.intValue();
        if (o == null) return 0;
        return (int) Math.round(Double.parseDouble(String.valueOf(o)));
    }

    private static long asLong(Object o) {
        if (o instanceof Number n) return n.longValue();
        if (o == null) return 0L;
        return Long.parseLong(String.valueOf(o));
    }

    private static boolean asBoolean(Object o) {
        return o instanceof Boolean b && b;
    }

    private static String jsonString(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(fmt("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    static final class JsonParser {
        private final String src;
        private int pos = 0;

        private JsonParser(String src) {
            this.src = src;
        }

        static Object parse(String src) {
            JsonParser p = new JsonParser(src);
            Object value = p.readValue();
            p.skipWs();
            if (p.pos != p.src.length()) {
                throw new IllegalArgumentException("Unexpected trailing JSON at index " + p.pos);
            }
            return value;
        }

        private void skipWs() {
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private Object readValue() {
            skipWs();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = src.charAt(pos);
            return switch (c) {
                case '{' -> readObject();
                case '[' -> readArray();
                case '"' -> readString();
                case 't' -> readLiteral("true", Boolean.TRUE);
                case 'f' -> readLiteral("false", Boolean.FALSE);
                case 'n' -> readLiteral("null", null);
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield readNumber();
                    }
                    throw new IllegalArgumentException("Unexpected char '" + c + "' at index " + pos);
                }
            };
        }

        private Map<String, Object> readObject() {
            pos++; // '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                if (pos >= src.length() || src.charAt(pos) != '"') {
                    throw new IllegalArgumentException("Expected object key at index " + pos);
                }
                String key = readString();
                skipWs();
                if (pos >= src.length() || src.charAt(pos) != ':') {
                    throw new IllegalArgumentException("Expected ':' at index " + pos);
                }
                pos++;
                map.put(key, readValue());
                skipWs();
                if (pos >= src.length()) {
                    throw new IllegalArgumentException("Unterminated object");
                }
                char c = src.charAt(pos++);
                if (c == '}') return map;
                if (c != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at index " + (pos - 1));
                }
            }
        }

        private List<Object> readArray() {
            pos++; // '['
            List<Object> list = new ArrayList<>();
            skipWs();
            if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(readValue());
                skipWs();
                if (pos >= src.length()) {
                    throw new IllegalArgumentException("Unterminated array");
                }
                char c = src.charAt(pos++);
                if (c == ']') return list;
                if (c != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at index " + (pos - 1));
                }
            }
        }

        private String readString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated escape sequence");
                    }
                    char e = src.charAt(pos++);
                    switch (e) {
                        case '"', '\\', '/' -> sb.append(e);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > src.length()) {
                                throw new IllegalArgumentException("Invalid \\u escape");
                            }
                            int code = Integer.parseInt(src.substring(pos, pos + 4), 16);
                            sb.append((char) code);
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid escape \\" + e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Object readLiteral(String literal, Object value) {
            if (!src.startsWith(literal, pos)) {
                throw new IllegalArgumentException("Expected '" + literal + "' at index " + pos);
            }
            pos += literal.length();
            return value;
        }

        private Number readNumber() {
            int start = pos;
            boolean isFloat = false;
            if (src.charAt(pos) == '-') pos++;
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            if (pos < src.length() && src.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < src.length() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            String token = src.substring(start, pos);
            return isFloat ? Double.parseDouble(token) : Long.parseLong(token);
        }
    }
}
