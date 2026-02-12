package org.nlang.vm;

import org.nlang.lexer.Token;

public record CallInfo(Token name, int argCount, Token assignTarget) {
}
