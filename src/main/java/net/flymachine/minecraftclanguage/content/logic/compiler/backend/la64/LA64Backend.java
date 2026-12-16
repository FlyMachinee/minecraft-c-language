package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64;

import net.flymachine.minecraftclanguage.content.logic.assembler.la64.assembly.LA64AsmStatement;
import net.flymachine.minecraftclanguage.content.logic.compiler.CompilerOptions;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelProgram;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelTopLevel;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring.GraphColoringAllocator;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.linear.SimpleLinearAllocator;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraphDumper;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.C99Frontend;

import java.util.List;

public final class LA64Backend {

    public LA64Backend() { }

    public List<LA64AsmStatement> compile(C99Frontend.Result frontendResult, CompilerOptions options) {
        TacToHighLevelAsmLowerer tacToHLAsm = new TacToHighLevelAsmLowerer(frontendResult.symbolTable());
        HighLevelProgram highLevelProgram = tacToHLAsm.lower(frontendResult.tacProgram());
        BackendSymbolTable backendSymbolTable = tacToHLAsm.getBackendSymbolTable();

        if (options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_RAW)) {
            System.out.println("=== Dumping High-Level Assembly before pseudo operand replacement ===");
            highLevelProgram.dumpPretty(System.out);
            System.out.println("=== Dumping Complete ===");
            System.out.println();
            if (options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_RAW_SYMTAB)) {
                System.out.println("=== Dumping Backend Symbol Table ===");
                backendSymbolTable.dump(System.out);
                System.out.println("=== Dumping Complete ===");
                System.out.println();
            }
        }

        if (options.optimization().level() != CompilerOptions.OptimizationLevel.O0) {
            for (HighLevelTopLevel topLevel : highLevelProgram.topLevels) {
                if (topLevel instanceof HighLevelFunction func) {
                    IntegerStrengthReduction.run(func);
                    ProcedureContext ctx = new ProcedureContext(func, backendSymbolTable);
                    ShiftAddFusion.run(ctx);

                    ctx.updateCfg();

                    if (options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_RAW)) {
                        System.out.println("=== Dumping HLAsm Control Flow Graph for " + func.name + " ===");
                        System.out.print(ControlFlowGraphDumper.toDotDetailed(
                            ctx.cfg(), "cfg_" + func.name + "_hlasm"));
                        System.out.println("=== Dumping Complete ===");
                        System.out.println();
                    }

                    switch (options.optimization().level()) {
                        case O1 -> SimpleLinearAllocator.allocate(ctx);
                        case O2 -> GraphColoringAllocator.allocate(ctx, options);
                    }
                }
            }

            if (options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_REG_ALLOC)) {
                System.out.println("=== Dumping High-Level Assembly after register allocation ===");
                highLevelProgram.dumpPretty(System.out);
                System.out.println("=== Dumping Complete ===");
                System.out.println();
            }
        }

        ReplacePseudoOperandPass replacePseudoOperandPass = new ReplacePseudoOperandPass(backendSymbolTable);
        replacePseudoOperandPass.runOnProgram(highLevelProgram);

        if (options.optimization().level() != CompilerOptions.OptimizationLevel.O0) {
            for (HighLevelTopLevel topLevel : highLevelProgram.topLevels) {
                if (topLevel instanceof HighLevelFunction func) {
                    omitFpSave(func);
                    BranchInvertPeephole.run(func);
                }
            }
        }

        if (options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_PSEUDO)) {
            System.out.println("=== Dumping High-Level Assembly after pseudo operand replacement ===");
            highLevelProgram.dumpPretty(System.out);
            System.out.println("=== Dumping Complete ===");
            System.out.println();
        }

        List<LA64AsmStatement> assembly = new HighLevelAsmToAsmLowerer(backendSymbolTable).lower(highLevelProgram);
        if (options.optimization().level() != CompilerOptions.OptimizationLevel.O0) {
            return StackLoadForwardingPeephole.run(assembly);
        }
        return assembly;
    }

    private static void omitFpSave(HighLevelFunction function) {
        // 函数不使用 $fp 时，省去对 $fp 的保存和恢复
        // 这包括：栈帧的建立以及恢复（$ra、callee-saved 寄存器、局部变量）、函数的栈上实参（需要通过 $fp 访问）、
        // 以及函数是否返回大结构体（此时返回地址保存在栈帧，需要通过 $fp 访问）
        if (function.isLeaf && function.variadicArea == null && function.variableSize == 0
            && function.signature.stackSize() == 0 && !function.returnBigStruct()
            && function.savedRegisters.size() == 1) {
            function.savedRegisters.clear();
        }
    }
}
