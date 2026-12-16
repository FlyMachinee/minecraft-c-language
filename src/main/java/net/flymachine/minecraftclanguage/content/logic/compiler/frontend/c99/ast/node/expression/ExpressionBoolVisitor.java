package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression;

/**
 * 对表达式进行求值，在求值末尾处生成“若求值结果为真”则跳转的指令
 * <p>
 * 需要保证传入的标签始终有定义，即使该方法最终断言始终跳转或永不跳转也不例外
 * <p>
 * exp - 要求值的表达式
 * <p>
 * jumpTarget - 生成跳转指令的跳转目标
 * <p>
 * inverse - 是否将表达式条件取反
 * <p>
 * 如果生成的跳转指令无条件跳转则返回 {@link BoolGenResult#ALWAYS_JUMP}，如果永不跳转则返回
 * {@link BoolGenResult#NEVER_JUMP}，否则返回 {@link BoolGenResult#VARIOUS}。
 * 返回 {@link BoolGenResult#ALWAYS_JUMP} 或 {@link BoolGenResult#NEVER_JUMP} 时将不生成任何跳转指令
 */
public interface ExpressionBoolVisitor {

    BoolGenResult defaultVisit(ExpressionNode exp, String jumpTarget, boolean inverse);

    default BoolGenResult visit(ConstantNode constant, String jumpTarget, boolean inverse) {
        return defaultVisit(constant, jumpTarget, inverse);
    }

    default BoolGenResult visit(UnaryExpressionNode unaryExp, String jumpTarget, boolean inverse) {
        return defaultVisit(unaryExp, jumpTarget, inverse);
    }

    default BoolGenResult visit(BinaryExpressionNode binaryExp, String jumpTarget, boolean inverse) {
        return defaultVisit(binaryExp, jumpTarget, inverse);
    }

    default BoolGenResult visit(AssignmentNode assignment, String jumpTarget, boolean inverse) {
        return defaultVisit(assignment, jumpTarget, inverse);
    }

    default BoolGenResult visit(VariableNode variable, String jumpTarget, boolean inverse) {
        return defaultVisit(variable, jumpTarget, inverse);
    }

    default BoolGenResult visit(IncrementDecrementNode incrementDecrement, String jumpTarget, boolean inverse) {
        return defaultVisit(incrementDecrement, jumpTarget, inverse);
    }

    default BoolGenResult visit(ConditionalExpressionNode condExp, String jumpTarget, boolean inverse) {
        return defaultVisit(condExp, jumpTarget, inverse);
    }

    default BoolGenResult visit(FunctionCallNode funcCall, String jumpTarget, boolean inverse) {
        return defaultVisit(funcCall, jumpTarget, inverse);
    }

    default BoolGenResult visit(CastExpressionNode castExp, String jumpTarget, boolean inverse) {
        return defaultVisit(castExp, jumpTarget, inverse);
    }

    default BoolGenResult visit(AddressOfNode addrOf, String jumpTarget, boolean inverse) {
        return defaultVisit(addrOf, jumpTarget, inverse);
    }

    default BoolGenResult visit(DereferenceNode deref, String jumpTarget, boolean inverse) {
        return defaultVisit(deref, jumpTarget, inverse);
    }

    default BoolGenResult visit(SubscriptNode subscript, String jumpTarget, boolean inverse) {
        return defaultVisit(subscript, jumpTarget, inverse);
    }

    default BoolGenResult visit(StringLiteralNode string, String jumpTarget, boolean inverse) {
        return defaultVisit(string, jumpTarget, inverse);
    }

    default BoolGenResult visit(SizeOfNode sizeof, String jumpTarget, boolean inverse) {
        return defaultVisit(sizeof, jumpTarget, inverse);
    }

    default BoolGenResult visit(SizeOfTypeNode sizeofType, String jumpTarget, boolean inverse) {
        return defaultVisit(sizeofType, jumpTarget, inverse);
    }

    default BoolGenResult visit(CommaExpressionNode commaExp, String jumpTarget, boolean inverse) {
        return defaultVisit(commaExp, jumpTarget, inverse);
    }

    default BoolGenResult visit(MemberAccessNode memberAccess, String jumpTarget, boolean inverse) {
        return defaultVisit(memberAccess, jumpTarget, inverse);
    }

    default BoolGenResult visit(PointerMemberAccessNode ptrMemberAccess, String jumpTarget, boolean inverse) {
        return defaultVisit(ptrMemberAccess, jumpTarget, inverse);
    }

    default BoolGenResult visit(VaStartNode vaStart, String jumpTarget, boolean inverse) {
        return defaultVisit(vaStart, jumpTarget, inverse);
    }

    default BoolGenResult visit(VaArgNode vaArg, String jumpTarget, boolean inverse) {
        return defaultVisit(vaArg, jumpTarget, inverse);
    }

    default BoolGenResult visit(VaCopyNode vaCopy, String jumpTarget, boolean inverse) {
        return defaultVisit(vaCopy, jumpTarget, inverse);
    }

    default BoolGenResult visit(VaEndNode vaEnd, String jumpTarget, boolean inverse) {
        return defaultVisit(vaEnd, jumpTarget, inverse);
    }

    /**
     * 作为该 visitor 的返回值
     */
    enum BoolGenResult {
        /**
         * 跳转指令的跳转结果在该阶段无法断言
         */
        VARIOUS,

        /**
         * 断言跳转指令无条件跳转
         */
        ALWAYS_JUMP,

        /**
         * 断言跳转指令永不跳转
         */
        NEVER_JUMP
    }
}