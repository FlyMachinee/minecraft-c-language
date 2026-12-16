package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression;

import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.AstVisitor;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;

import java.io.PrintStream;

public final class VaCopyNode extends VariadicBuiltinNode {
    public ExpressionNode dst;
    public ExpressionNode src;

    public VaCopyNode(SourceLocation wholeLocation, ExpressionNode dst, ExpressionNode src) {
        super(wholeLocation, "__builtin_va_copy");
        this.dst = dst;
        this.src = src;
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
        dumpOperand(stream, indentLevel, "dst", dst);
        dumpOperand(stream, indentLevel, "src", src);
    }
}
