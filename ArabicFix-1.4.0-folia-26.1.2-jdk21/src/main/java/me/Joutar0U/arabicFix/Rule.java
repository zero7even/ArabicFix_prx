package me.Joutar0U.arabicFix;

public final class Rule {
    private final String from;
    private final String to;

    public Rule(String from, String to) {
        this.from = from;
        this.to = to;
    }

    public String from() { return from; }
    public String to() { return to; }
}
