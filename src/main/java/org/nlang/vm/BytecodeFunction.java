package org.nlang.vm;

import org.nlang.parser.Param;

import java.util.List;

public final class BytecodeFunction {
    public final String name;
    public final List<Param> parameters;
    public final List<Instruction> code;

    public BytecodeFunction(String name, List<Param> parameters, List<Instruction> code) {
        this.name = name;
        this.parameters = parameters;
        this.code = code;
    }
}
