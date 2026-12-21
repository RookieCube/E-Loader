package com.eloader.epl;

import com.eloader.core.ModNaming;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JavaGenerator {
    public static final class GenError extends RuntimeException {
        public GenError(int line, String message) {
            super("第 " + line + " 行: " + message);
        }
    }

    private final EplAst.Program program;
    private final String modId;
    private final Map<String, EplAst.VarDecl> globals = new LinkedHashMap<>();
    private final Map<String, EplAst.Subroutine> subs = new LinkedHashMap<>();
    private final Map<String, Typed> constants = new LinkedHashMap<>();
    private StringBuilder out;
    private int tempCounter = 0;

    public JavaGenerator(EplAst.Program program, String modId) {
        this.program = program;
        this.modId = modId;
    }

    private static final class Typed {
        final String code;
        final EplType type;
        Typed(String code, EplType type) { this.code = code; this.type = type; }
    }

    private static final class Scope {
        final Map<String, EplType> vars = new LinkedHashMap<>();
        final EplAst.Subroutine sub;
        int loopDepth = 0;
        Scope(EplAst.Subroutine sub) { this.sub = sub; }
    }

    public String generate() {
        for (EplAst.VarDecl g : program.globals) {
            if (globals.containsKey(g.name)) throw new GenError(g.line, "全局变量重名: " + g.name);
            globals.put(g.name, g);
        }
        for (EplAst.Subroutine s : program.subroutines) {
            if (subs.containsKey(s.name)) throw new GenError(s.line, "子程序重名: " + s.name);
            subs.put(s.name, s);
        }
        for (EplAst.ConstDecl c : program.constants) {
            if (constants.containsKey(c.name) || globals.containsKey(c.name) || subs.containsKey(c.name)) {
                throw new GenError(c.line, "名字被占用了: " + c.name);
            }
            constants.put(c.name, constValue(c));
        }
        String fqcn = ModNaming.mainClass(modId);
        int dot = fqcn.lastIndexOf('.');
        String pkg = fqcn.substring(0, dot);
        String cls = fqcn.substring(dot + 1);
        out = new StringBuilder();
        out.append("// 本文件由 E-Loader 的易语言编译器自动生成，请不要手改。\n");
        out.append("package ").append(pkg).append(";\n\n");
        out.append("import com.eloader.epl.runtime.EplRuntime;\n\n");
        out.append("public final class ").append(cls).append(" {\n");
        out.append("    private ").append(cls).append("() {}\n\n");
        for (EplAst.VarDecl g : globals.values()) {
            out.append("    public static ").append(jtype(g.type)).append(" ").append(g.name).append(";\n");
        }
        if (!globals.isEmpty()) out.append("\n");
        for (EplAst.Subroutine s : subs.values()) emitSubroutine(s);
        out.append("}\n");
        return out.toString();
    }

    private void emitSubroutine(EplAst.Subroutine sub) {
        Scope sc = new Scope(sub);
        for (EplAst.VarDecl g : globals.values()) sc.vars.put(g.name, g.type);
        for (EplAst.VarDecl p : sub.params) {
            if (sc.vars.containsKey(p.name)) throw new GenError(p.line, "变量重名: " + p.name);
            sc.vars.put(p.name, p.type);
        }
        for (EplAst.VarDecl l : sub.locals) {
            if (sc.vars.containsKey(l.name)) throw new GenError(l.line, "变量重名: " + l.name);
            sc.vars.put(l.name, l.type);
        }
        out.append("    public static ").append(jtype(sub.returnType)).append(" ").append(sub.name).append("(");
        for (int i = 0; i < sub.params.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(jtype(sub.params.get(i).type)).append(" ").append(sub.params.get(i).name);
        }
        out.append(") {\n");
        for (EplAst.VarDecl l : sub.locals) {
            out.append("        ").append(jtype(l.type)).append(" ").append(l.name).append(" = ").append(defaultValue(l.type)).append(";\n");
        }
        for (EplAst.Stmt s : sub.body) genStmt(s, sc, "        ");
        if (sub.returnType != EplType.VOID && !endsWithReturn(sub.body)) {
            out.append("        return ").append(defaultValue(sub.returnType)).append(";\n");
        }
        out.append("    }\n\n");
    }

    private boolean endsWithReturn(List<EplAst.Stmt> body) {
        if (body.isEmpty()) return false;
        EplAst.Stmt s = body.get(body.size() - 1);
        if (s instanceof EplAst.ReturnStmt) return true;
        if (s instanceof EplAst.IfStmt i && !i.elseBody.isEmpty()) return endsWithReturn(i.thenBody) && endsWithReturn(i.elseBody);
        return false;
    }

    private void genStmt(EplAst.Stmt s, Scope sc, String indent) {
        if (s instanceof EplAst.Assign a) {
            Typed v = genExpr(a.value, sc);
            EplType target = sc.vars.get(a.name);
            if (target == null) throw new GenError(a.line, "错误(10005): 找不到指定的变量名称“" + a.name + "”。");
            String code;
            if (v.type == target) code = v.code;
            else if (target == EplType.ANY) code = v.code;
            else if (target.isNumeric() && v.type.isNumeric()) code = coerceNum(v.code, v.type, target);
            else throw new GenError(a.line, "错误(10004): 不能将“" + v.type.eplName + "”数据转换到“" + target.eplName + "”数据。");
            out.append(indent).append(a.name).append(" = ").append(code).append(";\n");
            return;
        }
        if (s instanceof EplAst.ExprStmt es) {
            Typed t = genExpr(es.expr, sc);
            out.append(indent).append(t.code).append(";\n");
            return;
        }
        if (s instanceof EplAst.IfStmt i) {
            Typed cond = genExpr(i.cond, sc);
            requireBool(cond, i.line, "如果");
            out.append(indent).append("if (").append(cond.code).append(") {\n");
            for (EplAst.Stmt t : i.thenBody) genStmt(t, sc, indent + "    ");
            if (!i.elseBody.isEmpty()) {
                out.append(indent).append("} else {\n");
                for (EplAst.Stmt t : i.elseBody) genStmt(t, sc, indent + "    ");
            }
            out.append(indent).append("}\n");
            return;
        }
        if (s instanceof EplAst.WhileStmt w) {
            Typed cond = genExpr(w.cond, sc);
            requireBool(cond, w.line, "循环条件");
            if (w.doWhile) {
                out.append(indent).append("do {\n");
                sc.loopDepth++;
                for (EplAst.Stmt t : w.body) genStmt(t, sc, indent + "    ");
                sc.loopDepth--;
                out.append(indent).append("} while (").append(cond.code).append(");\n");
            } else {
                out.append(indent).append("while (").append(cond.code).append(") {\n");
                sc.loopDepth++;
                for (EplAst.Stmt t : w.body) genStmt(t, sc, indent + "    ");
                sc.loopDepth--;
                out.append(indent).append("}\n");
            }
            return;
        }
        if (s instanceof EplAst.CountLoop c) {
            EplType vt = sc.vars.get(c.var);
            if (vt == null) throw new GenError(c.line, "循环变量没有声明过: " + c.var);
            if (vt != EplType.INT && vt != EplType.LONG) throw new GenError(c.line, "循环变量必须是整数型或长整数型: " + c.var);
            Typed cnt = genExpr(c.count, sc);
            if (!cnt.type.isNumeric()) throw new GenError(c.line, "循环次数必须是数字");
            String lim = "__epl_lim" + (++tempCounter);
            out.append(indent).append("{\n");
            out.append(indent).append("    long ").append(lim).append(" = (long)(").append(cnt.code).append(");\n");
            out.append(indent).append("    for (").append(c.var).append(" = 1; ").append(c.var).append(" <= ").append(lim).append("; ").append(c.var).append("++) {\n");
            sc.loopDepth++;
            for (EplAst.Stmt t : c.body) genStmt(t, sc, indent + "        ");
            sc.loopDepth--;
            out.append(indent).append("    }\n");
            out.append(indent).append("}\n");
            return;
        }
        if (s instanceof EplAst.VarLoop v) {
            EplType vt = sc.vars.get(v.var);
            if (vt == null) throw new GenError(v.line, "循环变量没有声明过: " + v.var);
            if (vt != EplType.INT && vt != EplType.LONG) throw new GenError(v.line, "循环变量必须是整数型或长整数型: " + v.var);
            Typed st = genExpr(v.start, sc);
            Typed en = genExpr(v.end, sc);
            Typed sp = genExpr(v.step, sc);
            if (!st.type.isNumeric() || !en.type.isNumeric() || !sp.type.isNumeric()) throw new GenError(v.line, "变量循环的起始值、结束值、步长都必须是数字");
            String sn = "__epl_vs" + (++tempCounter);
            String en2 = "__epl_ve" + (++tempCounter);
            String dn = "__epl_vd" + (++tempCounter);
            String cast = vt == EplType.INT ? "(int)" : "";
            out.append(indent).append("{\n");
            out.append(indent).append("    long ").append(sn).append(" = (long)(").append(st.code).append(");\n");
            out.append(indent).append("    long ").append(en2).append(" = (long)(").append(en.code).append(");\n");
            out.append(indent).append("    long ").append(dn).append(" = (long)(").append(sp.code).append(");\n");
            out.append(indent).append("    for (").append(v.var).append(" = ").append(cast).append(sn).append("; (").append(dn).append(" > 0 ? ").append(v.var).append(" <= ").append(en2).append(" : ").append(v.var).append(" >= ").append(en2).append("); ").append(v.var).append(" = ").append(cast).append("(").append(v.var).append(" + ").append(dn).append(")) {\n");
            sc.loopDepth++;
            for (EplAst.Stmt t : v.body) genStmt(t, sc, indent + "        ");
            sc.loopDepth--;
            out.append(indent).append("    }\n");
            out.append(indent).append("}\n");
            return;
        }
        if (s instanceof EplAst.ReturnStmt r) {
            if (r.value == null) {
                if (sc.sub.returnType != EplType.VOID) throw new GenError(r.line, "这个子程序声明了返回类型，返回 后面必须给值");
                out.append(indent).append("return;\n");
            } else {
                if (sc.sub.returnType == EplType.VOID) throw new GenError(r.line, "这个子程序没有返回类型，返回 后面不能给值");
                Typed v = genExpr(r.value, sc);
                String code;
                if (v.type == sc.sub.returnType) code = v.code;
                else if (sc.sub.returnType == EplType.ANY) code = v.code;
                else if (v.type.isNumeric() && sc.sub.returnType.isNumeric()) code = coerceNum(v.code, v.type, sc.sub.returnType);
                else throw new GenError(r.line, "返回值的类型不对: 需要 " + sc.sub.returnType.eplName + "，给了 " + v.type.eplName);
                out.append(indent).append("return ").append(code).append(";\n");
            }
            return;
        }
        if (s instanceof EplAst.BreakStmt b) {
            if (sc.loopDepth == 0) throw new GenError(b.line, "跳出循环 只能写在循环里面");
            out.append(indent).append("break;\n");
            return;
        }
        if (s instanceof EplAst.ContinueStmt c) {
            if (sc.loopDepth == 0) throw new GenError(c.line, "到循环尾 只能写在循环里面");
            out.append(indent).append("continue;\n");
            return;
        }
        throw new GenError(s.line(), "不认识的语句");
    }

    private Typed genExpr(EplAst.Expr e, Scope sc) {
        if (e instanceof EplAst.IntLit i) {
            long v;
            try { v = Long.parseLong(i.raw); } catch (NumberFormatException ex) { throw new GenError(i.line, "这个整数太大了: " + i.raw); }
            if (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) return new Typed(Integer.toString((int) v), EplType.INT);
            return new Typed(v + "L", EplType.LONG);
        }
        if (e instanceof EplAst.DoubleLit d) return new Typed(d.raw, EplType.DOUBLE);
        if (e instanceof EplAst.StringLit s) return new Typed(javaString(s.value), EplType.TEXT);
        if (e instanceof EplAst.BoolLit b) return new Typed(b.value ? "true" : "false", EplType.BOOL);
        if (e instanceof EplAst.ConstRef c) {
            switch (c.name) {
                case "#换行符": return new Typed("\"\\n\"", EplType.TEXT);
                case "#引号": return new Typed("\"\\\"\"", EplType.TEXT);
                case "#制表符": return new Typed("\"\\t\"", EplType.TEXT);
                case "#空文本": return new Typed("\"\"", EplType.TEXT);
                default: throw new GenError(c.line, "不认识的常量: " + c.name);
            }
        }
        if (e instanceof EplAst.VarRef v) {
            EplType t = sc.vars.get(v.name);
            if (t == null) {
                Typed c = constants.get(v.name);
                if (c != null) return c;
                throw new GenError(v.line, "错误(10005): 找不到指定的变量名称“" + v.name + "”。");
            }
            return new Typed(v.name, t);
        }
        if (e instanceof EplAst.Unary u) {
            Typed t = genExpr(u.operand, sc);
            if (u.op.equals("-")) {
                if (!t.type.isNumeric()) throw new GenError(u.line, "负号只能给数字用");
                return new Typed("(-(" + t.code + "))", t.type);
            }
            if (u.op.equals("!")) {
                if (t.type != EplType.BOOL) throw new GenError(u.line, "非 只能给逻辑型用");
                return new Typed("(!(" + t.code + "))", EplType.BOOL);
            }
            throw new GenError(u.line, "不认识的单目运算符: " + u.op);
        }
        if (e instanceof EplAst.Binary b) return genBinary(b, sc);
        if (e instanceof EplAst.Call c) return genCall(c, sc);
        throw new GenError(e.line(), "不认识的表达式");
    }

    private Typed genBinary(EplAst.Binary b, Scope sc) {
        Typed l = genExpr(b.left, sc);
        Typed r = genExpr(b.right, sc);
        switch (b.op) {
            case "&&": case "||":
                requireBool(l, b.line, b.op);
                requireBool(r, b.line, b.op);
                return new Typed("(" + l.code + " " + b.op + " " + r.code + ")", EplType.BOOL);
            case "=": case "!=": {
                boolean neg = b.op.equals("!=");
                if (l.type.isNumeric() && r.type.isNumeric()) {
                    EplType nt = numType(l.type, r.type);
                    return new Typed("(" + coerceNum(l.code, l.type, nt) + (neg ? " != " : " == ") + coerceNum(r.code, r.type, nt) + ")", EplType.BOOL);
                }
                if (l.type == EplType.BOOL && r.type == EplType.BOOL) {
                    return new Typed("(" + l.code + (neg ? " != " : " == ") + r.code + ")", EplType.BOOL);
                }
                String eq = "EplRuntime.文本相等(" + l.code + ", " + r.code + ")";
                return new Typed(neg ? "(!" + eq + ")" : eq, EplType.BOOL);
            }
            case "<": case ">": case "<=": case ">=": {
                if (l.type.isNumeric() && r.type.isNumeric()) {
                    EplType nt = numType(l.type, r.type);
                    return new Typed("(" + coerceNum(l.code, l.type, nt) + " " + b.op + " " + coerceNum(r.code, r.type, nt) + ")", EplType.BOOL);
                }
                return new Typed("(EplRuntime.文本比较(" + l.code + ", " + r.code + ") " + b.op + " 0)", EplType.BOOL);
            }
            case "+":
                if (l.type == EplType.TEXT || r.type == EplType.TEXT) {
                    return new Typed("EplRuntime.拼(" + l.code + ", " + r.code + ")", EplType.TEXT);
                }
                return numericBinary("+", l, r, b.line);
            case "-": case "*": case "/": case "%":
                return numericBinary(b.op, l, r, b.line);
            default:
                throw new GenError(b.line, "不认识的运算符: " + b.op);
        }
    }

    private Typed numericBinary(String op, Typed l, Typed r, int line) {
        if (!l.type.isNumeric() || !r.type.isNumeric()) throw new GenError(line, op + " 两边都必须是数字");
        EplType nt = numType(l.type, r.type);
        return new Typed("(" + coerceNum(l.code, l.type, nt) + " " + op + " " + coerceNum(r.code, r.type, nt) + ")", nt);
    }

    private Typed genCall(EplAst.Call c, Scope sc) {
        Builtins.Def def = Builtins.get(c.name);
        if (def != null) {
            if (c.args.size() > def.params.length) throw new GenError(c.line, "错误(10008): 调用命令“" + c.name + "”时传递的参数太多。");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < def.params.length; i++) {
                EplAst.Expr e = i < c.args.size() ? c.args.get(i) : null;
                String code;
                if (e == null) {
                    if (i < def.required) throw new GenError(c.line, "错误(10008): 调用命令“" + c.name + "”时必填的参数没有给。");
                    code = defaultValue(def.params[i]);
                } else {
                    Typed a = genExpr(e, sc);
                    code = coerceArg(a, def.params[i], c.line, c.name);
                }
                if (i > 0) sb.append(", ");
                sb.append(code);
            }
            return new Typed(def.owner + "." + def.javaName + "(" + sb + ")", def.ret);
        }
        EplAst.Subroutine sub = subs.get(c.name);
        if (sub == null) throw new GenError(c.line, "错误(10002): 指定子程序或类方法名称“" + c.name + "”未找到。");
        if (c.args.size() > sub.params.size()) throw new GenError(c.line, "错误(10008): 调用子程序“" + c.name + "”时传递的参数太多。");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sub.params.size(); i++) {
            EplAst.Expr e = i < c.args.size() ? c.args.get(i) : null;
            EplAst.VarDecl p = sub.params.get(i);
            String code;
            if (e == null) {
                if (!p.optional) throw new GenError(c.line, "错误(10008): 调用子程序“" + c.name + "”时缺少必填参数“" + p.name + "”。");
                code = defaultValue(p.type);
            } else {
                Typed a = genExpr(e, sc);
                code = coerceArg(a, p.type, c.line, c.name);
            }
            if (i > 0) sb.append(", ");
            sb.append(code);
        }
        return new Typed(c.name + "(" + sb + ")", sub.returnType);
    }

    private static Typed constValue(EplAst.ConstDecl c) {
        String raw = c.rawValue;
        if (raw.equals("真")) return new Typed("true", EplType.BOOL);
        if (raw.equals("假")) return new Typed("false", EplType.BOOL);
        if (raw.matches("-?\\d+")) {
            try {
                long v = Long.parseLong(raw);
                if (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) return new Typed(Integer.toString((int) v), EplType.INT);
                return new Typed(v + "L", EplType.LONG);
            } catch (NumberFormatException ex) {
                throw new GenError(c.line, "常量数字太大: " + raw);
            }
        }
        if (raw.matches("-?\\d+\\.\\d+")) return new Typed(raw, EplType.DOUBLE);
        return new Typed(javaString(raw), EplType.TEXT);
    }

    private String coerceArg(Typed a, EplType want, int line, String what) {
        if (want == EplType.ANY) return a.code;
        if (a.type == want) return a.code;
        if (want.isNumeric() && a.type.isNumeric()) return coerceNum(a.code, a.type, want);
        if (want == EplType.TEXT && a.type == EplType.TEXT) return a.code;
        throw new GenError(line, what + " 的参数类型不对: 需要 " + want.eplName + "，给了 " + a.type.eplName);
    }

    private static EplType numType(EplType a, EplType b) {
        if (a == EplType.DOUBLE || b == EplType.DOUBLE) return EplType.DOUBLE;
        if (a == EplType.LONG || b == EplType.LONG) return EplType.LONG;
        return EplType.INT;
    }

    private static String coerceNum(String code, EplType from, EplType to) {
        if (from == to) return code;
        return "(" + jtype(to) + ")(" + code + ")";
    }

    private static void requireBool(Typed t, int line, String what) {
        if (t.type != EplType.BOOL) throw new GenError(line, what + " 需要逻辑型，给了 " + t.type.eplName);
    }

    private static String jtype(EplType t) {
        switch (t) {
            case INT: return "int";
            case LONG: return "long";
            case DOUBLE: return "double";
            case BOOL: return "boolean";
            case TEXT: return "String";
            case ANY: return "Object";
            case VOID: return "void";
            default: throw new IllegalStateException();
        }
    }

    private static String defaultValue(EplType t) {
        switch (t) {
            case INT: return "0";
            case LONG: return "0L";
            case DOUBLE: return "0.0";
            case BOOL: return "false";
            case TEXT: case ANY: return "null";
            case VOID: return "null";
            default: throw new IllegalStateException();
        }
    }

    private static String javaString(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': b.append("\\\\"); break;
                case '"': b.append("\\\""); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default: b.append(c);
            }
        }
        return b.append("\"").toString();
    }
}
