package org.nlang.vm;

public enum OpCode {
    PUSH_CONST,
    DEF_VAR,
    SET_VAR,
    GET_VAR,
    POP,
    BIN_OP,
    UNARY_OP,
    PRINT,
    JUMP,
    JUMP_IF_FALSE,
    PUSH_ENV,
    POP_ENV,
    COERCE_ITERABLE,
    GET_LENGTH,
    MAKE_LIST,
    MAKE_OBJECT,
    GET_INDEX,
    SET_INDEX,
    GET_FIELD,
    CALL_FUNCTION,
    CALL_METHOD,
    DEF_FUNC,
    RETURN,
    ASSERT_BOOL,
    ASSERT_FAIL
}
