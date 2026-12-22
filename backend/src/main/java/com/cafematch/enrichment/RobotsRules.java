package com.cafematch.enrichment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minimal robots.txt reader: the rules for our bot's group if present, otherwise "*".
 * Longest matching Allow/Disallow prefix wins, as in RFC 9309.
 */
final class RobotsRules {

    private record Rule(boolean allow, String prefix) {}

    private final List<Rule> rules;

    private RobotsRules(List<Rule> rules) {
        this.rules = rules;
    }

    static RobotsRules parse(String text) {
        List<Rule> star = new ArrayList<>();
        List<Rule> ours = new ArrayList<>();
        List<String> agents = new ArrayList<>();
        boolean inRules = false;
        for (String raw : text.split("\\R")) {
            String line = raw.replaceAll("#.*", "").trim();
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();
            if (key.equals("user-agent")) {
                if (inRules) {
                    agents.clear();
                    inRules = false;
                }
                agents.add(value.toLowerCase(Locale.ROOT));
            } else if (key.equals("allow") || key.equals("disallow")) {
                inRules = true;
                if (value.isEmpty()) {
                    continue; // "Disallow:" with no path allows everything
                }
                Rule rule = new Rule(key.equals("allow"), value);
                if (agents.stream().anyMatch(a -> a.startsWith("cafematchbot"))) {
                    ours.add(rule);
                }
                if (agents.contains("*")) {
                    star.add(rule);
                }
            }
        }
        return new RobotsRules(ours.isEmpty() ? star : ours);
    }

    boolean allows(String path) {
        Rule best = null;
        for (Rule r : rules) {
            if (path.startsWith(r.prefix()) && (best == null || r.prefix().length() > best.prefix().length()
                    || (r.prefix().length() == best.prefix().length() && r.allow()))) {
                best = r;
            }
        }
        return best == null || best.allow();
    }
}
