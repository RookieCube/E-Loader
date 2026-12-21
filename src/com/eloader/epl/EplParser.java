package com.eloader.epl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EplParser {
    public static final class ParseError extends RuntimeException {
        public final int line;
        public ParseError(int line, String message) {
            super("第 " + line + " 行: " + message);
            this.line = line;
        }
    }

    private String directiveName;
    private String directiveArg;

    public EplAst.Program parse(String source) {
        EplAst.Program program = new EplAst.Program();
        String[] rawLines = source.split("\n", -1);
        EplAst.Subroutine current = null;
        Deque<Frame> stack = new ArrayDeque<>();
        Set<String> subNames = new HashSet<>();
        for (int idx = 0; idx < rawLines.length; idx++) {
            int lineNo = idx + 1;
            String line = stripComment(normalize(rawLines[idx])).trim();
            if (line.isEmpty()) continue;
            if (line.startsWith(".")) {
                current = handleDirective(line, lineNo, program, current, stack, subNames);
            } else {
                if (current == null) throw new ParseError(lineNo, "代码出现在 .子程序 外面");
                parseStatement(line, lineNo, current, stack);
            }
        }
        if (!stack.isEmpty()) throw new ParseError(stack.peek().line, "这个流程块没有对应的结束伪指令");
        return program;
    }

    // ---------- 行预处理 ----------

    public static String normalize(String s) {
        StringBuilder b = new StringBuilder(s.length());
        boolean inString = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '“' || c == '”' || c == '"') { b.append('"'); inString = !inString; continue; }
            if (inString) { b.append(c); continue; }
            switch (c) {
                case '＋': b.append('+'); break;
                case '－': b.append('-'); break;
                case '×': b.append('*'); break;
                case '÷': b.append('/'); break;
                case '％': b.append('%'); break;
                case '＝': b.append('='); break;
                case '≠': b.append('!').append('='); break;
                case '＞': b.append('>'); break;
                case '＜': b.append('<'); break;
                case '≥': b.append('>').append('='); break;
                case '≤': b.append('<').append('='); break;
                case '（': b.append('('); break;
                case '）': b.append(')'); break;
                case '，': b.append(','); break;
                case '　': b.append(' '); break;
                case '！': b.append('!'); break;
                case '＆': b.append('&'); break;
                case '｜': b.append('|'); break;
                case '；': b.append(','); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

    private static String stripComment(String s) {
        boolean inString = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') { inString = !inString; continue; }
            if (c == '\'' && !inString) return s.substring(0, i);
        }
        return s;
    }

    // ---------- 词法 ----------

    static final class Tok {
        enum K { IDENT, INT, DOUBLE, STRING, OP }
        final K k;
        final String s;
        Tok(K k, String s) { this.k = k; this.s = s; }
        public String toString() { return k + "(" + s + ")"; }
    }

    static boolean isIdentStart(char c) {
        return (Character.isLetter(c) || c == '_') && c != '且' && c != '或' && c != '非';
    }

    static boolean isIdentPart(char c) {
        return (Character.isLetterOrDigit(c) || c == '_') && c != '且' && c != '或' && c != '非';
    }

    static List<Tok> tokenize(String s, int lineNo) {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '"') {
                int j = i + 1;
                StringBuilder sb = new StringBuilder();
                while (j < n && s.charAt(j) != '"') { sb.append(s.charAt(j)); j++; }
                if (j >= n) throw new ParseError(lineNo, "文本常量少了右边的引号");
                out.add(new Tok(Tok.K.STRING, sb.toString()));
                i = j + 1;
                continue;
            }
            if (c >= '0' && c <= '9') {
                int j = i;
                while (j < n && s.charAt(j) >= '0' && s.charAt(j) <= '9') j++;
                boolean dbl = false;
                if (j + 1 < n && s.charAt(j) == '.' && s.charAt(j + 1) >= '0' && s.charAt(j + 1) <= '9') {
                    dbl = true;
                    j++;
                    while (j < n && s.charAt(j) >= '0' && s.charAt(j) <= '9') j++;
                }
                out.add(new Tok(dbl ? Tok.K.DOUBLE : Tok.K.INT, s.substring(i, j)));
                i = j;
                continue;
            }
            if (c == '且') { out.add(new Tok(Tok.K.OP, "&&")); i++; continue; }
            if (c == '或') { out.add(new Tok(Tok.K.OP, "||")); i++; continue; }
            if (c == '非') { out.add(new Tok(Tok.K.OP, "!")); i++; continue; }
            if (isIdentStart(c)) {
                int j = i;
                while (j < n && isIdentPart(s.charAt(j))) j++;
                String w = s.substring(i, j);
                i = j;
                if (w.equals("且")) out.add(new Tok(Tok.K.OP, "&&"));
                else if (w.equals("或")) out.add(new Tok(Tok.K.OP, "||"));
                else if (w.equals("非")) out.add(new Tok(Tok.K.OP, "!"));
                else out.add(new Tok(Tok.K.IDENT, w));
                continue;
            }
            if (c == '#') {
                int j = i + 1;
                while (j < n && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) j++;
                if (j == i + 1) throw new ParseError(lineNo, "# 后面应该跟常量名字");
                out.add(new Tok(Tok.K.IDENT, s.substring(i, j)));
                i = j;
                continue;
            }
            if (i + 1 < n) {
                String two = s.substring(i, i + 2);
                if (two.equals("==") || two.equals("!=") || two.equals("<=") || two.equals(">=") || two.equals("&&") || two.equals("||") || two.equals("<>")) {
                    out.add(new Tok(Tok.K.OP, two.equals("<>") ? "!=" : two));
                    i += 2;
                    continue;
                }
            }
            if ("+-*/%(),=<>![]".indexOf(c) >= 0) {
                out.add(new Tok(Tok.K.OP, String.valueOf(c)));
                i++;
                continue;
            }
            throw new ParseError(lineNo, "不认识的字符: " + c);
        }
        return out;
    }

    // ---------- 表达式 ----------

    static final class ExprParser {
        final List<Tok> toks;
        int pos;
        final int line;

        ExprParser(List<Tok> toks, int pos, int line) {
            this.toks = toks; this.pos = pos; this.line = line;
        }

        boolean eof() { return pos >= toks.size(); }
        Tok peek() { return pos < toks.size() ? toks.get(pos) : null; }
        Tok next() { return toks.get(pos++); }

        boolean isOp(String op) {
            Tok t = peek();
            return t != null && t.k == Tok.K.OP && t.s.equals(op);
        }

        boolean acceptOp(String op) {
            if (isOp(op)) { pos++; return true; }
            return false;
        }

        void expectOp(String op) {
            if (!acceptOp(op)) throw err("这里应该有一个 '" + op + "'");
        }

        ParseError err(String msg) { return new ParseError(line, msg); }

        EplAst.Expr parseExpression() { return parseOr(); }

        EplAst.Expr parseOr() {
            EplAst.Expr left = parseAnd();
            while (acceptOp("||")) left = new EplAst.Binary("||", left, parseAnd(), line);
            return left;
        }

        EplAst.Expr parseAnd() {
            EplAst.Expr left = parseEquality();
            while (acceptOp("&&")) left = new EplAst.Binary("&&", left, parseEquality(), line);
            return left;
        }

        EplAst.Expr parseEquality() {
            EplAst.Expr left = parseRel();
            while (true) {
                if (acceptOp("==")) left = new EplAst.Binary("=", left, parseRel(), line);
                else if (acceptOp("=")) left = new EplAst.Binary("=", left, parseRel(), line);
                else if (acceptOp("!=")) left = new EplAst.Binary("!=", left, parseRel(), line);
                else return left;
            }
        }

        EplAst.Expr parseRel() {
            EplAst.Expr left = parseAdd();
            while (true) {
                if (acceptOp("<")) left = new EplAst.Binary("<", left, parseAdd(), line);
                else if (acceptOp(">")) left = new EplAst.Binary(">", left, parseAdd(), line);
                else if (acceptOp("<=")) left = new EplAst.Binary("<=", left, parseAdd(), line);
                else if (acceptOp(">=")) left = new EplAst.Binary(">=", left, parseAdd(), line);
                else return left;
            }
        }

        EplAst.Expr parseAdd() {
            EplAst.Expr left = parseMul();
            while (true) {
                if (acceptOp("+")) left = new EplAst.Binary("+", left, parseMul(), line);
                else if (acceptOp("-")) left = new EplAst.Binary("-", left, parseMul(), line);
                else return left;
            }
        }

        EplAst.Expr parseMul() {
            EplAst.Expr left = parseUnary();
            while (true) {
                if (acceptOp("*")) left = new EplAst.Binary("*", left, parseUnary(), line);
                else if (acceptOp("/")) left = new EplAst.Binary("/", left, parseUnary(), line);
                else if (acceptOp("%")) left = new EplAst.Binary("%", left, parseUnary(), line);
                else return left;
            }
        }

        EplAst.Expr parseUnary() {
            if (acceptOp("-")) return new EplAst.Unary("-", parseUnary(), line);
            if (acceptOp("!")) return new EplAst.Unary("!", parseUnary(), line);
            return parsePrimary();
        }

        EplAst.Expr parsePrimary() {
            Tok t = peek();
            if (t == null) throw err("表达式不完整");
            if (t.k == Tok.K.INT) { pos++; return new EplAst.IntLit(t.s, line); }
            if (t.k == Tok.K.DOUBLE) { pos++; return new EplAst.DoubleLit(t.s, line); }
            if (t.k == Tok.K.STRING) { pos++; return new EplAst.StringLit(t.s, line); }
            if (t.k == Tok.K.OP && t.s.equals("(")) {
                pos++;
                EplAst.Expr e = parseExpression();
                expectOp(")");
                return e;
            }
            if (t.k == Tok.K.IDENT) {
                String s = t.s;
                pos++;
                if (s.equals("真")) return new EplAst.BoolLit(true, line);
                if (s.equals("假")) return new EplAst.BoolLit(false, line);
                if (s.startsWith("#")) return new EplAst.ConstRef(s, line);
                if (acceptOp("(")) {
                    List<EplAst.Expr> args = new ArrayList<>();
                    if (acceptOp(")")) return new EplAst.Call(s, args, line);
                    while (true) {
                        if (isOp(",")) { args.add(null); pos++; continue; }
                        if (isOp(")")) { args.add(null); pos++; break; }
                        args.add(parseExpression());
                        if (acceptOp(",")) {
                            if (isOp(")")) { args.add(null); pos++; break; }
                            continue;
                        }
                        expectOp(")");
                        break;
                    }
                    return new EplAst.Call(s, args, line);
                }
                if (acceptOp("[")) {
                    EplAst.Expr index = parseExpression();
                    expectOp("]");
                    return new EplAst.Index(s, index, line);
                }
                return new EplAst.VarRef(s, line);
            }
            throw err("表达式里出现了不该出现的东西: " + t.s);
        }
    }

    static EplAst.Expr parseExprText(String text, int lineNo) {
        List<Tok> toks = tokenize(text, lineNo);
        if (toks.isEmpty()) throw new ParseError(lineNo, "这里需要条件或表达式");
        ExprParser p = new ExprParser(toks, 0, lineNo);
        EplAst.Expr e = p.parseExpression();
        if (!p.eof()) throw new ParseError(lineNo, "表达式后面多了东西");
        return e;
    }

    // ---------- 语句 ----------

    private void parseStatement(String line, int lineNo, EplAst.Subroutine cur, Deque<Frame> stack) {
        List<Tok> toks = tokenize(line, lineNo);
        if (toks.isEmpty()) return;
        Tok t0 = toks.get(0);
        String first = t0.k == Tok.K.IDENT ? t0.s : null;
        if ("返回".equals(first)) {
            ExprParser ep = new ExprParser(toks, 1, lineNo);
            ep.expectOp("(");
            EplAst.Expr value = null;
            if (!ep.acceptOp(")")) {
                value = ep.parseExpression();
                ep.expectOp(")");
            }
            if (!ep.eof()) throw ep.err("返回 后面多了东西");
            append(cur, stack, new EplAst.ReturnStmt(value, lineNo));
            return;
        }
        if ("跳出循环".equals(first) || "到循环尾".equals(first)) {
            ExprParser ep = new ExprParser(toks, 1, lineNo);
            if (ep.acceptOp("(")) ep.expectOp(")");
            if (!ep.eof()) throw ep.err(first + " 后面多了东西");
            append(cur, stack, "跳出循环".equals(first) ? new EplAst.BreakStmt(lineNo) : new EplAst.ContinueStmt(lineNo));
            return;
        }
        if (toks.size() >= 2 && t0.k == Tok.K.IDENT && toks.get(1).k == Tok.K.OP && toks.get(1).s.equals("=")) {
            ExprParser ep = new ExprParser(toks, 2, lineNo);
            EplAst.Expr value = ep.parseExpression();
            if (!ep.eof()) throw ep.err("赋值语句后面多了东西");
            append(cur, stack, new EplAst.Assign(t0.s, value, lineNo));
            return;
        }
        if (toks.size() >= 4 && t0.k == Tok.K.IDENT && toks.get(1).k == Tok.K.OP && toks.get(1).s.equals("[")) {
            ExprParser ep = new ExprParser(toks, 2, lineNo);
            EplAst.Expr index = ep.parseExpression();
            ep.expectOp("]");
            ep.expectOp("=");
            EplAst.Expr value = ep.parseExpression();
            if (!ep.eof()) throw ep.err("赋值语句后面多了东西");
            append(cur, stack, new EplAst.AssignIndex(t0.s, index, value, lineNo));
            return;
        }
        ExprParser ep = new ExprParser(toks, 0, lineNo);
        EplAst.Expr e = ep.parseExpression();
        if (!ep.eof()) throw ep.err("语句后面多了东西");
        if (!(e instanceof EplAst.Call)) throw new ParseError(lineNo, "这一行既不是赋值也不是子程序调用");
        append(cur, stack, new EplAst.ExprStmt(e, lineNo));
    }

    private void append(EplAst.Subroutine cur, Deque<Frame> stack, EplAst.Stmt s) {
        if (stack.isEmpty()) cur.body.add(s);
        else stack.peek().current().add(s);
    }

    // ---------- 伪指令 ----------

    private static final class Frame {
        final String kind;
        final int line;
        EplAst.Expr cond;
        EplAst.Expr a;
        EplAst.Expr b;
        EplAst.Expr c;
        String var;
        boolean inElse;
        final List<EplAst.Stmt> body = new ArrayList<>();
        List<EplAst.Stmt> elseBody;
        Frame(String kind, int line) { this.kind = kind; this.line = line; }
        List<EplAst.Stmt> current() { return inElse ? elseBody : body; }
    }

    private void splitDirective(String line) {
        int i = 1;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_') i++; else break;
        }
        directiveName = line.substring(1, i);
        directiveArg = line.substring(i).trim();
    }

    private EplAst.Subroutine handleDirective(String line, int lineNo, EplAst.Program program, EplAst.Subroutine cur, Deque<Frame> stack, Set<String> subNames) {
        splitDirective(line);
        String name = directiveName;
        String arg = directiveArg;
        switch (name) {
            case "版本":
                if (!arg.equals("2")) throw new ParseError(lineNo, ".版本 只支持 2");
                return cur;
            case "支持库": {
                String lib = arg.trim();
                if (lib.isEmpty()) throw new ParseError(lineNo, ".支持库 后面要跟支持库名字");
                if (!lib.equals("核心支持库") && !lib.equals("ELoader")) {
                    throw new ParseError(lineNo, "错误(10003): 找不到指定的支持库“" + lib + "”。");
                }
                return cur;
            }
            case "程序集": {
                String[] parts = splitTopLevel(arg, lineNo);
                program.assemblyName = parts.length > 0 ? parts[0].trim() : "";
                return cur;
            }
            case "全局变量":
            case "程序集变量": {
                if (cur != null) throw new ParseError(lineNo, "." + name + " 只能写在所有 .子程序 前面");
                EplAst.VarDecl v = parseVarDecl(arg, lineNo, name.equals("全局变量") ? "GLOBAL" : "ASSEMBLY");
                checkDuplicate(program.globals, v, lineNo);
                program.globals.add(v);
                return cur;
            }
            case "常量": {
                EplAst.ConstDecl c = parseConst(arg, lineNo);
                for (EplAst.ConstDecl old : program.constants) {
                    if (old.name.equals(c.name)) throw new ParseError(lineNo, "常量重名: " + c.name);
                }
                program.constants.add(c);
                return cur;
            }
            case "子程序": {
                if (!stack.isEmpty()) throw new ParseError(lineNo, "上一个流程块还没结束就开了新的 .子程序");
                String[] parts = splitTopLevel(arg, lineNo);
                if (parts.length < 1 || parts[0].trim().isEmpty()) throw new ParseError(lineNo, ".子程序 缺少名字");
                String subName = parts[0].trim();
                EplType ret = EplType.VOID;
                if (parts.length >= 2 && !parts[1].trim().isEmpty()) {
                    ret = EplType.fromName(parts[1]);
                    if (ret == null || ret == EplType.VOID || ret == EplType.ANY) throw new ParseError(lineNo, "不认识的返回类型: " + parts[1].trim());
                }
                if (parts.length >= 3) {
                    String pub = parts[2].trim();
                    if (!pub.isEmpty() && !pub.equals("公开")) throw new ParseError(lineNo, ".子程序 的第 3 个字段只能是空或 公开");
                }
                requireIdentifier(subName, lineNo, "子程序的名字");
                if (Builtins.contains(subName)) throw new ParseError(lineNo, "子程序名字不能和内置命令重名: " + subName);
                if (!subNames.add(subName)) throw new ParseError(lineNo, "子程序重名: " + subName);
                EplAst.Subroutine s = new EplAst.Subroutine(subName, ret, lineNo);
                program.subroutines.add(s);
                return s;
            }
            case "参数": {
                if (cur == null) throw new ParseError(lineNo, ".参数 只能写在 .子程序 里面");
                if (!stack.isEmpty() || !cur.body.isEmpty()) throw new ParseError(lineNo, ".参数 只能写在子程序开头");
                EplAst.VarDecl v = parseVarDecl(arg, lineNo, "PARAM");
                checkDuplicate(cur.params, v, lineNo);
                cur.params.add(v);
                return cur;
            }
            case "局部变量": {
                if (cur == null) throw new ParseError(lineNo, ".局部变量 只能写在 .子程序 里面");
                if (!stack.isEmpty() || !cur.body.isEmpty()) throw new ParseError(lineNo, ".局部变量 只能写在子程序开头");
                EplAst.VarDecl v = parseVarDecl(arg, lineNo, "LOCAL");
                checkDuplicate(cur.locals, v, lineNo);
                cur.locals.add(v);
                return cur;
            }
            case "如果真": {
                Frame f = new Frame("IF_TRUE", lineNo);
                f.cond = parseExprText(stripParens(arg, lineNo), lineNo);
                stack.push(f);
                return cur;
            }
            case "如果真结束": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = popExpect(stack, "IF_TRUE", lineNo, name);
                append(cur, stack, new EplAst.IfStmt(f.cond, f.body, List.of(), f.line));
                return cur;
            }
            case "如果": {
                Frame f = new Frame("IF", lineNo);
                f.cond = parseExprText(stripParens(arg, lineNo), lineNo);
                stack.push(f);
                return cur;
            }
            case "否则": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = stack.peek();
                if (f == null || !f.kind.equals("IF") || f.inElse) throw new ParseError(lineNo, ".否则 没有对应的 .如果");
                f.inElse = true;
                f.elseBody = new ArrayList<>();
                return cur;
            }
            case "如果结束": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = popExpect(stack, "IF", lineNo, name);
                List<EplAst.Stmt> eb = f.elseBody == null ? List.of() : f.elseBody;
                append(cur, stack, new EplAst.IfStmt(f.cond, f.body, eb, f.line));
                return cur;
            }
            case "计次循环首": {
                String[] parts = splitTopLevel(stripParens(arg, lineNo), lineNo);
                if (parts.length != 2) throw new ParseError(lineNo, ".计次循环首 的写法是 .计次循环首 (次数, 循环变量)");
                Frame f = new Frame("COUNT", lineNo);
                f.a = parseExprText(parts[0], lineNo);
                f.var = parts[1].trim();
                requireIdentifier(f.var, lineNo, "循环变量");
                stack.push(f);
                return cur;
            }
            case "计次循环尾": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = popExpect(stack, "COUNT", lineNo, name);
                append(cur, stack, new EplAst.CountLoop(f.a, f.var, f.body, f.line));
                return cur;
            }
            case "判断循环首": {
                Frame f = new Frame("WHILE", lineNo);
                f.cond = parseExprText(stripParens(arg, lineNo), lineNo);
                stack.push(f);
                return cur;
            }
            case "判断循环尾": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = popExpect(stack, "WHILE", lineNo, name);
                append(cur, stack, new EplAst.WhileStmt(f.cond, f.body, false, f.line));
                return cur;
            }
            case "循环判断首": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = new Frame("DO_WHILE", lineNo);
                stack.push(f);
                return cur;
            }
            case "循环判断尾": {
                Frame f = popExpect(stack, "DO_WHILE", lineNo, name);
                f.cond = parseExprText(stripParens(arg, lineNo), lineNo);
                append(cur, stack, new EplAst.WhileStmt(f.cond, f.body, true, f.line));
                return cur;
            }
            case "变量循环首": {
                String[] parts = splitTopLevel(stripParens(arg, lineNo), lineNo);
                if (parts.length != 4) throw new ParseError(lineNo, ".变量循环首 的写法是 .变量循环首 (起始值, 结束值, 步长, 循环变量)");
                Frame f = new Frame("VAR_LOOP", lineNo);
                f.a = parseExprText(parts[0], lineNo);
                f.b = parseExprText(parts[1], lineNo);
                f.c = parseExprText(parts[2], lineNo);
                f.var = parts[3].trim();
                requireIdentifier(f.var, lineNo, "循环变量");
                stack.push(f);
                return cur;
            }
            case "变量循环尾": {
                checkEmptyArgs(arg, lineNo, name);
                Frame f = popExpect(stack, "VAR_LOOP", lineNo, name);
                append(cur, stack, new EplAst.VarLoop(f.a, f.b, f.c, f.var, f.body, f.line));
                return cur;
            }
            default:
                throw new ParseError(lineNo, "不认识的伪指令 ." + name);
        }
    }

    private Frame popExpect(Deque<Frame> stack, String kind, int line, String directive) {
        if (stack.isEmpty()) throw new ParseError(line, "." + directive + " 没有对应的开头");
        Frame f = stack.pop();
        if (!f.kind.equals(kind)) throw new ParseError(line, "." + directive + " 和开头的块对不上（开头在第 " + f.line + " 行）");
        return f;
    }

    private static void checkEmptyArgs(String arg, int line, String name) {
        String a = arg.trim();
        if (a.isEmpty() || a.equals("()")) return;
        throw new ParseError(line, "." + name + " 后面不应该有东西");
    }

    private static String stripParens(String arg, int line) {
        String a = arg.trim();
        if (!a.startsWith("(") || !a.endsWith(")")) throw new ParseError(line, "这里应该用括号包住");
        return a.substring(1, a.length() - 1).trim();
    }

    private static String[] splitTopLevel(String s, int line) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') { inString = !inString; cur.append(c); continue; }
            if (!inString) {
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == ',' && depth == 0) { parts.add(cur.toString()); cur.setLength(0); continue; }
            }
            cur.append(c);
        }
        parts.add(cur.toString());
        return parts.toArray(new String[0]);
    }

    private static EplAst.VarDecl parseVarDecl(String arg, int line, String kind) {
        String[] parts = splitTopLevel(arg, line);
        if (parts.length < 2) throw new ParseError(line, "变量声明的写法是 名字, 类型");
        String name = parts[0].trim();
        String typeName = parts[1].trim();
        requireIdentifier(name, line, "变量名");
        if (typeName.isEmpty()) throw new ParseError(line, "错误(10001): 指定数据类型名称未找到。");
        EplType type = EplType.fromName(typeName);
        if (type == null || type == EplType.VOID) throw new ParseError(line, "错误(10001): 指定数据类型名称未找到: " + typeName);
        boolean optional = false;
        boolean array = false;
        if (parts.length >= 3) {
            String slot3 = parts[2].trim();
            if (kind.equals("PARAM")) {
                for (String attr : slot3.split("\\s+")) {
                    if (attr.isEmpty()) continue;
                    if (attr.equals("可空")) optional = true;
                    else if (attr.equals("数组")) array = true;
                    else if (attr.equals("参考")) throw new ParseError(line, "错误(10033): 暂不支持“" + attr + "”参数: " + name);
                    else throw new ParseError(line, "不认识的参数属性: " + attr);
                }
            } else if (kind.equals("LOCAL")) {
                if (!slot3.isEmpty()) throw new ParseError(line, "错误(10033): 暂不支持静态局部变量: " + name);
            } else if (kind.equals("ASSEMBLY")) {
                if (!slot3.isEmpty()) throw new ParseError(line, ".程序集变量 的第 3 个字段必须留空: " + name);
            } else if (kind.equals("GLOBAL")) {
                if (!slot3.isEmpty() && !slot3.equals("公开")) throw new ParseError(line, ".全局变量 的第 3 个字段只能是空或 公开: " + name);
            }
        }
        if (parts.length >= 4 && !kind.equals("PARAM")) {
            String dim = unquoteSlot(parts[3]);
            if (!dim.isEmpty()) {
                if (!dim.matches("\\d+")) throw new ParseError(line, "数组维数必须是数字: " + dim);
                array = true;
            }
        }
        return new EplAst.VarDecl(name, type, optional, array, line);
    }

    private static String unquoteSlot(String s) {
        String t = s.trim();
        while (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"")) t = t.substring(1, t.length() - 1).trim();
        if (t.length() >= 2 && t.startsWith("“") && t.endsWith("”")) t = t.substring(1, t.length() - 1).trim();
        return t;
    }

    private static EplAst.ConstDecl parseConst(String arg, int line) {
        String[] parts = splitTopLevel(arg, line);
        if (parts.length < 2) throw new ParseError(line, ".常量 的写法是 .常量 名字, \"值\", 公开属性, 说明");
        String name = parts[0].trim();
        requireIdentifier(name, line, "常量名");
        String raw = unquoteSlot(parts[1]);
        if (raw.isEmpty()) throw new ParseError(line, "常量的值不能是空的: " + name);
        if (parts.length >= 3) {
            String slot3 = parts[2].trim();
            if (!slot3.isEmpty() && !slot3.equals("公开")) throw new ParseError(line, ".常量 的第 3 个字段只能是空或 公开: " + name);
        }
        return new EplAst.ConstDecl(name, raw, line);
    }

    private static void checkDuplicate(List<EplAst.VarDecl> list, EplAst.VarDecl v, int line) {
        for (EplAst.VarDecl old : list) {
            if (old.name.equals(v.name)) throw new ParseError(line, "同一个作用域里变量重名: " + v.name);
        }
    }

    private static final Set<String> JAVA_KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private",
            "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "var", "record", "sealed", "permits", "yield");

    static void requireIdentifier(String name, int line, String what) {
        if (name == null || name.isEmpty()) throw new ParseError(line, what + "不能是空的");
        if (name.startsWith("#")) throw new ParseError(line, what + "不能以 # 开头: " + name);
        char first = name.charAt(0);
        if (!(Character.isJavaIdentifierStart(first)) || first == '且' || first == '或' || first == '非') throw new ParseError(line, what + "不是一个合法的名字: " + name);
        for (int i = 1; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!Character.isJavaIdentifierPart(c) || c == '且' || c == '或' || c == '非') throw new ParseError(line, what + "不是一个合法的名字: " + name);
        }
        if (JAVA_KEYWORDS.contains(name)) throw new ParseError(line, what + "不能用 Java 关键字: " + name);
        if (name.equals("真") || name.equals("假")) throw new ParseError(line, what + "不能用 真/假: " + name);
        if (Builtins.contains(name)) throw new ParseError(line, what + "不能和内置命令重名: " + name);
        if (name.equals("ELoader") || name.equals("EplRuntime")) throw new ParseError(line, what + "不能用保留名字: " + name);
    }
}