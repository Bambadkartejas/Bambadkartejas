import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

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

    static final String ABOUT_HEADLINE =
            "Turning complex business challenges into scalable full-stack solutions";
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

    record DayData(String date, int count, int level) {}

    record LangShare(String name, long bytes, double pct) {}

    record Stats(
            int totalContributions,
            int commits,
            int pullRequests,
            int stars,
            int forks,
            int publicRepos,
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
                query($login: String!) {
                  user(login: $login) {
                    repositories(first: 100, ownerAffiliations: OWNER, privacy: PUBLIC) {
                      totalCount
                      nodes {
                        name
                        isFork
                        stargazerCount
                        forkCount
                        languages(first: 10, orderBy: {field: SIZE, direction: DESC}) {
                          edges {
                            size
                            node { name }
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
                          }
                        }
                      }
                    }
                  }
                }
                """;
        String payload = "{\"query\":" + jsonString(query)
                + ",\"variables\":{\"login\":" + jsonString(username) + "}}";

        Map<String, Object> res = (Map<String, Object>) httpJson(
                "https://api.github.com/graphql", token, payload);
        Map<String, Object> data = (Map<String, Object>) res.get("data");
        if (data == null || data.get("user") == null) {
            throw new IOException("GraphQL response missing data.user");
        }
        Map<String, Object> user = (Map<String, Object>) data.get("user");
        Map<String, Object> reposObj = (Map<String, Object>) user.get("repositories");
        List<Object> repoNodes = (List<Object>) reposObj.get("nodes");

        List<RepoData> repos = new ArrayList<>();
        int stars = 0;
        int forks = 0;
        for (Object item : repoNodes) {
            Map<String, Object> n = (Map<String, Object>) item;
            Map<String, Long> langs = new LinkedHashMap<>();
            Map<String, Object> langObj = (Map<String, Object>) n.get("languages");
            if (langObj != null && langObj.get("edges") instanceof List<?> edges) {
                for (Object edgeObj : edges) {
                    Map<String, Object> edge = (Map<String, Object>) edgeObj;
                    Map<String, Object> node = (Map<String, Object>) edge.get("node");
                    langs.put(String.valueOf(node.get("name")), asLong(edge.get("size")));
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

        Map<String, Integer> levelMap = Map.of(
                "NONE", 0,
                "FIRST_QUARTILE", 1,
                "SECOND_QUARTILE", 2,
                "THIRD_QUARTILE", 3,
                "FOURTH_QUARTILE", 4
        );

        Map<String, Object> cc = (Map<String, Object>) user.get("contributionsCollection");
        Map<String, Object> cal = (Map<String, Object>) cc.get("contributionCalendar");
        List<DayData> days = new ArrayList<>();
        for (Object wObj : (List<Object>) cal.get("weeks")) {
            Map<String, Object> w = (Map<String, Object>) wObj;
            for (Object dObj : (List<Object>) w.get("contributionDays")) {
                Map<String, Object> d = (Map<String, Object>) dObj;
                String levelStr = String.valueOf(d.get("contributionLevel"));
                days.add(new DayData(
                        String.valueOf(d.get("date")),
                        asInt(d.get("contributionCount")),
                        levelMap.getOrDefault(levelStr, 0)
                ));
            }
        }

        int totalContribs = asInt(cal.get("totalContributions"));
        int commits = asInt(cc.get("totalCommitContributions"))
                + asInt(cc.get("restrictedContributionsCount"));
        int prs = asInt(cc.get("totalPullRequestContributions"));
        int publicRepos = asInt(reposObj.get("totalCount"));

        return new Stats(totalContribs, commits, prs, stars, forks, publicRepos,
                days, aggregateLanguages(repos), "all");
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
                days, aggregateLanguages(repos), "public");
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
                days, aggregateLanguages(repos), "public");
    }

    @SuppressWarnings("unchecked")
    private static List<DayData> parseContribDays(Map<String, Object> contribJson) {
        List<DayData> days = new ArrayList<>();
        if (contribJson.get("contributions") instanceof List<?> list) {
            for (Object item : list) {
                Map<String, Object> d = (Map<String, Object>) item;
                days.add(new DayData(
                        String.valueOf(d.getOrDefault("date", "")),
                        asInt(d.get("count")),
                        asInt(d.get("level"))
                ));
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

    private static List<LangShare> aggregateLanguages(List<RepoData> repos) {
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
                .map(e -> new LangShare(e.getKey(), e.getValue(), (e.getValue() * 100.0) / grand))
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
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="252" viewBox="0 0 900 252" fill="none" role="img" aria-label="%s %s%s hero banner">
                  <defs>
                    <linearGradient id="bg" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0b1128"/>
                      <stop offset="50%%" stop-color="#111234"/>
                      <stop offset="100%%" stop-color="#081b29"/>
                    </linearGradient>
                    <linearGradient id="border" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#4338ca" stop-opacity="0.7"/>
                      <stop offset="50%%" stop-color="#334155" stop-opacity="0.6"/>
                      <stop offset="100%%" stop-color="#0ea5e9" stop-opacity="0.55"/>
                    </linearGradient>
                    <radialGradient id="glowViolet" cx="44%%" cy="18%%" r="48%%">
                      <stop offset="0%%" stop-color="#6d28d9" stop-opacity="0.55"/>
                      <stop offset="100%%" stop-color="#6d28d9" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="glowLime" cx="30%%" cy="108%%" r="45%%">
                      <stop offset="0%%" stop-color="#a3e635" stop-opacity="0.34"/>
                      <stop offset="50%%" stop-color="#0d9488" stop-opacity="0.16"/>
                      <stop offset="100%%" stop-color="#0d9488" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="glowOrb" cx="81%%" cy="50%%" r="28%%">
                      <stop offset="0%%" stop-color="#22d3ee" stop-opacity="0.22"/>
                      <stop offset="45%%" stop-color="#a3e635" stop-opacity="0.10"/>
                      <stop offset="100%%" stop-color="#0a0f1f" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="centerGlow" cx="50%%" cy="50%%" r="50%%">
                      <stop offset="0%%" stop-color="#d4ff3b" stop-opacity="0.85"/>
                      <stop offset="45%%" stop-color="#a3e635" stop-opacity="0.22"/>
                      <stop offset="100%%" stop-color="#a3e635" stop-opacity="0"/>
                    </radialGradient>
                    <clipPath id="cardClip">
                      <rect x="1" y="1" width="898" height="250" rx="16"/>
                    </clipPath>
                  </defs>

                  <g clip-path="url(#cardClip)">
                    <rect width="900" height="252" fill="url(#bg)"/>
                    <rect width="900" height="252" fill="url(#glowViolet)"/>
                    <rect width="900" height="252" fill="url(#glowLime)"/>
                    <rect width="900" height="252" fill="url(#glowOrb)"/>

                    <!-- Subtle grid dots -->
                    <g fill="#94a3b8" fill-opacity="0.07">
                      <circle cx="62" cy="40" r="1"/><circle cx="142" cy="40" r="1"/><circle cx="222" cy="40" r="1"/>
                      <circle cx="302" cy="40" r="1"/><circle cx="382" cy="40" r="1"/><circle cx="462" cy="40" r="1"/>
                      <circle cx="62" cy="120" r="1"/><circle cx="462" cy="120" r="1"/><circle cx="542" cy="120" r="1"/>
                      <circle cx="62" cy="200" r="1"/><circle cx="142" cy="200" r="1"/><circle cx="542" cy="200" r="1"/>
                    </g>

                    <!-- Orbital radar right side -->
                    <g transform="translate(730,126)">
                      <circle r="118" stroke="#64748b" stroke-opacity="0.16" stroke-width="1"/>
                      <circle r="84" stroke="#64748b" stroke-opacity="0.20" stroke-width="1"/>
                      <circle r="52" stroke="#38bdf8" stroke-opacity="0.28" stroke-width="1"/>
                      <circle r="54" fill="url(#centerGlow)">
                        <animate attributeName="opacity" values="0.72;1;0.72" dur="4s" repeatCount="indefinite"/>
                      </circle>

                      <!-- Rotating orbit 1 -->
                      <g>
                        <animateTransform attributeName="transform" type="rotate" from="0" to="360" dur="22s" repeatCount="indefinite"/>
                        <circle cx="84" cy="0" r="4.5" fill="#d4ff3b"/>
                        <circle cx="-84" cy="0" r="3" fill="#38bdf8" fill-opacity="0.85"/>
                      </g>
                      <!-- Rotating orbit 2 -->
                      <g>
                        <animateTransform attributeName="transform" type="rotate" from="360" to="0" dur="30s" repeatCount="indefinite"/>
                        <circle cx="0" cy="-118" r="3.5" fill="#22d3ee" fill-opacity="0.85"/>
                        <circle cx="96" cy="68" r="2.8" fill="#a855f7" fill-opacity="0.85"/>
                      </g>
                      <!-- Rotating inner dashed ring -->
                      <circle r="52" stroke="#a3e635" stroke-opacity="0.38" stroke-width="1.2" stroke-dasharray="6 14">
                        <animateTransform attributeName="transform" type="rotate" from="0" to="360" dur="18s" repeatCount="indefinite"/>
                      </circle>

                      <!-- Center code badge -->
                      <circle r="24" fill="#d4ff3b"/>
                      <circle r="28" stroke="#d4ff3b" stroke-opacity="0.4" stroke-width="1.2"/>
                      <text x="0" y="5" text-anchor="middle" font-family="%s" font-size="15" font-weight="800" fill="#091020">&lt;/&gt;</text>
                    </g>

                    <!-- Text content -->
                    <g transform="translate(44,0)">
                      <text x="0" y="58" font-family="%s" font-size="14" letter-spacing="0.4">
                        <tspan fill="#94a3b8">~ </tspan><tspan fill="#d4ff3b" font-weight="700">$ </tspan><tspan fill="#e2e8f0">whoami</tspan>
                      </text>

                      <text x="0" y="122" font-family="%s" font-size="52" font-weight="800" letter-spacing="-1.2">
                        <tspan fill="#f8fafc">%s </tspan><tspan fill="#d4ff3b">%s</tspan><tspan fill="#f8fafc">%s</tspan>
                      </text>

                      <text x="0" y="158" font-family="%s" font-size="16" font-weight="400" fill="#cbd5e1">%s</text>

                      <!-- Pill 1 -->
                      <rect x="0" y="184" width="174" height="32" rx="16" fill="#d4ff3b"/>
                      <text x="87" y="205" text-anchor="middle" font-family="%s" font-size="12.5" font-weight="700" fill="#0a0f1f">%s</text>

                      <!-- Pill 2 -->
                      <rect x="186" y="184" width="276" height="32" rx="16" fill="#0f172a" fill-opacity="0.72" stroke="#334155" stroke-width="1"/>
                      <circle cx="206" cy="200" r="4.5" fill="#34d399">
                        <animate attributeName="opacity" values="1;0.35;1" dur="2.2s" repeatCount="indefinite"/>
                      </circle>
                      <text x="219" y="205" font-family="%s" font-size="12" fill="#e2e8f0">%s</text>
                    </g>
                  </g>

                  <rect x="1" y="1" width="898" height="250" rx="16" stroke="url(#border)" stroke-width="1.4"/>
                </svg>
                """,
                first, la, lr,
                FONT_MONO, FONT_MONO, FONT_SANS,
                first, la, lr,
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

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="%d" viewBox="0 0 900 %d" fill="none" role="img" aria-label="About %s">
                  <defs>
                    <linearGradient id="abg" x1="0" y1="0" x2="900" y2="%d" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0b1025"/>
                      <stop offset="55%%" stop-color="#0d112a"/>
                      <stop offset="100%%" stop-color="#171133"/>
                    </linearGradient>
                    <linearGradient id="aborder" x1="0" y1="0" x2="900" y2="%d" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#334155" stop-opacity="0.7"/>
                      <stop offset="65%%" stop-color="#4338ca" stop-opacity="0.45"/>
                      <stop offset="100%%" stop-color="#0ea5e9" stop-opacity="0.5"/>
                    </linearGradient>
                    <radialGradient id="aglow1" cx="76%%" cy="22%%" r="48%%">
                      <stop offset="0%%" stop-color="#6d28d9" stop-opacity="0.42"/>
                      <stop offset="100%%" stop-color="#6d28d9" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="aglow2" cx="12%%" cy="100%%" r="40%%">
                      <stop offset="0%%" stop-color="#1d4ed8" stop-opacity="0.22"/>
                      <stop offset="100%%" stop-color="#1d4ed8" stop-opacity="0"/>
                    </radialGradient>
                    <clipPath id="aclip">
                      <rect x="1" y="1" width="898" height="%d" rx="16"/>
                    </clipPath>
                  </defs>

                  <g clip-path="url(#aclip)">
                    <rect width="900" height="%d" fill="url(#abg)"/>
                    <rect width="900" height="%d" fill="url(#aglow1)"/>
                    <rect width="900" height="%d" fill="url(#aglow2)"/>

                    <text x="44" y="36" font-family="%s" font-size="12" fill="#94a3b8" letter-spacing="0.4">~/about</text>
                    <text x="44" y="68" font-family="%s" font-size="21.5" font-weight="800" fill="#f8fafc" letter-spacing="-0.4">%s</text>
                    <rect x="44" y="80" width="76" height="3" rx="1.5" fill="#d4ff3b"/>

                %s

                    <circle cx="49" cy="%d" r="4" fill="#34d399">
                      <animate attributeName="opacity" values="1;0.35;1" dur="2.4s" repeatCount="indefinite"/>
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
                FONT_MONO, FONT_SANS, esc(ABOUT_HEADLINE),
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
                          <rect x="14" y="15" width="38" height="38" rx="10" fill="%s" fill-opacity="0.16" stroke="%s" stroke-opacity="0.45" stroke-width="1"/>
                          <text x="33" y="40" text-anchor="middle" font-family="%s" font-size="18" font-weight="800" fill="%s">in</text>""",
                    accent, accent, FONT_SANS, accent);
        }
        if ("mail".equals(kind)) {
            return fmt("""
                          <rect x="14" y="15" width="38" height="38" rx="10" fill="%s" fill-opacity="0.16" stroke="%s" stroke-opacity="0.45" stroke-width="1"/>
                          <rect x="23" y="26" width="20" height="16" rx="3" stroke="%s" stroke-width="1.8" fill="none"/>
                          <path d="M24 28 L33 35 L42 28" stroke="%s" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" fill="none"/>""",
                    accent, accent, accent, accent);
        }
        return fmt("""
                      <rect x="14" y="15" width="38" height="38" rx="10" fill="%s" fill-opacity="0.16" stroke="%s" stroke-opacity="0.45" stroke-width="1"/>
                      <circle cx="33" cy="34" r="9.5" stroke="%s" stroke-width="1.7" fill="none"/>
                      <ellipse cx="33" cy="34" rx="4.2" ry="9.5" stroke="%s" stroke-width="1.4" fill="none"/>
                      <line x1="23.8" y1="34" x2="42.2" y2="34" stroke="%s" stroke-width="1.4"/>""",
                accent, accent, accent, accent, accent);
    }

    static String renderLinkCard(LinkItem item) {
        String subSize = item.subtitle().length() > 18 ? "11.5" : "13";
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="290" height="68" viewBox="0 0 290 68" fill="none" role="img" aria-label="%s: %s">
                  <defs>
                    <linearGradient id="lbg" x1="0" y1="0" x2="290" y2="68" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0b1025"/>
                      <stop offset="100%%" stop-color="#121433"/>
                    </linearGradient>
                    <radialGradient id="lglow" cx="15%%" cy="50%%" r="55%%">
                      <stop offset="0%%" stop-color="%s" stop-opacity="0.16"/>
                      <stop offset="100%%" stop-color="%s" stop-opacity="0"/>
                    </radialGradient>
                  </defs>
                  <rect x="1" y="1" width="288" height="66" rx="13" fill="url(#lbg)" stroke="#263056" stroke-width="1.2"/>
                  <rect x="1" y="1" width="288" height="66" rx="13" fill="url(#lglow)"/>
                  %s
                  <text x="64" y="29" font-family="%s" font-size="10.5" fill="#94a3b8">%s</text>
                  <text x="64" y="47" font-family="%s" font-size="%s" font-weight="700" fill="#f8fafc">%s</text>
                  <text x="274" y="39" text-anchor="end" font-family="%s" font-size="14" font-weight="700" fill="#d4ff3b">-&gt;</text>
                </svg>
                """,
                esc(item.title()), esc(item.subtitle()),
                item.accent(), item.accent(),
                linkIconSvg(item.icon(), item.accent()),
                FONT_MONO, esc(item.title()),
                FONT_SANS, subSize, esc(item.subtitle()),
                FONT_MONO
        );
    }

    static String renderFeaturedHeader() {
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="44" viewBox="0 0 900 44" fill="none" role="img" aria-label="Featured work section header">
                  <defs>
                    <linearGradient id="fhbg" x1="0" y1="0" x2="900" y2="0" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0c122b"/>
                      <stop offset="100%%" stop-color="#0f1126"/>
                    </linearGradient>
                  </defs>
                  <rect x="1" y="1" width="898" height="42" rx="12" fill="url(#fhbg)" stroke="#263056" stroke-width="1.2"/>
                  <rect x="2" y="40" width="440" height="2.5" rx="1.2" fill="#d4ff3b" fill-opacity="0.8"/>
                  <text x="26" y="27" font-family="%s" font-size="12.5" font-weight="600" fill="#cbd5e1">~/featured-work</text>
                  <text x="874" y="27" text-anchor="end" font-family="%s" font-size="11.5" fill="#94a3b8">things I've built and shipped</text>
                </svg>
                """, FONT_MONO, FONT_MONO);
    }

    static String renderProjectCard(ProjectItem proj) {
        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="442" height="136" viewBox="0 0 442 136" fill="none" role="img" aria-label="%s">
                  <defs>
                    <linearGradient id="pbg" x1="0" y1="0" x2="442" y2="136" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#0a1024"/>
                      <stop offset="100%%" stop-color="#111633"/>
                    </linearGradient>
                    <radialGradient id="pg1" cx="92%%" cy="18%%" r="55%%">
                      <stop offset="0%%" stop-color="%s" stop-opacity="0.22"/>
                      <stop offset="100%%" stop-color="%s" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="pg2" cx="12%%" cy="95%%" r="50%%">
                      <stop offset="0%%" stop-color="%s" stop-opacity="0.18"/>
                      <stop offset="100%%" stop-color="%s" stop-opacity="0"/>
                    </radialGradient>
                    <clipPath id="pclip">
                      <rect x="1" y="1" width="440" height="134" rx="14"/>
                    </clipPath>
                  </defs>
                  <g clip-path="url(#pclip)">
                    <rect width="442" height="136" fill="url(#pbg)"/>
                    <rect width="442" height="136" fill="url(#pg1)"/>
                    <rect width="442" height="136" fill="url(#pg2)"/>
                    <circle cx="386" cy="24" r="56" fill="#ffffff" fill-opacity="0.025"/>

                    <text x="26" y="38" font-family="%s" font-size="19" font-weight="800" fill="#f8fafc" letter-spacing="-0.3">%s</text>
                    <text x="26" y="64" font-family="%s" font-size="13" fill="#cbd5e1">%s</text>
                    <text x="26" y="83" font-family="%s" font-size="13" fill="#cbd5e1">%s</text>

                    <line x1="26" y1="100" x2="416" y2="100" stroke="#334155" stroke-opacity="0.5" stroke-width="1"/>
                    <circle cx="31" cy="117" r="4.2" fill="%s"/>
                    <text x="42" y="121" font-family="%s" font-size="11.5" fill="#94a3b8">%s</text>
                    <text x="416" y="121" text-anchor="end" font-family="%s" font-size="11.5" font-weight="700" fill="#d4ff3b">%s</text>
                  </g>
                  <rect x="1" y="1" width="440" height="134" rx="14" stroke="#28335c" stroke-width="1.3"/>
                </svg>
                """,
                esc(proj.title()),
                proj.glowA(), proj.glowA(),
                proj.glowB(), proj.glowB(),
                FONT_SANS, esc(proj.title()),
                FONT_SANS, esc(proj.desc1()),
                FONT_SANS, esc(proj.desc2()),
                proj.langColor(), FONT_MONO, esc(proj.lang()),
                FONT_MONO, esc(proj.cta())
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

    static String renderYearInCode(Stats stats) {
        List<DayData> days = stats.days();
        int bestStreak = computeBestStreak(days);
        long activeDays = days.stream().filter(d -> d.count() > 0).count();
        String subLabel = "all".equals(stats.scopeLabel())
                ? "contributions in the last 12 months"
                : "public contributions (last 12 months)";

        // Deterministic starfield so diffs stay minimal
        Random rng = new Random(42L);
        double[] radii = {0.6, 0.8, 1.0, 1.35};
        StringBuilder starsSvg = new StringBuilder();
        for (int i = 0; i < 95; i++) {
            double sx = 14.0 + rng.nextDouble() * (886.0 - 14.0);
            double sy = 14.0 + rng.nextDouble() * (456.0 - 14.0);
            double sr = radii[rng.nextInt(radii.length)];
            double op = 0.18 + rng.nextDouble() * (0.72 - 0.18);
            if (i > 0) starsSvg.append("\n    ");
            starsSvg.append(fmt("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%s\" fill=\"#e2e8f0\" fill-opacity=\"%.2f\"/>",
                    sx, sy, sr, op));
        }

        // Last 364 days grouped into 52 weeks x 7 days
        int fromIdx = Math.max(0, days.size() - 364);
        List<DayData> recentDays = days.subList(fromIdx, days.size());
        int maxCount = recentDays.stream().mapToInt(DayData::count).max().orElse(1);
        if (maxCount <= 0) maxCount = 1;

        List<List<DayData>> weeks = new ArrayList<>();
        for (int i = 0; i < recentDays.size(); i += 7) {
            weeks.add(recentDays.subList(i, Math.min(recentDays.size(), i + 7)));
        }
        int numWeeks = Math.max(weeks.size(), 1);

        double originX = 114.0;
        double originY = 166.0;
        double stepWx = 8.4;
        double stepWy = 4.5;
        double stepDx = -8.4;
        double stepDy = 4.5;
        double barW = 11.4;
        double barD = 11.4;

        StringBuilder skyline = new StringBuilder();
        for (int wi = 0; wi < weeks.size(); wi++) {
            double t = wi / (double) Math.max(numWeeks - 1, 1);
            String col = spectrumColor(t);
            List<DayData> week = weeks.get(wi);
            for (int di = 0; di < week.size(); di++) {
                int cnt = week.get(di).count();
                double x = originX + wi * stepWx + di * stepDx;
                double y = originY + wi * stepWy + di * stepDy;
                if (skyline.length() > 0) skyline.append("\n      ");
                if (cnt > 0) {
                    double norm = cnt / (double) maxCount;
                    double h = 18.0 + Math.pow(norm, 0.75) * 68.0;
                    skyline.append(isoBar(x, y, barW, barD, h, col, true));
                } else {
                    skyline.append(isoBar(x, y, barW, barD, 2.4, col, false));
                }
            }
        }

        // 2x3 Stats Grid
        String[][] statCards = {
                {"commits", fmt("%,d", stats.commits()), "12 months", "#d4ff3b"},
                {"pull requests", fmt("%,d", stats.pullRequests()), "12 months", "#f8fafc"},
                {"stars earned", fmt("%,d", stats.stars()), "all repos", "#f8fafc"},
                {"forks", fmt("%,d", stats.forks()), "all repos", "#f8fafc"},
                {"public repos", fmt("%,d", stats.publicRepos()), "owned", "#f8fafc"},
                {"best streak", fmt("%,d", bestStreak), "days in a row", "#f8fafc"}
        };
        StringBuilder statsBlock = new StringBuilder();
        for (int i = 0; i < statCards.length; i++) {
            int colI = i % 2;
            int rowI = i / 2;
            int sx = 602 + colI * 136;
            int sy = 64 + rowI * 74;
            if (i > 0) statsBlock.append('\n');
            statsBlock.append(fmt("""
                        <g transform="translate(%d,%d)">
                          <rect width="124" height="64" rx="10" fill="#0d132b" fill-opacity="0.82" stroke="#28335c" stroke-width="1"/>
                          <text x="12" y="19" font-family="%s" font-size="10.2" fill="#94a3b8">%s</text>
                          <text x="12" y="42" font-family="%s" font-size="22" font-weight="800" fill="%s">%s</text>
                          <text x="12" y="56" font-family="%s" font-size="9.2" fill="#64748b">%s</text>
                        </g>""",
                    sx, sy,
                    FONT_MONO, esc(statCards[i][0]),
                    FONT_SANS, statCards[i][3], esc(statCards[i][1]),
                    FONT_MONO, esc(statCards[i][2])));
        }

        // Donut chart (top 5 languages by code size)
        List<LangShare> langs = stats.languages();
        List<LangShare> topLangs = langs.subList(0, Math.min(5, langs.size()));
        double cx = 656.0;
        double cy = 386.0;
        StringBuilder donutSegs = new StringBuilder();
        StringBuilder legendRows = new StringBuilder();

        if (!topLangs.isEmpty()) {
            double shownPctSum = topLangs.stream().mapToDouble(LangShare::pct).sum();
            double scale = shownPctSum > 0.0 ? 100.0 / shownPctSum : 1.0;
            double angle = 0.0;
            for (int i = 0; i < topLangs.size(); i++) {
                LangShare ls = topLangs.get(i);
                double span = ls.pct() * scale * 3.6;
                String color = LANG_COLORS.getOrDefault(ls.name(), "#94a3b8");
                double gap = topLangs.size() > 1 ? 2.0 : 0.0;
                if (i > 0) {
                    donutSegs.append("\n      ");
                    legendRows.append('\n');
                }
                String arc = donutArc(cx, cy, 44, 30, angle + gap / 2.0, angle + span - gap / 2.0, color);
                if (!arc.isEmpty()) {
                    donutSegs.append(arc);
                }
                angle += span;

                int ly = 354 + i * 17;
                legendRows.append(fmt(
                        "    <circle cx=\"722\" cy=\"%.1f\" r=\"3.5\" fill=\"%s\"/>"
                                + "    <text x=\"732\" y=\"%d\" font-family=\"%s\" font-size=\"10.5\" fill=\"#e2e8f0\">%s</text>"
                                + "    <text x=\"862\" y=\"%d\" text-anchor=\"end\" font-family=\"%s\" font-size=\"10.5\" fill=\"#94a3b8\">%.1f%%</text>",
                        ly - 3.5, color, ly, FONT_MONO, esc(ls.name()), ly, FONT_MONO, ls.pct()));
            }
        } else {
            donutSegs.append(donutArc(cx, cy, 44, 30, 0, 360, "#334155"));
        }

        String updatedStr = ZonedDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US));

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="476" viewBox="0 0 900 476" fill="none" role="img" aria-label="Year in code contribution skyline and stats">
                  <defs>
                    <linearGradient id="ybg" x1="0" y1="0" x2="900" y2="476" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#050814"/>
                      <stop offset="52%%" stop-color="#090e22"/>
                      <stop offset="100%%" stop-color="#0b1026"/>
                    </linearGradient>
                    <radialGradient id="yneb1" cx="28%%" cy="46%%" r="42%%">
                      <stop offset="0%%" stop-color="#4c1d95" stop-opacity="0.28"/>
                      <stop offset="100%%" stop-color="#4c1d95" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="yneb2" cx="44%%" cy="62%%" r="36%%">
                      <stop offset="0%%" stop-color="#be185d" stop-opacity="0.22"/>
                      <stop offset="100%%" stop-color="#be185d" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="yneb3" cx="20%%" cy="32%%" r="28%%">
                      <stop offset="0%%" stop-color="#84cc16" stop-opacity="0.14"/>
                      <stop offset="100%%" stop-color="#84cc16" stop-opacity="0"/>
                    </radialGradient>
                    <linearGradient id="meteor" x1="0" y1="0" x2="1" y2="0.4">
                      <stop offset="0%%" stop-color="#ffffff" stop-opacity="0"/>
                      <stop offset="100%%" stop-color="#e0f2fe" stop-opacity="0.9"/>
                    </linearGradient>
                    <clipPath id="yclip">
                      <rect x="1" y="1" width="898" height="474" rx="16"/>
                    </clipPath>
                  </defs>

                  <g clip-path="url(#yclip)">
                    <rect width="900" height="476" fill="url(#ybg)"/>
                    <rect width="900" height="476" fill="url(#yneb1)"/>
                    <rect width="900" height="476" fill="url(#yneb2)"/>
                    <rect width="900" height="476" fill="url(#yneb3)"/>

                    <!-- Starfield -->
                    %s

                    <!-- Subtle shooting star -->
                    <line x1="395" y1="92" x2="458" y2="112" stroke="url(#meteor)" stroke-width="1.4" stroke-linecap="round"/>
                    <circle cx="458" cy="112" r="1.8" fill="#f0f9ff"/>
                    <line x1="185" y1="330" x2="225" y2="342" stroke="url(#meteor)" stroke-width="1" stroke-linecap="round" opacity="0.65"/>

                    <!-- Header -->
                    <text x="36" y="36" font-family="%s" font-size="12" fill="#94a3b8">~/year-in-code</text>
                    <text x="36" y="76" font-family="%s" font-size="38" font-weight="800" fill="#f8fafc" letter-spacing="-0.8">%,d</text>
                    <text x="36" y="96" font-family="%s" font-size="11.2" fill="#94a3b8">%s · %d active days</text>

                    <!-- 3D Isometric Skyline -->
                    <g>
                      %s
                    </g>

                    <!-- Stats Grid (2x3) -->
                %s

                    <!-- Top Languages Card -->
                    <text x="604" y="316" font-family="%s" font-size="13.5" font-weight="700" fill="#f8fafc">Top languages</text>
                    <text x="862" y="316" text-anchor="end" font-family="%s" font-size="10" fill="#64748b">by code size</text>
                    <line x1="604" y1="325" x2="862" y2="325" stroke="#28335c" stroke-width="1"/>

                    <g>
                      %s
                      <text x="%.1f" y="%.1f" text-anchor="middle" font-family="%s" font-size="18" font-weight="800" fill="#f8fafc">%d</text>
                      <text x="%.1f" y="%.1f" text-anchor="middle" font-family="%s" font-size="7.4" fill="#94a3b8">languages</text>
                    </g>
                %s

                    <!-- Footer caption -->
                    <text x="36" y="454" font-family="%s" font-size="10" fill="#64748b">one building per day · taller = more contributions · updated %s</text>
                  </g>

                  <rect x="1" y="1" width="898" height="474" rx="16" stroke="#28335c" stroke-width="1.3"/>
                </svg>
                """,
                starsSvg,
                FONT_MONO, FONT_SANS, stats.totalContributions(),
                FONT_MONO, esc(subLabel), activeDays,
                skyline,
                statsBlock,
                FONT_SANS, FONT_MONO,
                donutSegs, cx, cy + 1.0, FONT_SANS, langs.size(),
                cx, cy + 13.0, FONT_MONO,
                legendRows,
                FONT_MONO, updatedStr
        );
    }

    static String renderFishTank(Stats stats) {
        List<DayData> allDays = stats.days();
        List<DayData> days = allDays.subList(Math.max(0, allDays.size() - 371), allDays.size());
        long activeDays = days.stream().filter(d -> d.count() > 0).count();
        long emptyDays = Math.max(days.size() - activeDays, 0);

        int cols = 53;
        double pitchX = 15.6;
        double pitchY = 14.5;
        double gridW = cols * pitchX;
        double gridX = (900.0 - gridW) / 2.0 + 3.0;
        double gridY = 52.0;

        Map<Integer, String> levelColors = Map.of(
                1, "#4d7c0f",
                2, "#84cc16",
                3, "#a3e635",
                4, "#d9f93d"
        );

        StringBuilder grid = new StringBuilder();
        for (int idx = 0; idx < days.size(); idx++) {
            int wi = idx / 7;
            int di = idx % 7;
            if (wi >= cols) break;
            DayData d = days.get(idx);
            double cx = gridX + wi * pitchX;
            double cy = gridY + di * pitchY;
            if (grid.length() > 0) grid.append("\n    ");
            if (d.count() > 0) {
                String color = levelColors.getOrDefault(d.level(), "#a3e635");
                grid.append(fmt("<rect x=\"%.1f\" y=\"%.1f\" width=\"11\" height=\"11\" rx=\"2.4\" fill=\"%s\"><title>%s: %d contribution(s)</title></rect>",
                        cx, cy, color, esc(d.date()), d.count()));
            } else {
                String delay = fmt("%.2fs", (wi / (double) cols) * 14.0);
                grid.append(fmt("<circle cx=\"%.1f\" cy=\"%.1f\" r=\"1.9\" fill=\"#93c5fd\" fill-opacity=\"0.45\">"
                                + "<animate attributeName=\"fill-opacity\" values=\"0.48;0.48;0.08;0.08;0.48\" "
                                + "keyTimes=\"0;0.1;0.18;0.88;1\" dur=\"14s\" begin=\"%s\" repeatCount=\"indefinite\"/></circle>",
                        cx + 5.5, cy + 5.5, delay));
            }
        }

        return fmt("""
                <svg xmlns="http://www.w3.org/2000/svg" width="900" height="196" viewBox="0 0 900 196" fill="none" role="img" aria-label="Animated fish tank contribution graph">
                  <defs>
                    <linearGradient id="ftbg" x1="0" y1="0" x2="900" y2="196" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="#071226"/>
                      <stop offset="50%%" stop-color="#0b1530"/>
                      <stop offset="100%%" stop-color="#091326"/>
                    </linearGradient>
                    <radialGradient id="ftglow" cx="15%%" cy="50%%" r="45%%">
                      <stop offset="0%%" stop-color="#0ea5e9" stop-opacity="0.16"/>
                      <stop offset="100%%" stop-color="#0ea5e9" stop-opacity="0"/>
                    </radialGradient>
                    <radialGradient id="ftglow2" cx="85%%" cy="50%%" r="42%%">
                      <stop offset="0%%" stop-color="#a3e635" stop-opacity="0.10"/>
                      <stop offset="100%%" stop-color="#a3e635" stop-opacity="0"/>
                    </radialGradient>
                    <clipPath id="ftclip">
                      <rect x="1" y="1" width="898" height="194" rx="16"/>
                    </clipPath>
                  </defs>

                  <g clip-path="url(#ftclip)">
                    <rect width="900" height="196" fill="url(#ftbg)"/>
                    <rect width="900" height="196" fill="url(#ftglow)"/>
                    <rect width="900" height="196" fill="url(#ftglow2)"/>

                    <text x="34" y="32" font-family="%s" font-size="12" fill="#94a3b8">~/fish-tank</text>
                    <text x="866" y="32" text-anchor="end" font-family="%s" font-size="11.2" fill="#94a3b8">the fish only eats empty days · commits stay.</text>

                    <!-- Contribution Grid -->
                    %s

                    <!-- Animated Clownfish -->
                    <g>
                      <animateMotion dur="14s" repeatCount="indefinite" path="M 48 118 Q 220 74 395 112 T 740 88 T 868 124" rotate="auto"/>
                      <!-- Bubble trail -->
                      <circle cx="-18" cy="-4" r="2.2" fill="#7dd3fc" fill-opacity="0.55">
                        <animate attributeName="opacity" values="0.65;0.1;0.65" dur="1.6s" repeatCount="indefinite"/>
                      </circle>
                      <circle cx="-26" cy="2" r="1.4" fill="#bae6fd" fill-opacity="0.45">
                        <animate attributeName="opacity" values="0.2;0.7;0.2" dur="1.9s" repeatCount="indefinite"/>
                      </circle>
                      <!-- Tail -->
                      <path d="M -8 0 L -16 -6.5 L -14 0 L -16 6.5 Z" fill="#f97316" stroke="#fed7aa" stroke-width="0.6">
                        <animateTransform attributeName="transform" type="rotate" values="-12 -8 0;12 -8 0;-12 -8 0" dur="0.45s" repeatCount="indefinite"/>
                      </path>
                      <!-- Body -->
                      <ellipse cx="0" cy="0" rx="10.5" ry="6.8" fill="#fb923c" stroke="#ea580c" stroke-width="0.8"/>
                      <!-- White stripes -->
                      <path d="M -2.5 -6.3 C -0.5 -2 -0.5 2 -2.5 6.3" stroke="#fff7ed" stroke-width="2.4" fill="none"/>
                      <path d="M 3.2 -5.5 C 4.5 -2 4.5 2 3.2 5.5" stroke="#fff7ed" stroke-width="1.9" fill="none"/>
                      <!-- Dorsal fin -->
                      <path d="M -4 -6 Q 0 -10 4 -5.8" fill="#f97316"/>
                      <!-- Eye -->
                      <circle cx="6.2" cy="-1.6" r="1.5" fill="#0f172a"/>
                      <circle cx="6.7" cy="-2.1" r="0.5" fill="#ffffff"/>
                    </g>

                    <text x="34" y="176" font-family="%s" font-size="10.5" fill="#94a3b8">%d active days · %,d contributions · %d empty days of fish food</text>
                  </g>

                  <rect x="1" y="1" width="898" height="194" rx="16" stroke="#263056" stroke-width="1.3"/>
                </svg>
                """,
                FONT_MONO, FONT_MONO,
                grid,
                FONT_MONO, activeDays, stats.totalContributions(), emptyDays
        );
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
