package com.eloader.core;

import java.util.Set;
import java.util.regex.Pattern;

public final class ModNaming {
    private ModNaming() {}

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.-]{0,63}");
    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private",
            "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "var", "record", "sealed", "permits", "yield");

    public static boolean isValidId(String id) {
        return id != null && ID.matcher(id).matches() && !id.contains("..");
    }

    public static String sanitizeId(String id) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_') b.append(c);
            else b.append('_');
        }
        String s = b.toString();
        if (s.isEmpty()) s = "mod";
        char first = s.charAt(0);
        if (!(Character.isLetter(first) || first == '_')) s = "_" + s;
        if (JAVA_KEYWORDS.contains(s)) s = s + "_";
        return s;
    }

    public static String mainClass(String modId) {
        return "el." + sanitizeId(modId) + ".DaiMa";
    }
}
