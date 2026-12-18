package me.Joutar0U.arabicFixBridge;

import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight Arabic reshaper for Minecraft legacy chat.
 * It converts Arabic letters to presentation forms and reverses RTL runs.
 */
public final class ArabicTextFixer {
    private ArabicTextFixer() {}

    private record Forms(char isolated, char finalForm, char initial, char medial, boolean joinsBefore, boolean joinsAfter) {}

    private static final Map<Character, Forms> FORMS = new HashMap<>();

    static {
        add('ء', '\uFE80', '\uFE80', '\uFE80', '\uFE80', false, false);
        add('آ', '\uFE81', '\uFE82', '\uFE81', '\uFE82', true, false);
        add('أ', '\uFE83', '\uFE84', '\uFE83', '\uFE84', true, false);
        add('ؤ', '\uFE85', '\uFE86', '\uFE85', '\uFE86', true, false);
        add('إ', '\uFE87', '\uFE88', '\uFE87', '\uFE88', true, false);
        add('ئ', '\uFE89', '\uFE8A', '\uFE8B', '\uFE8C', true, true);
        add('ا', '\uFE8D', '\uFE8E', '\uFE8D', '\uFE8E', true, false);
        add('ب', '\uFE8F', '\uFE90', '\uFE91', '\uFE92', true, true);
        add('ة', '\uFE93', '\uFE94', '\uFE93', '\uFE94', true, false);
        add('ت', '\uFE95', '\uFE96', '\uFE97', '\uFE98', true, true);
        add('ث', '\uFE99', '\uFE9A', '\uFE9B', '\uFE9C', true, true);
        add('ج', '\uFE9D', '\uFE9E', '\uFE9F', '\uFEA0', true, true);
        add('ح', '\uFEA1', '\uFEA2', '\uFEA3', '\uFEA4', true, true);
        add('خ', '\uFEA5', '\uFEA6', '\uFEA7', '\uFEA8', true, true);
        add('د', '\uFEA9', '\uFEAA', '\uFEA9', '\uFEAA', true, false);
        add('ذ', '\uFEAB', '\uFEAC', '\uFEAB', '\uFEAC', true, false);
        add('ر', '\uFEAD', '\uFEAE', '\uFEAD', '\uFEAE', true, false);
        add('ز', '\uFEAF', '\uFEB0', '\uFEAF', '\uFEB0', true, false);
        add('س', '\uFEB1', '\uFEB2', '\uFEB3', '\uFEB4', true, true);
        add('ش', '\uFEB5', '\uFEB6', '\uFEB7', '\uFEB8', true, true);
        add('ص', '\uFEB9', '\uFEBA', '\uFEBB', '\uFEBC', true, true);
        add('ض', '\uFEBD', '\uFEBE', '\uFEBF', '\uFEC0', true, true);
        add('ط', '\uFEC1', '\uFEC2', '\uFEC3', '\uFEC4', true, true);
        add('ظ', '\uFEC5', '\uFEC6', '\uFEC7', '\uFEC8', true, true);
        add('ع', '\uFEC9', '\uFECA', '\uFECB', '\uFECC', true, true);
        add('غ', '\uFECD', '\uFECE', '\uFECF', '\uFED0', true, true);
        add('ف', '\uFED1', '\uFED2', '\uFED3', '\uFED4', true, true);
        add('ق', '\uFED5', '\uFED6', '\uFED7', '\uFED8', true, true);
        add('ك', '\uFED9', '\uFEDA', '\uFEDB', '\uFEDC', true, true);
        add('ل', '\uFEDD', '\uFEDE', '\uFEDF', '\uFEE0', true, true);
        add('م', '\uFEE1', '\uFEE2', '\uFEE3', '\uFEE4', true, true);
        add('ن', '\uFEE5', '\uFEE6', '\uFEE7', '\uFEE8', true, true);
        add('ه', '\uFEE9', '\uFEEA', '\uFEEB', '\uFEEC', true, true);
        add('و', '\uFEED', '\uFEEE', '\uFEED', '\uFEEE', true, false);
        add('ى', '\uFEEF', '\uFEF0', '\uFEEF', '\uFEF0', true, false);
        add('ي', '\uFEF1', '\uFEF2', '\uFEF3', '\uFEF4', true, true);
        add('ی', '\uFBFC', '\uFBFD', '\uFBFE', '\uFBFF', true, true);
        add('ک', '\uFB8E', '\uFB8F', '\uFB90', '\uFB91', true, true);
    }

