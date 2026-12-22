package com.cafematch.ai;

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.cafematch.common.UpstreamException;
import com.cafematch.recommendation.KnownAreas;
import com.cafematch.recommendation.Preferences;
import com.cafematch.recommendation.Preferences.Mood;
import com.cafematch.recommendation.Preferences.PlaceKind;
import com.cafematch.recommendation.Preferences.Purpose;
import com.cafematch.recommendation.Preferences.Requirement;
import com.cafematch.recommendation.Preferences.Vibe;
import com.cafematch.recommendation.RecommendationDtos.ParseResponse;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stage 1 of the pipeline: turns "I'm tired, want somewhere quiet under 500 taka"
 * into structured {@link Preferences} with Gemini. The model only extracts what
 * the user said; it never sees or suggests cafes. Output is validated and
 * clamped before use.
 */
@Component
public class PreferenceParser {

    private static final Logger log = LoggerFactory.getLogger(PreferenceParser.class);

    static final String SYSTEM_PROMPT = """
            You convert a user's description of the cafe outing they want into structured preferences
            for a cafe recommender in Bangladesh. Only extract what the user states or clearly implies.
            Never invent preferences, and never suggest cafes. (Repeating a place or cafe name the user typed is fine.)

            The user may write in English, Bangla (বাংলা) or Banglish (Bangla in Latin letters), often mixed,
            with informal spelling. Understand all of them the same way. Examples:
            - "৫০০ টাকার মধ্যে শান্ত একটা cafe চাই" -> budgetMax 500, vibes [QUIET]
            - "500 taka er moddhe ekta quiet cafe" -> budgetMax 500, vibes [QUIET]
            - "bhai porashuna korbo, wifi thakle valo hoy" -> purpose STUDY, niceToHave [WIFI]
            - "15 min er beshi hata jabe na" -> maxDistanceKm 1.2 (walking)
            - "date er jonno aesthetic jayga" -> purpose DATE, vibes [ROMANTIC]
            - "raat e khola thakbe?" -> openNow null (they care about late hours; do not set false)
            - "bondhura mile adda dibo" -> purpose SOCIALIZE, vibes [LIVELY]
            - "khub tired, ektu boshte chai" -> mood TIRED, purpose RELAX
            - "gulshan cafe" -> place "Gulshan", placeKind AREA
            - "banani 11 te quiet kothao" -> place "Banani 11", placeKind AREA, vibes [QUIET]
            - "north end coffee roasters e jabo" -> place "North End Coffee Roasters", placeKind CAFE
            - "ধানমন্ডি ২৭ এ ক্যাফে" -> place "Dhanmondi 27", placeKind AREA
            - "most famous cafe in gulshan" -> place "Gulshan", placeKind AREA, popular true
            - "banani r sobcheye jonopriyo coffee shop" -> place "Banani", placeKind AREA, popular true

            Rules:
            - budgetMax: maximum spend per person in Bangladeshi taka (BDT) as an integer. "500 taka", "500tk",
              "৳500", "৫০০ টাকা" -> 500. "cheap", "kom dame", "broke" with no number -> 300. Otherwise null.
            - maxDistanceKm: kilometres. Walking minutes -> minutes * 0.08. Driving or rickshaw minutes
              -> minutes * 0.3. "nearby", "close", "kache" with no number -> 1.5. Otherwise null.
            - mood: how the user says they feel, if stated.
            - vibes: atmosphere wanted ("quiet", "calm", "shanto", "শান্ত" -> QUIET; "cozy" -> COZY;
              "lively", "fun", "adda" -> LIVELY; "romantic", "aesthetic for a date" -> ROMANTIC).
            - purpose: the main activity, if stated ("porashuna" = study, "kaj" = work, "adda" = socialize).
            - requirements: facilities the user says they NEED ("must", "need", "lagbei", "required").
            - niceToHave: facilities the user would merely like ("would be nice", "if possible", "thakle valo").
              A facility goes in only one of the two lists.
            - openNow: false only if the user is planning for a later time; otherwise null.
            - place: a neighbourhood, road, landmark or specific cafe the user names, in English spelling as a
              map search would expect ("Gulshan 2", "Dhanmondi 27", "Bashundhara City"). Drop filler words like
              "cafe", "e", "te", "near". Null when no place is named; never guess one.
            - popular: true when the user wants famous, popular, best-known, top or most-visited places
              ("famous", "best", "top", "jonopriyo", "bikkhato", "nam kora", "জনপ্রিয়", "বিখ্যাত", "সেরা");
              otherwise null.
            - placeKind: AREA for a neighbourhood, road, landmark or mall; CAFE for one specific cafe or cafe chain.
              Null when place is null.
            - summary: one short English sentence restating what you understood, addressed to the user
              ("Quiet place to study, up to ৳500, within 2 km."). No medical advice.
            """;

