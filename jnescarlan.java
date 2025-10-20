// I declare, upon my honor, that I did this machine problem assignment by myself
// using online resources from the following ChatGPT, ClaudeAI, PDF from the class.
// Further, my solution is not a copy from the aforementioned sources.

import java.util.*;
import java.util.regex.*;

public class jnescarlan {

    private static boolean enableTrace = true;

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        // Read number of lines
        int n = Integer.parseInt(scanner.nextLine().trim());

        // Read all lines of code
        List<String> codeLines = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            codeLines.add(scanner.nextLine());
        }

        // Calculate time complexity with tracing
        ComplexityResult result = calculateTimeComplexity(codeLines);

        // Output result
        System.out.println("T(n) = " + result.toPolynomial());

        scanner.close();
    }

    /**
     * Public wrapper for complexity calculation. Handles top-level tracing.
     */
    public static ComplexityResult calculateTimeComplexity(List<String> codeLines) {
        if (enableTrace) {
            System.out.println("=== OPERATION TRACE ===\n");
        }

        ComplexityResult totalResult = calculateBlockComplexity(codeLines, null);

        if (enableTrace) {
            System.out.println("\n" + "=".repeat(50));
            System.out.println("TOTAL OPERATIONS: " + totalResult.toPolynomial());
            System.out.println("=".repeat(50));
        }

        return totalResult;
    }

    /**
     * Recursively calculates the complexity of a block of code.
     */
    private static ComplexityResult calculateBlockComplexity(List<String> codeLines, String outerLoopVar) {
        ComplexityResult totalResult = new ComplexityResult();
        int i = 0;
        while (i < codeLines.size()) {
            String line = codeLines.get(i).trim();

            if (isForLoop(line)) {
                LoopAnalysis loopAnalysis = analyzeLoop(codeLines, i, outerLoopVar);
                totalResult.add(loopAnalysis.result);
                if (enableTrace) {
                    printLoopTrace(loopAnalysis);
                }
                i = loopAnalysis.endIndex + 1;
            } else if (line.startsWith("if")) {
                IfElseAnalysis analysis = analyzeIfElseBlock(codeLines, i);
                totalResult.addConstant(analysis.cost);
                OperationCount opCount = new OperationCount();
                opCount.arithmetic = analysis.conditionOps.arithmetic;
                opCount.comparisons = analysis.conditionOps.comparisons;
                opCount.logical = analysis.conditionOps.logical;

                opCount.calculateTotal();
                if (enableTrace) {
                    System.out.println(formatTraceLine(line, opCount, 0));
                }
                i = analysis.endIndex + 1;
            } else {
                if (!line.startsWith("else") && !line.equals("}") && !line.equals("{")) {
                    OperationCount opCount = countOperationsInLine(line);
                    totalResult.addConstant(opCount.total);
                    if (enableTrace && opCount.total > 0) {
                        // For multi-statement lines, print the original line
                        System.out.println(formatTraceLine(line, opCount, 0));
                    }
                }
                i++;
            }
        }
        return totalResult;
    }


    private static IfElseAnalysis analyzeIfElseBlock(List<String> codeLines, int ifStartIndex) {
        String ifLine = codeLines.get(ifStartIndex);
        ExpressionCount conditionExprCount = countExpressionOperations(extractCondition(ifLine));
        int conditionOpsTotal = conditionExprCount.total();

        int ifBodyEnd = findEndOfBlock(codeLines, ifStartIndex);
        int ifBodyStart = ifStartIndex + 1;
        if (ifBodyStart < codeLines.size() && codeLines.get(ifBodyStart).trim().equals("{")) ifBodyStart++;

        ComplexityResult ifBodyComplexity = calculateBlockComplexity(codeLines.subList(ifBodyStart, ifBodyEnd + 1), null);
        int ifCost = ifBodyComplexity.constant;


        int elseCost = 0;
        int finalEndIndex = ifBodyEnd;

        int potentialElseIndex = ifBodyEnd + 1;
        if (potentialElseIndex < codeLines.size() && codeLines.get(potentialElseIndex).trim().startsWith("else")) {
            int elseBodyEnd = findEndOfBlock(codeLines, potentialElseIndex);
            int elseBodyStart = potentialElseIndex + 1;
            if (elseBodyStart < codeLines.size() && codeLines.get(elseBodyStart).trim().equals("{")) elseBodyStart++;

            ComplexityResult elseBodyComplexity = calculateBlockComplexity(codeLines.subList(elseBodyStart, elseBodyEnd + 1), null);
            elseCost = elseBodyComplexity.constant;

            finalEndIndex = elseBodyEnd;
        }

        int totalCost = conditionOpsTotal + Math.max(ifCost, elseCost);
        return new IfElseAnalysis(totalCost, finalEndIndex, conditionExprCount);
    }

    private static int findEndOfBlock(List<String> codeLines, int ownerIndex) {
        if(ownerIndex >= codeLines.size()) return ownerIndex;

        int searchStart = ownerIndex + 1;
        if (searchStart >= codeLines.size()) return ownerIndex;

        String ownerLine = codeLines.get(ownerIndex).trim();
        String nextLine = codeLines.get(searchStart).trim();

        // CASE 1: Block with braces
        if (ownerLine.endsWith("{") || nextLine.equals("{")) {
            int braceLevel = 1;
            int startIndexForScan = searchStart;

            if (nextLine.equals("{")) {
                startIndexForScan = searchStart + 1;
            }

            for (int i = startIndexForScan; i < codeLines.size(); i++) {
                String line = codeLines.get(i);
                braceLevel += countPattern(line, "\\{");
                braceLevel -= countPattern(line, "\\}");
                if (braceLevel == 0) {
                    return i;
                }
            }
            return codeLines.size() - 1; // Fallback
        }
        // CASE 2: Single-line statement that is a control structure
        else if (isForLoop(nextLine) || nextLine.startsWith("if")) {
            return findEndOfBlock(codeLines, searchStart);
        }
        // CASE 3: Simple single-line statement
        else {
            return searchStart;
        }
    }


    /**
     * Check if a line is a for loop
     */
    private static boolean isForLoop(String line) {
        return line.trim().matches("^for\\s*\\(.*");
    }

    /**
     * Analyze a complete for loop, including nested structures.
     */
    private static LoopAnalysis analyzeLoop(List<String> codeLines, int startIndex, String outerLoopVar) {
        LoopAnalysis analysis = new LoopAnalysis();
        analysis.startIndex = startIndex;
        String forLine = codeLines.get(startIndex).trim();

        // 1. Parse header to get overhead and loop bounds
        Pattern pattern = Pattern.compile("for\\s*\\((.*)\\)");
        Matcher matcher = pattern.matcher(forLine);

        if (matcher.find()) {
            String forHeader = matcher.group(1);
            String[] parts = forHeader.split(";");

            if (parts.length == 3) {
                analysis.initialization = parts[0].trim();
                analysis.initOps = countOperationsInLine(analysis.initialization).total;

                analysis.condition = parts[1].trim();
                analysis.condOps = countExpressionOperations(analysis.condition).total();

                analysis.increment = parts[2].trim();
                analysis.incOps = countIncrementOperations(analysis.increment).total;
                if (analysis.incOps == 0) { // Check for *=, /=
                    analysis.incOps += countPattern(analysis.increment, "[*/]=");
                }

                LoopBounds bounds = parseLoopBounds(analysis.initialization, analysis.condition, analysis.increment, outerLoopVar);
                analysis.type = bounds.type;
                analysis.variable = bounds.variable;
                analysis.iterations = bounds.constantIterations;
                analysis.logBase = bounds.logBase;
                analysis.isDependent = bounds.isDependent;
            }
        }

        // 2. Find loop body and recursively calculate its complexity
        analysis.endIndex = findEndOfBlock(codeLines, startIndex);
        int bodyStartIndex = startIndex + 1;
        int bodyEndIndex = analysis.endIndex;

        if (bodyStartIndex < codeLines.size() && codeLines.get(bodyStartIndex).trim().equals("{")) {
            bodyStartIndex++;
        }
        if (bodyEndIndex >=0 && bodyEndIndex < codeLines.size() && codeLines.get(bodyEndIndex).trim().equals("}")) {
            bodyEndIndex--;
        }

        List<String> bodyCode = new ArrayList<>();
        if (bodyStartIndex <= bodyEndIndex && bodyStartIndex < codeLines.size()) {
            bodyCode = codeLines.subList(bodyStartIndex, bodyEndIndex + 1);
        }

        // Use the actual loop counter variable (e.g., 'i' from 'i = 1') when
        // analyzing nested blocks so we can detect dependencies like 'j = i + 1'
        String currentLoopCounterVar = extractLoopCounterVariable(analysis.initialization);
        ComplexityResult bodyComplexity = calculateBlockComplexity(bodyCode, currentLoopCounterVar);

        // 3. Calculate total complexity for the entire loop
        analysis.result = new ComplexityResult();

        if (analysis.type == LoopType.LOGARITHMIC) {
            String loopVar = analysis.variable;
            int loopBase = analysis.logBase;
            // Overhead
            analysis.result.addConstant(analysis.initOps + analysis.condOps);
            analysis.result.addLog(loopVar, loopBase, analysis.condOps + analysis.incOps);
            // Body Promotion
            analysis.result.addLog(loopVar, loopBase, bodyComplexity.constant);
            bodyComplexity.linear.forEach((bodyVar, bodyCoeff) -> {
                analysis.result.addLinearLog(bodyVar, loopVar, loopBase, bodyCoeff);
            });
            bodyComplexity.log.forEach((key, bodyCoeff) -> {
                String[] keyParts = key.split(",");
                String bodyVar = keyParts[0];
                int bodyBase = Integer.parseInt(keyParts[1]);
                analysis.result.addLogLog(loopVar, loopBase, bodyVar, bodyBase, bodyCoeff);
            });

        } else if (analysis.type == LoopType.SQRT) {
            String loopVar = analysis.variable;
            analysis.result.addConstant(analysis.initOps + analysis.condOps);
            analysis.result.addSqrt(loopVar, analysis.condOps + analysis.incOps);

            analysis.result.addSqrt(loopVar, bodyComplexity.constant);
            bodyComplexity.sqrt.forEach((bodyVar, bodyCoeff) -> {
                if (loopVar.equals(bodyVar)) {
                    analysis.result.addLinear(loopVar, bodyCoeff);
                }
            });
            bodyComplexity.linear.forEach((bodyVar, bodyCoeff) -> {
                analysis.result.addLinearSqrt(bodyVar, loopVar, bodyCoeff);
            });
            bodyComplexity.quadratic.forEach((key, val) -> {});

        } else if (analysis.type == LoopType.LINEAR) {
            String loopVar = analysis.variable;
            analysis.result.addConstant(analysis.initOps + analysis.condOps);
            analysis.result.addLinear(loopVar, analysis.condOps + analysis.incOps);

            analysis.result.addLinear(loopVar, bodyComplexity.constant);
            final int depSign = bodyComplexity.isDependent ? inferDependentLinearSign(bodyCode, currentLoopCounterVar) : 1;
            bodyComplexity.linear.forEach((bodyVar, bodyCoeff) -> {
                if(bodyComplexity.isDependent) {
                    analysis.result.addQuadratic(loopVar, bodyVar, bodyCoeff / 2);
                    analysis.result.addLinear(loopVar, depSign * (bodyCoeff / 2)); // N(N±1)/2 correction
                } else {
                    analysis.result.addQuadratic(loopVar, bodyVar, bodyCoeff);
                }
            });

        } else { // Constant-iteration loop
            int k = analysis.iterations;
            analysis.result.addConstant(analysis.initOps + (k + 1) * analysis.condOps + k * analysis.incOps);
            analysis.result.addConstant(k * bodyComplexity.constant);
            bodyComplexity.linear.forEach((var, val) -> analysis.result.addLinear(var, k * val));
            bodyComplexity.quadratic.forEach((key, val) -> analysis.result.addQuadraticTerm(key, k * val));
        }

        analysis.result.isDependent = analysis.isDependent;
        return analysis;
    }


    /**
     * Print trace for a loop's overhead. Body trace is handled by recursion.
     */
    private static void printLoopTrace(LoopAnalysis analysis) {
        String forHeader = String.format("for(%s; %s; %s)",
                analysis.initialization, analysis.condition, analysis.increment);

        String loopVarStr;
        String loopPlusOneStr;

        if (analysis.type == LoopType.LOGARITHMIC) {
            loopVarStr = "log(" + analysis.logBase + ") " + analysis.variable;
            loopPlusOneStr = "log(" + analysis.logBase + ") " + analysis.variable + "+1";
        } else if (analysis.type == LoopType.SQRT) {
            loopVarStr = "sqrt(" + analysis.variable + ")";
            loopPlusOneStr = "sqrt(" + analysis.variable + ")+1";
        } else if (analysis.type == LoopType.LINEAR) {
            loopVarStr = analysis.variable;
            loopPlusOneStr = analysis.variable + "+1";
        } else {
            loopVarStr = String.valueOf(analysis.iterations);
            loopPlusOneStr = String.valueOf(analysis.iterations + 1);
        }


        String loopOverheadStr = String.format("%d + (%s)*%d + %s*%d",
                analysis.initOps,
                loopPlusOneStr,
                analysis.condOps,
                loopVarStr,
                analysis.incOps);


        System.out.println(String.format("%-45s → %s",
                forHeader.length() > 40 ? forHeader.substring(0, 37) + "..." : forHeader,
                "Overhead: " + loopOverheadStr));
    }

    /**
     * Format a trace line
     */
    private static String formatTraceLine(String code, OperationCount opCount, int indent) {
        StringBuilder trace = new StringBuilder();

        trace.append("    ".repeat(indent));

        String formattedCode = code.trim();
        int maxLen = 40 - (indent * 4);
        if (formattedCode.length() > maxLen) {
            formattedCode = formattedCode.substring(0, maxLen - 3) + "...";
        }

        trace.append(String.format("%-" + (45 - indent * 4) + "s → ", formattedCode));

        List<String> parts = new ArrayList<>();
        if (opCount.assignments > 0) parts.add(opCount.assignments + " assignment" + (opCount.assignments > 1 ? "s" : ""));
        if (opCount.arithmetic > 0) parts.add(opCount.arithmetic + " arithmetic");
        if (opCount.comparisons > 0) parts.add(opCount.comparisons + " comparison" + (opCount.comparisons > 1 ? "s" : ""));
        if (opCount.logical > 0) parts.add(opCount.logical + " logical");
        if (opCount.io > 0) parts.add(opCount.io + " I/O");

        trace.append(String.join(" + ", parts));

        if (opCount.total > 0) {
            trace.append(" = " + opCount.total);
        }

        return trace.toString();
    }

    /**
     * Count increment operations (i++, ++i, i--, --i)
     */
    private static OperationCount countIncrementOperations(String expr) {
        OperationCount count = new OperationCount();
        expr = expr.trim();
        int incrementCount = 0;
        incrementCount += countPattern(expr, "\\+\\+");
        incrementCount += countPattern(expr, "--");

        if (incrementCount > 0) {
            count.assignments = incrementCount;
        }

        count.calculateTotal();
        return count;
    }

    /**
     * Count operations in a single line of code, handling multiple statements.
     */
    private static OperationCount countOperationsInLine(String line) {
        OperationCount totalCount = new OperationCount();
        line = line.trim();

        if (line.isEmpty() || line.equals("}") || line.equals("{") || line.startsWith("else")) {
            return totalCount;
        }

        String[] statements = line.split(";");

        for(String statement : statements) {
            statement = statement.trim();
            if(statement.isEmpty()) continue;

            OperationCount statementCount = new OperationCount();

            statementCount.io += countPattern(statement, "cin\\s*>>");

            if (statement.startsWith("cout")) {
                statementCount.io += 1;
                String[] coutParts = statement.split("<<");
                for (int j = 1; j < coutParts.length; j++) {
                    ExpressionCount exprCount = countExpressionOperations(coutParts[j]);
                    statementCount.arithmetic += exprCount.arithmetic;
                    statementCount.comparisons += exprCount.comparisons;
                    statementCount.logical += exprCount.logical;
                }
            } else if (statement.matches("^(int|float|double|long|short|char|bool|boolean)\\s+.*")) {
                statementCount.add(countDeclarationOperations(statement));
            } else if (statement.contains("=") && !statement.startsWith("if") && !statement.startsWith("for")) {
                statementCount.add(countAssignmentOperations(statement));
            } else if (statement.matches(".*[+\\-]{2}.*")) { // Handle standalone increments like a--;
                statementCount.add(countIncrementOperations(statement));
            }

            totalCount.add(statementCount);
        }


        totalCount.calculateTotal();
        return totalCount;
    }

    private static OperationCount countDeclarationOperations(String line) {
        OperationCount count = new OperationCount();
        line = line.replaceFirst("^(int|float|double|long|short|char|bool|boolean)\\s+", "");
        String[] variables = line.split(",");

        for (String var : variables) {
            var = var.trim().replace(";", "");
            if (var.contains("=")) {
                String[] parts = var.split("=", 2);
                String value = parts[1].trim();
                count.assignments += 1;
                ExpressionCount exprCount = countExpressionOperations(value);
                count.arithmetic += exprCount.arithmetic;
                count.comparisons += exprCount.comparisons;
                count.logical += exprCount.logical;
            }
        }
        return count;
    }

    private static OperationCount countAssignmentOperations(String line) {
        OperationCount count = new OperationCount();
        line = line.replace(";", "").trim();

        if (line.contains("+=") || line.contains("-=") ||
                line.contains("*=") || line.contains("/=")) {
            count.assignments += 1;
            return count;
        }

        String[] parts = line.split("=");
        if (parts.length > 1) {
            count.assignments += parts.length - 1;
            String expression = parts[parts.length - 1].trim();
            ExpressionCount exprCount = countExpressionOperations(expression);
            count.arithmetic += exprCount.arithmetic;
            count.comparisons += exprCount.comparisons;
            count.logical += exprCount.logical;
        }
        return count;
    }

    private static ExpressionCount countExpressionOperations(String expr) {
        ExpressionCount count = new ExpressionCount();
        count.arithmetic += countArithmeticOperators(expr);
        count.comparisons += countPattern(expr, "==");
        count.comparisons += countPattern(expr, "!=");
        count.comparisons += countPattern(expr, "<=");
        count.comparisons += countPattern(expr, ">=");
        count.comparisons += countPattern(expr, "<(?![=<])");
        count.comparisons += countPattern(expr, ">(?![=>])");
        count.logical += countPattern(expr, "&&");
        count.logical += countPattern(expr, "\\|\\|");
        return count;
    }

    private static int countArithmeticOperators(String expr) {
        int count = 0;
        expr = expr.replaceAll("\"(.*?)\"", "");
        for (int i = 0; i < expr.length(); i++) {
            char ch = expr.charAt(i);
            if (ch == '+' || ch == '*' || ch == '/' || ch == '%') {
                if (i + 1 < expr.length() && expr.charAt(i + 1) == ch) {
                    count++;
                    i++;
                    continue;
                }
                count++;
            } else if (ch == '-') {
                if (i + 1 < expr.length() && expr.charAt(i + 1) == ch) {
                    count++;
                    i++;
                    continue;
                }
                if (i > 0) {
                    char prev = expr.charAt(i - 1);
                    if (Character.isLetterOrDigit(prev) || prev == ')' || Character.isWhitespace(prev)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static String extractCondition(String line) {
        Pattern pattern = Pattern.compile("(if|for)\\s*\\((.*)\\)");
        Matcher matcher = pattern.matcher(line);
        if (matcher.find()) return matcher.group(2);
        return "";
    }

    private static String extractLoopCounterVariable(String initialization) {
        if (initialization == null) return null;
        String init = initialization.trim();
        if (init.isEmpty()) return null;
        Pattern p = Pattern.compile("^(?:[a-zA-Z_][\\w]*\\s+)?([a-zA-Z_][\\w]*)\\s*=");
        Matcher m = p.matcher(init);
        if (m.find()) return m.group(1);
        return null;
    }

    private static int inferDependentLinearSign(List<String> bodyCode, String outerLoopVar) {
        if (outerLoopVar == null) return 1;
        for (String raw : bodyCode) {
            String line = raw.trim();
            if (!isForLoop(line)) continue;
            Matcher m = Pattern.compile("for\\s*\\(([^;]*);").matcher(line);
            if (!m.find()) continue;
            String init = m.group(1).trim();
            int eqPos = init.indexOf('=');
            if (eqPos < 0) continue;
            String rhs = init.substring(eqPos + 1).trim();
            if (rhs.matches("\\b" + Pattern.quote(outerLoopVar) + "\\b")) return 1; // j = i
            Pattern plusOne = Pattern.compile("\\b" + Pattern.quote(outerLoopVar) + "\\s*\\+\\s*1\\b");
            if (plusOne.matcher(rhs).find()) return -1; // j = i + 1
        }
        return 1;
    }

    private static int countPattern(String str, String regex) {
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(str);
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    private static LoopBounds parseLoopBounds(String init, String condition, String increment, String outerLoopVar) {
        boolean isDependent = false;
        if(outerLoopVar != null) {
            Pattern p = Pattern.compile("\\b" + outerLoopVar + "\\b");
            if(p.matcher(init).find()){
                isDependent = true;
            }
        }

        // Check for logarithmic pattern, e.g., i *= 2, i /= 3
        Pattern logPattern = Pattern.compile("(\\w+)\\s*([*/])=\\s*(\\d+)");
        Matcher logMatcher = logPattern.matcher(increment);
        if (logMatcher.find()) {
            int base = Integer.parseInt(logMatcher.group(3));
            Pattern p = Pattern.compile("[a-zA-Z]+");
            Matcher m = p.matcher(condition);
            List<String> vars = new ArrayList<>();
            while (m.find()) vars.add(m.group());
            if (vars.size() > 1) {
                return new LoopBounds(LoopType.LOGARITHMIC, vars.get(1), 0, base, isDependent);
            }
        }

        // Check for sqrt pattern, e.g., i*i <= n
        Pattern sqrtPattern = Pattern.compile("(\\w+)\\s*\\*\\s*\\1\\s*<(=?)\\s*(\\w+)");
        Matcher sqrtMatcher = sqrtPattern.matcher(condition);
        if (sqrtMatcher.find()) {
            String boundVar = sqrtMatcher.group(3);
            if (!boundVar.matches("\\d+")) {
                return new LoopBounds(LoopType.SQRT, boundVar, 0, -1, isDependent);
            }
        }

        // Default to linear or constant
        Pattern p = Pattern.compile("[a-zA-Z]+");
        Matcher m = p.matcher(condition);
        List<String> vars = new ArrayList<>();
        while (m.find()) vars.add(m.group());

        if (vars.size() > 1) {
            String loopVar = vars.get(0);
            String boundVar = vars.get(vars.size() - 1);
            if(loopVar.equals(boundVar)) { // Case like i < n + i
                boundVar = vars.get(vars.size() - 2);
            }
            return new LoopBounds(LoopType.LINEAR, boundVar, 0, -1, isDependent);
        }

        Pattern digitPattern = Pattern.compile("\\d+");
        Matcher digitMatcher = digitPattern.matcher(condition);
        int limit = 0;
        while (digitMatcher.find()) {
            limit = Integer.parseInt(digitMatcher.group(0));
        }
        return new LoopBounds(LoopType.CONSTANT, null, limit, -1, isDependent);
    }

    // Helper classes
    enum LoopType { CONSTANT, LINEAR, SQRT, LOGARITHMIC }

    static class IfElseAnalysis {
        int cost, endIndex;
        ExpressionCount conditionOps;
        IfElseAnalysis(int cost, int endIndex, ExpressionCount conditionOps) {
            this.cost = cost; this.endIndex = endIndex; this.conditionOps = conditionOps;
        }
    }

    static class LoopBounds {
        final LoopType type;
        final String variable;
        final int constantIterations;
        final int logBase;
        final boolean isDependent;

        LoopBounds(LoopType type, String variable, int iterations, int logBase, boolean isDependent) {
            this.type = type;
            this.variable = variable;
            this.constantIterations = iterations;
            this.logBase = logBase;
            this.isDependent = isDependent;
        }
    }

    static class ComplexityResult {
        int constant = 0;
        boolean isDependent = false;
        Map<String, Integer> linear = new HashMap<>();
        Map<String, Integer> quadratic = new HashMap<>();
        Map<String, Integer> sqrt = new HashMap<>();
        Map<String, Integer> log = new HashMap<>(); // Key: "var,base"
        Map<String, Integer> logLog = new HashMap<>(); // Key: "var1,base1,var2,base2"
        Map<String, Integer> linearLog = new HashMap<>();
        Map<String, Integer> linearSqrt = new HashMap<>();

        void addConstant(int ops) { constant += ops; }
        void addLinear(String var, int ops) { linear.put(var, linear.getOrDefault(var, 0) + ops); }
        void addSqrt(String var, int ops) { sqrt.put(var, sqrt.getOrDefault(var, 0) + ops); }
        void addLog(String var, int base, int ops) {
            String key = var + "," + base;
            log.put(key, log.getOrDefault(key, 0) + ops);
        }
        void addLogLog(String var1, int base1, String var2, int base2, int ops) {
            String key;
            if (var1.compareTo(var2) < 0) {
                key = var1 + "," + base1 + "," + var2 + "," + base2;
            } else {
                key = var2 + "," + base2 + "," + var1 + "," + base1;
            }
            logLog.put(key, logLog.getOrDefault(key, 0) + ops);
        }

        void addLinearLog(String linearVar, String logVar, int logBase, int ops) {
            String key = linearVar + "," + logVar + "," + logBase;
            linearLog.put(key, linearLog.getOrDefault(key, 0) + ops);
        }

        void addLinearSqrt(String linearVar, String sqrtVar, int ops) {
            String key = linearVar + "," + sqrtVar;
            linearSqrt.put(key, linearSqrt.getOrDefault(key, 0) + ops);
        }

        void addQuadraticTerm(String key, int ops) { quadratic.put(key, quadratic.getOrDefault(key, 0) + ops); }
        void addQuadratic(String var1, String var2, int ops) {
            String[] vars = {var1, var2};
            Arrays.sort(vars);
            String key = vars[0] + vars[1];
            addQuadraticTerm(key, ops);
        }

        void add(ComplexityResult other) {
            this.isDependent = this.isDependent || other.isDependent;
            this.constant += other.constant;
            other.linear.forEach(this::addLinear);
            other.quadratic.forEach(this::addQuadraticTerm);
            other.sqrt.forEach(this::addSqrt);
            other.log.forEach((key, val) -> {
                String[] parts = key.split(",");
                addLog(parts[0], Integer.parseInt(parts[1]), val);
            });
            other.logLog.forEach((key, val) -> {
                String[] parts = key.split(",");
                addLogLog(parts[0], Integer.parseInt(parts[1]), parts[2], Integer.parseInt(parts[3]), val);
            });
            other.linearLog.forEach((key, val) -> {
                String[] parts = key.split(",");
                addLinearLog(parts[0], parts[1], Integer.parseInt(parts[2]), val);
            });
            other.linearSqrt.forEach((key, val) -> {
                String[] parts = key.split(",");
                addLinearSqrt(parts[0], parts[1], val);
            });
        }

        String toPolynomial() {
            List<String> parts = new ArrayList<>();
            // Order is important for matching expected output
            List<String> quadKeys = new ArrayList<>(quadratic.keySet());
            Collections.sort(quadKeys);
            for (String key : quadKeys) {
                if (quadratic.get(key) == 0) continue;
                String term = key.length() > 1 && key.charAt(0) == key.charAt(1) ? key.charAt(0) + "^2" : key;
                parts.add(quadratic.get(key) + term);
            }

            List<String> logLogKeys = new ArrayList<>(logLog.keySet());
            Collections.sort(logLogKeys);
            for(String key : logLogKeys) {
                if (logLog.get(key) == 0) continue;
                String[] p = key.split(",");
                if (p[0].equals(p[2]) && p[1].equals(p[3])) {
                    parts.add(logLog.get(key) + " log(" + p[1] + ")^2 " + p[0]);
                } else {
                    parts.add(logLog.get(key) + " log(" + p[1] + ") " + p[0] + " log(" + p[3] + ") " + p[2]);
                }
            }

            List<String> linearLogKeys = new ArrayList<>(linearLog.keySet());
            Collections.sort(linearLogKeys);
            for (String key : linearLogKeys) {
                if (linearLog.get(key) == 0) continue;
                String[] p = key.split(",");
                parts.add(linearLog.get(key) + p[0] + " log(" + p[2] + ") " + p[1]);
            }

            List<String> linearSqrtKeys = new ArrayList<>(linearSqrt.keySet());
            Collections.sort(linearSqrtKeys);
            for (String key : linearSqrtKeys) {
                if (linearSqrt.get(key) == 0) continue;
                String[] p = key.split(",");
                parts.add(linearSqrt.get(key) + p[0] + " sqrt(" + p[1] + ")");
            }

            List<String> linKeys = new ArrayList<>(linear.keySet());
            Collections.sort(linKeys);
            for (String var : linKeys) {
                if (linear.get(var) == 0) continue;
                parts.add(linear.get(var) + var);
            }

            List<String> logKeys = new ArrayList<>(log.keySet());
            Collections.sort(logKeys);
            for(String key : logKeys) {
                if (log.get(key) == 0) continue;
                String[] p = key.split(",");
                parts.add(log.get(key) + " log(" + p[1] + ") " + p[0]);
            }

            List<String> sqrtKeys = new ArrayList<>(sqrt.keySet());
            Collections.sort(sqrtKeys);
            for (String var : sqrtKeys) {
                if (sqrt.get(var) == 0) continue;
                parts.add(sqrt.get(var) + " sqrt(" + var + ")");
            }

            if (constant != 0 || parts.isEmpty()) {
                parts.add(String.valueOf(constant));
            } else if(parts.isEmpty() && constant == 0) {
                return "0";
            }


            return String.join(" + ", parts);
        }
    }

    static class LoopAnalysis {
        int startIndex, endIndex, initOps, condOps, incOps, iterations, logBase;
        String initialization = "", condition = "", increment = "";
        ComplexityResult result = new ComplexityResult();
        String variable = null;
        LoopType type;
        boolean isDependent;
    }

    static class OperationCount {
        int assignments=0, arithmetic=0, comparisons=0, logical=0, io=0, total=0;
        void add(OperationCount other) {
            this.assignments += other.assignments; this.arithmetic += other.arithmetic;
            this.comparisons += other.comparisons; this.logical += other.logical; this.io += other.io;
        }
        void calculateTotal() { total = assignments + arithmetic + comparisons + logical + io; }
    }

    static class ExpressionCount {
        int arithmetic = 0, comparisons = 0, logical = 0;
        int total() { return arithmetic + comparisons + logical; }
    }
}

