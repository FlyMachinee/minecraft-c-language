package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.linear;

import com.google.common.collect.MinMaxPriorityQueue;
import it.unimi.dsi.fastutil.ints.IntHeapPriorityQueue;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.BackendSymbolTable;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.OperandInterner;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.liveness.LivenessAnalysis;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;

import java.util.*;

import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister.*;
import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.*;

public final class SimpleLinearAllocator {

    private final static GeneralPurposeRegister[] GPR_ALLOWS = {S0, S1, S2, S3, S4, S5, S6, S7, S8};
    private final static FloatingPointRegister[] FPR_ALLOWS = {FS0, FS1, FS2, FS3, FS4, FS5, FS6, FS7};

    private final BackendSymbolTable symbolTable;

    public SimpleLinearAllocator(BackendSymbolTable symbolTable) {
        this.symbolTable = symbolTable;
    }

    public void allocate(ProcedureContext ctx) {
        DataFlowResult liveness = LivenessAnalysis.analyze(ctx);

        Map<Pseudo, Integer> integerAlloc = allocate(ctx, liveness, true, GPR_ALLOWS.length);
        Map<Pseudo, Integer> floatingAlloc = allocate(ctx, liveness, false, FPR_ALLOWS.length);

        // 进行操作数替换
        PseudoReplacer.replace(ctx.func(), integerAlloc, GPR_ALLOWS);
        PseudoReplacer.replace(ctx.func(), floatingAlloc, FPR_ALLOWS);

        // 将分配使用的寄存器写入函数信息
        ctx.func().savedRegisters.addAll(
            integerAlloc.values().stream().distinct().sorted().map(i -> GPR_ALLOWS[i]).toList());
        ctx.func().savedRegisters.addAll(
            floatingAlloc.values().stream().distinct().sorted().map(i -> FPR_ALLOWS[i]).toList());
    }

    @SuppressWarnings({"UnstableApiUsage"})
    private Map<Pseudo, Integer> allocate(ProcedureContext ctx, DataFlowResult liveness, boolean allocateGpr,
        int regCount) {

        BitSet candidates = collectCandidates(ctx, allocateGpr);
        List<LiveRange> liveRanges = collectRanges(ctx, liveness, candidates);

        IntHeapPriorityQueue freeRegisters = new IntHeapPriorityQueue();
        for (int i = 0; i < regCount; ++i) {
            freeRegisters.enqueue(i);
        }
        MinMaxPriorityQueue<LiveRange> active =
            MinMaxPriorityQueue.<LiveRange>orderedBy(Comparator.comparingInt(lr -> lr.end)).create();
        Map<Pseudo, Integer> allocation = new HashMap<>();

        for (LiveRange lr : liveRanges) {
            // 回收过期区间及其分配的寄存器
            int now = lr.start;
            while (!active.isEmpty() && Objects.requireNonNull(active.peek()).end < now) {
                LiveRange expired = active.poll();
                freeRegisters.enqueue((int) allocation.get(Objects.requireNonNull(expired).pseudo));
            }

            // 尝试分配当前区间
            if (!freeRegisters.isEmpty()) {
                // 有空闲寄存器
                int regIndex = freeRegisters.dequeueInt();
                allocation.put(lr.pseudo, regIndex);
                active.add(lr);
            } else {
                // 没有空闲寄存器，溢出
                // 溢出 end 最大的
                LiveRange spill = active.peekLast();
                if (Objects.requireNonNull(spill).end > lr.end) {
                    // 溢出 spill，分配其寄存器给当前区间
                    active.pollLast();
                    allocation.put(lr.pseudo, allocation.get(spill.pseudo));
                    allocation.remove(spill.pseudo);
                    active.add(lr);
                }
                // 否则溢出自己
            }
        }

        return allocation;
    }

    private BitSet collectCandidates(ProcedureContext ctx, boolean allocateGpr) {
        BitSet candidates = new BitSet();
        OperandInterner interner = ctx.interner();

        for (int id = 0; id < interner.size(); id++) {
            String name = interner.pseudoAt(id).name();
            BackendSymbolTable.ObjectEntry entry = (BackendSymbolTable.ObjectEntry) symbolTable.get(name);
            boolean typeAllowed = entry.asmType() == AsmType.DOUBLE ^ allocateGpr;
            if (typeAllowed && !entry.isStatic()) {
                candidates.set(id);
            }
        }
        candidates.andNot(ctx.addressTakenPseudos());
        return candidates;
    }

