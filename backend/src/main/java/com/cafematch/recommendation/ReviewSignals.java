package com.cafematch.recommendation;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts atmosphere/facility evidence from real review text by keyword
 * matching. Deliberately simple and explainable: every signal can be traced to
 * "N of M reviews mention X".
 */
public final class ReviewSignals {

    public enum Signal {
        QUIET("it's quiet", List.of("quiet", "calm", "peaceful", "relaxing", "serene", "tranquil", "silent"),
                List.of("loud", "noisy", "crowded", "packed", "chaotic")),
        COZY("a cozy atmosphere", List.of("cozy", "cosy", "comfy", "comfortable", "homely", "warm vibe"), List.of()),
        LIVELY("a lively atmosphere", List.of("lively", "vibrant", "buzzing", "energetic", "live music", "fun vibe"),
                List.of("empty", "dead", "boring")),
        ROMANTIC("a romantic setting", List.of("romantic", "date night", "dates", "intimate", "candle"), List.of()),
        WORK_FRIENDLY("studying or working there", List.of("study", "studying", "laptop", "work from", "working from",
                "remote work", "get work done", "workspace"), List.of()),
        WIFI("Wi-Fi", List.of("wifi", "wi-fi", "internet"), List.of("slow wifi", "bad wifi", "wifi was slow")),
        POWER("power outlets", List.of("socket", "sockets", "outlet", "outlets", "charging point", "plug point"), List.of()),
        GROUPS("coming with friends", List.of("friends", "group", "groups", "hangout", "hang out", "gathering"), List.of()),
        LONG_STAY("staying for hours", List.of("for hours", "spent hours", "stayed for", "sat for", "no one rushes",
                "nobody rushes", "no rush", "whole afternoon", "all day"), List.of("rushed", "time limit", "asked to leave"));

        final String phrase;
        final List<Pattern> positive;
        final List<Pattern> negative;

        Signal(String phrase, List<String> positive, List<String> negative) {
            this.phrase = phrase;
            this.positive = positive.stream().map(ReviewSignals::word).toList();
            this.negative = negative.stream().map(ReviewSignals::word).toList();
        }
    }

    /** Counts of reviews mentioning a signal favorably / unfavorably. */
    public record Evidence(int positive, int negative, int reviews) {

        public boolean isKnown() {
            return positive + negative > 0;
        }

        /** 0..1, shrunk toward 0.5 when there are few mentions. Null if unknown. */
        public Double score() {
            if (!isKnown()) {
                return null;
            }
            double raw = (double) positive / (positive + negative);
            double confidence = Math.min(1.0, (positive + negative) / 2.0);
            return 0.5 + (raw - 0.5) * confidence;
        }
    }

    private static final Pattern NEGATION = Pattern.compile("\\b(not|no|never|without|isn't|wasn't|aren't|don't|didn't|doesn't|hardly)\\s+(\\w+\\s+){0,2}$");

    private ReviewSignals() {}

    public static Map<Signal, Evidence> analyze(List<String> reviewTexts) {
        Map<Signal, Evidence> result = new EnumMap<>(Signal.class);
        List<String> texts = reviewTexts.stream().map(t -> t.toLowerCase(Locale.ROOT)).toList();
        for (Signal signal : Signal.values()) {
            int pos = 0;
            int neg = 0;
            for (String text : texts) {
                // "not quiet" counts against; "not crowded" counts for. Mixed reviews count against (conservative).
                boolean negMention = containsNonNegated(text, signal.negative) || containsNegated(text, signal.positive);
                boolean posMention = containsNonNegated(text, signal.positive) || containsNegated(text, signal.negative);
                if (negMention) {
                    neg++;
                } else if (posMention) {
                    pos++;
                }
            }
            result.put(signal, new Evidence(pos, neg, texts.size()));
        }
        return result;
    }

    private static boolean containsNonNegated(String text, List<Pattern> patterns) {
        for (Pattern p : patterns) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                if (!isNegated(text, m.start())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsNegated(String text, List<Pattern> patterns) {
        for (Pattern p : patterns) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                if (isNegated(text, m.start())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isNegated(String text, int matchStart) {
        String before = text.substring(Math.max(0, matchStart - 30), matchStart);
        return NEGATION.matcher(before).find();
    }

    private static Pattern word(String keyword) {
        return Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b");
    }
}
