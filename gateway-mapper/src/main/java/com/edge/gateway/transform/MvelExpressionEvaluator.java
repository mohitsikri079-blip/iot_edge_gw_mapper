package com.edge.gateway.transform;

import org.mvel2.MVEL;

import java.io.Serializable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Expression evaluator using MVEL.
 */
public final class MvelExpressionEvaluator implements ExpressionEvaluator {
    private final ConcurrentHashMap<String, Serializable> compiled = new ConcurrentHashMap<>();

    @Override
    public Object evaluate(String expression, Map<String, Object> variables) {
        if (expression == null || expression.isBlank()) {
            return variables.get("value");
        }
        Serializable compiledExpression = compiled.computeIfAbsent(expression, MVEL::compileExpression);
        return MVEL.executeExpression(compiledExpression, variables);
    }

    @Override
    public boolean evaluateCondition(String expression, Map<String, Object> variables) {
        if (expression == null || expression.isBlank()) {
            return true;
        }
        Object result = evaluate(expression, variables);
        return Boolean.TRUE.equals(result);
    }
}
