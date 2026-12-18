package me.Joutar0U.arabicFix.text;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MessageNormalizer {
    private MessageNormalizer() {
    }

    public static String normalize(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        String normalized = Normalizer.normalize(input, Normalizer.Form.NFKC)
                .replace("\u200B", "")
                .replace("\u200C", "")
                .replace("\u200D", "")
                .replace("\uFEFF", "")
                .replace("ـ", "")
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ٱ', 'ا')
                .replace('ى', 'ي')
                .replace('ی', 'ي')
                .replace('ک', 'ك')
                .toLowerCase(Locale.ROOT);

        StringBuilder out = new StringBuilder(normalized.length());
        boolean previousWhitespace = false;
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK
                    || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) {
                continue;
            }

            if (Character.isWhitespace(c)) {
                if (!previousWhitespace && !out.isEmpty()) {
                    out.append(' ');
                }
                previousWhitespace = true;
            } else {
                out.append(c);
                previousWhitespace = false;
            }
        }

        int length = out.length();
        if (length > 0 && out.charAt(length - 1) == ' ') {
            out.setLength(length - 1);
        }
        return out.toString();
    }

    public static String normalizeForModeration(String input) {
        return normalizeModerationInternal(input, false);
    }

    public static String normalizeLatinLeetspeakForModeration(String input) {
        return normalizeModerationInternal(foldLatinLeetspeak(input), true);
    }

    private static String normalizeModerationInternal(String input, boolean foldHomoglyphs) {
        String normalized = normalize(input).replace('ة', 'ه');
        if (foldHomoglyphs) {
            normalized = stripLatinDiacritics(foldLatinHomoglyphs(normalized));
        }

        StringBuilder out = new StringBuilder(normalized.length());
        int index = 0;
        while (index < normalized.length()) {
            char c = normalized.charAt(index);
            if (Character.isLetterOrDigit(c)) {
                int runEnd = index + 1;
                while (runEnd < normalized.length() && normalized.charAt(runEnd) == c) {
                    runEnd++;
                }
                int runLength = runEnd - index;
                int copies = runLength >= 3 ? 1 : runLength;
                for (int i = 0; i < copies; i++) {
                    out.append(c);
                }
                index = runEnd;
                continue;
            }

            if (!out.isEmpty() && out.charAt(out.length() - 1) != ' ') {
                out.append(' ');
            }
            index++;
        }

        trimTrailingSpace(out);
        return out.toString();
    }

    /**
     * Joins runs of two or more one-character tokens. This catches common
     * obfuscation such as "f.u.c.k", "f u c k", or "ك.س" without compacting normal
     * words such as "dispute" into a substring match for "pute".
     */
    public static String joinSingleCharacterRuns(String normalized) {
        if (normalized == null || normalized.isBlank()) {
            return "";
        }

        String[] tokens = normalized.trim().split("\\s+");
        List<String> output = new ArrayList<>(tokens.length);
        int index = 0;
        while (index < tokens.length) {
            int end = index;
            while (end < tokens.length && isSingleLetterOrDigit(tokens[end])) {
                end++;
            }

            int runLength = end - index;
            if (runLength >= 2) {
                StringBuilder joined = new StringBuilder(runLength);
                for (int i = index; i < end; i++) {
                    joined.append(tokens[i]);
                }
                output.add(joined.toString());
                index = end;
                continue;
            }

            output.add(tokens[index]);
            index++;
        }
        return String.join(" ", output);
    }

    public static boolean containsWord(String normalizedText, String normalizedWord) {
        return containsBounded(normalizedText, normalizedWord);
    }

    public static boolean containsPhrase(String normalizedText, String normalizedPhrase) {
        return containsBounded(normalizedText, normalizedPhrase);
    }

    private static boolean containsBounded(String normalizedText, String normalizedNeedle) {
        if (normalizedText == null || normalizedNeedle == null || normalizedNeedle.isEmpty()) {
            return false;
        }

        int from = 0;
        while (true) {
            int index = normalizedText.indexOf(normalizedNeedle, from);
            if (index < 0) {
                return false;
            }
            int beforeIndex = index - 1;
            int afterIndex = index + normalizedNeedle.length();
            boolean beforeBoundary = beforeIndex < 0 || !isWordCharacter(normalizedText.charAt(beforeIndex));
            boolean afterBoundary = afterIndex >= normalizedText.length() || !isWordCharacter(normalizedText.charAt(afterIndex));
            if (beforeBoundary && afterBoundary) {
                return true;
            }
            from = index + 1;
        }
    }

    private static String foldLatinLeetspeak(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            out.append(switch (c) {
                case '0' -> 'o';
                case '1', '!', '|' -> 'i';
                case '3' -> 'e';
                case '4', '@' -> 'a';
                case '5', '$' -> 's';
                case '6', '9' -> 'g';
                case '7', '+' -> 't';
                case '8' -> 'b';
                default -> c;
            });
        }
        return out.toString();
    }

    private static String stripLatinDiacritics(String input) {
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFKD);
        StringBuilder out = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            int type = Character.getType(c);
            if (type != Character.NON_SPACING_MARK
                    && type != Character.COMBINING_SPACING_MARK
                    && type != Character.ENCLOSING_MARK) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String foldLatinHomoglyphs(String input) {
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            out.append(switch (c) {
                case 'а' -> 'a';
                case 'е' -> 'e';
                case 'о' -> 'o';
                case 'р' -> 'p';
                case 'с' -> 'c';
                case 'х' -> 'x';
                case 'у' -> 'y';
                case 'к' -> 'k';
                case 'м' -> 'm';
                case 'т' -> 't';
                case 'в' -> 'b';
                case 'н' -> 'h';
                default -> c;
            });
        }
        return out.toString();
    }

    private static boolean isSingleLetterOrDigit(String token) {
        return token != null
                && token.length() == 1
                && Character.isLetterOrDigit(token.charAt(0));
    }

    private static void trimTrailingSpace(StringBuilder builder) {
        int length = builder.length();
        if (length > 0 && builder.charAt(length - 1) == ' ') {
            builder.setLength(length - 1);
        }
    }

    private static boolean isWordCharacter(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
