package org.nlang.parser;

import org.nlang.lexer.Token;
import org.nlang.lexer.Token.TokenType;
import org.nlang.err.Err;
import org.nlang.vm.BytecodeFunction;
import org.nlang.vm.CallInfo;
import org.nlang.vm.Instruction;
import org.nlang.vm.OpCode;
import org.nlang.vm.OutArg;

import java.util.ArrayList;
import java.util.List;

public final class BytecodeCompiler {

    private int loopCounter = 0;
    private static final Token PLUS_TOKEN = new Token(TokenType.PLUS, "+", 0, 0, 0);
    private static final Token SMALLER_TOKEN = new Token(TokenType.SMALLER, "<", 0, 0, 0);
    private final java.util.Map<String, FunctionDefinitionNode> functionDefs = new java.util.HashMap<>();

    public BytecodeFunction compile(List<ASTNode> statements) {
        List<Instruction> code = new ArrayList<>();
        collectFunctionDefinitions(statements);
        for (ASTNode stmt : statements) {
            compileStatement(stmt, code);
        }
        code.add(new Instruction(OpCode.PUSH_CONST, null));
        code.add(new Instruction(OpCode.RETURN));
        return new BytecodeFunction("<main>", List.of(), code);
    }

    private void compileStatement(ASTNode node, List<Instruction> code) {
        if (node instanceof FunctionDefinitionNode fn) {
            BytecodeFunction compiled = compileFunction(fn);
            code.add(new Instruction(OpCode.DEF_FUNC, compiled));
            return;
        }
        if (node instanceof VarDeclarationNode v) {
            compileExpression(v.value, code);
            code.add(new Instruction(OpCode.DEF_VAR, v.token));
            return;
        }
        if (node instanceof AssignmentNode a) {
            compileExpression(a.value, code);
            code.add(new Instruction(OpCode.SET_VAR, a.token));
            return;
        }
        if (node instanceof IndexSetNode idxSet) {
            compileExpression(idxSet.arrayVariable, code);
            compileExpression(idxSet.index, code);
            compileExpression(idxSet.value, code);
            code.add(new Instruction(OpCode.SET_INDEX));
            return;
        }
        if (node instanceof PrintNode p) {
            for (ASTNode expr : p.expressions) {
                compileExpression(expr, code);
            }
            code.add(new Instruction(OpCode.PRINT, p.expressions.size()));
            return;
        }
        if (node instanceof ReturnNode r) {
            if (r.value == null) {
                code.add(new Instruction(OpCode.PUSH_CONST, null));
            } else {
                compileExpression(r.value, code);
            }
            code.add(new Instruction(OpCode.RETURN));
            return;
        }
        if (node instanceof BlockNode b) {
            code.add(new Instruction(OpCode.PUSH_ENV));
            for (ASTNode expr : b.getExpressions()) {
                compileStatement(expr, code);
            }
            code.add(new Instruction(OpCode.POP_ENV));
            return;
        }
        if (node instanceof IfNode ifNode) {
            compileExpression(ifNode.condition, code);
            int jumpIfFalse = code.size();
            code.add(new Instruction(OpCode.JUMP_IF_FALSE, 0));
            compileStatement(ifNode.blockExpr, code);
            int end = code.size();
            code.set(jumpIfFalse, new Instruction(OpCode.JUMP_IF_FALSE, end));
            return;
        }
        if (node instanceof ForLoopNode loop) {
            compileForLoop(loop, code);
            return;
        }
        if (node instanceof ForInLoopNode loop) {
            compileForInLoop(loop, code);
            return;
        }
        if (node instanceof AssertNode assertNode) {
            compileAssert(assertNode, code);
            return;
        }
        if (node instanceof CallNode call) {
            compileExpression(call, code);
            code.add(new Instruction(OpCode.POP));
            return;
        }
        compileExpression(node, code);
        code.add(new Instruction(OpCode.POP));
    }

    private BytecodeFunction compileFunction(FunctionDefinitionNode fn) {
        List<Instruction> code = new ArrayList<>();
        for (ASTNode stmt : fn.getBody()) {
            compileStatement(stmt, code);
        }
        code.add(new Instruction(OpCode.PUSH_CONST, null));
        code.add(new Instruction(OpCode.RETURN));
        return new BytecodeFunction(fn.name.value, fn.getParameters(), code);
    }

