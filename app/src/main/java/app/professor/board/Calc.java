package app.professor.board;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Tiny calculator: + - × ÷ * / % ^ and brackets, Kurdish or Latin digits. */
public final class Calc {
    private final String s;
    private int pos;

    private Calc(String s) {
        this.s = s;
    }

    /** Finds the maths expression at the end of {@code text}. Returns null when there is none. */
    public static String tailExpression(String text) {
        int i = text.length();
        while (i > 0 && " ".indexOf(text.charAt(i - 1)) >= 0) i--;
        int end = i;
        while (i > 0 && isExprChar(text.charAt(i - 1))) i--;
        String e = text.substring(i, end).trim();
        boolean op = false, dig = false;
        for (int k = 0; k < e.length(); k++) {
            char c = e.charAt(k);
            if ("+-*/×÷^%".indexOf(c) >= 0) op = true;
            if (Character.isDigit(c)) dig = true;
        }
        return op && dig ? e : null;
    }

    private static boolean isExprChar(char c) {
        return Character.isDigit(c) || "+-*/×÷^%().,٫ ".indexOf(c) >= 0;
    }

    public static String evaluate(String expr) {
        String norm = Kurdish.toLatinDigits(expr).replace('×', '*').replace('÷', '/')
                .replace('٫', '.').replace(",", "").replace(" ", "");
        Calc c = new Calc(norm);
        double v = c.expr();
        if (c.pos != norm.length() || Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException();
        BigDecimal bd = new BigDecimal(v).setScale(8, RoundingMode.HALF_UP).stripTrailingZeros();
        String out = bd.toPlainString();
        return Kurdish.hasKuDigits(expr) ? Kurdish.toKuDigits(out) : out;
    }

    private char peek() {
        return pos < s.length() ? s.charAt(pos) : 0;
    }

    private double expr() {
        double v = term();
        while (peek() == '+' || peek() == '-') {
            char o = s.charAt(pos++);
            double r = term();
            v = o == '+' ? v + r : v - r;
        }
        return v;
    }

    private double term() {
        double v = power();
        while (peek() == '*' || peek() == '/' || peek() == '%') {
            char o = s.charAt(pos++);
            if (o == '%' && !startsValue()) {
                v = v / 100.0;
                continue;
            }
            double r = power();
            if (o == '*') v *= r;
            else if (o == '/') v /= r;
            else v = v % r;
        }
        return v;
    }

    private boolean startsValue() {
        char c = peek();
        return Character.isDigit(c) || c == '(' || c == '.' || c == '-';
    }

    private double power() {
        double b = unary();
        if (peek() == '^') {
            pos++;
            return Math.pow(b, power());
        }
        return b;
    }

    private double unary() {
        if (peek() == '-') {
            pos++;
            return -unary();
        }
        if (peek() == '+') {
            pos++;
            return unary();
        }
        return atom();
    }

    private double atom() {
        if (peek() == '(') {
            pos++;
            double v = expr();
            if (peek() == ')') pos++;
            return v;
        }
        int st = pos;
        while (Character.isDigit(peek()) || peek() == '.') pos++;
        if (st == pos) throw new IllegalArgumentException();
        return Double.parseDouble(s.substring(st, pos));
    }
}
