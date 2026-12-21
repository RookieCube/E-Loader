package com.eloader.epl;

import java.util.ArrayList;
import java.util.List;

public final class EplAst {
    private EplAst() {}

    public static final class Program {
        public String assemblyName = "";
        public final List<VarDecl> globals = new ArrayList<>();
        public final List<ConstDecl> constants = new ArrayList<>();
        public final List<Subroutine> subroutines = new ArrayList<>();
    }

    public static final class VarDecl {
        public final String name;
        public final EplType type;
        public final boolean optional;
        public final boolean array;
        public final int line;
        public VarDecl(String name, EplType type, int line) {
            this(name, type, false, false, line);
        }
        public VarDecl(String name, EplType type, boolean optional, int line) {
            this(name, type, optional, false, line);
        }
        public VarDecl(String name, EplType type, boolean optional, boolean array, int line) {
            this.name = name; this.type = type; this.optional = optional; this.array = array; this.line = line;
        }
    }

    public static final class ConstDecl {
        public final String name;
        public final String rawValue;
        public final int line;
        public ConstDecl(String name, String rawValue, int line) {
            this.name = name; this.rawValue = rawValue; this.line = line;
        }
    }

    public static final class Subroutine {
        public final String name;
        public final EplType returnType;
        public final int line;
        public final List<VarDecl> params = new ArrayList<>();
        public final List<VarDecl> locals = new ArrayList<>();
        public final List<Stmt> body = new ArrayList<>();
        public Subroutine(String name, EplType returnType, int line) {
            this.name = name; this.returnType = returnType; this.line = line;
        }
    }

    public interface Stmt { int line(); }
    public interface Expr { int line(); }

    public static final class Assign implements Stmt {
        public final String name; public final Expr value; public final int line;
        public Assign(String name, Expr value, int line) { this.name = name; this.value = value; this.line = line; }
        public int line() { return line; }
    }

    public static final class ExprStmt implements Stmt {
        public final Expr expr; public final int line;
        public ExprStmt(Expr expr, int line) { this.expr = expr; this.line = line; }
        public int line() { return line; }
    }

    public static final class AssignIndex implements Stmt {
        public final String name; public final Expr index; public final Expr value; public final int line;
        public AssignIndex(String name, Expr index, Expr value, int line) {
            this.name = name; this.index = index; this.value = value; this.line = line;
        }
        public int line() { return line; }
    }

    public static final class IfStmt implements Stmt {
        public final Expr cond; public final List<Stmt> thenBody; public final List<Stmt> elseBody; public final int line;
        public IfStmt(Expr cond, List<Stmt> thenBody, List<Stmt> elseBody, int line) { this.cond = cond; this.thenBody = thenBody; this.elseBody = elseBody; this.line = line; }
        public int line() { return line; }
    }

    public static final class WhileStmt implements Stmt {
        public final Expr cond; public final List<Stmt> body; public final boolean doWhile; public final int line;
        public WhileStmt(Expr cond, List<Stmt> body, boolean doWhile, int line) { this.cond = cond; this.body = body; this.doWhile = doWhile; this.line = line; }
        public int line() { return line; }
    }

    public static final class CountLoop implements Stmt {
        public final Expr count; public final String var; public final List<Stmt> body; public final int line;
        public CountLoop(Expr count, String var, List<Stmt> body, int line) { this.count = count; this.var = var; this.body = body; this.line = line; }
        public int line() { return line; }
    }

    public static final class VarLoop implements Stmt {
        public final Expr start; public final Expr end; public final Expr step; public final String var;
        public final List<Stmt> body; public final int line;
        public VarLoop(Expr start, Expr end, Expr step, String var, List<Stmt> body, int line) {
            this.start = start; this.end = end; this.step = step; this.var = var; this.body = body; this.line = line;
        }
        public int line() { return line; }
    }

    public static final class ReturnStmt implements Stmt {
        public final Expr value; public final int line;
        public ReturnStmt(Expr value, int line) { this.value = value; this.line = line; }
        public int line() { return line; }
    }

    public static final class BreakStmt implements Stmt {
        public final int line; public BreakStmt(int line) { this.line = line; } public int line() { return line; }
    }

    public static final class ContinueStmt implements Stmt {
        public final int line; public ContinueStmt(int line) { this.line = line; } public int line() { return line; }
    }

    public static final class IntLit implements Expr {
        public final String raw; public final int line;
        public IntLit(String raw, int line) { this.raw = raw; this.line = line; }
        public int line() { return line; }
    }

    public static final class DoubleLit implements Expr {
        public final String raw; public final int line;
        public DoubleLit(String raw, int line) { this.raw = raw; this.line = line; }
        public int line() { return line; }
    }

    public static final class StringLit implements Expr {
        public final String value; public final int line;
        public StringLit(String value, int line) { this.value = value; this.line = line; }
        public int line() { return line; }
    }

    public static final class BoolLit implements Expr {
        public final boolean value; public final int line;
        public BoolLit(boolean value, int line) { this.value = value; this.line = line; }
        public int line() { return line; }
    }

    public static final class ConstRef implements Expr {
        public final String name; public final int line;
        public ConstRef(String name, int line) { this.name = name; this.line = line; }
        public int line() { return line; }
    }

    public static final class VarRef implements Expr {
        public final String name; public final int line;
        public VarRef(String name, int line) { this.name = name; this.line = line; }
        public int line() { return line; }
    }

    public static final class Index implements Expr {
        public final String name; public final Expr index; public final int line;
        public Index(String name, Expr index, int line) { this.name = name; this.index = index; this.line = line; }
        public int line() { return line; }
    }

    public static final class Unary implements Expr {
        public final String op; public final Expr operand; public final int line;
        public Unary(String op, Expr operand, int line) { this.op = op; this.operand = operand; this.line = line; }
        public int line() { return line; }
    }

    public static final class Binary implements Expr {
        public final String op; public final Expr left; public final Expr right; public final int line;
        public Binary(String op, Expr left, Expr right, int line) { this.op = op; this.left = left; this.right = right; this.line = line; }
        public int line() { return line; }
    }

    public static final class Call implements Expr {
        public final String name; public final List<Expr> args; public final int line;
        public Call(String name, List<Expr> args, int line) { this.name = name; this.args = args; this.line = line; }
        public int line() { return line; }
    }
}