    private void compileExpression(ASTNode node, List<Instruction> code) {
        if (node instanceof NumberNode n) {
            code.add(new Instruction(OpCode.PUSH_CONST, n.value));
            return;
        }
        if (node instanceof StringNode s) {
            code.add(new Instruction(OpCode.PUSH_CONST, s.value));
            return;
        }
        if (node instanceof BooleanNode b) {
            code.add(new Instruction(OpCode.PUSH_CONST, b.token.type == TokenType.TRUE));
            return;
        }
        if (node instanceof VariableNode v) {
            code.add(new Instruction(OpCode.GET_VAR, v.token));
            return;
        }
        if (node instanceof BinaryNode bin) {
            compileExpression(bin.left, code);
            compileExpression(bin.right, code);
            code.add(new Instruction(OpCode.BIN_OP, bin.operatorToken));
            return;
        }
        if (node instanceof UnaryNode un) {
            compileExpression(un.expr, code);
            code.add(new Instruction(OpCode.UNARY_OP, un.operator));
            return;
        }
        if (node instanceof CallNode call) {
            compileCall(call, code);
            return;
        }
        if (node instanceof IndexAccessNode idx) {
            compileExpression(idx.parent, code);
            compileExpression(idx.index, code);
            code.add(new Instruction(OpCode.GET_INDEX, idx.indexValue));
            return;
        }
        if (node instanceof ChildAccessNode child) {
            compileExpression(child.parent, code);
            code.add(new Instruction(OpCode.GET_FIELD, child.indexToken));
            return;
        }
        if (node instanceof NLangArray arr) {
            for (ASTNode expr : arr.elements) {
                compileExpression(expr, code);
            }
            code.add(new Instruction(OpCode.MAKE_LIST, arr.elements.size()));
            return;
        }
        if (node instanceof ContainerNode obj) {
            obj.fields.forEach((k, v) -> {
                compileExpression(k, code);
                compileExpression(v, code);
            });
            code.add(new Instruction(OpCode.MAKE_OBJECT, obj.fields.size()));
            return;
        }
        if (node instanceof BlockNode b) {
            code.add(new Instruction(OpCode.PUSH_ENV));
            for (ASTNode expr : b.getExpressions()) {
                compileStatement(expr, code);
            }
            code.add(new Instruction(OpCode.POP_ENV));
            return;
        }
        if (node instanceof IfNode ifNode) {
            compileExpression(ifNode.condition, code);
            int jumpIfFalse = code.size();
            code.add(new Instruction(OpCode.JUMP_IF_FALSE, 0));
            compileStatement(ifNode.blockExpr, code);
            int end = code.size();
            code.set(jumpIfFalse, new Instruction(OpCode.JUMP_IF_FALSE, end));
            return;
        }
        throw new IllegalStateException("Unsupported AST node: " + node.getClass().getSimpleName());
    }

    private void compileCall(CallNode call, List<Instruction> code) {
        if (call.callee == null) {
            FunctionDefinitionNode def = functionDefs.get(call.name.value);
            if (def == null) {
                for (ASTNode arg : call.arguments) {
                    compileExpression(arg, code);
                }
                code.add(new Instruction(OpCode.CALL_FUNCTION, call.name, call.arguments.size()));
                return;
            }
            List<Param> params = def.getParameters();
            if (params.size() != call.arguments.size()) {
                throw Err.err("Argument count mismatch in function call: ", call.name);
            }
            for (int i = 0; i < call.arguments.size(); i++) {
                Param param = params.get(i);
                ASTNode arg = call.arguments.get(i);
                if (param.isOut) {
                    if (arg instanceof VariableNode v) {
                        code.add(new Instruction(OpCode.PUSH_CONST, new OutArg(v.token)));
                    } else {
                        throw Err.err("out parameter requires identifier", call.name);
                    }
                } else {
                    compileExpression(arg, code);
                }
            }
            code.add(new Instruction(OpCode.CALL_FUNCTION, call.name, call.arguments.size()));
            return;
        }
        compileExpression(call.callee, code);
        for (ASTNode arg : call.arguments) {
            compileExpression(arg, code);
        }
        Token assignTarget = findAssignTarget(call.callee);
        CallInfo info = new CallInfo(call.name, call.arguments.size(), assignTarget);
        code.add(new Instruction(OpCode.CALL_METHOD, info));
    }

    private void compileAssert(AssertNode node, List<Instruction> code) {
        compileExpression(node.expr, code);
        code.add(new Instruction(OpCode.ASSERT_BOOL, node.token));
        int jumpIfFalse = code.size();
        code.add(new Instruction(OpCode.JUMP_IF_FALSE, 0));
        int endJump = code.size();
        code.add(new Instruction(OpCode.JUMP, 0));
        int failLabel = code.size();
        if (node.message != null) {
            compileExpression(node.message, code);
        } else {
            code.add(new Instruction(OpCode.PUSH_CONST, null));
        }
        code.add(new Instruction(OpCode.ASSERT_FAIL, node.token));
        int end = code.size();
        code.set(jumpIfFalse, new Instruction(OpCode.JUMP_IF_FALSE, failLabel));
        code.set(endJump, new Instruction(OpCode.JUMP, end));
    }

