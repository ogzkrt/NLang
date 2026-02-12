package org.nlang.parser;

import org.nlang.lexer.Token;

public final class Param {
    public final Token name;
    public final boolean isOut;

    public Param(Token name, boolean isOut) {
        this.name = name;
        this.isOut = isOut;
    }
}
