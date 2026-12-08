package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.BackendSymbolTable;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.alias.AddressTakenAnalysis;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.cfg.HighLevelControlFlowGraphHelper;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;

import java.util.BitSet;

public final class ProcedureContext {
    private final HighLevelFunction func;
    private final ControlFlowGraph<HighLevelInstruction> cfg;
    private final BackendSymbolTable symbolTable;
    private final OperandInterner interner = new OperandInterner();
    private final UseDefCollector collector = new UseDefCollector(interner);
    private BitSet addrTakenPseudos = null;

    public ProcedureContext(HighLevelFunction function, BackendSymbolTable symbolTable) {
        this.func = function;
        this.symbolTable = symbolTable;
        this.cfg = HighLevelControlFlowGraphHelper.build(function);
    }

    public HighLevelFunction func() { return func; }

    public ControlFlowGraph<HighLevelInstruction> cfg() { return cfg; }

    public OperandInterner interner() { return interner; }

    public UseDefCollector collector() { return collector; }

    public BitSet addressTakenPseudos() {
        if (addrTakenPseudos == null) {
            addrTakenPseudos = AddressTakenAnalysis.analyze(this);
        }
        return addrTakenPseudos;
    }
}