    private void compileForLoop(ForLoopNode loop, List<Instruction> code) {
        Token endToken = new Token(TokenType.IDENTIFIER,
                "__nlang_for_end_" + loopCounter++, 0, 0, 0);

        code.add(new Instruction(OpCode.PUSH_ENV));
        compileExpression(loop.start, code);
        code.add(new Instruction(OpCode.DEF_VAR, loop.indexVariable));

        compileExpression(loop.end, code);
        if (loop.isEqual) {
            code.add(new Instruction(OpCode.PUSH_CONST, 1.0));
            code.add(new Instruction(OpCode.BIN_OP, PLUS_TOKEN));
        }
        code.add(new Instruction(OpCode.DEF_VAR, endToken));

        int loopStart = code.size();
        code.add(new Instruction(OpCode.GET_VAR, loop.indexVariable));
        code.add(new Instruction(OpCode.GET_VAR, endToken));
        code.add(new Instruction(OpCode.BIN_OP, SMALLER_TOKEN));
        int jumpOut = code.size();
        code.add(new Instruction(OpCode.JUMP_IF_FALSE, 0));

        compileStatement(loop.body, code);

        code.add(new Instruction(OpCode.GET_VAR, loop.indexVariable));
        code.add(new Instruction(OpCode.PUSH_CONST, 1.0));
        code.add(new Instruction(OpCode.BIN_OP, PLUS_TOKEN));
        code.add(new Instruction(OpCode.SET_VAR, loop.indexVariable));
        code.add(new Instruction(OpCode.JUMP, loopStart));

        int loopEnd = code.size();
        code.set(jumpOut, new Instruction(OpCode.JUMP_IF_FALSE, loopEnd));
        code.add(new Instruction(OpCode.POP_ENV));
    }

    private void compileForInLoop(ForInLoopNode loop, List<Instruction> code) {
        Token listToken = new Token(TokenType.IDENTIFIER,
                "__nlang_for_list_" + loopCounter++, 0, 0, 0);

        code.add(new Instruction(OpCode.PUSH_ENV));
        compileExpression(loop.end, code);
        code.add(new Instruction(OpCode.COERCE_ITERABLE, loop.endToken));
        code.add(new Instruction(OpCode.DEF_VAR, listToken));

        code.add(new Instruction(OpCode.PUSH_CONST, 0.0));
        code.add(new Instruction(OpCode.DEF_VAR, loop.indexVar));

        int loopStart = code.size();
        code.add(new Instruction(OpCode.GET_VAR, loop.indexVar));
        code.add(new Instruction(OpCode.GET_VAR, listToken));
        code.add(new Instruction(OpCode.GET_LENGTH));
        code.add(new Instruction(OpCode.BIN_OP, SMALLER_TOKEN));
        int jumpOut = code.size();
        code.add(new Instruction(OpCode.JUMP_IF_FALSE, 0));

        code.add(new Instruction(OpCode.GET_VAR, listToken));
        code.add(new Instruction(OpCode.GET_VAR, loop.indexVar));
        code.add(new Instruction(OpCode.GET_INDEX, loop.indexVar));
        code.add(new Instruction(OpCode.DEF_VAR, loop.loopVar));

        compileStatement(loop.body, code);

        code.add(new Instruction(OpCode.GET_VAR, loop.indexVar));
        code.add(new Instruction(OpCode.PUSH_CONST, 1.0));
        code.add(new Instruction(OpCode.BIN_OP, PLUS_TOKEN));
        code.add(new Instruction(OpCode.SET_VAR, loop.indexVar));
        code.add(new Instruction(OpCode.JUMP, loopStart));

        int loopEnd = code.size();
        code.set(jumpOut, new Instruction(OpCode.JUMP_IF_FALSE, loopEnd));
        code.add(new Instruction(OpCode.POP_ENV));
    }

    private Token findAssignTarget(ASTNode callee) {
        if (callee instanceof VariableNode v) {
            return v.token;
        }
        if (callee instanceof CallNode c) {
            return findAssignTarget(c.callee);
        }
        return null;
    }

    private void collectFunctionDefinitions(List<ASTNode> statements) {
        for (ASTNode stmt : statements) {
            if (stmt instanceof FunctionDefinitionNode fn) {
                functionDefs.put(fn.name.value, fn);
            }
        }
    }
}