    private static void add(char base, char isolated, char finalForm, char initial, char medial, boolean joinsBefore, boolean joinsAfter) {
        FORMS.put(base, new Forms(isolated, finalForm, initial, medial, joinsBefore, joinsAfter));
    }

    public static String fix(String input) {
        if (input == null || input.isEmpty() || !containsArabic(input)) {
            return input;
        }

        StringBuilder out = new StringBuilder(input.length());
        StringBuilder rtlRun = new StringBuilder();

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (isRtlRunChar(c)) {
                rtlRun.append(c);
            } else {
                flushRtl(out, rtlRun);
                out.append(c);
            }
        }
        flushRtl(out, rtlRun);
        return out.toString();
    }

    private static void flushRtl(StringBuilder out, StringBuilder run) {
        if (run.isEmpty()) {
            return;
        }
        String shaped = shape(run.toString());
        out.append(new StringBuilder(shaped).reverse());
        run.setLength(0);
    }

    private static String shape(String text) {
        char[] chars = text.toCharArray();
        StringBuilder out = new StringBuilder(chars.length);
        for (int i = 0; i < chars.length; i++) {
            char c = chars[i];
            Forms current = FORMS.get(c);
            if (current == null) {
                out.append(c);
                continue;
            }

            Forms previous = previousForms(chars, i);
            Forms next = nextForms(chars, i);
            boolean connectPrevious = previous != null && previous.joinsAfter && current.joinsBefore;
            boolean connectNext = next != null && current.joinsAfter && next.joinsBefore;

            if (connectPrevious && connectNext) {
                out.append(current.medial);
            } else if (connectPrevious) {
                out.append(current.finalForm);
            } else if (connectNext) {
                out.append(current.initial);
            } else {
                out.append(current.isolated);
            }
        }
        return out.toString();
    }

    private static Forms previousForms(char[] chars, int index) {
        for (int i = index - 1; i >= 0; i--) {
            if (Character.isWhitespace(chars[i])) {
                return null;
            }
            Forms forms = FORMS.get(chars[i]);
            if (forms != null) {
                return forms;
            }
            if (!isArabicMark(chars[i])) {
                return null;
            }
        }
        return null;
    }

    private static Forms nextForms(char[] chars, int index) {
        for (int i = index + 1; i < chars.length; i++) {
            if (Character.isWhitespace(chars[i])) {
                return null;
            }
            Forms forms = FORMS.get(chars[i]);
            if (forms != null) {
                return forms;
            }
            if (!isArabicMark(chars[i])) {
                return null;
            }
        }
        return null;
    }

    private static boolean containsArabic(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (isArabic(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRtlRunChar(char c) {
        return isArabic(c) || isArabicMark(c) || Character.isWhitespace(c)
                || "،؛؟ـ0123456789٠١٢٣٤٥٦٧٨٩!?.:;()[]{}+-*/=_".indexOf(c) >= 0;
    }

    private static boolean isArabic(char c) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.ARABIC
                || block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_A
                || block == Character.UnicodeBlock.ARABIC_PRESENTATION_FORMS_B
                || block == Character.UnicodeBlock.ARABIC_SUPPLEMENT
                || block == Character.UnicodeBlock.ARABIC_EXTENDED_A;
    }

    private static boolean isArabicMark(char c) {
        int type = Character.getType(c);
        return type == Character.NON_SPACING_MARK || c == '\u0640';
    }
}
