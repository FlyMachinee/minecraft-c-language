package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.liveness;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowProblem;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowSolver;

import java.util.BitSet;

public final class LivenessAnalysis {
    private LivenessAnalysis() { }

    public static DataFlowResult analyze(ProcedureContext ctx) {
        ControlFlowGraph<HighLevelInstruction> cfg = ctx.cfg();
        int slotCount = cfg.slotCount();

        BitSet[] useB = new BitSet[slotCount];
        BitSet[] defB = new BitSet[slotCount];
        BitSet instUse = new BitSet();
        BitSet instDef = new BitSet();

        for (BasicBlock<HighLevelInstruction> block : cfg.blocks()) {
            int id = block.id();
            BitSet use = useB[id] = new BitSet();
            BitSet def = defB[id] = new BitSet();
            for (HighLevelInstruction inst : block.instructions()) {
                instUse.clear();
                instDef.clear();
                ctx.collector().collect(inst, instUse, instDef);
                instUse.andNot(def);
                use.or(instUse);
                def.or(instDef);
            }
        }

        return DataFlowSolver.solve(new LivenessProblem(useB, defB), cfg, ctx.interner().size());
    }

    private record LivenessProblem(BitSet[] use, BitSet[] def) implements DataFlowProblem {
        @Override
        public Direction direction() { return Direction.BACKWARD; }

        @Override
        public Meet meet() { return Meet.UNION; }

        @Override
        public BitSet transfer(int blockId, BitSet before) {
            BitSet live = (BitSet) before.clone();
            live.andNot(def[blockId]);
            live.or(use[blockId]);
            return live;
        }

        @Override
        public void init(BitSet[] afters, int n) { }
    }
}
