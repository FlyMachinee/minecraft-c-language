package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.BackendSymbolTable;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.RegisterAllowance;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;

import java.util.BitSet;
import java.util.function.Consumer;

public final class InterferenceGraphBuilder {

    public static InterferenceGraph buildIntegerGraph(ProcedureContext ctx, DataFlowResult liveness) {
        return InterferenceGraphBuilder.buildGraph(ctx, liveness, RegisterAllowance.GPR_ALLOWANCE);
    }

    public static InterferenceGraph buildFloatingPointGraph(ProcedureContext ctx, DataFlowResult liveness) {
        return InterferenceGraphBuilder.buildGraph(ctx, liveness, RegisterAllowance.FPR_ALLOWANCE);
    }

    public static InterferenceGraph buildGraph(ProcedureContext ctx, DataFlowResult liveness, RegisterAllowance allow) {
        InterferenceGraph graph = InterferenceGraph.baseGraph(allow);

        // 添加所有对应的 Pseudo 至图中
        ctx.func().insts.forEach(inst -> inst.accept(new OperandVisitor(operand -> {
            if (operand instanceof Pseudo pseudo) {
                BackendSymbolTable.Entry e = ctx.symbolTable().get(pseudo.name());
                if (!(e instanceof BackendSymbolTable.ObjectEntry entry)) {
                    return;
                }
                if (!entry.isStatic() && !ctx.addressTakenPseudos().get(ctx.interner().intern(pseudo)) &&
                    allow.isGpr == (entry.asmType() != AsmType.DOUBLE)) {
                    if (!graph.hasNode(operand)) {
                        graph.addNode(operand, 1.0);
                    } else {
                        graph.node(operand).spillCost += 1.0;
                    }
                }
            }
        })));

        // 根据活跃分析结果添加边
        BitSet live = new BitSet(ctx.interner().size());
        BitSet use = new BitSet(ctx.interner().size());
        BitSet def = new BitSet(ctx.interner().size());
        for (BasicBlock<HighLevelInstruction> block : ctx.cfg().blocks()) {
            live.clear();
            live.or(liveness.out(block));

            for (int i = block.instructions().size() - 1; i >= 0; i--) {
                HighLevelInstruction inst = block.instructions().get(i);
                use.clear();
                def.clear();
                ctx.collector().collect(inst, use, def);

                // 对于每个定义的 Pseudo，添加与当前活跃集合中所有 Pseudo 的边
                for (int liveIdx = live.nextSetBit(0); liveIdx >= 0; liveIdx = live.nextSetBit(liveIdx + 1)) {
                    HighLevelOperand liveOperand = ctx.interner().operandAt(liveIdx);
                    if (!graph.hasNode(liveOperand)) {
                        continue;
                    }
                    if (inst instanceof Move move && move.src.equals(liveOperand)) {
                        continue;
                    }

                    for (int defIdx = def.nextSetBit(0); defIdx >= 0; defIdx = def.nextSetBit(defIdx + 1)) {
                        HighLevelOperand defOperand = ctx.interner().operandAt(defIdx);
                        if (!graph.hasNode(defOperand) || defOperand.equals(liveOperand)) {
                            continue;
                        }
                        graph.addEdge(liveOperand, defOperand);
                    }
                }
                // 更新活跃集合
                live.andNot(def);
                live.or(use);
            }
        }

        return graph;
    }

    private record OperandVisitor(Consumer<HighLevelOperand> onVisit) implements HighLevelVisitor<Void> {

        @Override
        public Void visit(Move inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(Ret inst) {
            return null;
        }

        @Override
        public Void visit(Binary inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(AddSi12 inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(Label inst) {
            return null;
        }

        @Override
        public Void visit(Branch inst) {
            return null;
        }

        @Override
        public Void visit(BranchIfZero inst) {
            onVisit.accept(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfNotZero inst) {
            onVisit.accept(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfComparison inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            return null;
        }

        @Override
        public Void visit(Call inst) {
            return null;
        }

        @Override
        public Void visit(Compare inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(DivOrMod inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(BitwiseShift inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(Bitwise inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(ZeroExtend inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(SignExtend inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleFromInt inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleToIntRoundZero inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(CompareDouble inst) {
            onVisit.accept(inst.lhs);
            onVisit.accept(inst.rhs);
            return null;
        }

        @Override
        public Void visit(GetCC inst) {
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(BranchIfCCZero inst) {
            return null;
        }

        @Override
        public Void visit(BranchIfCCNotZero inst) {
            return null;
        }

        @Override
        public Void visit(DoubleNegate inst) {
            onVisit.accept(inst.src);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(LoadAddress inst) {
            onVisit.accept(inst.obj);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(Load inst) {
            onVisit.accept(inst.ptr);
            onVisit.accept(inst.offset);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(Store inst) {
            onVisit.accept(inst.ptr);
            onVisit.accept(inst.offset);
            onVisit.accept(inst.src);
            return null;
        }

        @Override
        public Void visit(AddLeftShift inst) {
            onVisit.accept(inst.base);
            onVisit.accept(inst.index);
            onVisit.accept(inst.dst);
            return null;
        }

        @Override
        public Void visit(CallIndirect inst) {
            onVisit.accept(inst.funcPtr);
            return null;
        }

        @Override
        public Void visit(CopyByteArray inst) {
            onVisit.accept(inst.dst);
            return null;
        }
    }

}
