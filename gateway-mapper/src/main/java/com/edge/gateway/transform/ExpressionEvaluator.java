package com.edge.gateway.transform;

import java.util.Map;

/**
 * Interface for evaluating expressions and conditions in field mappings.
 */
public interface ExpressionEvaluator {
    /**
     * Evaluates the given expression with the provided variables.
     *
     * @param expression The expression to evaluate.
     * @param variables The variables for the evaluation.
     * @return The result of the evaluation.
     */
    Object evaluate(String expression, Map<String, Object> variables);

    /**
     * Evaluates the given condition with the provided variables.
     *
     * @param expression The condition to evaluate.
     * @param variables The variables for the evaluation.
     * @return The result of the condition evaluation.
     */
    boolean evaluateCondition(String expression, Map<String, Object> variables);
}