    private final RestClient restClient;
    private final AiProperties props;
    private final JsonMapper json;

    public PreferenceParser(RestClient.Builder builder, AiProperties props, JsonMapper json) {
        this.props = props;
        this.json = json;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newHttpClient());
        factory.setReadTimeout(props.timeout());
        this.restClient = builder.clone()
                .baseUrl(props.geminiBaseUrl())
                .defaultHeader("x-goog-api-key", props.hasApiKey() ? props.geminiApiKey() : "")
                .requestFactory(factory)
                .build();
    }

    /**
     * AI first. When the AI is slow, down or unconfigured, a named area and a taka amount are still read
     * deterministically, because losing "Mirpur 10" would silently search around the user instead.
     */
    public ParseResponse parse(String text) {
        ParseResponse result;
        try {
            result = parseWithAi(text);
        } catch (UpstreamException e) {
            Optional<ParseResponse> basic = parseBasic(text);
            if (basic.isEmpty()) {
                throw e;
            }
            log.info("AI parse failed ({}); used the basic reader", e.getMessage());
            return basic.get();
        }
        // The AI occasionally misses an area or a "most famous" it was told about; don't lose either.
        if (!result.preferences().hasPlace()) {
            ParseResponse r = result;
            result = KnownAreas.find(text)
                    .map(area -> new ParseResponse(r.preferences().withPlace(area, PlaceKind.AREA), r.summary()))
                    .orElse(r);
        }
        if (!result.preferences().wantsPopular() && asksForPopular(text)) {
            result = new ParseResponse(result.preferences().withPopular(true), result.summary());
        }
        return result;
    }

    private static final Pattern POPULAR = Pattern.compile(
            "(?iu)\\b(famous|popular|best|top|most visited|well[- ]known|renowned|iconic|viral|trending|"
                    + "jonopriyo|jonoprio|bikkhato|bikhato|nam ?kora|namkora)\\b|জনপ্রিয়|বিখ্যাত|সেরা|নামকরা");

    /** "most famous cafe in gulshan", "gulshan er best cafe", "সেরা ক্যাফে" -> true. */
    static boolean asksForPopular(String text) {
        return text != null && POPULAR.matcher(text).find();
    }

    private ParseResponse parseWithAi(String text) {
        if (!props.hasApiKey()) {
            throw new UpstreamException("GEMINI_API_KEY is not configured");
        }
        String output = generateHedged(text);
        try {
            RawPreferences raw = json.readValue(output, RawPreferences.class);
            return new ParseResponse(raw.toPreferences(), raw.summary());
        } catch (JacksonException e) {
            log.warn("Gemini returned unparseable JSON: {}", output);
            throw new UpstreamException("Gemini returned invalid JSON", e);
        }
    }

    private static final Pattern TAKA = Pattern.compile(
            "(?iu)(?:৳\\s*(\\d{2,6})|(\\d{2,6})\\s*(?:tk|taka|takar|৳|bdt)\\b|(\\d{2,6})\\s*টাকা)");

    /** Area and budget only; everything else is left for the user's own choices. */
    static Optional<ParseResponse> parseBasic(String text) {
        Optional<String> area = KnownAreas.find(text);
        if (area.isEmpty()) {
            return Optional.empty();
        }
        Integer budget = null;
        Matcher m = TAKA.matcher(banglaDigitsToAscii(text));
        if (m.find()) {
            String n = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            budget = Math.max(50, Math.min(100_000, Integer.parseInt(n)));
        }
        boolean popular = asksForPopular(text);
        Preferences prefs = new Preferences(null, Set.of(), null, budget, null, Set.of(), Set.of(), null,
                area.get(), PlaceKind.AREA, popular ? Boolean.TRUE : null);
        String summary = "Looking for " + (popular ? "the best-known cafés" : "a café") + " in " + area.get()
                + (budget != null ? ", up to ৳" + budget : "") + ".";
        return Optional.of(new ParseResponse(prefs, summary));
    }

    private static String banglaDigitsToAscii(String s) {
        StringBuilder out = new StringBuilder(s.length());
        s.codePoints().forEach(c -> out.appendCodePoint(c >= '০' && c <= '৯' ? '0' + (c - '০') : c));
        return out.toString();
    }

    private Map<String, Object> requestBody(String text, String model) {
        Map<String, Object> config = new java.util.HashMap<>(Map.of(
                "temperature", 0,
                "responseMimeType", "application/json",
                "responseSchema", schema()));
        // Extraction needs no reasoning; thinking only adds seconds. Gemini 3 models take a level.
        if (model.startsWith("gemini-3")) {
            config.put("thinkingConfig", Map.of("thinkingLevel", "minimal"));
        }
        return Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", SYSTEM_PROMPT))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", text)))),
                "generationConfig", config);
    }

    /** Start the next model if the current one hasn't answered by then. */
    static final long HEDGE_DELAY_MS = 2_500;
    /** After this the basic reader answers instead; nobody should wait longer to see cafés. */
    static final long DEADLINE_MS = 12_000;

    private final ExecutorService hedgePool = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * Gemini is often slow or overloaded (503s, 20-40 s answers). Instead of waiting on one model at a time,
     * start the next model when the previous one fails or hasn't answered within {@link #HEDGE_DELAY_MS},
     * take the first good answer, and give up at {@link #DEADLINE_MS} so the basic reader can answer.
     */
    private String generateHedged(String text) {
        List<String> models = props.modelsInOrder();
        if (models.isEmpty()) {
            throw new UpstreamException("No Gemini model configured");
        }
        CompletableFuture<String> first = new CompletableFuture<>();
        List<CountDownLatch> go = models.stream().map(m -> new CountDownLatch(1)).toList();
        go.getFirst().countDown();
        AtomicInteger failed = new AtomicInteger();
        List<Future<?>> calls = new ArrayList<>();
        for (int i = 0; i < models.size(); i++) {
            int index = i;
            String model = models.get(i);
            calls.add(hedgePool.submit(() -> {
                try {
                    // Start when the model before this one fails, or after the hedge delay, whichever is first.
                    go.get(index).await(HEDGE_DELAY_MS * index, TimeUnit.MILLISECONDS);
                    if (first.isDone()) {
                        return;
                    }
                    first.complete(extractText(callModel(model, text)));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException e) {
                    log.info("Gemini {}: {}", model, e.getMessage());
                    if (index + 1 < go.size()) {
                        go.get(index + 1).countDown();
                    }
                    if (failed.incrementAndGet() == models.size()) {
                        first.completeExceptionally(e);
                    }
                }
            }));
        }
        try {
            return first.get(DEADLINE_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw new UpstreamException("Gemini didn't answer within " + DEADLINE_MS / 1000 + " s");
        } catch (ExecutionException e) {
            throw e.getCause() instanceof UpstreamException u ? u : new UpstreamException("Gemini failed", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UpstreamException("Interrupted while waiting for Gemini", e);
        } finally {
            calls.forEach(c -> c.cancel(true));
        }
    }

    private GenerateResponse callModel(String model, String text) {
        try {
            return restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .body(requestBody(text, model))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        int status = res.getStatusCode().value();
                        throw new UpstreamException("HTTP " + status + (status == 404 ? " (check GEMINI_MODEL)" : ""));
                    })
                    .body(GenerateResponse.class);
        } catch (ResourceAccessException e) {
            throw new UpstreamException("unreachable: " + e.getMessage(), e);
        }
    }

    private static String extractText(GenerateResponse response) {
        if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
            throw new UpstreamException("Gemini returned no candidates");
        }
        Content content = response.candidates().getFirst().content();
        if (content == null || content.parts() == null) {
            throw new UpstreamException("Gemini returned an empty candidate");
        }
        StringBuilder sb = new StringBuilder();
        content.parts().stream()
                .filter(p -> !Boolean.TRUE.equals(p.thought()) && p.text() != null)
                .forEach(p -> sb.append(p.text()));
        return sb.toString();
    }

    private static Map<String, Object> schema() {
        return Map.of(
                "type", "OBJECT",
                "properties", Map.<String, Object>ofEntries(
                        Map.entry("mood", enumField(Mood.values(), true)),
                        Map.entry("vibes", Map.of("type", "ARRAY", "items", enumField(Vibe.values(), false))),
                        Map.entry("purpose", enumField(Purpose.values(), true)),
                        Map.entry("budgetMax", Map.of("type", "INTEGER", "nullable", true)),
                        Map.entry("maxDistanceKm", Map.of("type", "NUMBER", "nullable", true)),
                        Map.entry("requirements", Map.of("type", "ARRAY", "items", enumField(Requirement.values(), false))),
                        Map.entry("niceToHave", Map.of("type", "ARRAY", "items", enumField(Requirement.values(), false))),
                        Map.entry("openNow", Map.of("type", "BOOLEAN", "nullable", true)),
                        Map.entry("place", Map.of("type", "STRING", "nullable", true)),
                        Map.entry("placeKind", enumField(PlaceKind.values(), true)),
                        Map.entry("popular", Map.of("type", "BOOLEAN", "nullable", true)),
                        Map.entry("summary", Map.of("type", "STRING"))),
                "required", List.of("vibes", "requirements", "niceToHave", "summary"));
    }

    private static Map<String, Object> enumField(Enum<?>[] values, boolean nullable) {
        List<String> names = java.util.Arrays.stream(values).map(Enum::name).toList();
        return nullable
                ? Map.of("type", "STRING", "enum", names, "nullable", true)
                : Map.of("type", "STRING", "enum", names);
    }

    /** Lenient mirror of the schema; anything unexpected is dropped rather than trusted. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RawPreferences(String mood, List<String> vibes, String purpose, Double budgetMax, Double maxDistanceKm,
            List<String> requirements, List<String> niceToHave, Boolean openNow, String place, String placeKind, Boolean popular,
            String summary) {

        Preferences toPreferences() {
            Integer budget = budgetMax == null || budgetMax <= 0 ? null
                    : (int) Math.round(Math.max(50, Math.min(100_000, budgetMax)));
            Double distance = maxDistanceKm == null || maxDistanceKm <= 0 ? null
                    : Math.max(0.2, Math.min(20, maxDistanceKm));
            return new Preferences(
                    toEnum(Mood.class, mood),
                    toEnumSet(Vibe.class, vibes),
                    toEnum(Purpose.class, purpose),
                    budget,
                    distance,
                    toEnumSet(Requirement.class, requirements),
                    toEnumSet(Requirement.class, niceToHave),
                    Boolean.FALSE.equals(openNow) ? Boolean.FALSE : null,
                    cleanPlace(place),
                    cleanPlace(place) == null ? null : toEnum(PlaceKind.class, placeKind),
                    Boolean.TRUE.equals(popular) ? Boolean.TRUE : null);
        }

        /** Plain text only, and short: it becomes a map search query. */
        static String cleanPlace(String place) {
            if (place == null) {
                return null;
            }
            String cleaned = place.replaceAll("[\\p{Cntrl}<>\"]", " ").replaceAll("\\s+", " ").strip();
            if (cleaned.isEmpty() || cleaned.equalsIgnoreCase("null")) {
                return null;
            }
            return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
        }

        private static <E extends Enum<E>> E toEnum(Class<E> type, String value) {
            if (value == null) {
                return null;
            }
            try {
                return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        private static <E extends Enum<E>> Set<E> toEnumSet(Class<E> type, List<String> values) {
            Set<E> result = EnumSet.noneOf(type);
            for (String v : values == null ? new ArrayList<String>() : values) {
                E e = toEnum(type, v);
                if (e != null) {
                    result.add(e);
                }
            }
            return result;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GenerateResponse(List<Candidate> candidates) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text, Boolean thought) {}
}