    private static List<LiveRange> collectRanges(ProcedureContext ctx, DataFlowResult liveness, BitSet candidates) {
        OperandInterner interner = ctx.interner();
        LiveRange[] pseudos = new LiveRange[interner.size()];
        BitSet live = new BitSet();
        BitSet use = new BitSet();
        BitSet def = new BitSet();
        BitSet tmp = new BitSet();

        List<BasicBlock<HighLevelInstruction>> blocks = ctx.cfg().blocks();
        // 从函数开头编号，每条指令先读后写，标签不占位置
        int position = 2 * blocks.stream().mapToInt(block -> block.instructions().size()).sum();

        // 倒序处理每个基本块，倒序处理其内部指令
        // 使 position 与实际的逻辑位置保持一致
        for (int i = blocks.size() - 1; i >= 0; i--) {
            BasicBlock<HighLevelInstruction> block = blocks.get(i);
            live.clear();
            live.or(liveness.out(block.id()));

            for (int j = block.instructions().size() - 1; j >= 0; j--) {
                HighLevelInstruction inst = block.instructions().get(j);
                use.clear();
                def.clear();
                ctx.collector().collect(inst, use, def);

                // 写入点
                tmp.clear();
                tmp.or(live);
                tmp.or(def);
                tmp.and(candidates); // 仅分配非 aliased pseudo
                markPosition(interner, pseudos, tmp, --position);

                // 回推活跃信息
                live.andNot(def);
                live.or(use);

                // 读取点
                tmp.clear();
                tmp.or(live);
                tmp.and(candidates);
                markPosition(interner, pseudos, tmp, --position);
            }
        }

        List<LiveRange> ranges = new ArrayList<>();
        for (LiveRange range : pseudos) {
            if (range != null) {
                ranges.add(range);
            }
        }
        ranges.sort(Comparator.comparingInt(range -> range.start));
        return ranges;
    }

    private static void markPosition(OperandInterner interner, LiveRange[] pseudos, BitSet live, int position) {
        for (int id = live.nextSetBit(0); id >= 0; id = live.nextSetBit(id + 1)) {
            if (pseudos[id] == null) {
                pseudos[id] = new LiveRange(position, position, interner.pseudoAt(id));
            } else {
                pseudos[id].start = position;
            }
        }
    }

    private static final class LiveRange {
        int start;
        int end;
        final Pseudo pseudo;

        LiveRange(int start, int end, Pseudo pseudo) {
            this.start = start;
            this.end = end;
            this.pseudo = pseudo;
        }
    }

    private record PseudoReplacer(Map<Pseudo, Integer> allocation, LA64Register[] allows)
        implements HighLevelVisitor<Void> {

        public static void replace(HighLevelFunction func, Map<Pseudo, Integer> allocation, LA64Register[] allows) {
            PseudoReplacer replacer = new PseudoReplacer(allocation, allows);
            replacer.replaceInner(func);
        }

        private void replaceInner(HighLevelFunction func) {
            for (HighLevelInstruction inst : func.insts) {
                inst.accept(this);
            }
        }

        private HighLevelOperand replaceOperand(HighLevelOperand operand) {
            if (operand instanceof Pseudo pseudo && allocation.containsKey(pseudo)) {
                int regIndex = allocation.get(pseudo);
                operand = (HighLevelOperand) allows[regIndex];
            }
            return operand;
        }

        @Override
        public Void visit(Move inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Ret inst) {
            return null;
        }

        @Override
        public Void visit(Binary inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(AddSi12 inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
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
            inst.cond = replaceOperand(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfNotZero inst) {
            inst.cond = replaceOperand(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfComparison inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            return null;
        }

        @Override
        public Void visit(Call inst) {
            return null;
        }

        @Override
        public Void visit(Compare inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DivOrMod inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(BitwiseShift inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Bitwise inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(ZeroExtend inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(SignExtend inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleFromInt inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleToIntRoundZero inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(CompareDouble inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            return null;
        }

        @Override
        public Void visit(GetCC inst) {
            inst.dst = replaceOperand(inst.dst);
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
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(LoadAddress inst) {
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Load inst) {
            inst.ptr = replaceOperand(inst.ptr);
            inst.offset = replaceOperand(inst.offset);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Store inst) {
            inst.ptr = replaceOperand(inst.ptr);
            inst.offset = replaceOperand(inst.offset);
            inst.src = replaceOperand(inst.src);
            return null;
        }

        @Override
        public Void visit(AddLeftShift inst) {
            inst.base = replaceOperand(inst.base);
            inst.index = replaceOperand(inst.index);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(CallIndirect inst) {
            inst.funcPtr = replaceOperand(inst.funcPtr);
            return null;
        }

        @Override
        public Void visit(CopyByteArray inst) {
            return null;
        }
    }
}
