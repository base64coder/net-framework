package com.dtc.gateway.abac;

import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 零反射、零代码执行的递归下降 AST 条件求值器（对齐 {@code Cinaval IAM} ABAC 语法）。
 * <ul>
 *   <li>仅允许访问 {@code sub.<key>}、{@code res.<key>}、{@code env.<key>} 三大受控命名空间；</li>
 *   <li>支持运算符：{@code ==}, {@code !=}, {@code >}, {@code >=}, {@code <}, {@code <=},
 *       {@code in}, {@code not in}, {@code contains}, {@code &&}, {@code ||}, {@code !} 及括号；</li>
 *   <li>强制校验 <strong>AST 节点总数 {@code <= 32}</strong>，超限立即拒绝编译，彻底杜绝表达式注入与复杂度炸弹。</li>
 * </ul>
 */
@Singleton
public final class SafeAbacConditionEvaluator {

    public static final int MAX_AST_NODES = 32;
    public static final int MAX_EXPRESSION_LENGTH = 1024;
    private static final Set<String> ALLOWED_NAMESPACES = Set.of("sub", "res", "env");

    /**
     * 求值上下文：提供 {@code sub}、{@code res}、{@code env} 三大只读属性映射。
     */
    public record EvaluationContext(
            Map<String, Object> sub,
            Map<String, Object> res,
            Map<String, Object> env) {

        public EvaluationContext {
            sub = sub == null ? Collections.emptyMap() : sub;
            res = res == null ? Collections.emptyMap() : res;
            env = env == null ? Collections.emptyMap() : env;
        }

        public Object resolve(String namespace, List<String> path) {
            Map<String, Object> root = switch (namespace) {
                case "sub" -> sub;
                case "res" -> res;
                case "env" -> env;
                default -> null;
            };
            if (root == null || path.isEmpty()) {
                return null;
            }
            Object current = root;
            for (String segment : path) {
                if (!(current instanceof Map<?, ?> map)) {
                    return null;
                }
                current = map.get(segment);
                if (current == null) {
                    return null;
                }
            }
            return current;
        }
    }

    /**
     * 预编译不可变 AST 表达式（热路径可直接求值，零重复解析开销）。
     */
    public static final class CompiledExpression {
        private final AstNode root;
        private final int nodeCount;

        private CompiledExpression(AstNode root, int nodeCount) {
            this.root = root;
            this.nodeCount = nodeCount;
        }

        public boolean evaluate(EvaluationContext context) {
            Object value = root.eval(Objects.requireNonNull(context, "context"));
            return toBoolean(value);
        }

        public int getNodeCount() {
            return nodeCount;
        }
    }

