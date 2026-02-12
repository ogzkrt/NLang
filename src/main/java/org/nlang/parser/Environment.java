package org.nlang.parser;

import org.nlang.err.Err;
import org.nlang.lexer.Token;
import org.nlang.parser.builtins.LengthFunction;
import org.nlang.parser.builtins.TimeFunction;

import java.util.HashMap;
import java.util.Map;

public class Environment {
    private final Map<String, Object> variables = new HashMap<>();
    private final Map<String, Object> functions = new HashMap<>();
    private final Environment parent;

    public Environment() {
        this(null);

        addFunction(new TimeFunction().getnLangFunction());
        addFunction(new LengthFunction().getnLangFunction());
    }

    public Environment(final Environment parent) {
        this.parent = parent;
    }

    public Object getVariable(final Token token) {

        if (variables.containsKey(token.value)) {
            Object value = variables.get(token.value);
            if (value instanceof VariableRef ref) {
                return ref.env.getVariable(ref.token);
            }
            return value;
        }
        if (parent != null) {
            return parent.getVariable(token);
        }
        throw Err.err("Undefined variable: " + token.value, token);
    }

    public void assignVariable(final Token token, final Object value) {
        if (variables.containsKey(token.value)) {
            Object existing = variables.get(token.value);
            if (existing instanceof VariableRef ref) {
                ref.env.assignVariable(ref.token, value);
                return;
            }
            variables.put(token.value, value);
            return;
        }
        if (parent != null) {
            parent.assignVariable(token, value);
            return;
        }
        throw Err.err("Undefined variable: " + token.value, token);
    }

    public void defineVariable(final Token token, final Object value) {
        variables.put(token.value, value);
    }

    public void defineAlias(final Token name, final Environment targetEnv, final Token targetToken) {
        variables.put(name.value, new VariableRef(targetEnv, targetToken));
    }

    public Environment resolveVariableEnv(final Token token) {
        if (variables.containsKey(token.value)) {
            return this;
        }
        if (parent != null) {
            return parent.resolveVariableEnv(token);
        }
        return null;
    }

    public void ensureLocalVariable(final Token token) {
        if (!variables.containsKey(token.value)) {
            variables.put(token.value, null);
        }
    }

    public void addFunction(final FunctionDefinitionNode function) {
        functions.put(String.valueOf(function.name.value), function);
    }

    public void addFunction(final String name, final Object function) {
        functions.put(name, function);
    }

    public Object getFunctionObject(final Token token) {
        if (functions.containsKey(token.value)) {
            return functions.get(token.value);
        }
        if (parent != null) {
            return parent.getFunctionObject(token);
        }
        throw Err.err("function doesn't exist", token);
    }

    public FunctionDefinitionNode getFunctionDefinition(final Token token) {
        Object fn = getFunctionObject(token);
        if (fn instanceof FunctionDefinitionNode def) {
            return def;
        }
        throw Err.err("function doesn't exist", token);
    }

    public static final class VariableRef {
        public final Environment env;
        public final Token token;

        public VariableRef(Environment env, Token token) {
            this.env = env;
            this.token = token;
        }
    }

}
