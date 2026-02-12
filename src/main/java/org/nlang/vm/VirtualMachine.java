package org.nlang.vm;

import org.nlang.err.Err;
import org.nlang.lexer.Token;
import org.nlang.parser.Environment;
import org.nlang.parser.FunctionDefinitionNode;
import org.nlang.parser.NObjectInstance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class VirtualMachine {

    public Object execute(BytecodeFunction function, Environment environment) {
        final List<Instruction> code = function.code;
        final List<Object> stack = new ArrayList<>(Math.max(16, code.size()));
        final Deque<Environment> envStack = new ArrayDeque<>();
        Environment currentEnv = environment;

        int ip = 0;
        while (ip < code.size()) {
            Instruction ins = code.get(ip);
            switch (ins.op) {
                case PUSH_CONST -> stack.add(ins.operand);
                case DEF_VAR -> {
                    Object value = pop(stack);
                    currentEnv.defineVariable((Token) ins.operand, value);
                }
                case SET_VAR -> {
                    Object value = pop(stack);
                    currentEnv.assignVariable((Token) ins.operand, value);
                }
                case GET_VAR -> stack.add(currentEnv.getVariable((Token) ins.operand));
                case POP -> {
                    pop(stack);
                }
                case BIN_OP -> {
                    Object right = pop(stack);
                    Object left = pop(stack);
                    Token operatorToken = (Token) ins.operand;
                    stack.add(applyBinary(operatorToken, left, right));
                }
                case UNARY_OP -> {
                    Object value = pop(stack);
                    Token operatorToken = (Token) ins.operand;
                    stack.add(applyUnary(operatorToken, value));
                }
                case PRINT -> {
                    int count = ins.intOperand;
                    Object[] values = new Object[count];
                    for (int i = count - 1; i >= 0; i--) {
                        values[i] = pop(stack);
                    }
                    for (Object v : values) {
                        printValue(v);
                    }
                    System.out.println();
                }
                case JUMP -> {
                    ip = ins.intOperand;
                    continue;
                }
                case JUMP_IF_FALSE -> {
                    Object cond = pop(stack);
                    boolean result = (boolean) cond;
                    if (!result) {
                        ip = ins.intOperand;
                        continue;
                    }
                }
                case PUSH_ENV -> {
                    envStack.push(currentEnv);
                    currentEnv = new Environment(currentEnv);
                }
                case POP_ENV -> {
                    if (!envStack.isEmpty()) {
                        currentEnv = envStack.pop();
                    }
                }
                case COERCE_ITERABLE -> {
                    Object value = pop(stack);
                    stack.add(coerceIterable(value, (Token) ins.operand));
                }
                case GET_LENGTH -> {
                    Object value = pop(stack);
                    if (value instanceof String s) {
                        stack.add((double) s.length());
                    } else if (value instanceof List<?> list) {
                        stack.add((double) list.size());
                    } else {
                        stack.add(0.0);
                    }
                }
                case MAKE_LIST -> {
                    int count = ins.intOperand;
                    Object[] values = new Object[count];
                    for (int i = count - 1; i >= 0; i--) {
                        values[i] = pop(stack);
                    }
                    List<Object> list = new ArrayList<>(count);
                    for (Object v : values) {
                        list.add(v);
                    }
                    stack.add(list);
                }
                case MAKE_OBJECT -> {
                    int count = ins.intOperand;
                    Object[] keys = new Object[count];
                    Object[] values = new Object[count];
                    for (int i = count - 1; i >= 0; i--) {
                        values[i] = pop(stack);
                        keys[i] = pop(stack);
                    }
                    NObjectInstance instance = new NObjectInstance();
                    for (int i = 0; i < count; i++) {
                        instance.defineField(keys[i], values[i]);
                    }
                    stack.add(instance);
                }
                case GET_INDEX -> {
                    Object indexValue = pop(stack);
                    Object parent = pop(stack);
                    Token indexToken = (Token) ins.operand;
                    if (parent instanceof Iterable<?>) {
                        List<Object> list = (List<Object>) parent;
                        Double idx = (Double) indexValue;
                        stack.add(list.get(idx.intValue()));
                    } else if (parent instanceof NObjectInstance n) {
                        stack.add(n.getField(indexToken));
                    } else {
                        throw Err.err("[\"value\"] operation only supported for iterables and objects", indexToken);
                    }
                }
                case SET_INDEX -> {
                    Object value = pop(stack);
                    Object indexValue = pop(stack);
                    Object parent = pop(stack);
                    if (indexValue instanceof String key) {
                        if (parent instanceof NObjectInstance n) {
                            n.defineField(key, value);
                        }
                    } else if (indexValue instanceof Double idx) {
                        List<Object> list = (List<Object>) parent;
                        int requiredSize = idx.intValue();
                        while (list.size() <= requiredSize) {
                            list.add(null);
                        }
                        list.set(idx.intValue(), value);
                    }
                }
                case GET_FIELD -> {
                    Object parent = pop(stack);
                    Token name = (Token) ins.operand;
                    NObjectInstance n = (NObjectInstance) parent;
                    stack.add(n.getField(name));
                }
                case CALL_FUNCTION -> {
                    Token name = (Token) ins.operand;
                    int argCount = ins.intOperand;
                    List<Object> args = popArgs(stack, argCount);
                    Object fn = currentEnv.getFunctionObject(name);
                    stack.add(callFunction(fn, name, args, currentEnv));
                }
                case CALL_METHOD -> {
                    CallInfo call = (CallInfo) ins.operand;
                    List<Object> args = popArgs(stack, call.argCount());
                    Object receiver = pop(stack);
                    stack.add(callMethod(receiver, call, args, currentEnv));
                }
                case DEF_FUNC -> {
                    BytecodeFunction fn = (BytecodeFunction) ins.operand;
                    currentEnv.addFunction(fn.name, fn);
                }
                case RETURN -> {
                    Object value = stack.isEmpty() ? null : pop(stack);
                    return value;
                }
                case ASSERT_BOOL -> {
                    Object value = stack.isEmpty() ? null : stack.get(stack.size() - 1);
                    if (!(value instanceof Boolean)) {
                        throw Err.err("Assert only accepts expr which evaluates to boolean", (Token) ins.operand);
                    }
                }
                case ASSERT_FAIL -> {
                    Object message = pop(stack);
                    Token token = (Token) ins.operand;
                    if (message != null) {
                        throw Err.err(String.format("Assertion failed: %s", message), token);
                    }
                    throw Err.err("Assertion failed: ", token);
                }
            }
            ip++;
        }

        return null;
    }

    private static List<Object> popArgs(List<Object> stack, int argCount) {
        Object[] args = new Object[argCount];
        for (int i = argCount - 1; i >= 0; i--) {
            args[i] = pop(stack);
        }
        List<Object> result = new ArrayList<>(argCount);
        for (Object a : args) {
            result.add(a);
        }
        return result;
    }

    private static Object pop(List<Object> stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return stack.remove(stack.size() - 1);
    }

    private Object callFunction(Object fn, Token name, List<Object> args, Environment env) {
        if (fn instanceof BytecodeFunction bc) {
            if (args.size() != bc.parameters.size()) {
                throw Err.err("Argument count mismatch in function call: ", name);
            }
            Environment local = new Environment(env);
            for (int i = 0; i < bc.parameters.size(); i++) {
                var param = bc.parameters.get(i);
                if (param.isOut) {
                    Object arg = args.get(i);
                    if (!(arg instanceof OutArg outArg)) {
                        throw Err.err("out parameter requires identifier", name);
                    }
                    Environment targetEnv = env.resolveVariableEnv(outArg.token);
                    if (targetEnv == null) {
                        env.ensureLocalVariable(outArg.token);
                        targetEnv = env;
                    }
                    local.defineAlias(param.name, targetEnv, outArg.token);
                } else {
                    local.defineVariable(param.name, args.get(i));
                }
            }
            return execute(bc, local);
        }
        if (fn instanceof FunctionDefinitionNode def) {
            var result = def.call(args, env);
            return result == null ? null : result.result;
        }
        throw Err.err("function doesn't exist", name);
    }

    private static Object callMethod(Object receiver, CallInfo call, List<Object> args, Environment env) {
        Token name = call.name();
        if (receiver instanceof Iterable<?>) {
            List<Object> list = new ArrayList<>((List<Object>) receiver);
            String method = name.value;
            switch (method) {
                case "add" -> {
                    list.addAll(args);
                    assignResult(env, call.assignTarget(), list);
                    return new ArrayList<>(list);
                }
                case "remove" -> {
                    for (Object arg : args) {
                        list.remove(arg);
                    }
                    assignResult(env, call.assignTarget(), list);
                    return new ArrayList<>(list);
                }
                case "reverse" -> {
                    List<Object> reversed = new ArrayList<>(list);
                    reversed = reversed.reversed();
                    return reversed;
                }
                case "last" -> {
                    return list.getLast();
                }
                case "first" -> {
                    return list.getFirst();
                }
                default -> throw Err.err(String.format("%s is not a valid method on iterable", name.value), name);
            }
        }
        if (receiver instanceof String str) {
            List<String> chars = new ArrayList<>(str.length());
            for (int i = 0; i < str.length(); i++) {
                chars.add(String.valueOf(str.charAt(i)));
            }
            String method = name.value;
            switch (method) {
                case "add" -> {
                    for (Object arg : args) {
                        chars.add((String) arg);
                    }
                    String result = String.join("", chars);
                    assignResult(env, call.assignTarget(), result);
                    return result;
                }
                case "remove" -> {
                    for (Object arg : args) {
                        chars.remove(arg);
                    }
                    String result = String.join("", chars);
                    assignResult(env, call.assignTarget(), result);
                    return result;
                }
                case "reverse" -> {
                    List<String> reversed = new ArrayList<>(chars);
                    reversed = reversed.reversed();
                    return String.join("", reversed);
                }
                case "last" -> {
                    return chars.getLast();
                }
                case "first" -> {
                    return chars.getFirst();
                }
                default -> throw Err.err(String.format("%s is not a valid method on iterable", name.value), name);
            }
        }
        if (receiver instanceof NObjectInstance n) {
            return n.getField(name);
        }
        throw Err.err(String.format("Can not make array operation '%s'", name.value), name);
    }

    private static void assignResult(Environment env, Token assignTarget, Object value) {
        if (assignTarget == null) {
            return;
        }
        env.assignVariable(assignTarget, value);
    }

    private static Object applyUnary(Token operator, Object value) {
        return switch (operator.type) {
            case MINUS -> -(double) value;
            case NOT -> !(boolean) value;
            default -> throw Err.err("Token type is not suitable for unary", operator);
        };
    }

    private static Object applyBinary(Token operatorToken, Object leftVal, Object rightVal) {
        return switch (operatorToken.type) {
            case EQUAL -> leftVal.equals(rightVal);
            case NOT_EQUAL -> !leftVal.equals(rightVal);
            case AND -> (boolean) leftVal && (boolean) rightVal;
            case OR -> (boolean) leftVal || (boolean) rightVal;
            case PLUS -> (double) leftVal + (double) rightVal;
            case MINUS -> (double) leftVal - (double) rightVal;
            case MULTIPLY -> (double) leftVal * (double) rightVal;
            case DIVIDE -> (double) leftVal / (double) rightVal;
            case GREATER -> (double) leftVal > (double) rightVal;
            case SMALLER -> (double) leftVal < (double) rightVal;
            default -> throw Err.err("Unknown operator: " + operatorToken.value, operatorToken);
        };
    }

    private static List<Object> coerceIterable(Object value, Token token) {
        if (value instanceof String str) {
            List<Object> list = new ArrayList<>(str.length());
            for (int i = 0; i < str.length(); i++) {
                list.add(String.valueOf(str.charAt(i)));
            }
            return list;
        }
        if (value instanceof Iterable<?>) {
            return (List<Object>) value;
        }
        throw Err.err("variable " + token.value + " is not iterable.", token);
    }

    private static void printValue(Object result) {
        if (result instanceof NObjectInstance sp) {
            System.out.println(sp.formattedView(0));
            return;
        }
        if (result instanceof Double r) {
            if (r % 1 == 0) {
                System.out.print(r.intValue());
            } else {
                System.out.print(r);
            }
            return;
        }
        if (result instanceof List<?> array) {
            printList(array);
            return;
        }
        System.out.print(result);
    }

    private static void printList(List<?> array) {
        System.out.print("[");
        for (int i = 0; i < array.size(); i++) {
            printValue(array.get(i));
            if (i < array.size() - 1) {
                System.out.print(", ");
            }
        }
        System.out.print("]");
    }
}
