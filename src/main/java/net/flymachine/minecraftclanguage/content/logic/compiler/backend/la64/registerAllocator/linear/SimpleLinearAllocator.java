package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.linear;

import com.google.common.collect.MinMaxPriorityQueue;
import it.unimi.dsi.fastutil.ints.IntHeapPriorityQueue;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64RegisterResolver;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.BackendSymbolTable;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.OperandInterner;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.RegisterAllowance;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.liveness.LivenessAnalysis;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;

import java.util.*;

public final class SimpleLinearAllocator {

    private final BackendSymbolTable symbolTable;

    public SimpleLinearAllocator(BackendSymbolTable symbolTable) {
        this.symbolTable = symbolTable;
    }

    public void allocate(ProcedureContext ctx) {
        DataFlowResult liveness = LivenessAnalysis.analyze(ctx);
        BitSet callWrites = collectCallWrites(ctx);

        Map<Pseudo, LA64Register> integerAlloc = allocate(ctx, liveness, RegisterAllowance.GPR_ALLOWANCE, callWrites);
        Map<Pseudo, LA64Register> floatingAlloc = allocate(ctx, liveness, RegisterAllowance.FPR_ALLOWANCE, callWrites);

        // 进行操作数替换
        PseudoReplacer.replace(ctx.func(), integerAlloc);
        PseudoReplacer.replace(ctx.func(), floatingAlloc);

        // 将分配使用的寄存器写入函数信息
        ctx.func().savedRegisters.addAll(
            integerAlloc.values().stream().filter(RegisterAllowance.GPR_ALLOWANCE.staticReg::contains).distinct()
                        .sorted().toList());
        ctx.func().savedRegisters.addAll(
            floatingAlloc.values().stream().filter(RegisterAllowance.FPR_ALLOWANCE.staticReg::contains).distinct()
                         .sorted().toList());
    }

