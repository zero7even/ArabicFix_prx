package me.Joutar0U.arabicFix;

/** Kept for compatibility with the original jar class layout. */
@Deprecated
public final class test {
    private test() {}

    public static String fix(String input) {
        return ArabicTextFixer.fix(input);
    }
}