    public CompiledExpression compile(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new AbacExpressionException("ABAC expression must not be blank");
        }
        if (expression.length() > MAX_EXPRESSION_LENGTH) {
            throw new AbacExpressionException(
                    "ABAC expression length exceeds limit (" + MAX_EXPRESSION_LENGTH + "): " + expression.length());
        }
        List<Token> tokens = tokenize(expression);
        Parser parser = new Parser(tokens);
        AstNode root = parser.parseExpression();
        return new CompiledExpression(root, parser.nodeCount);
    }

    public boolean evaluate(String expression, EvaluationContext context) {
        if (expression == null || expression.isBlank()) {
            return true;
        }
        return compile(expression).evaluate(context);
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        return false;
    }

    static boolean valuesEqual(Object left, Object right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        if (left instanceof Number ln && right instanceof Number rn) {
            if (isIntegral(ln) && isIntegral(rn)) {
                return ln.longValue() == rn.longValue();
            }
            return Double.compare(ln.doubleValue(), rn.doubleValue()) == 0;
        }
        return left.equals(right);
    }

    private static int compareValues(Object left, Object right) {
        if (left instanceof Number ln && right instanceof Number rn) {
            if (isIntegral(ln) && isIntegral(rn)) {
                return Long.compare(ln.longValue(), rn.longValue());
            }
            return Double.compare(ln.doubleValue(), rn.doubleValue());
        }
        if (left instanceof String ls && right instanceof String rs) {
            return ls.compareTo(rs);
        }
        throw new ClassCastException("Incomparable operands");
    }

    private static boolean isIntegral(Number n) {
        return n instanceof Long || n instanceof Integer || n instanceof Short || n instanceof Byte;
    }

    private static boolean checkIn(Object needle, Object haystack) {
        if (!(haystack instanceof Collection<?> col)) {
            return false;
        }
        for (Object item : col) {
            if (valuesEqual(needle, item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean checkContains(Object container, Object element) {
        if (container instanceof Collection<?> col) {
            for (Object item : col) {
                if (valuesEqual(item, element)) {
                    return true;
                }
            }
            return false;
        }
        if (container instanceof String str && element instanceof String sub) {
            return str.contains(sub);
        }
        return false;
    }

    // ==================== AST 节点定义 ====================

    private interface AstNode {
        Object eval(EvaluationContext ctx);
    }

    private record LiteralNode(Object value) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            return value;
        }
    }

    private record ListNode(List<AstNode> elements) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            List<Object> values = new ArrayList<>(elements.size());
            for (AstNode elem : elements) {
                values.add(elem.eval(ctx));
            }
            return values;
        }
    }

    private record AttrRefNode(String namespace, List<String> path) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            return ctx.resolve(namespace, path);
        }
    }

    private record NotNode(AstNode operand) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            return !toBoolean(operand.eval(ctx));
        }
    }

    private record LogicalNode(String op, AstNode left, AstNode right) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            boolean l = toBoolean(left.eval(ctx));
            if ("&&".equals(op)) {
                return l && toBoolean(right.eval(ctx));
            }
            return l || toBoolean(right.eval(ctx));
        }
    }

    private record BinaryPredNode(String op, AstNode left, AstNode right) implements AstNode {
        @Override
        public Object eval(EvaluationContext ctx) {
            Object lv = left.eval(ctx);
            Object rv = right.eval(ctx);
            return switch (op) {
                case "==" -> valuesEqual(lv, rv);
                case "!=" -> !valuesEqual(lv, rv);
                case ">", ">=", "<", "<=" -> {
                    if (lv == null || rv == null) {
                        yield false;
                    }
                    try {
                        int cmp = compareValues(lv, rv);
                        yield switch (op) {
                            case ">" -> cmp > 0;
                            case ">=" -> cmp >= 0;
                            case "<" -> cmp < 0;
                            case "<=" -> cmp <= 0;
                            default -> false;
                        };
                    } catch (ClassCastException ignored) {
                        yield false;
                    }
                }
                case "in" -> checkIn(lv, rv);
                case "not in" -> !checkIn(lv, rv);
                case "contains" -> checkContains(lv, rv);
                default -> false;
            };
        }
    }

    // ==================== 词法分析器 ====================

    private enum TokenType {
        IDENT,
        STRING,
        NUMBER,
        DOT,
        COMMA,
        LPAREN,
        RPAREN,
        LBRACKET,
        RBRACKET,
        AND,
        OR,
        NOT,
        EQ,
        NEQ,
        GT,
        GTE,
        LT,
        LTE,
        EOF
    }

    private record Token(TokenType type, String text, Object literal, int pos) {
    }

    private static List<Token> tokenize(String src) {
        List<Token> tokens = new ArrayList<>();
        int n = src.length();
        int i = 0;
        while (i < n) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            switch (c) {
                case '.' -> {
                    tokens.add(new Token(TokenType.DOT, ".", null, i++));
                    continue;
                }
                case ',' -> {
                    tokens.add(new Token(TokenType.COMMA, ",", null, i++));
                    continue;
                }
                case '(' -> {
                    tokens.add(new Token(TokenType.LPAREN, "(", null, i++));
                    continue;
                }
                case ')' -> {
                    tokens.add(new Token(TokenType.RPAREN, ")", null, i++));
                    continue;
                }
                case '[' -> {
                    tokens.add(new Token(TokenType.LBRACKET, "[", null, i++));
                    continue;
                }
                case ']' -> {
                    tokens.add(new Token(TokenType.RBRACKET, "]", null, i++));
                    continue;
                }
                case '&' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '&') {
                        tokens.add(new Token(TokenType.AND, "&&", null, i));
                        i += 2;
                        continue;
                    }
                    throw new AbacExpressionException("Unexpected '&' at position " + i);
                }
                case '|' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '|') {
                        tokens.add(new Token(TokenType.OR, "||", null, i));
                        i += 2;
                        continue;
                    }
                    throw new AbacExpressionException("Unexpected '|' at position " + i);
                }
                case '=' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '=') {
                        tokens.add(new Token(TokenType.EQ, "==", null, i));
                        i += 2;
                        continue;
                    }
                    throw new AbacExpressionException("Single '=' is not allowed at position " + i);
                }
                case '!' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '=') {
                        tokens.add(new Token(TokenType.NEQ, "!=", null, i));
                        i += 2;
                    } else {
                        tokens.add(new Token(TokenType.NOT, "!", null, i++));
                    }
                    continue;
                }
                case '>' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '=') {
                        tokens.add(new Token(TokenType.GTE, ">=", null, i));
                        i += 2;
                    } else {
                        tokens.add(new Token(TokenType.GT, ">", null, i++));
                    }
                    continue;
                }
                case '<' -> {
                    if (i + 1 < n && src.charAt(i + 1) == '=') {
                        tokens.add(new Token(TokenType.LTE, "<=", null, i));
                        i += 2;
                    } else {
                        tokens.add(new Token(TokenType.LT, "<", null, i++));
                    }
                    continue;
                }
                case '\'', '"' -> {
                    char quote = c;
                    int start = i++;
                    StringBuilder sb = new StringBuilder();
                    boolean closed = false;
                    while (i < n) {
                        char ch = src.charAt(i++);
                        if (ch == '\\') {
                            if (i >= n) {
                                throw new AbacExpressionException("Unterminated escape in string at " + start);
                            }
                            char esc = src.charAt(i++);
                            switch (esc) {
                                case 'n' -> sb.append('\n');
                                case 'r' -> sb.append('\r');
                                case 't' -> sb.append('\t');
                                case '\\', '\'', '"' -> sb.append(esc);
                                default -> sb.append(esc);
                            }
                        } else if (ch == quote) {
                            closed = true;
                            break;
                        } else {
                            sb.append(ch);
                        }
                    }
                    if (!closed) {
                        throw new AbacExpressionException("Unterminated string literal at position " + start);
                    }
                    String str = sb.toString();
                    tokens.add(new Token(TokenType.STRING, str, str, start));
                    continue;
                }
                default -> {
                    // fall through to number / identifier
                }
            }

            if (Character.isDigit(c) || (c == '-' && i + 1 < n && Character.isDigit(src.charAt(i + 1)))) {
                int start = i;
                if (c == '-') {
                    i++;
                }
                boolean isDecimal = false;
                while (i < n) {
                    char d = src.charAt(i);
                    if (Character.isDigit(d)) {
                        i++;
                    } else if (d == '.' && !isDecimal && i + 1 < n && Character.isDigit(src.charAt(i + 1))) {
                        isDecimal = true;
                        i++;
                    } else {
                        break;
                    }
                }
                String rawNum = src.substring(start, i);
                try {
                    Number parsed = isDecimal ? Double.valueOf(rawNum) : Long.valueOf(rawNum);
                    tokens.add(new Token(TokenType.NUMBER, rawNum, parsed, start));
                } catch (NumberFormatException e) {
                    throw new AbacExpressionException("Invalid numeric literal '" + rawNum + "' at " + start);
                }
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int start = i++;
                while (i < n) {
                    char idc = src.charAt(i);
                    if (Character.isLetterOrDigit(idc) || idc == '_' || idc == '-') {
                        i++;
                    } else {
                        break;
                    }
                }
                String ident = src.substring(start, i);
                tokens.add(new Token(TokenType.IDENT, ident, null, start));
                continue;
            }

            throw new AbacExpressionException("Illegal character '" + c + "' at position " + i);
        }
        tokens.add(new Token(TokenType.EOF, "", null, n));
        return tokens;
    }

    // ==================== 递归下降语法分析器（带 <= 32 节点强制熔断） ====================

    private static final class Parser {
        private final List<Token> tokens;
        private int pos = 0;
        private int nodeCount = 0;
        private int parenDepth = 0;

        private Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        private <T extends AstNode> T registerNode(T node) {
            nodeCount++;
            if (nodeCount > MAX_AST_NODES) {
                throw new AbacExpressionException(
                        "ABAC expression exceeds max AST node count (" + MAX_AST_NODES + "): " + nodeCount);
            }
            return node;
        }

        private AstNode parseExpression() {
            AstNode expr = parseOr();
            Token end = peek();
            if (end.type != TokenType.EOF) {
                throw new AbacExpressionException(
                        "Unexpected trailing token '" + end.text + "' at position " + end.pos);
            }
            return expr;
        }

        private AstNode parseOr() {
            AstNode left = parseAnd();
            while (match(TokenType.OR)) {
                AstNode right = parseAnd();
                left = registerNode(new LogicalNode("||", left, right));
            }
            return left;
        }

        private AstNode parseAnd() {
            AstNode left = parseNot();
            while (match(TokenType.AND)) {
                AstNode right = parseNot();
                left = registerNode(new LogicalNode("&&", left, right));
            }
            return left;
        }

        private AstNode parseNot() {
            if (match(TokenType.NOT)) {
                AstNode target = parseNot();
                return registerNode(new NotNode(target));
            }
            return parseComparison();
        }

        private AstNode parseComparison() {
            AstNode left = parseAtom();
            Token next = peek();
            switch (next.type) {
                case EQ, NEQ, GT, GTE, LT, LTE -> {
                    advance();
                    AstNode right = parseAtom();
                    return registerNode(new BinaryPredNode(next.text, left, right));
                }
                case IDENT -> {
                    if ("in".equals(next.text)) {
                        advance();
                        AstNode right = parseAtom();
                        return registerNode(new BinaryPredNode("in", left, right));
                    }
                    if ("not".equals(next.text) && peekNext().type == TokenType.IDENT && "in".equals(peekNext().text)) {
                        advance();
                        advance();
                        AstNode right = parseAtom();
                        return registerNode(new BinaryPredNode("not in", left, right));
                    }
                    if ("contains".equals(next.text)) {
                        advance();
                        AstNode right = parseAtom();
                        return registerNode(new BinaryPredNode("contains", left, right));
                    }
                    return left;
                }
                default -> {
                    return left;
                }
            }
        }

        private AstNode parseAtom() {
            Token tok = peek();
            if (match(TokenType.LPAREN)) {
                if (++parenDepth > MAX_AST_NODES) {
                    throw new AbacExpressionException(
                            "ABAC expression exceeds max parenthesis nesting depth (" + MAX_AST_NODES + "): "
                                    + parenDepth);
                }
                try {
                    AstNode inner = parseOr();
                    expect(TokenType.RPAREN, "Expected ')'");
                    return inner;
                } finally {
                    parenDepth--;
                }
            }
            if (match(TokenType.LBRACKET)) {
                if (++parenDepth > MAX_AST_NODES) {
                    throw new AbacExpressionException(
                            "ABAC expression exceeds max bracket nesting depth (" + MAX_AST_NODES + "): "
                                    + parenDepth);
                }
                try {
                    List<AstNode> elements = new ArrayList<>();
                    if (!check(TokenType.RBRACKET)) {
                        do {
                            elements.add(parseAtom());
                        } while (match(TokenType.COMMA));
                    }
                    expect(TokenType.RBRACKET, "Expected ']'");
                    return registerNode(new ListNode(List.copyOf(elements)));
                } finally {
                    parenDepth--;
                }
            }
            if (match(TokenType.STRING) || match(TokenType.NUMBER)) {
                return registerNode(new LiteralNode(tok.literal));
            }
            if (match(TokenType.IDENT)) {
                if ("true".equals(tok.text)) {
                    return registerNode(new LiteralNode(Boolean.TRUE));
                }
                if ("false".equals(tok.text)) {
                    return registerNode(new LiteralNode(Boolean.FALSE));
                }
                if ("null".equals(tok.text)) {
                    return registerNode(new LiteralNode(null));
                }
                // 严禁任何函数/方法调用如 foo(...)
                if (check(TokenType.LPAREN)) {
                    throw new AbacExpressionException(
                            "Function/method invocation is strictly forbidden in ABAC: '" + tok.text + "('");
                }
                if (!ALLOWED_NAMESPACES.contains(tok.text)) {
                    throw new AbacExpressionException(
                            "Disallowed ABAC namespace '" + tok.text + "' (only sub, res, env permitted)");
                }
                expect(TokenType.DOT, "Expected '.' after namespace '" + tok.text + "'");
                List<String> path = new ArrayList<>(2);
                do {
                    Token seg = expect(TokenType.IDENT, "Expected attribute identifier after '.'");
                    if (check(TokenType.LPAREN)) {
                        throw new AbacExpressionException(
                                "Method invocation is strictly forbidden in ABAC: '" + seg.text + "('");
                    }
                    path.add(seg.text);
                } while (match(TokenType.DOT));
                return registerNode(new AttrRefNode(tok.text, List.copyOf(path)));
            }
            throw new AbacExpressionException(
                    "Unexpected token '" + tok.text + "' at position " + tok.pos);
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token peekNext() {
            return pos + 1 < tokens.size() ? tokens.get(pos + 1) : tokens.get(tokens.size() - 1);
        }

        private Token advance() {
            Token t = tokens.get(pos);
            if (t.type != TokenType.EOF) {
                pos++;
            }
            return t;
        }

        private boolean check(TokenType type) {
            return peek().type == type;
        }

        private boolean match(TokenType type) {
            if (check(type)) {
                advance();
                return true;
            }
            return false;
        }

        private Token expect(TokenType type, String message) {
            if (check(type)) {
                return advance();
            }
            Token actual = peek();
            throw new AbacExpressionException(message + ", got '" + actual.text + "' at " + actual.pos);
        }
    }
}