    @SuppressWarnings({"UnstableApiUsage"})
    private Map<Pseudo, LA64Register> allocate(ProcedureContext ctx, DataFlowResult liveness,
        RegisterAllowance regAllow, BitSet callWrites) {

        final boolean isGpr = regAllow.isGpr;
        final LA64Register.RegType regType = isGpr ? LA64Register.RegType.GPR : LA64Register.RegType.FPR;
        final LA64RegisterResolver resolver = LA64RegisterResolver.getInstance();

        BitSet candidates = collectCandidates(ctx, isGpr);
        List<LiveRange> liveRanges = collectRanges(ctx, liveness, candidates);

        IntHeapPriorityQueue freeSaved = new IntHeapPriorityQueue(
            regAllow.staticReg.stream().mapToInt(LA64Register::getNumber).toArray());
        IntHeapPriorityQueue freeTemps = new IntHeapPriorityQueue(
            regAllow.temporaryReg.stream().mapToInt(LA64Register::getNumber).toArray());

        MinMaxPriorityQueue<LiveRange> active =
            MinMaxPriorityQueue.<LiveRange>orderedBy(Comparator.comparingInt(lr -> lr.end)).create();
        Map<Pseudo, Integer> allocation = new HashMap<>();

        for (LiveRange lr : liveRanges) {
            // 回收过期区间及其分配的寄存器
            int now = lr.start;
            while (!active.isEmpty() && Objects.requireNonNull(active.peek()).end < now) {
                LiveRange expired = active.poll();
                int regIndex = allocation.get(Objects.requireNonNull(expired).pseudo);
                LA64Register reg = resolver.getRegister(regType, regIndex).orElseThrow();
                if (reg.isStatic()) {
                    freeSaved.enqueue(regIndex);
                } else {
                    freeTemps.enqueue(regIndex);
                }
            }

            // 当前区间是否跨越函数调用
            int firstCall = callWrites.nextSetBit(lr.start);
            boolean crossCall = firstCall >= 0 && firstCall <= lr.end;

            // 优先使用临时寄存器，若跨越函数调用、或者没有空闲临时寄存器，则使用静态寄存器
            IntHeapPriorityQueue pool = !crossCall && !freeTemps.isEmpty() ? freeTemps : freeSaved;

            // 尝试分配当前区间
            if (!pool.isEmpty()) {
                // 有空闲寄存器
                int regIndex = pool.dequeueInt();
                allocation.put(lr.pseudo, regIndex);
                active.add(lr);
            } else {
                // 此时 pool 一定为 freeSaved
                // 没有空闲寄存器，溢出
                // 溢出 end 最大的
                LiveRange spill = active.peekLast();
                if (Objects.requireNonNull(spill).end > lr.end) {
                    int regIndex = allocation.get(spill.pseudo);
                    LA64Register reg = resolver.getRegister(regType, regIndex).orElseThrow();

                    // 此处条件逻辑为
                    // 若当前 Pseudo 不跨越函数调用，则可以分配至临时寄存器或静态寄存器
                    // 若当前 Pseudo 跨越函数调用，则只能分配至静态寄存器
                    // 即 !crossCall || reg.isStatic()
                    /*
                        考察条件 !crossCall || reg.isStatic()
                        当 crossCall 为 false 时，此条件为 true
                        当 crossCall 为 true 时，说明当前区间跨越调用点 p，即 lr.start <= p <= lr.end
                        此时，active 中区间的 start 均小于等于 lr.start
                        而在此调用点处，end 均大于 lr.end
                        即 spill.start <= lr.start <= p <= lr.end < spill.end
                        则 spill 也跨越调用点 p，其分配到的寄存器 reg 必然为静态寄存器
                        从而该条件始终成立
                     */
                    assert !crossCall || reg.isStatic();

                    // 溢出 spill，分配其寄存器给当前区间
                    active.pollLast();
                    allocation.put(lr.pseudo, allocation.get(spill.pseudo));
                    allocation.remove(spill.pseudo);
                    active.add(lr);
                }
                // 否则溢出自己
            }
        }

        Map<Pseudo, LA64Register> result = new HashMap<>();
        for (Map.Entry<Pseudo, Integer> entry : allocation.entrySet()) {
            Pseudo pseudo = entry.getKey();
            int regIndex = entry.getValue();
            LA64Register reg = resolver.getRegister(regType, regIndex).orElseThrow();
            result.put(pseudo, reg);
        }
        return result;
    }

    private BitSet collectCandidates(ProcedureContext ctx, boolean allocateGpr) {
        BitSet candidates = new BitSet();
        OperandInterner interner = ctx.interner();

        for (int id = 0; id < interner.size(); id++) {
            if (!interner.isPseudo(id)) {
                continue;
            }
            String name = interner.pseudoAt(id).name();
            if (symbolTable.get(name) instanceof BackendSymbolTable.ObjectEntry entry
                && entry.asmType() instanceof AsmType.PrimitiveType
                && allocateGpr == !AsmType.DOUBLE.equals(entry.asmType()) && !entry.isStatic()) {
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

    private static BitSet collectCallWrites(ProcedureContext ctx) {
        BitSet callWrites = new BitSet();
        int position = 0;

        for (BasicBlock<HighLevelInstruction> block : ctx.cfg().blocks()) {
            for (HighLevelInstruction inst : block.instructions()) {
                if (inst instanceof Call || inst instanceof CallIndirect) {
                    callWrites.set(position + 1);
                }
                position += 2;
            }
        }

        return callWrites;
    }

    private record PseudoReplacer(Map<Pseudo, LA64Register> allocation)
        implements HighLevelVisitor<Void> {

        public static void replace(HighLevelFunction func, Map<Pseudo, LA64Register> allocation) {
            PseudoReplacer replacer = new PseudoReplacer(allocation);
            replacer.replaceInner(func);
        }

        private void replaceInner(HighLevelFunction func) {
            for (HighLevelInstruction inst : func.insts) {
                inst.accept(this);
            }
        }

        private HighLevelOperand replaceOperand(HighLevelOperand operand) {
            if (operand instanceof Pseudo pseudo && allocation.containsKey(pseudo)) {
                operand = (HighLevelOperand) allocation.get(pseudo);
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
