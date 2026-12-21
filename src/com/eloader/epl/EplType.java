package com.eloader.epl;

public enum EplType {
    INT("整数型", "int"),
    LONG("长整数型", "long"),
    DOUBLE("小数型", "double"),
    BOOL("逻辑型", "boolean"),
    TEXT("文本型", "String"),
    ANY("任意", "Object"),
    VOID("", "void");

    public final String eplName;
    public final String javaName;

    EplType(String eplName, String javaName) {
        this.eplName = eplName;
        this.javaName = javaName;
    }

    public boolean isNumeric() {
        return this == INT || this == LONG || this == DOUBLE;
    }

    public static EplType fromName(String name) {
        if (name == null) return null;
        String s = name.trim();
        if (s.equals("双精度小数型")) s = "小数型";
        for (EplType t : values()) {
            if (!t.eplName.isEmpty() && t.eplName.equals(s)) return t;
        }
        if (s.equals("小数值")) return INT;
        return null;
    }
}
