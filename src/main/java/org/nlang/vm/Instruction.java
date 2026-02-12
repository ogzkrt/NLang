package org.nlang.vm;

public final class Instruction {
    public final OpCode op;
    public final Object operand;
    public final int intOperand;

    public Instruction(OpCode op) {
        this(op, null, 0);
    }

    public Instruction(OpCode op, Object operand) {
        this(op, operand, 0);
    }

    public Instruction(OpCode op, int intOperand) {
        this(op, null, intOperand);
    }

    public Instruction(OpCode op, Object operand, int intOperand) {
        this.op = op;
        this.operand = operand;
        this.intOperand = intOperand;
    }
}
