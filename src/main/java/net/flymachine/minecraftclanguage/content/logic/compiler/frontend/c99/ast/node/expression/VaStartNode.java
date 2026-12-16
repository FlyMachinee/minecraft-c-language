package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression;

import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.AstVisitor;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;

import java.io.PrintStream;

public final class VaStartNode extends VariadicBuiltinNode {
    public ExpressionNode ap;
    public ExpressionNode last;

    public VaStartNode(SourceLocation wholeLocation, ExpressionNode ap, ExpressionNode last) {
        super(wholeLocation, "__builtin_va_start");
        this.ap = ap;
        this.last = last;
    }

    @Override
    public <T> T accept(AstVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public <T> T accept(ExpressionVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public ExpressionBoolVisitor.BoolGenResult accept(
        ExpressionBoolVisitor visitor, String jumpTarget, boolean inverse) {
        return visitor.visit(this, jumpTarget, inverse);
    }

    @Override
    protected void dumpOperands(PrintStream stream, int indentLevel) {
        dumpOperand(stream, indentLevel, "ap", ap);
        dumpOperand(stream, indentLevel, "last", last);
    }
}
